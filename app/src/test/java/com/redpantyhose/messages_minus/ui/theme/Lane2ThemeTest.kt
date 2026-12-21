package com.redpantyhose.messages_minus.ui.theme

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Lane 2 (L2-19): the navigation bar appearance follows the app theme.
 * The dynamic-AMOLED cases went with the mode (#36).
 */
class Lane2ThemeTest {

    private val root: File by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .firstOrNull { File(it, "gradle/libs.versions.toml").isFile }
            ?: error("repo root not found")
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
