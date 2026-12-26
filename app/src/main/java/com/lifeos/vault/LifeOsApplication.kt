package com.lifeos.vault

import android.app.Application
import com.lifeos.vault.di.AppContainer

class LifeOsApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // Near-zero work on Main Thread: instantiate lazy DI container and kick off async IO warmup
        container = AppContainer(this)
        container.preWarmAsync()
    }
}
