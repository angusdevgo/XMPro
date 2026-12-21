package teikengstudio.xmpro.player

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import teikengstudio.xmpro.api.XmlyHttp
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Process-wide Media3 disk cache, OkHttp-backed CDN streaming, and burst-buffering LoadControl.
 *
 * Speech audiobooks are small (~3-8 MB per episode). Buffering up to 5 minutes
 * ahead into a 200 MB LRU disk cache lets cellular 5G/4G radios burst-download
 * most or all of an episode in seconds and then drop back to idle instead of
 * waking the modem every 50 seconds.
 */
@OptIn(UnstableApi::class)
internal object AudioCache {
    private const val CACHE_DIR_NAME = "audio_cache"
    private const val MAX_CACHE_BYTES = 200L * 1024L * 1024L
    const val DEFAULT_PREFETCH_BYTES = 1_536L * 1024L // ~1.5 MB (~3 min of 64 kbps speech)

    private const val MIN_BUFFER_MS = 120_000
    private const val MAX_BUFFER_MS = 300_000
    private const val BUFFER_FOR_PLAYBACK_MS = 1_500
    private const val BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS = 3_000
    private const val BACK_BUFFER_MS = 30_000

    @Volatile
    private var cache: SimpleCache? = null

    private fun getCache(context: Context): SimpleCache {
        cache?.let { return it }
        return synchronized(this) {
            cache ?: run {
                val appContext = context.applicationContext
                val dir = File(appContext.cacheDir, CACHE_DIR_NAME)
                SimpleCache(
                    dir,
                    LeastRecentlyUsedCacheEvictor(MAX_CACHE_BYTES),
                    StandaloneDatabaseProvider(appContext),
                ).also { cache = it }
            }
        }
    }

    private fun httpFactory(): DataSource.Factory = DataSource.Factory {
        OkHttpStreamDataSource(XmlyHttp.streamClient)
    }

