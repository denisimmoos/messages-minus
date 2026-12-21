package com.redpantyhose.messages_minus.ui.theme

import androidx.compose.ui.graphics.Color
import com.redpantyhose.messages_minus.data.SettingsStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class WidgetThemeTest {

    @Test
    fun fixedDarkIsDarkOnBothSides() {
        val (day, night) = widgetSchemes(SettingsStore.THEME_DARK)
        assertSame(DarkColors, day)
        assertSame(DarkColors, night)
    }

    @Test
    fun lightIgnoresLauncherNightMode() {
        val (day, night) = widgetSchemes(SettingsStore.THEME_LIGHT)
        assertSame(LightColors, day)
        assertSame(LightColors, night)
    }

    @Test
    fun amoledStaysAmoledInDaylight() {
        val (day, night) = widgetSchemes(SettingsStore.THEME_AMOLED)
        assertSame(AmoledColors, day)
        assertSame(AmoledColors, night)
    }

    @Test
    fun systemFollowsTheLauncher() {
        val (day, night) = widgetSchemes(SettingsStore.THEME_SYSTEM)
        assertSame(LightColors, day)
        assertSame(DarkColors, night)
    }

    @Test
    fun dynamicUsesTheSuppliedSchemes() {
        val dynamicDay = LightColors.copy(primary = Color(0xFFFF0000))
        val dynamicNight = DarkColors.copy(primary = Color(0xFF0000FF))
        val (day, night) = widgetSchemes(
            SettingsStore.THEME_DYNAMIC, dynamicDay, dynamicNight
        )
        assertEquals(Color(0xFFFF0000), day.primary)
        assertEquals(Color(0xFF0000FF), night.primary)
    }
}
