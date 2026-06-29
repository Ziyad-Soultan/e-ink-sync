package com.einksync.reader.ui

import android.graphics.Color
import android.graphics.Typeface

object EinkTheme {
    val Paper: Int = Color.rgb(248, 247, 241)
    val Ink: Int = Color.rgb(20, 20, 18)
    val MutedInk: Int = Color.rgb(86, 84, 78)
    val Hairline: Int = Color.rgb(44, 43, 39)
    val SoftRule: Int = Color.rgb(190, 186, 174)

    val DisplayFace: Typeface = Typeface.create("serif", Typeface.BOLD)
    val BodyFace: Typeface = Typeface.create("serif", Typeface.NORMAL)
    val UiFace: Typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    val UiBoldFace: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    val MonoFace: Typeface = Typeface.create("monospace", Typeface.NORMAL)
}
