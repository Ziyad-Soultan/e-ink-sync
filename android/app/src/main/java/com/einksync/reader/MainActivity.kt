package com.einksync.reader

import android.app.Activity
import android.os.Bundle
import com.einksync.reader.config.DebugSettingsOverride
import com.einksync.reader.config.SettingsStore
import com.einksync.reader.reader.GenericRefreshController
import com.einksync.reader.reader.ReaderPage
import com.einksync.reader.reader.ReaderView
import com.einksync.reader.storage.ReaderDatabase
import com.einksync.reader.sync.SyncRepository
import com.einksync.reader.ui.SetupView
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException

class MainActivity : Activity() {
    private lateinit var settingsStore: SettingsStore
    private lateinit var readerDatabase: ReaderDatabase
    private var readerView: ReaderView? = null
    private var syncThread: Thread? = null
    private val progressExecutor = Executors.newSingleThreadExecutor()

    @Volatile
    private var destroyed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setWindowAnimations(0)

        settingsStore = SettingsStore(this)
        applyDebugSettingsOverride()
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
        progressExecutor.shutdown()
        if (syncThread?.isAlive != true && progressExecutor.isTerminated) {
            readerDatabase.close()
        }
        super.onDestroy()
    }

    override fun finish() {
        super.finish()
        overridePendingTransition(0, 0)
    }

    private fun applyDebugSettingsOverride() {
        val override = DebugSettingsOverride.fromExtras(
            isDebugBuild = BuildConfig.DEBUG,
            extras = mapOf(
                DebugSettingsOverride.EXTRA_BACKEND_URL to intent.getStringExtra(DebugSettingsOverride.EXTRA_BACKEND_URL),
                DebugSettingsOverride.EXTRA_API_TOKEN to intent.getStringExtra(DebugSettingsOverride.EXTRA_API_TOKEN),
            ),
        ) ?: return

        settingsStore.save(override)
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
            onPageChanged = { page ->
                persistProgressInBackground(page)
            },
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
                if (progressExecutor.isTerminated) {
                    readerDatabase.close()
                }
                return@Thread
            }
            runOnUiThread {
                if (!destroyed) {
                    readerDatabase.loadFirstReadablePages()
                    readerView?.setPages(
                        readerDatabase.loadFirstReadablePages(
                            readerDatabase.loadDebugStatus(result.toReaderStatus()).toDisplayText(),
                        ),
                    )
                }
            }
        }.apply { start() }
    }

    private fun persistProgressInBackground(page: ReaderPage) {
        if (destroyed) {
            return
        }

        try {
            progressExecutor.execute {
                if (destroyed) {
                    return@execute
                }
                readerDatabase.saveReadingProgress(
                    postId = page.postId,
                    pageIndex = page.pageIndex,
                    pageCount = page.pageCount,
                    layoutSignature = page.layoutSignature,
                    textOffset = page.textStartOffset,
                    semanticAnchor = page.semanticAnchor,
                    semanticOffset = page.semanticOffset,
                )
            }
        } catch (_: RejectedExecutionException) {
            // Activity teardown won the race; dropping one progress write is safer than blocking page turns.
        }
    }
}
