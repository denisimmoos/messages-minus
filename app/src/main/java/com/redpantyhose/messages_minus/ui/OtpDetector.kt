package com.redpantyhose.messages_minus.ui

import com.google.i18n.phonenumbers.PhoneNumberUtil
import com.redpantyhose.messages_minus.data.CopyConfig
import com.redpantyhose.messages_minus.data.CopyPatterns
import com.redpantyhose.messages_minus.data.OtpRule
import com.redpantyhose.messages_minus.data.CopyableDetector

/**
 * Finds the one-time codes in a message. The chat underlines exactly these and
 * the notification's OTP button copies the first of them (#6), so the two can
 * never disagree.
 *
 * Rules with a keyword run first and pick the number closest to it. Only when
 * none matched does a bare 4 to 8 digit number count, and only when it is the
 * single one in the text: with two numbers there is no telling which is the
 * code. Phone numbers (found by libphonenumber for [region]) are never codes.
 *
 * Each rule is an [OtpRule] the user can switch off, and the user's own
 * patterns (#3) come before all of them.
 */
object OtpDetector {

    /** Keywords that on their own say the text carries a code. */
    internal val STRONG_WORDS = listOf(
        "otp", "one-time", "one time", "onetime", "security-code", "verification", "verify", "passcode", "2fa", "security code",
        "bestätigungscode", "verifizierungscode", "sicherheitscode", "einmalcode", "einmalpasswort",
        "aktivierungscode", "freigabecode", "mtan", "smstan", "tan",
        "code de vérification", "code de confirmation", "code de sécurité", "code d'accès",
        "código de verificación", "código de seguridad", "código de confirmación",
        "código de verificação", "código de segurança", "código de confirmação",
        "codice di verifica", "codice di sicurezza", "codice di conferma",
        "kod weryfikacyjny", "kod potwierdzający", "kod jednorazowy", "kod sms",
        "код подтверждения", "проверочный код", "одноразовый код", "код безопасности",
        "رمز التحقق", "رمز التأكيد", "كلمة المرور لمرة واحدة",
        "کد تأیید", "کد تایید", "رمز یکبار مصرف",
        "सत्यापन कोड", "ओटीपी",
    )

    /** Script without spaces between words: matched anywhere, no word boundary. */
    internal val STRONG_NO_SPACE = listOf(
        "認証コード", "確認コード", "ワンタイム", "인증번호", "인증 번호", "인증코드", "인증 코드",
        "验证码", "驗證碼", "校验码", "動態碼", "动态码",
    )

    /** Words that mean a code only right next to a number. */
    internal val WEAK_WORDS = listOf(
        "code", "pin", "token", "password", "passwort", "kennwort", "codice", "código", "kod", "код",
        "پین", "کد", "رمز", "कोड", "コード", "코드", "密码", "密碼",
    )

    private val B = """(?<![\p{L}\p{N}])"""
    private val E = """(?![\p{L}\p{N}])"""
    private val STRONG = "(?:$B(?:${STRONG_WORDS.joinToString("|")})$E|(?:${STRONG_NO_SPACE.joinToString("|")}))"
    private val WEAK = "(?:$B(?:${WEAK_WORDS.joinToString("|")})$E)"
    private val CI = setOf(RegexOption.IGNORE_CASE)

    private val STRONG_KEYWORD = Regex(STRONG, CI)
    private val WEAK_KEYWORD = Regex(WEAK, CI)

    /** "Your OTP is 482913", "Ihr Bestätigungscode lautet 482913", "验证码是123456": keyword, up to three words, code. */
    private val STRONG_BEFORE = Regex("""$STRONG(?:[^\p{L}\d]{0,3}\p{L}{1,12}){0,3}[^\p{L}\d]{0,4}(\d{4,8})(?!\d)""", CI)

