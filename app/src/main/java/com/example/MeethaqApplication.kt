package com.example

import android.app.Application
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

class MeethaqApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        // Log any uncaught exception before system crash dialog to assist in diagnostics
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            Log.e("MeethaqAppCrash", "FATAL EXCEPTION on thread ${thread.name}: ${throwable.message}", throwable)
            defaultHandler?.uncaughtException(thread, throwable)
        }

        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                val options = FirebaseOptions.Builder()
                    .setApplicationId("1:492893012879:android:6971178760e546aa9981fa")
                    .setApiKey("AIzaSyBCYhGua7HRznZb9mUIDjx0-vgR9cn7H-0")
                    .setProjectId("gen-lang-client-0199534867")
                    .setGcmSenderId("492893012879")
                    .setStorageBucket("gen-lang-client-0199534867.firebasestorage.app")
                    .build()
                FirebaseApp.initializeApp(this, options)
                Log.i("MeethaqApplication", "FirebaseApp initialized via fallback options.")
            }
        } catch (e: Throwable) {
            Log.e("MeethaqApplication", "Error during Firebase fallback initialization", e)
        }
    }
}
