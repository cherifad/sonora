package com.adlen.sonora.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

val AppBackground: Color get() =
    if (com.adlen.sonora.power.EnergySettings.oledBlack) Color.Black else Color(0xFF121212)
val GridBackground: Color get() = tone(0xFF2A2A2A)
/**
 * The accent of the look now on screen: the Immersive default pink (or its chosen colour) in the
 * Immersive look, Spotify green (or the chosen colour) in Classic. Shared components that read
 * [AppAccent] used to turn green inside the Immersive look (the download badge in its sheets,
 * the quality radios, waveform gestures): one colour per look, from one place.
 */
val AppPalette: Color get() = AppAccent
val AppAccent: Color get() =
    if (com.adlen.sonora.app.data.preferences.LookPref.look == com.adlen.sonora.app.data.preferences.Look.IMMERSIVE)
        com.adlen.sonora.app.ui.immersive.Immersive.Accent
    else com.adlen.sonora.app.data.api.SupportReminder.accentColor

/** Primary text and icons. */
val AppText: Color = Color.White
/** Secondary text and icons. */
val AppMuted: Color = Color(0xFFB3B3B3)
/** Destructive actions (delete, leave, block) and failures shown as text. */
val AppDestructive = Color(0xFFF15E6C)
/** What a tint is mixed with to make a header. */
val AppShade: Color = Color.Black

/** One of the palette's raised greys (#181818 ... #3E3E3E): "a bit raised from the page". */
fun tone(argb: Long): Color = Color(argb)

/** The cover's colour as a page header: darkened toward black, so the title stays readable. */
fun headerTint(tint: Color, amount: Float): Color = lerp(tint, Color.Black, amount)