    /** "482913 is your verification code", "Use 4821 to verify": code, up to two words, keyword. */
    private val STRONG_AFTER = Regex("""(?<!\d)(\d{4,8})(?!\d)[^\p{L}\d]{0,3}(?:\p{L}{1,12}[^\p{L}\d]{0,3}){0,2}$STRONG""", CI)

    /** "Your code: 7788", "Ihr Code lautet 4821": weak keyword, at most one word, code. */
    private val WEAK_BEFORE = Regex("""$WEAK(?:[^\p{L}\d]{1,3}\p{L}{1,8})?[^\p{L}\d]{1,3}(\d{4,8})(?!\d)""", CI)

    /** "1122 is your PIN", "1122: your code". Without the connector it would fire on "2024 code review". */
    private val WEAK_AFTER = Regex("""(?<!\d)(\d{4,8})\s*(?:is|:)\s+(?:(?:your|the|my)\s+){0,2}$WEAK""", CI)

    /** Google's "G-123456": only the digits are copied. */
    private val GOOGLE = Regex("""(?<![\p{L}\p{N}])G-(\d{6})(?!\d)""")

    /** A bank mTAN with a check suffix, "4821-55" (copied as "482155"). */
    private val MTAN = Regex("""(?<![\d-])(\d{4,6}-\d{2})(?![\d-])""")

    /** Letter-and-digit codes split by a dash: "X7K-9P2", "ABC-123". */
    private val LETTER_DASH = Regex("""(?<![A-Za-z0-9-])([A-Za-z0-9]{3,4}-[A-Za-z0-9]{3,4})(?![A-Za-z0-9-])""")

    private val ALPHA_NUM = Regex("""(?<![a-zA-Z\d])([a-zA-Z]\d[a-zA-Z0-9]{2,6}[a-zA-Z0-9]?)(?![a-zA-Z\d])""")
    private val GROUPED_6 = Regex("""(?<![\d-])(\d{3})[ -](\d{3})(?![\d-])""")
    private val GROUPED_8 = Regex("""(?<![\d-])(\d{4})[ -](\d{4})(?![\d-])""")
    private val BARE_6 = Regex("""(?<!\d)(\d{6})(?!\d)""")
    /** A standalone number of 4 to 8 digits, or 3+3 / 4+4 grouped by a space or dash. */
    private val LOOSE_NUMBER = Regex("""(?<![\d.,+/:])(\d{3}[ -]\d{3}|\d{4}[ -]\d{4}|\d{4,8})(?![\d.,/:]\d|\d)""")
    private val YEAR = Regex("""(19|20)\d{2}""")
    private val YEAR_KEYWORD = Regex("""(?i)(otp|code|pin|verification|passcode|2fa|tan)""")
    private val CURRENCY_BEFORE = Regex("""(?i)(chf|fr\.|eur|usd|inr|rs\.?|[€$£₹])\P{L}{0,2}$""")
    private val CURRENCY_AFTER = Regex("""(?i)^\s?(chf|fr\.|eur|usd|[€$£₹])""")

    private data class Candidate(val range: IntRange, val distance: Int)

    /**
     * The ranges of [body] that hold a code, best first: own patterns, then
     * the number nearest a keyword. [region] is the ISO country used to
     * recognise national phone numbers ("079 123 45 67" in CH); null skips the
     * phone number check. [config] says which rules are off and holds the
     * user's own patterns.
     */
    fun findRanges(body: String, region: String? = null, config: CopyConfig = CopyConfig()): List<IntRange> {
        if (body.isBlank()) return emptyList()
        val own = CopyPatterns.ownMatches(body, config.ownCompiled)
        val ownRanges = own.map { it.range }
        val structured = CopyableDetector.structuredRanges(body)
        val builtIn = builtInRanges(body, region, config.otpOff).filter { !overlaps(it, ownRanges) && !overlaps(it, structured) }
        return own.filter { it.url == null }.map { it.range } + builtIn
    }

