package com.example

import android.app.Application
import com.example.auth.FirebaseBootstrap

class GspMartApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        FirebaseBootstrap.ensureInitialized(this)
    }
}
