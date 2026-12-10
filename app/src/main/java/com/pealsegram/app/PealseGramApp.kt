package com.pealsegram.app

import android.app.Application
import com.pealsegram.app.data.ServiceLocator

class PealseGramApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ServiceLocator.init(this)
    }
}
