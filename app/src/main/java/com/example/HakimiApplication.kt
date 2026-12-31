package com.example

import android.app.Application
import com.example.data.HakimiDatabase
import com.example.data.HakimiRepository
import com.example.data.PreferencesStore

class HakimiApplication : Application() {
    lateinit var repository: HakimiRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val db = HakimiDatabase.getInstance(this)
        val prefs = PreferencesStore(this)
        repository = HakimiRepository(db.hakimiDao(), prefs)
    }
}
