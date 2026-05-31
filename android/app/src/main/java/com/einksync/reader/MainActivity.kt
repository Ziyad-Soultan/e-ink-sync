package com.einksync.reader

import android.app.Activity
import android.os.Bundle
import com.einksync.reader.config.SettingsStore
import com.einksync.reader.reader.GenericRefreshController
import com.einksync.reader.reader.ReaderView
import com.einksync.reader.storage.ReaderDatabase
import com.einksync.reader.ui.SetupView

class MainActivity : Activity() {
    private lateinit var settingsStore: SettingsStore
    private lateinit var readerDatabase: ReaderDatabase

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setWindowAnimations(0)

        settingsStore = SettingsStore(this)
        readerDatabase = ReaderDatabase(this)
        readerDatabase.ensureSeedArticle()

        if (settingsStore.load().isConfigured) {
            showReader()
        } else {
            showSetup()
        }
    }

    override fun onDestroy() {
        readerDatabase.close()
        super.onDestroy()
    }

    override fun finish() {
        super.finish()
        overridePendingTransition(0, 0)
    }

    private fun showSetup() {
        setContentView(
            SetupView(
                context = this,
                initialSettings = settingsStore.load(),
                onSave = { settings ->
                    settingsStore.save(settings)
                    showReader()
                },
            ),
        )
        overridePendingTransition(0, 0)
    }

    private fun showReader() {
        val readerView = ReaderView(
            context = this,
            refreshController = GenericRefreshController(fullRefreshEveryTurns = 8),
        )
        readerView.setPages(readerDatabase.loadFirstReadablePages())

        setContentView(readerView)
        overridePendingTransition(0, 0)
    }
}
