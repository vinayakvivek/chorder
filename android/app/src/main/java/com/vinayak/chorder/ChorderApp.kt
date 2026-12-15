package com.vinayak.chorder

import android.app.Application
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

/**
 * The app's own Firebase project (the website uses an older one). These values ship inside every copy of
 * the app and aren't secret; access is controlled by sign-in and the Firestore rules.
 */
object FirebaseConfig {
    const val WEB_CLIENT_ID = "445798977384-g8t0ijrss8trvc6bhurjt6tejvj6ahdd.apps.googleusercontent.com"

    val options: FirebaseOptions = FirebaseOptions.Builder()
        .setProjectId("chorder-6695e")
        .setApplicationId("1:445798977384:android:b106e8a03f055868af50dd")
        .setApiKey("AIzaSyAygmJuDJsO0KLmHbymJ5IEOjY3CEuCcEY")
        .setGcmSenderId("445798977384")
        .build()
}

class ChorderApp : Application() {
    override fun onCreate() {
        super.onCreate()
        if (FirebaseApp.getApps(this).isEmpty()) FirebaseApp.initializeApp(this, FirebaseConfig.options)
    }
}
