package com.redpantyhose.messages_minus.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * #340/#347 wiring: long-press keeps opening a conversation's action sheet (the
 * familiar entry point), the sheet's "Multi select" row is what switches the
 * inbox into a selection, and the "Start chat" pill paints with the role pair
 * that Diagnostics reports.
 */
class ConversationListWiringTest {

    private val main: File by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main") }
            .firstOrNull { File(it, "java").isDirectory }
            ?: error("app/src/main not found")
    }

    private fun read(rel: String) = File(main, rel).readText()

    private val screens = listOf(
        "java/com/redpantyhose/messages_minus/ui/ConversationsScreen.kt",
    )

    @Test
    fun aLongPressStillOpensTheActionSheet() {
        screens.forEach { path ->
            val src = read(path)
            assertTrue(
                "$path: long-press must open the per-conversation sheet, not a selection",
                src.contains("onLongClick = { sheetConvoId = convo.id }")
            )
        }
    }

    @Test
    fun selectionStartsFromTheTopBarNotTheSheet() {
        screens.forEach { path ->
            val src = read(path)
            assertTrue("$path: the sheet still offers Select more", !src.contains("sheet_multi_select"))
            assertTrue("$path: the sheet must not seed a selection", !src.contains("selectedIds = setOf(sheetConvo.id)"))
            // One button in the inbox bar and one in the archive bar.
            assertEquals(
                "$path: the top bars need the select button",
                2,
                Regex("""IconButton\(onClick = \{ selecting = true \}\) \{\s*\n\s*Icon\(Icons\.Rounded\.SelectAll, stringResource\(R\.string\.conversations_select\)\)""")
                    .findAll(src).count()
            )
        }
    }

    @Test
    fun everyLocaleTranslatesTheSelectButton() {
        val res = File(main, "res")
        res.listFiles { f: File -> f.isDirectory && (f.name == "values" || f.name.startsWith("values-")) }
            .orEmpty()
            .forEach { dir ->
                val file = File(dir, "strings_main.xml")
                if (!file.isFile) return@forEach
                val value = Regex("""<string name="conversations_select">([^<]*)</string>""")
                    .find(file.readText())?.groupValues?.get(1)
                assertTrue("${dir.name} has no conversations_select", !value.isNullOrBlank())
            }
    }

    @Test
    fun theBarAndTheSheetShareTheSelectAllGlyph() {
        // Both "add to the selection" entry points use the dotted-square
        // select-all icon, so one glyph means one idea.
        val bar = read("java/com/redpantyhose/messages_minus/ui/ConversationSelectionBar.kt")
        assertTrue(
            "the bar's select-all action must use the SelectAll glyph",
            bar.contains("Icons.Rounded.SelectAll")
        )
        screens.forEach { path ->
            assertTrue(
                "$path: the top bar's select button must use the SelectAll glyph",
                read(path).contains("Icons.Rounded.SelectAll")
            )
        }
    }

    @Test
    fun startingASelectionDoesNotMoveTheList() {
        // The title row and the selection bar must be the same height, or every
        // row jumps when the bar replaces the title (it did).
        val bar = read("java/com/redpantyhose/messages_minus/ui/ConversationSelectionBar.kt")
        assertTrue(
            "the selection bar must use the shared header height",
            bar.contains(".height(ConversationHeader.HEIGHT)")
        )
        screens.forEach { path ->
            assertTrue(
                "$path: the title row must use the shared header height",
                read(path).contains(".height(ConversationHeader.HEIGHT)")
            )
        }
    }

    @Test
    fun theStartChatPillAndDiagnosticsShareOnePair() {
        val fab = read("java/com/redpantyhose/messages_minus/ui/ConversationsScreen.kt")
        val theme = read("java/com/redpantyhose/messages_minus/ui/theme/Theme.kt")
        val report = read("java/com/redpantyhose/messages_minus/diagnostics/DiagnosticsReport.kt")
        assertTrue(
            "the pill must paint with the shared pair, not a mismatched role",
            fab.contains("background(cs.startChatContainer)") &&
                fab.contains("tint = cs.startChatContent") &&
                fab.contains("color = cs.startChatContent")
        )
        assertTrue(
            "the pair is defined once, in the theme, as the tinted accent container (#347)",
            theme.contains("val ColorScheme.startChatContainer: Color get() = primaryContainer") &&
                theme.contains("if (primaryContainer.luminance() < 0.5f) onPrimaryContainer else primary")
        )
        assertTrue(
            "Diagnostics must report the pair the pill paints with",
            report.contains("resolvedStartChatHex(")
        )
    }
}
