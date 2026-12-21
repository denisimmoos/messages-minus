package com.redpantyhose.messages_minus.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The M⁻ launcher icon: a speech bubble with M and a raised minus, violet for
 * the real app and terracotta for the debug build (Denis, 2026-12-21).
 *
 * A monochrome layer is a mask: the launcher tints opaque pixels one colour and
 * the plate shows through everything else. So the bubble has to be a fill and
 * M and the minus have to be holes cut out of it; a stroke would be opaque and
 * merge into the fill, which is how the first themed icon rendered blank.
 */
class ThemedIconTest {

    private val src: File by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src") }
            .firstOrNull { it.isDirectory }
            ?: error("app/src not found")
    }

    private fun read(rel: String) = File(src, rel).readText()

    private fun paths(xml: String) =
        Regex("android:pathData=\"([^\"]+)\"").findAll(xml).map { it.groupValues[1] }.toList()

    private fun fills(xml: String) =
        Regex("android:fillColor=\"(#[0-9A-F]+)\"").findAll(xml).map { it.groupValues[1] }.toList()

    private val monochrome by lazy { read("main/res/drawable/ic_launcher_monochrome.xml") }

    @Test
    fun bothLauncherIconsPointAtTheMonochromeLayer() {
        listOf(
            "main/res/mipmap-anydpi-v26/ic_launcher.xml",
            "main/res/mipmap-anydpi-v26/ic_launcher_round.xml"
        ).forEach { path ->
            assertTrue(
                "$path must use the monochrome drawable",
                read(path).contains("android:drawable=\"@drawable/ic_launcher_monochrome\"")
            )
        }
    }

    @Test
    fun theBubbleIsFilledAndTheLettersAreHoles() {
        assertEquals("evenOdd", Regex("""android:fillType="(\w+)"""").find(monochrome)?.groupValues?.get(1))
        assertFalse(monochrome.contains("android:strokeColor"))
        assertEquals("bubble, M and minus in one path", 3, paths(monochrome).single().split(" M").size)
    }

    @Test
    fun theMonochromeLayerIsTheColouredArtworkInOnePath() {
        listOf("main", "debug").forEach { set ->
            val fg = paths(read("$set/res/drawable/ic_launcher_foreground.xml"))
            assertEquals("$set foreground: bubble, M, minus", 3, fg.size)
            assertEquals(fg.joinToString(" "), paths(monochrome).single())
        }
    }

    @Test
    fun theRealAppIsVioletAndTheDebugBuildTerracotta() {
        assertEquals(listOf("#3D1E8F"), fills(read("main/res/drawable/ic_launcher_background.xml")))
        assertEquals(listOf("#EEE6FF", "#2A1170", "#2A1170"), fills(read("main/res/drawable/ic_launcher_foreground.xml")))
        assertEquals(listOf("#D0543A"), fills(read("debug/res/drawable/ic_launcher_background.xml")))
        assertEquals(listOf("#FFE7DD", "#4E1A10", "#4E1A10"), fills(read("debug/res/drawable/ic_launcher_foreground.xml")))
    }

    @Test
    fun theAboutMarkUsesTheLauncherColoursAndArtwork() {
        val theme = read("main/java/com/redpantyhose/messages_minus/ui/theme/Theme.kt")
        assertTrue(theme.contains("AppMarkViolet = Color(0xFF3D1E8F)"))
        assertTrue(theme.contains("AppMarkLavender = Color(0xFFEEE6FF)"))
        assertEquals(paths(monochrome), paths(read("main/res/drawable/ic_about_app.xml")))
    }
}
