package com.redpantyhose.messages_minus.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.glance.color.ColorProvider as dayNightColorProvider
import androidx.glance.color.ColorProviders
import androidx.glance.material3.ColorProviders as material3ColorProviders
import androidx.glance.unit.ColorProvider
import com.redpantyhose.messages_minus.data.SettingsStore
import com.redpantyhose.messages_minus.ui.avatarColor
import com.redpantyhose.messages_minus.ui.avatarGlyphInk

/**
 * The (day, night) schemes a widget paints with. A fixed theme mode resolves to
 * the same scheme on both sides, so the launcher's night setting cannot change
 * a widget the app has pinned to light or dark.
 */
internal fun widgetSchemes(mode: String): Pair<ColorScheme, ColorScheme> =
    schemeFor(darkTheme = themeIsDark(mode, false)) to
        schemeFor(darkTheme = themeIsDark(mode, true))

internal data class WidgetColors(
    val providers: ColorProviders,
    val day: ColorScheme,
    val night: ColorScheme
) {
    val avatarInk: ColorProvider
        get() = dayNightColorProvider(day = avatarGlyphInk(day), night = avatarGlyphInk(night))

    fun avatarFill(key: String): ColorProvider {
        val fill = avatarColor(key)
        return dayNightColorProvider(day = fill, night = fill)
    }
}

internal fun widgetColors(settings: SettingsStore): WidgetColors {
    val (day, night) = widgetSchemes(settings.themeMode)
    return WidgetColors(material3ColorProviders(day, night), day, night)
}
