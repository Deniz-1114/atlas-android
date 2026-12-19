package app.atlas.tv

import android.app.Application
import app.atlas.tv.data.AtlasRepository
import app.atlas.tv.data.EmbeddedServer
import app.atlas.tv.data.ServerMode
import app.atlas.tv.data.SettingsStore
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class AtlasApp : Application(), SingletonImageLoader.Factory {

    lateinit var settings: SettingsStore
        private set

    lateinit var repository: AtlasRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        settings = SettingsStore(this)
        repository = AtlasRepository(settings)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            settings.settingsFlow.collect { config ->
                runCatching {
                    if (config.serverMode == ServerMode.ON_DEVICE) {
                        EmbeddedServer.start(this@AtlasApp, config.localPort, config.bindLan, config.lanUsername, config.lanPassword)
                    } else {
                        EmbeddedServer.stop()
                    }
                }
            }
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val okHttp = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(18, TimeUnit.SECONDS)
            .build()
        return ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { okHttp }))
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("atlas_img_cache"))
                    .maxSizePercent(0.04)
                    .build()
            }
            .crossfade(false)
            .build()
    }

    companion object {
        lateinit var instance: AtlasApp
            private set
    }
}
