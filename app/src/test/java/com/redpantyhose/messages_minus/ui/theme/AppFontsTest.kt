package com.redpantyhose.messages_minus.ui.theme

import androidx.compose.ui.text.font.FontFamily
import com.redpantyhose.messages_minus.data.SettingsStore
import org.junit.Assert.assertEquals
import org.junit.Test

class AppFontsTest {

    @Test
    fun mapsEachKeyToItsFamily() {
        assertEquals(FontFamily.Default, AppFonts.familyFor(SettingsStore.FONT_SYSTEM))
        assertEquals(DmSansFontFamily, AppFonts.familyFor(SettingsStore.FONT_DM_SANS))
        assertEquals(FigtreeFontFamily, AppFonts.familyFor(SettingsStore.FONT_FIGTREE))
    }

    @Test
    fun retiredFontsFallBackToSystem() {
        SettingsStore.RETIRED_FONTS.forEach {
            assertEquals(FontFamily.Default, AppFonts.familyFor(it))
            assertEquals(false, it in AppFonts.options)
        }
    }

    @Test
    fun unknownKeyFallsBackToSystem() {
        assertEquals(FontFamily.Default, AppFonts.familyFor("nope"))
    }

    @Test
    fun optionsStartWithSystemAndAreDistinct() {
        assertEquals(SettingsStore.FONT_SYSTEM, AppFonts.options.first())
        assertEquals(3, AppFonts.options.size)
        assertEquals(AppFonts.options.size, AppFonts.options.toSet().size)
    }
}
