package teikengstudio.xmpro.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import java.io.File

/**
 * Process-wide Media3 disk cache and burst-buffering LoadControl.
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
    private const val HTTP_TIMEOUT_MS = 15_000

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

    fun mediaSourceFactory(context: Context): MediaSource.Factory {
        val appContext = context.applicationContext
        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(HTTP_TIMEOUT_MS)
            .setReadTimeoutMs(HTTP_TIMEOUT_MS)
        val localFactory = DefaultDataSource.Factory(appContext, httpFactory)
        val cacheFactory = CacheDataSource.Factory()
            .setCache(getCache(appContext))
            .setUpstreamDataSourceFactory(httpFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

        val routingFactory = DataSource.Factory {
            SchemeRoutingDataSource(
                httpCache = cacheFactory.createDataSource(),
                local = localFactory.createDataSource(),
            )
        }
        return DefaultMediaSourceFactory(routingFactory)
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

        override fun open(dataSpec: androidx.media3.datasource.DataSpec): Long {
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
