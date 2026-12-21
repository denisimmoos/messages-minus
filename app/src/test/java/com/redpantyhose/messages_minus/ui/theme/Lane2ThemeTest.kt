package com.redpantyhose.messages_minus.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.redpantyhose.messages_minus.data.SettingsStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Lane 2 (L2-01/L2-02/L2-09/L2-19): the start-chat aliases read scheme
 * roles, the dynamic-AMOLED mode blackens only the page roles, the
 * navigation bar appearance follows the app theme.
 */
class Lane2ThemeTest {

    private val root: File by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .firstOrNull { File(it, "gradle/libs.versions.toml").isFile }
            ?: error("repo root not found")
    }

    private fun contrast(a: Color, b: Color): Float {
        val la = a.luminance()
        val lb = b.luminance()
        return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
    }

    @Test
    fun dynamicAmoledBlackensOnlyThePageRoles() {
        val wallpaper = darkColorScheme(
            background = Color(0xFF102030),
            surface = Color(0xFF102030),
            surfaceDim = Color(0xFF102030),
            surfaceContainerLowest = Color(0xFF102030),
            surfaceContainer = Color(0xFF405060),
            primary = Color(0xFFA8C7FA)
        )
        val blackened = wallpaper.amoledBlackened()
        assertEquals(Color.Black, blackened.background)
        assertEquals(Color.Black, blackened.surface)
        assertEquals(Color.Black, blackened.surfaceDim)
        assertEquals(Color.Black, blackened.surfaceContainerLowest)
        assertEquals(Color(0xFF405060), blackened.surfaceContainer)
        assertEquals(Color(0xFFA8C7FA), blackened.primary)
    }

    @Test
    fun dynamicAmoledResolvesDarkAndBlackWithoutWallpaper() {
        assertTrue(themeIsDark(THEME_DYNAMIC_AMOLED, systemIsDark = false))
        assertTrue(themeIsDark(THEME_DYNAMIC_AMOLED, systemIsDark = true))
        val wallpaper = darkColorScheme(primary = Color(0xFFA8C7FA))
        val withWallpaper = schemeFor(
            THEME_DYNAMIC_AMOLED, darkTheme = true, dynamic = wallpaper
        )
        assertEquals(Color.Black, withWallpaper.background)
        assertEquals(Color.Black, withWallpaper.surface)
        assertEquals(wallpaper.primary, withWallpaper.primary)
        // API < 31: no wallpaper scheme, the seeded AMOLED page still wins.
        val without = schemeFor(THEME_DYNAMIC_AMOLED, darkTheme = true, dynamic = null)
        assertEquals(AmoledColors.background, without.background)
    }

    @Test
    fun navigationBarAppearanceIsSetWithTheStatusBar() {
        val theme = File(
            root, "app/src/main/java/com/redpantyhose/messages_minus/ui/theme/Theme.kt"
        ).readText()
        val sideEffect = theme.substringAfter("SideEffect {")
            .substringBefore("val typography")
        assertTrue(sideEffect.contains(".isAppearanceLightStatusBars = !darkTheme"))
        assertTrue(sideEffect.contains(".isAppearanceLightNavigationBars = !darkTheme"))
        assertTrue(theme.contains("shapes = MessagesShapes"))
    }
}
