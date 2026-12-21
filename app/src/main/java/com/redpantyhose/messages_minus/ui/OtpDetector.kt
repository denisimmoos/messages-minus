package com.redpantyhose.messages_minus.ui

import com.google.i18n.phonenumbers.PhoneNumberUtil

/**
 * Finds the one-time codes in a message. The chat underlines exactly these and
 * the notification's OTP button copies the first of them (#6), so the two can
 * never disagree.
 *
 * Rules with a keyword run first and pick the number closest to it. Only when
 * none matched does a bare 4 to 8 digit number count, and only when it is the
 * single one in the text: with two numbers there is no telling which is the
 * code. Phone numbers (found by libphonenumber for [region]) are never codes.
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
     * The ranges of [body] that hold a code, closest to a keyword first.
     * [region] is the ISO country used to recognise national phone numbers
     * ("079 123 45 67" in CH); null skips the phone number check.
     */
    fun findRanges(body: String, region: String? = null): List<IntRange> {
        if (body.isBlank()) return emptyList()
        val phones = phoneRanges(body, region)
        val strong = STRONG_KEYWORD.containsMatchIn(body)
        val out = mutableListOf<Candidate>()

        for (m in STRONG_BEFORE.findAll(body)) m.groups[1]?.range?.let { out += Candidate(it, it.first - m.range.first) }
        for (m in STRONG_AFTER.findAll(body)) m.groups[1]?.range?.let { out += Candidate(it, m.range.last - it.last) }
        if (strong) for (re in listOf(GROUPED_6, GROUPED_8)) for (m in re.findAll(body)) out += Candidate(m.range, 999)
        if (WEAK_KEYWORD.containsMatchIn(body)) {
            for (m in WEAK_BEFORE.findAll(body)) m.groups[1]?.range?.let { out += Candidate(it, it.first - m.range.first) }
            for (m in WEAK_AFTER.findAll(body)) m.groups[1]?.range?.let { out += Candidate(it, m.range.last - it.last) }
        }
        var found = resolve(body, out, phones)
        if (found.isEmpty() && strong) found = resolve(body, BARE_6.findAll(body).map { Candidate(it.range, 999) }.toList(), phones)
        if (found.isEmpty() && strong) found = resolve(body, ALPHA_NUM.findAll(body).map { Candidate(it.range, 999) }.toList(), phones)
        if (found.isEmpty()) found = loneNumber(body, phones)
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

    /** Phone numbers in [body] that are valid for [region] or written with a country code. */
    internal fun phoneRanges(body: String, region: String?): List<IntRange> {
        if (region.isNullOrBlank() || body.count { it.isDigit() } < 7) return emptyList()
        return try {
            phoneUtil.findNumbers(body, region.uppercase(), PhoneNumberUtil.Leniency.VALID, Long.MAX_VALUE)
                .map { it.start() until it.end() }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
