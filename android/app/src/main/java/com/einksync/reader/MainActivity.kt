package com.einksync.reader

import android.app.Activity
import android.os.Bundle
import com.einksync.reader.config.SettingsStore
import com.einksync.reader.reader.GenericRefreshController
import com.einksync.reader.reader.ReaderView
import com.einksync.reader.storage.ReaderDatabase
import com.einksync.reader.sync.SyncRepository
import com.einksync.reader.ui.SetupView

class MainActivity : Activity() {
    private lateinit var settingsStore: SettingsStore
    private lateinit var readerDatabase: ReaderDatabase
    private var readerView: ReaderView? = null
    private var syncThread: Thread? = null

    @Volatile
    private var destroyed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setWindowAnimations(0)

        settingsStore = SettingsStore(this)
        readerDatabase = ReaderDatabase(applicationContext)
        readerDatabase.ensureSeedArticle()

        if (settingsStore.load().isConfigured) {
            showReader()
        } else {
            showSetup()
        }
    }

    override fun onDestroy() {
        destroyed = true
        readerView = null
        if (syncThread?.isAlive != true) {
            readerDatabase.close()
        }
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
        val view = ReaderView(
            context = this,
            refreshController = GenericRefreshController(fullRefreshEveryTurns = 8),
        )
        view.setPages(readerDatabase.loadFirstReadablePages())
        readerView = view

        setContentView(view)
        overridePendingTransition(0, 0)
        syncInBackground()
    }

    private fun syncInBackground() {
        val settings = settingsStore.load()
        if (!settings.isConfigured) {
            return
        }

        syncThread = Thread {
            val result = SyncRepository(
                settings = settings,
                database = readerDatabase,
            ).syncOnce()
            if (destroyed) {
                readerDatabase.close()
                return@Thread
            }
            runOnUiThread {
                if (!destroyed) {
                    readerView?.setPages(readerDatabase.loadFirstReadablePages(result.toReaderStatus()))
                }
            }
        }.apply { start() }
    }
}
