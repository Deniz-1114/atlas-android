package app.atlas.tv

import android.app.Application
import app.atlas.tv.data.SettingsStore
import app.atlas.tv.data.AtlasRepository
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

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
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val okHttp = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
        return ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { okHttp }))
            }
            .build()
    }

    companion object {
        lateinit var instance: AtlasApp
            private set
    }
}
