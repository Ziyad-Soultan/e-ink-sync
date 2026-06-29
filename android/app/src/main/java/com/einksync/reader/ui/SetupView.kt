package com.einksync.reader.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.einksync.reader.config.BackendSettings

class SetupView(
    context: Context,
    initialSettings: BackendSettings,
    private val onSave: (BackendSettings) -> Unit,
    private val onCancel: (() -> Unit)? = null,
    private val onClear: (() -> Unit)? = null,
) : LinearLayout(context) {
    private val backendUrlInput = EditText(context)
    private val apiTokenInput = EditText(context)
    private val messageView = TextView(context)

    init {
        orientation = VERTICAL
        setBackgroundColor(Color.WHITE)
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
            setTextColor(Color.BLACK)
            textSize = 14f
            text = ""
        })
    }

    private fun title(value: String): TextView {
        return TextView(context).apply {
            text = value
            setTextColor(Color.BLACK)
            textSize = 28f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            setPadding(0, 0, 0, 28)
        }
    }

    private fun body(value: String): TextView {
        return TextView(context).apply {
            text = value
            setTextColor(Color.BLACK)
            textSize = 18f
            typeface = Typeface.SERIF
            setPadding(0, 0, 0, 36)
        }
    }

    private fun label(value: String): TextView {
        return TextView(context).apply {
            text = value
            setTextColor(Color.BLACK)
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 20, 0, 8)
        }
    }

    private fun input(view: EditText, hintValue: String, initialValue: String, isPassword: Boolean = false): EditText {
        return view.apply {
            hint = hintValue
            setText(initialValue)
            setTextColor(Color.BLACK)
            setHintTextColor(Color.DKGRAY)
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
            setTextColor(Color.BLACK)
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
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
            setTextColor(Color.BLACK)
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = borderedBox(strokeWidth = 2)
            setPadding(18, 14, 18, 14)
            layoutParams = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                setMargins(0, 0, 0, 12)
            }
            setOnClickListener { action() }
        }
    }
    private fun borderedBox(strokeWidth: Int = 2): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.WHITE)
            setStroke(strokeWidth, Color.BLACK)
        }
    }
}
