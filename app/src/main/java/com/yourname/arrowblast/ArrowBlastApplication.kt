package com.yourname.arrowblast

import android.app.Application
import android.util.Log

/**
 * Custom Application class with global CrashGuard.
 * Intercepts and safely suppresses any unhandled runtime exceptions from 3rd-party ad SDK
 * background worker threads so the core game process never crashes.
 */
class ArrowBlastApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        installCrashGuard()
    }

    companion object {
        fun installCrashGuard() {
            val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                val trace = throwable.stackTraceToString()
                val isAdRelated = trace.contains("com.unity3d", ignoreCase = true) ||
                    trace.contains("UnityAds", ignoreCase = true) ||
                    trace.contains("BannerView", ignoreCase = true) ||
                    trace.contains("unity3d", ignoreCase = true)
                if (isAdRelated) {
                    Log.e("ArrowBlastApp", "CrashGuard: Safely suppressed ad SDK exception on ${thread.name}", throwable)
                } else {
                    defaultHandler?.uncaughtException(thread, throwable)
                }
            }
        }
    }
}
