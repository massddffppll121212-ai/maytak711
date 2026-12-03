package com.example

import android.app.Application
import android.util.Log

class MeethaqApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        // Log any uncaught exception before system crash dialog to assist in diagnostics
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            Log.e("MeethaqAppCrash", "FATAL EXCEPTION on thread ${thread.name}: ${throwable.message}", throwable)
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }
}
