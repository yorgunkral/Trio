package com.example

import android.app.Application
import com.example.data.local.ErrorLogStore

class TrioTvApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        ErrorLogStore.init(this)
        container = AppContainer(this)
    }
}
