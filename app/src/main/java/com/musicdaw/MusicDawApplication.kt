package com.musicdaw

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class MusicDawApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Initialize any global state here
    }
}