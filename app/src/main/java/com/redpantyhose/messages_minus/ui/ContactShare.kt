package com.redpantyhose.messages_minus.ui

import android.content.Context
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.Charset
import java.util.Locale
import com.redpantyhose.messages_minus.data.MmsSupport

/**
 * A contact sent as a vCard.
 *
 * The card leaves as an MMS part — `text/x-vCard`, named `contact.vcf` — so the
 * receiving phone gets a contact it can save, which a vCard pasted into the text
 * of an SMS does not give it: most apps show that as a wall of `BEGIN:VCARD`
 * properties rather than as a card.
 */
object ContactShare {

    /** What the attachment is declared as on the wire. */
    const val MIME = MmsSupport.VCARD_MIME

    /** The name the receiving app sees; its extension is what makes a contact
     *  app treat the part as a card rather than as an unnamed file. */
    const val FILE_NAME = "contact.vcf"

    /** Shortest thing a network will dial. */
    const val MIN_DIGITS = 7

    /**
     * The contact as a plain SMS, for a SIM that cannot send MMS: the name on
     * the first line and the number on the second, which the receiving phone
     * turns into a tappable number.
     */
    fun asText(name: String, number: String): String {
        val cleanNumber = number.replace("\n", "").replace("\r", "").trim()
        val cleanName = name.replace("\n", " ").replace("\r", " ").trim()
        return if (cleanName.isEmpty() || cleanName == cleanNumber) cleanNumber
        else "$cleanName\n$cleanNumber"
    }

    /**
     * vCard 3.0, which is the version every Android contacts app imports.
     *
     * A line break inside a property ends it, so a two-line contact name is
     * folded to one line and semicolons (the property separator) are dropped:
     * either would leave the receiving app a malformed card.
     */
    fun vCard(name: String, number: String): String {
        val cleanNumber = number.replace("\n", "").replace("\r", "").trim()
        val cleanName = name.trim()
            .replace(Regex("[\\r\\n]+"), " ")
            .replace(";", " ")
            .ifEmpty { cleanNumber }
        return buildString {
            appendLine("BEGIN:VCARD")
            appendLine("VERSION:3.0")
            appendLine("FN:$cleanName")
            appendLine("N:$cleanName;;;;")
            appendLine("TEL;TYPE=CELL:$cleanNumber")
            append("END:VCARD")
        }
    }

    /**
     * Writes the card to a file and hands back the uri MMS reads it from.
     *
     * The picker's own uri cannot travel: its grant ends with the process, and
     * the send path reads the bytes after the composer has moved on. A file in
     * this app's cache is readable for as long as the message needs it.
     */
    fun writeCard(context: Context, name: String, number: String): Uri? = try {
        val dir = File(context.cacheDir, "vcard").apply { mkdirs() }
        val file = File(dir, "contact_${System.currentTimeMillis()}.vcf")
        file.writeText(vCard(name, number))
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    } catch (_: Exception) {
        null
    }

    /** The name and number a card carries, or null when it has no number. */
    fun parse(vCard: String): Pair<String, String>? = parse(vCard.toByteArray())

    /**
     * The card as bytes, because each property may declare its own charset. The
     * lines are read as Latin-1, which keeps every byte as one char, and each
     * value is decoded once its CHARSET is known.
     */
    fun parse(vCard: ByteArray): Pair<String, String>? {
        var formattedName = ""
        var structuredName = ""
        var number = ""
        for (line in contentLines(vCard.toString(Charsets.ISO_8859_1))) {
            val colon = valueSeparator(line)
            if (colon < 0) continue
            val header = line.substring(0, colon).split(';')
            val value = decodeValue(line.substring(colon + 1), header.drop(1))
            // "item1.TEL" is TEL in the group "item1".
            when (header.first().substringAfterLast('.').trim().uppercase(Locale.ROOT)) {
                "FN" -> if (formattedName.isEmpty()) formattedName = unescape(value)
                "N" -> if (structuredName.isEmpty()) structuredName = givenThenFamily(value)
                "TEL" -> if (number.isEmpty()) number = phoneNumber(value)
            }
        }
        if (number.isEmpty()) return null
        return formattedName.ifEmpty { structuredName }.ifEmpty { number } to number
    }

