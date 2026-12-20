package com.redpantyhose.messages_minus.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

/**
 * The app has one idea for unwanted senders: Mark as spam. The folder they land
 * in is called "Spam" in every language, and no screen talks about "blocked"
 * any more, so the words match the action that put a sender there.
 */
class SpamFolderLabelTest {

    private val res: File by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main/res") }
            .firstOrNull { it.isDirectory }
            ?: error("app/src/main/res not found")
    }

    private fun value(locale: String, key: String): String? =
        File(res, locale).listFiles().orEmpty()
            .filter { it.name.startsWith("strings") }
            .firstNotNullOfOrNull { f ->
                Regex("""<string name="$key">([^<]*)</string>""").find(f.readText())?.groupValues?.get(1)
            }

    private val expectedTitles = mapOf(
        "values" to "Spam",
        "values-ar" to "الرسائل المزعجة",
        "values-de" to "Spam",
        "values-es" to "Spam",
        "values-fa" to "هرزنامه",
        "values-fr" to "Spam",
        "values-hi" to "स्पैम",
        "values-ja" to "迷惑メッセージ",
        "values-ko" to "스팸",
        "values-pl" to "Spam",
        "values-pt-rBR" to "Spam",
        "values-ru" to "Спам",
        "values-zh-rCN" to "垃圾信息",
        "values-zh-rTW" to "垃圾訊息",
    )

    @Test
    fun theFolderIsCalledSpamInEveryLanguage() {
        expectedTitles.forEach { (locale, title) ->
            assertEquals("$locale title", title, value(locale, "conversations_spam_blocked"))
        }
    }

    @Test
    fun englishNoLongerSaysBlocked() {
        val english = File(res, "values").listFiles().orEmpty()
            .filter { it.name.startsWith("strings") }
            .joinToString("\n") { it.readText().replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), "") }
        val texts = Regex("""<(?:string|item)[^>]*>([^<]*)</""").findAll(english).map { it.groupValues[1] }
        assertEquals(emptyList<String>(), texts.filter { it.contains("block", ignoreCase = true) }.toList())
    }

    @Test
    fun theEmptyStateSaysThereIsNoSpam() {
        assertEquals("No spam", value("values", "conversations_spam_blocked_empty"))
        assertFalse(value("values-de", "conversations_spam_blocked_empty")!!.contains("Blockiert"))
    }
}
