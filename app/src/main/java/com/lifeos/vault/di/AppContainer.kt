package com.lifeos.vault.di

import android.content.Context
import com.lifeos.vault.data.db.AppDatabase
import com.lifeos.vault.data.db.LifeOsDao
import com.lifeos.vault.data.security.FastBootSnapshotStore
import com.lifeos.vault.data.security.HardwareKeystoreVaultProvider
import com.lifeos.vault.data.security.VaultCryptoProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Manual Dependency Injection container — zero reflection overhead, <1ms instantiation.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val snapshotStore: FastBootSnapshotStore by lazy {
        FastBootSnapshotStore(appContext)
    }

    val cryptoProvider: VaultCryptoProvider by lazy {
        HardwareKeystoreVaultProvider(appContext)
    }

    val database: AppDatabase by lazy {
        AppDatabase.create(appContext)
    }

    val dao: LifeOsDao by lazy {
        database.lifeOsDao()
    }

    fun preWarmAsync() {
        appScope.launch {
            cryptoProvider.warmUpKeystore()
            // Touch Room open callback on IO thread so WAL + mmap pragmas execute off main thread
            database.openHelper.writableDatabase
        }
    }
}
