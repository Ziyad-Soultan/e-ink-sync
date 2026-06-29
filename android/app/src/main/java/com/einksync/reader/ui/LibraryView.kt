package com.einksync.reader.ui

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.einksync.reader.library.ArticleListItem
import com.einksync.reader.library.LibraryState

class LibraryView(
    context: Context,
    state: LibraryState,
    private val onOpenArticle: (String) -> Unit,
    private val onSyncNow: () -> Unit,
    private val onDiagnostics: () -> Unit,
    private val onSettings: () -> Unit,
    private val onResetCache: () -> Unit,
) : ScrollView(context) {
    init {
        setBackgroundColor(EinkTheme.Paper)
        isFillViewport = true
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(42, 38, 42, 42)
        }
        addView(root, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        root.addView(kicker("E‑Ink Sync"))
        root.addView(title("Library"))
        root.addView(body(state.headerLine))
        root.addView(actionRow(state))
        if (state.visibleArticles.isEmpty()) {
            root.addView(section("Articles"))
            root.addView(emptyCard("No articles yet. Sync once, then this screen should become useful instead of decorative."))
        } else {
            var number = 1
            if (state.continueReading.isNotEmpty()) {
                root.addView(section("Continue Reading"))
                state.continueReading.forEach { article ->
                    root.addView(articleRow(number++, article))
                }
            }
            if (state.unreadArticles.isNotEmpty()) {
                root.addView(section("Unread"))
                state.unreadArticles.forEach { article ->
                    root.addView(articleRow(number++, article))
                }
            }
            if (state.readArticles.isNotEmpty()) {
                root.addView(section("Read"))
                state.readArticles.forEach { article ->
                    root.addView(articleRow(number++, article))
                }
            }
        }
    }

    private fun actionRow(state: LibraryState): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(button(state.primaryActionLabel, onSyncNow, enabled = !state.isSyncing, primary = true))
            addView(twoColumnRow(
                button("Diagnostics", onDiagnostics),
                button("Settings", onSettings),
            ))
            addView(button("Reset Local Cache", onResetCache, primary = false))
            addView(statusCard(state.status))
        }
    }

    private fun twoColumnRow(left: View, right: View): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(left, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(0, 0, 8, 10)
            })
            addView(right, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(8, 0, 0, 10)
            })
        }
    }

    private fun articleRow(number: Int, article: ArticleListItem): TextView {
        return TextView(context).apply {
            text = "$number  ${article.title}\n${article.summaryLine()}"
            setTextColor(EinkTheme.Ink)
            textSize = 18f
            typeface = EinkTheme.BodyFace
            includeFontPadding = true
            letterSpacing = 0.01f
            background = borderedBox(radius = 10f)
            setPadding(20, 17, 20, 17)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                setMargins(0, 0, 0, 14)
            }
            setOnClickListener { onOpenArticle(article.postId) }
        }
    }

    private fun button(label: String, action: () -> Unit, enabled: Boolean = true, primary: Boolean = false): TextView {
        return TextView(context).apply {
            text = label
            setTextColor(if (enabled) EinkTheme.Ink else EinkTheme.MutedInk)
            textSize = if (primary) 18f else 16f
            typeface = EinkTheme.UiBoldFace
            letterSpacing = 0.04f
            gravity = Gravity.CENTER
            background = borderedBox(strokeWidth = if (primary) 3 else 2, radius = 12f)
            setPadding(18, if (primary) 17 else 14, 18, if (primary) 17 else 14)
            isEnabled = enabled
            alpha = if (enabled) 1f else 0.58f
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                setMargins(0, 0, 0, 10)
            }
            if (enabled) {
                setOnClickListener { action() }
            }
        }
    }

    private fun kicker(value: String): TextView {
        return TextView(context).apply {
            text = value.uppercase()
            setTextColor(EinkTheme.MutedInk)
            textSize = 12f
            typeface = EinkTheme.UiBoldFace
            letterSpacing = 0.12f
            setPadding(0, 0, 0, 8)
        }
    }

    private fun title(value: String): TextView {
        return TextView(context).apply {
            text = value
            setTextColor(EinkTheme.Ink)
            textSize = 34f
            typeface = EinkTheme.DisplayFace
            setPadding(0, 0, 0, 10)
        }
    }

    private fun section(value: String): TextView {
        return TextView(context).apply {
            text = value
            setTextColor(EinkTheme.Ink)
            textSize = 20f
            typeface = EinkTheme.UiBoldFace
            letterSpacing = 0.03f
            setPadding(0, 18, 0, 12)
        }
    }

    private fun body(value: String): TextView {
        return TextView(context).apply {
            text = value
            setTextColor(EinkTheme.MutedInk)
            textSize = 16f
            typeface = EinkTheme.UiFace
            setPadding(0, 0, 0, 20)
        }
    }

    private fun statusCard(value: String): TextView {
        return TextView(context).apply {
            text = value.lines()
                .filter { it.isNotBlank() }
                .filterNot { it == "Debug Status" || it.startsWith("DB v") }
                .take(5)
                .joinToString("\n")
            setTextColor(EinkTheme.MutedInk)
            textSize = 12f
            typeface = EinkTheme.MonoFace
            background = borderedBox(strokeWidth = 1, radius = 8f, ink = EinkTheme.SoftRule)
            setPadding(16, 14, 16, 14)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                setMargins(0, 4, 0, 8)
            }
        }
    }

    private fun emptyCard(value: String): TextView {
        return TextView(context).apply {
            text = value
            setTextColor(EinkTheme.MutedInk)
            textSize = 17f
            typeface = EinkTheme.BodyFace
            background = borderedBox(strokeWidth = 1, radius = 10f, ink = EinkTheme.SoftRule)
            setPadding(20, 18, 20, 18)
        }
    }

    private fun borderedBox(strokeWidth: Int = 2, radius: Float = 0f, ink: Int = EinkTheme.Hairline): GradientDrawable {
        return GradientDrawable().apply {
            setColor(EinkTheme.Paper)
            cornerRadius = radius
            setStroke(strokeWidth, ink)
        }
    }
}
