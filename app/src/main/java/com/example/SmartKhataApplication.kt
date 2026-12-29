package com.example

import android.app.Application
import com.example.data.local.PreferencesManager
import com.example.data.local.SmartKhataDatabase
import com.example.data.repository.KhataRepository

class AppContainer(application: Application) {
    val database: SmartKhataDatabase by lazy {
        SmartKhataDatabase.getInstance(application)
    }
    val repository: KhataRepository by lazy {
        KhataRepository(database)
    }
    val preferencesManager: PreferencesManager by lazy {
        PreferencesManager(application)
    }
}

class SmartKhataApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
