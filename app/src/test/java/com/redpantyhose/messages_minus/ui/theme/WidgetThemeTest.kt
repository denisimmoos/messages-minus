package com.redpantyhose.messages_minus.ui.theme

import com.redpantyhose.messages_minus.data.SettingsStore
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
    fun systemFollowsTheLauncher() {
        val (day, night) = widgetSchemes(SettingsStore.THEME_SYSTEM)
        assertSame(LightColors, day)
        assertSame(DarkColors, night)
    }
}
