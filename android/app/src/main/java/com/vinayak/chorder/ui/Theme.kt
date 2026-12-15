@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.vinayak.chorder.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.vinayak.chorder.R

/** Dark only, so a chart reads the same on a dim stage and at home. */
object Ink {
    val ground = Color(0xFF1B2230)
    val surface = Color(0xFF252E3F)
    val raised = Color(0xFF323D52)
    val key = Color(0xFF3D4A63)
    val barLine = Color(0xFF6B7A94)
    val text = Color(0xFFEEF1F6)
    val lyric = Color(0xFFC9D1DE)
    val quiet = Color(0xFFA9B4C6)
    val brass = Color(0xFFF0C05A)
    val danger = Color(0xFFFF9C8F)
}

private fun weight(w: Int) = Font(R.font.atkinson, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

/** Atkinson Hyperlegible: drawn so similar characters stay distinct from a distance. */
val Atkinson = FontFamily(weight(400), weight(500), weight(600), weight(700))

private val type = Typography().run {
    fun TextStyle.own() = copy(fontFamily = Atkinson)
    Typography(
        displayLarge.own(), displayMedium.own(), displaySmall.own(), headlineLarge.own(), headlineMedium.own(), headlineSmall.own(),
        titleLarge.own(), titleMedium.own(), titleSmall.own(), bodyLarge.own(), bodyMedium.own(), bodySmall.own(),
        labelLarge.own(), labelMedium.own(), labelSmall.own(),
    )
}

@Composable
fun ChorderTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(
        primary = Ink.brass, onPrimary = Ink.ground, background = Ink.ground, onBackground = Ink.text,
        surface = Ink.ground, onSurface = Ink.text, onSurfaceVariant = Ink.quiet, outline = Ink.barLine,
        surfaceContainer = Ink.surface, surfaceContainerLow = Ink.surface, surfaceContainerHigh = Ink.surface, surfaceContainerHighest = Ink.raised,
        error = Ink.danger,
    ),
    typography = type,
    content = content,
)