    /** Joins folded lines: a continuation starts with a space or tab, or, in a
     *  quoted-printable value, follows a line that ends in `=`. */
    private fun contentLines(text: String): List<String> {
        val lines = mutableListOf<StringBuilder>()
        var softBreak = false
        for (raw in text.lineSequence()) {
            val last = lines.lastOrNull()
            if (last != null && softBreak) {
                last.setLength(last.length - 1)
                last.append(raw)
            } else if (last != null && (raw.startsWith(' ') || raw.startsWith('\t'))) {
                last.append(raw, 1, raw.length)
            } else {
                lines += StringBuilder(raw)
            }
            softBreak = raw.endsWith('=') && isQuotedPrintable(lines.last())
        }
        return lines.map { it.toString() }
    }

    private fun isQuotedPrintable(line: CharSequence): Boolean {
        val colon = valueSeparator(line)
        return colon >= 0 && isQuotedPrintable(line.substring(0, colon).split(';').drop(1))
    }

    /** The first colon outside quotes; a quoted parameter may hold one. */
    private fun valueSeparator(line: CharSequence): Int {
        var quoted = false
        line.forEachIndexed { index, char ->
            if (char == '"') quoted = !quoted
            if (char == ':' && !quoted) return index
        }
        return -1
    }

    private fun isQuotedPrintable(params: List<String>): Boolean =
        params.any { it.substringAfter('=').trim().equals("QUOTED-PRINTABLE", ignoreCase = true) }

    private fun decodeValue(raw: String, params: List<String>): String {
        val charset = params
            .firstOrNull { it.trim().startsWith("CHARSET=", ignoreCase = true) }
            ?.substringAfter('=')?.trim(' ', '"')
            ?.let { runCatching { Charset.forName(it) }.getOrNull() }
            ?: Charsets.UTF_8
        val bytes = if (isQuotedPrintable(params)) unquote(raw) else raw.toByteArray(Charsets.ISO_8859_1)
        return bytes.toString(charset)
    }

    private fun unquote(raw: String): ByteArray {
        val out = ByteArrayOutputStream(raw.length)
        var i = 0
        while (i < raw.length) {
            val high = if (raw[i] == '=') raw.getOrNull(i + 1)?.digitToIntOrNull(16) else null
            val low = if (high != null) raw.getOrNull(i + 2)?.digitToIntOrNull(16) else null
            if (high != null && low != null) {
                out.write(high * 16 + low)
                i += 3
            } else {
                out.write(raw[i].code)
                i++
            }
        }
        return out.toByteArray()
    }

    /** `\,` `\;` and `\\` stand for themselves; a line break becomes a space. */
    private fun unescape(value: String): String =
        value.replace(Regex("""\\(.)""")) { match ->
            match.groupValues[1].let { if (it.equals("n", ignoreCase = true)) " " else it }
        }.trim()

    /** N is "Family;Given;Additional;Prefix;Suffix". */
    private fun givenThenFamily(value: String): String {
        val parts = value.split(Regex("""(?<!\\);""")).map(::unescape)
        return listOf(parts.getOrElse(1) { "" }, parts[0]).filter { it.isNotEmpty() }.joinToString(" ")
    }

    /** vCard 4.0 writes the number as a uri: `tel:+1-555-0100;ext=5`. */
    private fun phoneNumber(value: String): String {
        val text = unescape(value)
        return if (text.startsWith("tel:", ignoreCase = true)) {
            text.substring(4).substringBefore(';').trim()
        } else {
            text
        }
    }

    /** The card behind an attachment uri, for drawing it as a card. */
    fun readCard(context: Context, uri: Uri): Pair<String, String>? = try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            parse(input.readBytes())
        }
    } catch (_: Exception) {
        null
    }

    /** The name and first phone number behind a contact uri, or null. */
    fun read(context: Context, uri: Uri): Pair<String, String>? = try {
        val name = context.contentResolver.query(
            uri,
            arrayOf(ContactsContract.Contacts.DISPLAY_NAME),
            null, null, null
        )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }

        val id = uri.lastPathSegment
        val number = if (id == null) null else context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
            "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID}=?",
            arrayOf(id),
            null
        )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }

        if (number.isNullOrBlank()) null else (name.orEmpty() to number)
    } catch (_: Exception) {
        null
    }

    /** Whether a number looks like something a vCard can carry. */
    fun isSendable(number: String): Boolean =
        number.count { it.isDigit() } >= MIN_DIGITS && number.none { it.isISOControl() }
}