    private fun builtInRanges(body: String, region: String?, off: Set<OtpRule>): List<IntRange> {
        fun on(rule: OtpRule) = rule !in off
        val phones = phoneRanges(body, region)
        val strong = STRONG_KEYWORD.containsMatchIn(body)
        val out = mutableListOf<Candidate>()

        if (on(OtpRule.GOOGLE)) for (m in GOOGLE.findAll(body)) m.groups[1]?.range?.let { out += Candidate(it, 0) }
        if (on(OtpRule.KEYWORD_BEFORE)) for (m in STRONG_BEFORE.findAll(body)) m.groups[1]?.range?.let { out += Candidate(it, it.first - m.range.first) }
        if (on(OtpRule.KEYWORD_AFTER)) for (m in STRONG_AFTER.findAll(body)) m.groups[1]?.range?.let { out += Candidate(it, m.range.last - it.last) }
        if (strong && on(OtpRule.MTAN)) for (m in MTAN.findAll(body)) out += Candidate(m.range, 1)
        if (strong && on(OtpRule.GROUPED)) for (re in listOf(GROUPED_6, GROUPED_8)) for (m in re.findAll(body)) out += Candidate(m.range, 999)
        if (WEAK_KEYWORD.containsMatchIn(body)) {
            if (on(OtpRule.WEAK_BEFORE)) for (m in WEAK_BEFORE.findAll(body)) m.groups[1]?.range?.let { out += Candidate(it, it.first - m.range.first) }
            if (on(OtpRule.WEAK_AFTER)) for (m in WEAK_AFTER.findAll(body)) m.groups[1]?.range?.let { out += Candidate(it, m.range.last - it.last) }
        }
        if (strong && on(OtpRule.LETTER_DASH)) for (m in LETTER_DASH.findAll(body)) {
            if (m.value.any { it.isLetter() } && m.value.any { it.isDigit() }) out += Candidate(m.range, 500)
        }
        var found = resolve(body, out, phones)
        if (found.isEmpty() && strong && on(OtpRule.SIX_DIGITS)) found = resolve(body, BARE_6.findAll(body).map { Candidate(it.range, 999) }.toList(), phones)
        if (found.isEmpty() && strong && on(OtpRule.LETTERS_AND_DIGITS)) found = resolve(body, ALPHA_NUM.findAll(body).map { Candidate(it.range, 999) }.toList(), phones)
        if (found.isEmpty() && on(OtpRule.LONE_NUMBER)) found = loneNumber(body, phoneRanges(body, region, europe = true))
        return found
    }

    /** The only code-like number in [body], or nothing when there are none or several. */
    private fun loneNumber(body: String, phones: List<IntRange>): List<IntRange> {
        val numbers = LOOSE_NUMBER.findAll(body).map { it.range }.filter { r ->
            !overlaps(r, phones) && !isYear(body.substring(r)) && !isAmount(body, r)
        }.toList()
        return if (numbers.size == 1) numbers else emptyList()
    }

    private fun resolve(body: String, raw: List<Candidate>, phones: List<IntRange>): List<IntRange> {
        if (raw.isEmpty()) return emptyList()
        val sorted = raw.sortedBy { it.distance }.distinctBy { it.range }
        // Drop candidates inside a larger one (the "4433" in "4433-2211").
        val ranges = sorted.map { it.range }
        return sorted.filter { c ->
            ranges.none { o -> o != c.range && o.first <= c.range.first && o.last >= c.range.last }
        }.filter { c ->
            val text = body.substring(c.range)
            if (overlaps(c.range, phones)) return@filter false
            if (isYear(text) && !YEAR_KEYWORD.containsMatchIn(body.substring(0, c.range.first).takeLast(20))) return@filter false
            !isAmount(body, c.range)
        }.map { it.range }
    }

    private fun isYear(text: String) = text.length == 4 && YEAR.matches(text)

