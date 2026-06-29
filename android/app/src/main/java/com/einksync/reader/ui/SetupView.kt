package com.einksync.reader.ui

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.einksync.reader.config.ReaderSettings
import com.einksync.reader.config.ReaderSettingsStore
import com.einksync.reader.config.BackendSettings

class SetupView(
    context: Context,
    initialSettings: BackendSettings,
    private val onSave: (BackendSettings) -> Unit,
    private val onCancel: (() -> Unit)? = null,
    private val onClear: (() -> Unit)? = null,
    private val readerSettingsStore: ReaderSettingsStore? = null,
) : LinearLayout(context) {
    private val backendUrlInput = EditText(context)
    private val apiTokenInput = EditText(context)
    private val messageView = TextView(context)

    init {
        orientation = VERTICAL
        setBackgroundColor(EinkTheme.Paper)
        setPadding(48, 48, 48, 48)

        addView(title("E-Ink Sync Setup"))
        addView(body("Configure the private backend before opening the offline reader cache."))
        addView(label("Backend URL"))
        addView(input(backendUrlInput, "http://192.168.1.80:8080", initialSettings.backendUrl))
        addView(label("API Token"))
        addView(input(apiTokenInput, "Local API token", initialSettings.apiToken, isPassword = true))
        addView(saveButton())
        onCancel?.let { addView(secondaryButton("Back Without Saving", it)) }
        onClear?.let { addView(secondaryButton("Clear Settings", it)) }
        addView(messageView.apply {
            setTextColor(EinkTheme.Ink)
            textSize = 14f
            text = ""
        })
    }

    private fun title(value: String): TextView {
        return TextView(context).apply {
            text = value
            setTextColor(EinkTheme.Ink)
            textSize = 28f
            typeface = EinkTheme.DisplayFace
            setPadding(0, 0, 0, 28)
        }
    }

    private fun body(value: String): TextView {
        return TextView(context).apply {
            text = value
            setTextColor(EinkTheme.Ink)
            textSize = 18f
            typeface = EinkTheme.BodyFace
            setPadding(0, 0, 0, 36)
        }
    }

    private fun label(value: String): TextView {
        return TextView(context).apply {
            text = value
            setTextColor(EinkTheme.Ink)
            textSize = 16f
            typeface = EinkTheme.UiBoldFace
            setPadding(0, 20, 0, 8)
        }
    }

    private fun input(view: EditText, hintValue: String, initialValue: String, isPassword: Boolean = false): EditText {
        return view.apply {
            hint = hintValue
            setText(initialValue)
            setTextColor(EinkTheme.Ink)
            setHintTextColor(EinkTheme.MutedInk)
            textSize = 18f
            setSingleLine(true)
            inputType = if (isPassword) {
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            } else {
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            }
            background = borderedBox()
            setPadding(18, 12, 18, 12)
            layoutParams = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    private fun saveButton(): TextView {
        return TextView(context).apply {
            text = "Save And Open Reader"
            setTextColor(EinkTheme.Ink)
            textSize = 18f
            typeface = EinkTheme.UiBoldFace
            gravity = Gravity.CENTER
            background = borderedBox(strokeWidth = 3)
            setPadding(18, 18, 18, 18)
            layoutParams = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                setMargins(0, 36, 0, 18)
            }
            setOnClickListener {
                val settings = BackendSettings(
                    backendUrl = backendUrlInput.text.toString(),
                    apiToken = apiTokenInput.text.toString(),
                )
                if (settings.isConfigured) {
                    onSave(settings)
                } else {
                    messageView.text = "Backend URL and API token are required."
                }
            }
        }
    }


    private fun secondaryButton(label: String, action: () -> Unit): TextView {
        return TextView(context).apply {
            text = label
            setTextColor(EinkTheme.Ink)
            textSize = 16f
            typeface = EinkTheme.UiBoldFace
            gravity = Gravity.CENTER
            background = borderedBox(strokeWidth = 2)
            setPadding(18, 14, 18, 14)
            layoutParams = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                setMargins(0, 0, 0, 12)
            }
            setOnClickListener { action() }
        }
    }

    private fun readerSettingsSection(current: ReaderSettings, store: ReaderSettingsStore): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 20, 0, 0)
            addView(label("Reader Settings"))
            addView(fontSizeRow(current, store))
            addView(marginRow(current, store))
            addView(lineSpacingRow(current, store))
        }
    }

    private fun fontSizeRow(current: ReaderSettings, store: ReaderSettingsStore): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(body("Font Size").apply { layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f) })
            addView(fontSizeButton("A−", current.fontSizeStep > -4) {
                val next = current.copy(fontSizeStep = current.fontSizeStep - 1)
                store.save(next)
                refreshFontSizeButtons(this, next, store)
            })
            addView(fontSizeButton("A+", current.fontSizeStep < 6) {
                val next = current.copy(fontSizeStep = current.fontSizeStep + 1)
                store.save(next)
                refreshFontSizeButtons(this, next, store)
            })
        }
    }

    private fun refreshFontSizeButtons(row: LinearLayout, settings: ReaderSettings, store: ReaderSettingsStore) {
        // Simple approach: find the buttons and update enabled state
        for (i in 0 until row.childCount) {
            val child = row.getChildAt(i)
            if (child is TextView && child.text.toString().contains("−")) {
                child.isEnabled = settings.fontSizeStep > -4
                child.alpha = if (child.isEnabled) 1f else 0.5f
            }
            if (child is TextView && child.text.toString().contains("+")) {
                child.isEnabled = settings.fontSizeStep < 6
                child.alpha = if (child.isEnabled) 1f else 0.5f
            }
        }
    }

    private fun marginRow(current: ReaderSettings, store: ReaderSettingsStore): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(body("Margins").apply { layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f) })
            for (preset in ReaderSettings.MarginPreset.entries) {
                val label = when (preset) {
                    ReaderSettings.MarginPreset.NARROW -> "Narrow"
                    ReaderSettings.MarginPreset.MEDIUM -> "Med"
                    ReaderSettings.MarginPreset.WIDE -> "Wide"
                }
                addView(smallToggle(label, current.marginPreset == preset) {
                    store.save(current.copy(marginPreset = preset))
                })
            }
        }
    }

    private fun lineSpacingRow(current: ReaderSettings, store: ReaderSettingsStore): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(body("Line Spacing").apply { layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f) })
            addView(smallToggle("1.0", current.lineSpacingMultiplier == 1.0f) {
                store.save(current.copy(lineSpacingMultiplier = 1.0f))
            })
            addView(smallToggle("1.2", current.lineSpacingMultiplier == 1.2f) {
                store.save(current.copy(lineSpacingMultiplier = 1.2f))
            })
            addView(smallToggle("1.5", current.lineSpacingMultiplier == 1.5f) {
                store.save(current.copy(lineSpacingMultiplier = 1.5f))
            })
        }
    }

    private fun smallToggle(label: String, selected: Boolean, action: () -> Unit): TextView {
        return TextView(context).apply {
            text = label
            setTextColor(if (selected) EinkTheme.Paper else EinkTheme.Ink)
            textSize = 14f
            typeface = EinkTheme.UiBoldFace
            gravity = Gravity.CENTER
            background = borderedBox(
                strokeWidth = if (selected) 3 else 1,
                radius = 8f,
                ink = if (selected) EinkTheme.Ink else EinkTheme.SoftRule,
            ).also { it.setColor(if (selected) EinkTheme.Ink else EinkTheme.Paper) }
            setPadding(16, 10, 16, 10)
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                setMargins(6, 0, 6, 0)
            }
            setOnClickListener { action() }
        }
    }

    private fun fontSizeButton(label: String, enabled: Boolean, action: () -> Unit): TextView {
        return TextView(context).apply {
            text = label
            setTextColor(if (enabled) EinkTheme.Ink else EinkTheme.MutedInk)
            textSize = 18f
            typeface = EinkTheme.UiBoldFace
            gravity = Gravity.CENTER
            background = borderedBox(strokeWidth = 2, radius = 8f)
            setPadding(20, 10, 20, 10)
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                setMargins(6, 0, 6, 0)
            }
            isEnabled = enabled
            alpha = if (enabled) 1f else 0.5f
            if (enabled) setOnClickListener { action() }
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
