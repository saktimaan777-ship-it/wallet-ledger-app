package com.lifeos.vault

import android.app.Application
import com.lifeos.vault.di.AppContainer
import java.io.File

class LifeOsApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        val prevHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                File(filesDir, "last_crash.txt").writeText(throwable.stackTraceToString())
            }
            prevHandler?.uncaughtException(thread, throwable)
        }
        container = AppContainer(this)
        container.preWarmAsync()
    }
}
