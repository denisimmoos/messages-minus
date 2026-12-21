package com.redpantyhose.messages_minus.data

import com.redpantyhose.messages_minus.ui.OtpDetector
import java.math.BigInteger

/** What else a tap copies in a message besides one-time codes (#29). */
enum class CopyType(val key: String) {
    PHONE("phone"), IBAN("iban"), TRACKING("tracking"), FLIGHT("flight");
}

/** A copyable value in a message: where it is and what goes on the clipboard. */
data class Copyable(val type: CopyType, val range: IntRange, val value: String)

/**
 * Finds phone numbers, IBANs, parcel tracking numbers and flight numbers in a
 * message (#29). Pure, so the chat, the notification and the tests agree.
 */
object CopyableDetector {

    /** Expected IBAN length per country; others need 15 to 34 characters and a valid check. */
    internal val IBAN_LENGTH = mapOf(
        "AD" to 24, "AT" to 20, "BE" to 16, "BG" to 22, "CH" to 21, "CY" to 28, "CZ" to 24, "DE" to 22,
        "DK" to 18, "EE" to 20, "ES" to 24, "FI" to 18, "FR" to 27, "GB" to 22, "GR" to 27, "HR" to 21,
        "HU" to 28, "IE" to 22, "IS" to 26, "IT" to 27, "LI" to 21, "LT" to 20, "LU" to 20, "LV" to 21,
        "MC" to 27, "MT" to 31, "NL" to 18, "NO" to 15, "PL" to 28, "PT" to 25, "RO" to 24, "SE" to 24,
        "SI" to 19, "SK" to 24, "SM" to 27, "TR" to 26, "UA" to 29,
    )

    private val IBAN = Regex("""(?<![A-Za-z0-9])[A-Z]{2}\d{2}(?: ?[A-Z0-9]){11,30}""")

    internal val SWISS_POST = Regex("""(?<![\d.])99\.\d{2}\.\d{6}\.\d{8}(?![\d.])""")
    internal val UPU_S10 = Regex("""(?<![A-Za-z0-9])[A-Z]{2}\d{9}[A-Z]{2}(?![A-Za-z0-9])""")
    internal val UPS = Regex("""(?<![A-Za-z0-9])1Z[0-9A-Z]{16}(?![A-Za-z0-9])""")
    internal val DHL = Regex("""(?<![A-Za-z0-9])JJD\d{18}(?![A-Za-z0-9])""")
    internal val DHL_EXPRESS = Regex("""(?<![\d.,])\d{10}(?![\d.,])""")
    private val DHL_WORD = Regex("""(?i)(?<!\p{L})dhl(?!\p{L})""")

    internal val FLIGHT = Regex("""(?<![A-Za-z0-9])((?:[A-Z]{2}|[A-Z]\d|\d[A-Z]|[A-Z]{3}) ?\d{1,4}[A-Z]?)(?![A-Za-z0-9])""")
    private val FLIGHT_WORD = Regex(
        """(?i)(?<!\p{L})(flight|flug|vol|volo|vuelo|voo|lot|rejs|рейс|boarding|gate|abflug|départ|partenza|salida|embarquement|einsteigen|航班|フライト|항공편|رحلة|پرواز|उड़ान)"""
    )

    /** "Gate A52", "Seat 12C": a word right before that says it is not a flight. */
    private val NOT_FLIGHT_BEFORE = Regex("""(?i)(gate|terminal|seat|sitz|sitzplatz|platz|porte|puerta|portão|porta|siège|posto|asiento|assento|miejsce|место|выход)\W{0,3}$""")

    /** The regexes behind each type, for the long-press sheet. Phone numbers have none. */
    fun patternsOf(type: CopyType): List<Pair<String, String>> = when (type) {
        CopyType.PHONE -> emptyList()
        CopyType.IBAN -> listOf("IBAN" to IBAN.pattern)
        CopyType.TRACKING -> listOf(
            "Swiss Post" to SWISS_POST.pattern, "International post" to UPU_S10.pattern,
            "UPS" to UPS.pattern, "DHL" to DHL.pattern, "DHL Express" to DHL_EXPRESS.pattern,
        )
        CopyType.FLIGHT -> listOf("Flight" to FLIGHT.pattern)
    }

    /** Everything of the [on] types in [body], in text order, without overlaps. */
    fun find(body: String, region: String?, on: Set<CopyType> = CopyType.entries.toSet()): List<Copyable> {
        if (body.isBlank() || on.isEmpty()) return emptyList()
        val out = mutableListOf<Copyable>()
        fun add(c: Copyable) { if (out.none { it.range.first <= c.range.last && c.range.first <= it.range.last }) out += c }
        if (CopyType.IBAN in on) ibans(body).forEach(::add)
        if (CopyType.TRACKING in on) tracking(body).forEach(::add)
        if (CopyType.PHONE in on) {
            OtpDetector.phoneRanges(body, region, europe = true).forEach { r ->
                add(Copyable(CopyType.PHONE, r, phoneValue(body.substring(r))))
            }
        }
        if (CopyType.FLIGHT in on && FLIGHT_WORD.containsMatchIn(body)) {
            FLIGHT.findAll(body).forEach { m ->
                val before = body.substring(maxOf(0, m.range.first - 14), m.range.first)
                if (m.value.any { it.isDigit() } && !NOT_FLIGHT_BEFORE.containsMatchIn(before)) {
                    add(Copyable(CopyType.FLIGHT, m.range, m.value.replace(" ", "")))
                }
            }
        }
        return out.sortedBy { it.range.first }
    }

