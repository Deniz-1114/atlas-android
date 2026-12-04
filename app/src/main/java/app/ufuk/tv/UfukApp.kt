package app.ufuk.tv

import android.app.Application
import app.ufuk.tv.data.SettingsStore
import app.ufuk.tv.data.UfukRepository
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class UfukApp : Application(), SingletonImageLoader.Factory {

    lateinit var settings: SettingsStore
        private set

    lateinit var repository: UfukRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        settings = SettingsStore(this)
        repository = UfukRepository(settings)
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
        lateinit var instance: UfukApp
            private set
    }
}