    private fun isAmount(body: String, r: IntRange): Boolean {
        val before = body.substring(maxOf(0, r.first - 6), r.first)
        val after = body.substring(r.last + 1, minOf(body.length, r.last + 6))
        return CURRENCY_BEFORE.containsMatchIn(before) || CURRENCY_AFTER.containsMatchIn(after)
    }

    private fun overlaps(r: IntRange, others: List<IntRange>) = others.any { it.first <= r.last && r.first <= it.last }

    private val phoneUtil by lazy { PhoneNumberUtil.getInstance() }

    /** The regexes behind [rule], as the app runs them. */
    fun patternsOf(rule: OtpRule): List<String> = when (rule) {
        OtpRule.KEYWORD_BEFORE -> listOf(STRONG_BEFORE.pattern)
        OtpRule.KEYWORD_AFTER -> listOf(STRONG_AFTER.pattern)
        OtpRule.WEAK_BEFORE -> listOf(WEAK_BEFORE.pattern)
        OtpRule.WEAK_AFTER -> listOf(WEAK_AFTER.pattern)
        OtpRule.GROUPED -> listOf(GROUPED_6.pattern, GROUPED_8.pattern)
        OtpRule.GOOGLE -> listOf(GOOGLE.pattern)
        OtpRule.MTAN -> listOf(MTAN.pattern)
        OtpRule.LETTER_DASH -> listOf(LETTER_DASH.pattern)
        OtpRule.SIX_DIGITS -> listOf(BARE_6.pattern)
        OtpRule.LETTERS_AND_DIGITS -> listOf(ALPHA_NUM.pattern)
        OtpRule.LONE_NUMBER -> listOf(LOOSE_NUMBER.pattern)
    }

    /**
     * [patternsOf] shortened for the screen: the long keyword lists read as
     * STRONG and WEAK, which the page lists once below the rules.
     */
    fun shortPatternsOf(rule: OtpRule): List<String> = patternsOf(rule).map {
        it.replace(STRONG, "(STRONG)").replace(WEAK, "(WEAK)")
    }

    /** European regions whose national formats also count as phone numbers (Denis, #29). */
    internal val EUROPE = listOf(
        "AD", "AL", "AT", "BA", "BE", "BG", "BY", "CH", "CY", "CZ", "DE", "DK", "EE", "ES", "FI", "FO",
        "FR", "GB", "GI", "GR", "HR", "HU", "IE", "IS", "IT", "LI", "LT", "LU", "LV", "MC", "MD", "ME",
        "MK", "MT", "NL", "NO", "PL", "PT", "RO", "RS", "RU", "SE", "SI", "SK", "SM", "UA", "VA",
    )

    /** A foreign national number needs this many digits, so short codes are not mistaken for one. */
    internal const val FOREIGN_MIN_DIGITS = 8

    private val LONG_DIGIT_RUN = Regex("""(?:\d[\s./-]?){$FOREIGN_MIN_DIGITS,}""")

    /**
     * Phone numbers in [body]: valid for [region] or written with a country
     * code, and with [europe] also national numbers of any European country
     * that have at least [FOREIGN_MIN_DIGITS] digits.
     */
    internal fun phoneRanges(body: String, region: String?, europe: Boolean = false): List<IntRange> {
        if (region.isNullOrBlank() || body.count { it.isDigit() } < 7) return emptyList()
        val home = region.uppercase()
        val found = find(body, home).toMutableList()
        if (europe && LONG_DIGIT_RUN.containsMatchIn(body)) {
            for (r in EUROPE) {
                if (r == home) continue
                found += find(body, r).filter { range ->
                    body.substring(range).count { it.isDigit() } >= FOREIGN_MIN_DIGITS && found.none { it == range }
                }
            }
        }
        return found.distinct().sortedBy { it.first }
    }

    private fun find(body: String, region: String): List<IntRange> = try {
        phoneUtil.findNumbers(body, region, PhoneNumberUtil.Leniency.VALID, Long.MAX_VALUE)
            .map { it.start() until it.end() }
    } catch (_: Exception) {
        emptyList()
    }
}
