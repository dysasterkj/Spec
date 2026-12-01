package com.kjota.spec.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Accent = Color(0xFFFF7A00)
val Bg = Color(0xFF0E0E10)
val Surface1 = Color(0xFF17171B)
val Border = Color(0xFF2A2A31)
val TextMain = Color(0xFFF5F5F7)
val TextSub = Color(0xFF9A9AA5)
val Danger = Color(0xFFFF4D4D)
val Ok = Color(0xFF2ECC71)

private val scheme = darkColorScheme(
    primary = Accent,
    onPrimary = Bg,
    background = Bg,
    onBackground = TextMain,
    surface = Surface1,
    onSurface = TextMain
)

@Composable
fun SpecTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, content = content)
}
