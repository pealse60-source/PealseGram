package com.pealsegram.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.pealsegram.app.data.ServiceLocator
import com.pealsegram.app.data.media.PealseImageLoader
import com.pealsegram.app.data.notifications.PushTokenRegistrar

class PealseGramApp : Application(), ImageLoaderFactory {

    override fun onCreate() {
        super.onCreate()
        ServiceLocator.init(this)
        // The registrar is a no-op until a valid google-services.json is added
        // to the build; it never crashes a build without Firebase.
        PushTokenRegistrar.register(this)
    }

    override fun newImageLoader(): ImageLoader = PealseImageLoader.get(this)
}
