package com.jagica.cellar

import android.app.Application
import com.jagica.cellar.data.CellarDatabase
import com.jagica.cellar.data.CellarRepository
import java.io.File

class CellarApp : Application() {
    lateinit var repo: CellarRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val labels = File(filesDir, "labels").apply { mkdirs() }
        repo = CellarRepository(CellarDatabase.create(this), labels)
    }
}