    private fun cacheDataSourceFactory(context: Context): CacheDataSource.Factory {
        val appContext = context.applicationContext
        return CacheDataSource.Factory()
            .setCache(getCache(appContext))
            .setUpstreamDataSourceFactory(httpFactory())
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    fun mediaSourceFactory(context: Context): MediaSource.Factory {
        val appContext = context.applicationContext
        val localFactory = DefaultDataSource.Factory(appContext, httpFactory())
        val cacheFactory = cacheDataSourceFactory(appContext)

        val routingFactory = DataSource.Factory {
            SchemeRoutingDataSource(
                httpCache = cacheFactory.createDataSource(),
                local = localFactory.createDataSource(),
            )
        }
        return DefaultMediaSourceFactory(routingFactory)
    }

    /**
     * Prefetches up to [maxBytes] of an upcoming episode into [SimpleCache] so
     * track transitions succeed immediately even in weak-signal zones.
     */
    fun prefetch(
        context: Context,
        url: String,
        cacheKey: String,
        maxBytes: Long = DEFAULT_PREFETCH_BYTES,
        cancel: AtomicBoolean = AtomicBoolean(false),
    ): Boolean {
        if (url.isBlank() || cacheKey.isBlank() || maxBytes <= 0L) return false
        val scheme = runCatching { Uri.parse(url).scheme?.lowercase() }.getOrNull()
        if (scheme != "http" && scheme != "https") return false
        val simpleCache = getCache(context)
        val alreadyCached = runCatching { simpleCache.getCachedBytes(cacheKey, 0L, maxBytes) }.getOrDefault(0L)
        if (alreadyCached >= minOf(maxBytes, 512L * 1024L)) {
            return true
        }
        val spec = DataSpec.Builder()
            .setUri(url)
            .setKey(cacheKey)
            .setPosition(0L)
            .setLength(maxBytes)
            .build()
        val dataSource = cacheDataSourceFactory(context).createDataSource()
        var writerRef: CacheWriter? = null
        val writer = CacheWriter(
            dataSource,
            spec,
            null,
        ) { _, _, _ ->
            if (cancel.get()) {
                writerRef?.cancel()
            }
        }
        writerRef = writer
        return try {
            if (cancel.get()) return false
            writer.cache()
            Log.i("XMProPower", "prefetch cached key=$cacheKey")
            true
        } catch (error: Exception) {
            if (!cancel.get()) {
                Log.d("XMProPower", "prefetch skipped key=$cacheKey: ${error.message}")
            }
            false
        }
    }

    fun loadControl(): LoadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(
            MIN_BUFFER_MS,
            MAX_BUFFER_MS,
            BUFFER_FOR_PLAYBACK_MS,
            BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS,
        )
        .setBackBuffer(BACK_BUFFER_MS, /* retainBackBufferFromKeyframe = */ false)
        .build()

    /**
     * Lightweight OkHttp-backed [DataSource] that reuses [XmlyHttp.streamClient]'s
     * connection pool and HTTP/2 multiplexing without extra Maven dependencies.
     */
    private class OkHttpStreamDataSource(
        private val client: OkHttpClient,
    ) : BaseDataSource(/* isNetwork = */ true) {
        private var currentSpec: DataSpec? = null
        private var response: Response? = null
        private var stream: InputStream? = null
        private var opened = false
        private var bytesToRead = C.LENGTH_UNSET.toLong()
        private var bytesRead = 0L

        override fun open(dataSpec: DataSpec): Long {
            currentSpec = dataSpec
            bytesRead = 0L
            transferInitializing(dataSpec)

            val builder = Request.Builder().url(dataSpec.uri.toString())
            dataSpec.httpRequestHeaders.forEach { (k, v) -> builder.header(k, v) }
            if (dataSpec.position > 0L || dataSpec.length != C.LENGTH_UNSET.toLong()) {
                val range = buildString {
                    append("bytes=").append(dataSpec.position).append('-')
                    if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
                        append(dataSpec.position + dataSpec.length - 1L)
                    }
                }
                builder.header("Range", range)
            }

            val resp = try {
                client.newCall(builder.build()).execute()
            } catch (io: IOException) {
                throw HttpDataSource.HttpDataSourceException.createForIOException(
                    io,
                    dataSpec,
                    HttpDataSource.HttpDataSourceException.TYPE_OPEN,
                )
            }
            response = resp
            val code = resp.code
            if (code !in 200..299) {
                val headers = resp.headers.toMultimap()
                closeQuietly()
                throw HttpDataSource.InvalidResponseCodeException(
                    code,
                    resp.message,
                    null,
                    headers,
                    dataSpec,
                    ByteArray(0),
                )
            }

            val body = resp.body ?: run {
                closeQuietly()
                throw HttpDataSource.HttpDataSourceException(
                    "Empty response body",
                    dataSpec,
                    PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
                    HttpDataSource.HttpDataSourceException.TYPE_OPEN,
                )
            }
            stream = body.byteStream()
            val contentLength = body.contentLength()
            bytesToRead = when {
                dataSpec.length != C.LENGTH_UNSET.toLong() && contentLength >= 0L ->
                    minOf(dataSpec.length, contentLength)
                dataSpec.length != C.LENGTH_UNSET.toLong() -> dataSpec.length
                contentLength >= 0L -> contentLength
                else -> C.LENGTH_UNSET.toLong()
            }
            opened = true
            transferStarted(dataSpec)
            return bytesToRead
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (length == 0) return 0
            if (bytesToRead != C.LENGTH_UNSET.toLong()) {
                val remaining = bytesToRead - bytesRead
                if (remaining <= 0L) return C.RESULT_END_OF_INPUT
                val toRead = minOf(length.toLong(), remaining).toInt()
                return readInternal(buffer, offset, toRead)
            }
            return readInternal(buffer, offset, length)
        }

        private fun readInternal(buffer: ByteArray, offset: Int, length: Int): Int {
            val input = stream ?: return C.RESULT_END_OF_INPUT
            val read = try {
                input.read(buffer, offset, length)
            } catch (io: IOException) {
                throw HttpDataSource.HttpDataSourceException.createForIOException(
                    io,
                    currentSpec ?: DataSpec(Uri.EMPTY),
                    HttpDataSource.HttpDataSourceException.TYPE_READ,
                )
            }
            if (read == -1) return C.RESULT_END_OF_INPUT
            bytesRead += read
            bytesTransferred(read)
            return read
        }

        override fun getUri(): Uri? =
            response?.request?.url?.toString()?.let(Uri::parse) ?: currentSpec?.uri

        override fun getResponseHeaders(): Map<String, List<String>> =
            response?.headers?.toMultimap() ?: emptyMap()

        override fun close() {
            currentSpec = null
            closeQuietly()
            if (opened) {
                opened = false
                transferEnded()
            }
        }

        private fun closeQuietly() {
            runCatching { stream?.close() }
            stream = null
            runCatching { response?.close() }
            response = null
        }
    }

    /**
     * Routes http/https streams through [SimpleCache] while leaving local
     * `file://` downloads untouched so offline files are never duplicated.
     */
    private class SchemeRoutingDataSource(
        private val httpCache: DataSource,
        private val local: DataSource,
    ) : DataSource {
        private var active: DataSource = local

        override fun addTransferListener(transferListener: androidx.media3.datasource.TransferListener) {
            httpCache.addTransferListener(transferListener)
            local.addTransferListener(transferListener)
        }

        override fun open(dataSpec: DataSpec): Long {
            val scheme = dataSpec.uri.scheme?.lowercase()
            active = if (scheme == "http" || scheme == "https") httpCache else local
            return active.open(dataSpec)
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
            active.read(buffer, offset, length)

        override fun getUri() = active.uri

        override fun getResponseHeaders(): Map<String, List<String>> = active.responseHeaders

        override fun close() {
            active.close()
        }
    }
}
