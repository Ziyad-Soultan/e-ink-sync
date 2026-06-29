package com.einksync.reader

import android.app.Activity
import android.widget.Toast
import android.content.Intent
import android.os.Bundle
import com.einksync.reader.config.DebugSettingsOverride
import com.einksync.reader.config.ReaderSettingsStore
import com.einksync.reader.config.SettingsStore
import com.einksync.reader.library.LibraryState
import com.einksync.reader.reader.GenericRefreshController
import com.einksync.reader.reader.ReaderPage
import com.einksync.reader.reader.ReaderView
import com.einksync.reader.storage.ReaderDatabase
import com.einksync.reader.sync.SaveUrlTask
import com.einksync.reader.sync.SyncScheduler
import com.einksync.reader.sync.SyncRepository
import com.einksync.reader.ui.LibraryView
import com.einksync.reader.ui.SetupView
import java.time.Instant
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException

class MainActivity : Activity() {
    private lateinit var settingsStore: SettingsStore
    private lateinit var readerSettingsStore: ReaderSettingsStore
    private lateinit var syncScheduler: SyncScheduler
    private lateinit var readerDatabase: ReaderDatabase
    private var readerView: ReaderView? = null
    private var syncThread: Thread? = null
    private var isSyncing = false
    private var lastStatus: String? = null
    private val progressExecutor = Executors.newSingleThreadExecutor()

    @Volatile
    private var destroyed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setWindowAnimations(0)

        settingsStore = SettingsStore(this)
        readerSettingsStore = ReaderSettingsStore(this)
        syncScheduler = SyncScheduler(this)
        applyDebugSettingsOverride()
        readerDatabase = ReaderDatabase(applicationContext)
        readerDatabase.ensureSeedArticle()

        if (settingsStore.load().isConfigured) {
            handleShareIntent()
            showLibrary()
        } else {
            showSetup(allowBack = false)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent()
    }

    private fun handleShareIntent() {
        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
        val url = extractUrl(sharedText)
        if (url.isNullOrBlank()) return
        intent.removeExtra(Intent.EXTRA_TEXT)

        Toast.makeText(this, "Saving: $url", Toast.LENGTH_SHORT).show()
        Thread {
            val task = SaveUrlTask(this)
            val result = task.saveUrl(url)
            task.close()
            runOnUiThread {
                if (!destroyed) {
                    val msg = when (result) {
                        is com.einksync.reader.sync.SaveUrlResult.Success -> "Saved: ${result.title}"
                        is com.einksync.reader.sync.SaveUrlResult.Failure -> "Save failed: ${result.message}"
                    }
                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    private fun extractUrl(text: String): String? {
        val urlRegex = Regex("https?://[^\\s]+")
        return urlRegex.find(text)?.value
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

    private fun showSetup(allowBack: Boolean) {
        readerView = null
        setContentView(
            SetupView(
                context = this,
                initialSettings = settingsStore.load(),
                onSave = { settings ->
                    settingsStore.save(settings)
                    showLibrary("Settings saved. Hit Sync Now to refresh the cache.")
                },
                onCancel = if (allowBack) ({ showLibrary() }) else null,
                onClear = if (allowBack) ({
                    settingsStore.clear()
                    showSetup(allowBack = false)
                }) else null,
                readerSettingsStore = readerSettingsStore,
            ),
        )
        overridePendingTransition(0, 0)
    }

    private fun showLibrary(status: String? = null) {
        readerView = null
        val displayStatus = status ?: syncScheduler.lastSyncLabel()
        setContentView(
            LibraryView(
                context = this,
                state = LibraryState(
                    allArticles = readerDatabase.listArticles(),
                    isSyncing = isSyncing,
                    status = readerDatabase.loadDebugStatus(displayStatus).toDisplayText(),
                ),
                onOpenArticle = { postId -> showReader(postId) },
                onSyncNow = { syncInBackground() },
                onDiagnostics = { showDiagnostics(status) },
                onSettings = { showSetup(allowBack = true) },
                onResetCache = {
                    readerDatabase.resetLocalCache()
                    readerDatabase.ensureSeedArticle()
                    showLibrary("Local cache reset. Settings were preserved.")
                },
            ),
        )
        overridePendingTransition(0, 0)
        if (!isSyncing && syncScheduler.shouldAutoSync() && settingsStore.load().isConfigured) {
            syncInBackground()
        }
    }

    private fun showReader(postId: String) {
        val view = ReaderView(
            context = this,
            refreshController = GenericRefreshController(fullRefreshEveryTurns = 8),
            onPageChanged = { page ->
                persistProgressInBackground(page)
            },
            onExitRequested = { showLibrary() },
            settings = readerSettingsStore.load(),
        )
        view.setPages(readerDatabase.loadArticlePages(postId = postId))
        readerView = view

        setContentView(view)
        overridePendingTransition(0, 0)
    }

    private fun showDiagnostics(status: String? = null) {
        val view = ReaderView(
            context = this,
            refreshController = GenericRefreshController(fullRefreshEveryTurns = 8),
            settings = readerSettingsStore.load(),
        )
        view.setPages(
            listOf(
                ReaderPage(
                    postId = "",
                    title = "Diagnostics",
                    body = readerDatabase.loadDebugStatus(status).toDisplayText(),
                ),
            ),
        )
        readerView = view
        setContentView(view)
        overridePendingTransition(0, 0)
    }

    override fun onBackPressed() {
        if (readerView != null) {
            showLibrary()
        } else {
            super.onBackPressed()
        }
    }

    private fun syncInBackground() {
        val settings = settingsStore.load()
        if (!settings.isConfigured || isSyncing) {
            return
        }

        isSyncing = true
        showLibrary("Syncing…")
        syncThread = Thread {
            val result = SyncRepository(
                settings = settings,
                database = readerDatabase,
            ).syncOnce()
            if (destroyed) {
                isSyncing = false
                if (progressExecutor.isTerminated) {
                    readerDatabase.close()
                }
                return@Thread
            }
            runOnUiThread {
                if (!destroyed) {
                    val stampedStatus = "${result.toReaderStatus()}\nLast sync: ${Instant.now()}"
                    lastStatus = stampedStatus
                    isSyncing = false
                    syncScheduler.recordSyncTime()
                    readerDatabase.loadFirstReadablePages()
                    showLibrary(stampedStatus)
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
