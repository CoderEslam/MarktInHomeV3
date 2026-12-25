package com.doubleclick.marktinhome.app

import android.app.Application
import android.content.Context

class BaseApp : Application() {

    init {
        instance = this
    }

    companion object {
        private lateinit var instance: BaseApp

        fun applicationContext(): Context = instance.applicationContext
    }
}