    /** IBANs and tracking numbers in [body]: never taken for a one-time code. */
    fun structuredRanges(body: String): List<IntRange> =
        if (body.count { it.isDigit() } < 10) emptyList() else (ibans(body) + tracking(body)).map { it.range }

    /** "079 123 45 67" copies as "0791234567", "+41 79 123 45 67" as "+41791234567". */
    internal fun phoneValue(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return if (raw.trimStart().startsWith("+")) "+$digits" else digits
    }

    private fun ibans(body: String): List<Copyable> = IBAN.findAll(body).mapNotNull { m ->
        val compact = m.value.replace(" ", "")
        val wanted = IBAN_LENGTH[compact.take(2)]
        val candidates = if (wanted != null) listOf(wanted) else (34 downTo 15).toList()
        val length = candidates.firstOrNull { it <= compact.length && ibanValid(compact.take(it)) } ?: return@mapNotNull null
        // Map the compact length back to the end of the match, spaces included.
        var seen = 0
        var end = m.range.first
        while (seen < length) { if (body[end] != ' ') seen++; end++ }
        Copyable(CopyType.IBAN, m.range.first until end, compact.take(length))
    }.toList()

    /** The ISO 13616 mod-97 check. */
    internal fun ibanValid(iban: String): Boolean {
        if (iban.length < 15 || iban.length > 34 || !iban.all { it.isLetterOrDigit() }) return false
        val moved = iban.drop(4) + iban.take(4)
        val digits = buildString { moved.forEach { c -> if (c.isDigit()) append(c) else append(c.uppercaseChar() - 'A' + 10) } }
        return BigInteger(digits).mod(BigInteger.valueOf(97)) == BigInteger.ONE
    }

    private fun tracking(body: String): List<Copyable> {
        val out = mutableListOf<Copyable>()
        SWISS_POST.findAll(body).forEach { out += Copyable(CopyType.TRACKING, it.range, it.value) }
        UPU_S10.findAll(body).filter { s10Valid(it.value) }.forEach { out += Copyable(CopyType.TRACKING, it.range, it.value) }
        UPS.findAll(body).forEach { out += Copyable(CopyType.TRACKING, it.range, it.value) }
        DHL.findAll(body).forEach { out += Copyable(CopyType.TRACKING, it.range, it.value) }
        if (DHL_WORD.containsMatchIn(body)) DHL_EXPRESS.findAll(body).forEach { out += Copyable(CopyType.TRACKING, it.range, it.value) }
        return out
    }

    /** The UPU S10 check digit of "RR123456785CH". */
    internal fun s10Valid(code: String): Boolean {
        val digits = code.substring(2, 10).map { it - '0' }
        val weights = intArrayOf(8, 6, 4, 2, 3, 5, 9, 7)
        val sum = digits.indices.sumOf { digits[it] * weights[it] }
        val check = when (val r = 11 - sum % 11) { 10 -> 0; 11 -> 5; else -> r }
        return check == code[10] - '0'
    }

    /** Copy automatically runs only for a new text, never in privacy mode or for a re-posted notification. */
    fun autoCopies(autoCopy: Boolean, privacyMode: Boolean, repost: Boolean): Boolean =
        autoCopy && !privacyMode && !repost

    /**
     * What Copy automatically puts on the clipboard for a new text: the
     * one-time code first, then IBAN, tracking number, flight number and
     * phone number. Switched-off types are skipped, and so is anything
     * inside an own pattern's match: the chat doesn't underline it there
     * either, and a match with "Open as link" opens rather than copies (#32).
     */
    fun autoCopyValue(body: String, region: String?, config: CopyConfig): String? {
        OtpDetector.findRanges(body, region, config).firstOrNull()?.let { r ->
            body.substring(r).filter { it.isLetterOrDigit() }.takeIf { it.isNotEmpty() }?.let { return it }
        }
        val own = CopyPatterns.ownMatches(body, config.ownCompiled).map { it.range }
        val found = find(body, region, config.types)
            .filter { c -> own.none { o -> c.range.first <= o.last && o.first <= c.range.last } }
        for (type in listOf(CopyType.IBAN, CopyType.TRACKING, CopyType.FLIGHT, CopyType.PHONE)) {
            found.firstOrNull { it.type == type }?.let { return it.value }
        }
        return null
    }
}
