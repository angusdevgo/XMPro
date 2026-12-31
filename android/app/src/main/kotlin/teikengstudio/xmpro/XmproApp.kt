package teikengstudio.xmpro

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import teikengstudio.xmpro.data.AppContainer
import teikengstudio.xmpro.nativebridge.XmproNative

/** Owns the single service graph and tuned global Coil image cache for the process. */
class XmproApp : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // Touch native bridge early so libxmpro_core.so initializes before storage & DSP.
        XmproNative.isAvailable
        container = AppContainer(this)
        // A crash during a debit leaves `submitting` receipts; reconcile them
        // locally before any playback or download can start.
        runCatching { container.ledger.recoverAll() }
    }

    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_cover_cache"))
                    .maxSizeBytes(128L * 1024L * 1024L)
                    .build()
            }
            .allowHardware(true)
            .respectCacheHeaders(false)
            .build()
}
