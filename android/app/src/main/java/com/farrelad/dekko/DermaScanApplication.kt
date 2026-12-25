package com.farrelad.dekko

import android.app.Application
import com.farrelad.dekko.di.AppContainer
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck

class DermaScanApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        val firebaseApp = FirebaseApp.initializeApp(this)
        if (firebaseApp != null) {
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(appCheckProvider())
        }
        container.telemetry.init(this)
    }
}
