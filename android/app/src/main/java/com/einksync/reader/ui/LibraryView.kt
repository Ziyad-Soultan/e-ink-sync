package com.einksync.reader.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.einksync.reader.library.ArticleListItem

class LibraryView(
    context: Context,
    articles: List<ArticleListItem>,
    status: String,
    private val onOpenArticle: (String) -> Unit,
    private val onSyncNow: () -> Unit,
    private val onDiagnostics: () -> Unit,
    private val onSettings: () -> Unit,
    private val onResetCache: () -> Unit,
) : ScrollView(context) {
    init {
        setBackgroundColor(Color.WHITE)
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 40, 40, 40)
        }
        addView(root, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        root.addView(title("Library"))
        root.addView(body(status))
        root.addView(actionRow())
        root.addView(section("Articles"))

        if (articles.isEmpty()) {
            root.addView(body("No cached articles yet. Hit Sync Now once the backend is reachable."))
        } else {
            articles.forEachIndexed { index, article ->
                root.addView(articleRow(index + 1, article))
            }
        }
    }

    private fun actionRow(): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(button("Sync Now", onSyncNow))
            addView(button("Diagnostics", onDiagnostics))
            addView(button("Settings", onSettings))
            addView(button("Reset Local Cache", onResetCache))
        }
    }

    private fun articleRow(number: Int, article: ArticleListItem): TextView {
        return TextView(context).apply {
            text = "$number. ${article.title}\n${article.summaryLine()}"
            setTextColor(Color.BLACK)
            textSize = 18f
            typeface = Typeface.SERIF
            background = borderedBox()
            setPadding(18, 16, 18, 16)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                setMargins(0, 0, 0, 14)
            }
            setOnClickListener { onOpenArticle(article.postId) }
        }
    }

    private fun button(label: String, action: () -> Unit): TextView {
        return TextView(context).apply {
            text = label
            setTextColor(Color.BLACK)
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = borderedBox(strokeWidth = 3)
            setPadding(18, 14, 18, 14)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                setMargins(0, 0, 0, 10)
            }
            setOnClickListener { action() }
        }
    }

    private fun title(value: String): TextView {
        return TextView(context).apply {
            text = value
            setTextColor(Color.BLACK)
            textSize = 30f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            setPadding(0, 0, 0, 18)
        }
    }

    private fun section(value: String): TextView {
        return TextView(context).apply {
            text = value
            setTextColor(Color.BLACK)
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 20, 0, 14)
        }
    }

    private fun body(value: String): TextView {
        return TextView(context).apply {
            text = value
            setTextColor(Color.BLACK)
            textSize = 15f
            typeface = Typeface.MONOSPACE
            setPadding(0, 0, 0, 20)
        }
    }

    private fun borderedBox(strokeWidth: Int = 2): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.WHITE)
            setStroke(strokeWidth, Color.BLACK)
        }
    }
}
