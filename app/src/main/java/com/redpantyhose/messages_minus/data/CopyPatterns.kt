package com.redpantyhose.messages_minus.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The built-in one-time code rules (#3). Each can be switched off, none deleted. */
enum class OtpRule(val key: String) {
    KEYWORD_BEFORE("keyword_before"),
    KEYWORD_AFTER("keyword_after"),
    WEAK_BEFORE("weak_before"),
    WEAK_AFTER("weak_after"),
    GROUPED("grouped"),
    GOOGLE("google"),
    MTAN("mtan"),
    LETTER_DASH("letter_dash"),
    SIX_DIGITS("six_digits"),
    LETTERS_AND_DIGITS("letters_digits"),
    LONE_NUMBER("lone_number");

    companion object {
        fun fromKey(key: String): OtpRule? = entries.firstOrNull { it.key == key }
    }
}

/**
 * A pattern the user wrote: whatever it matches is underlined and copied (#3),
 * or, with a [link], opened in the browser (#32).
 */
data class OwnPattern(
    val id: Long,
    val name: String,
    val regex: String,
    val enabled: Boolean = true,
    val link: String? = null,
)

/** An own pattern ready to run; [link] is null when it copies or its link is unusable. */
class CompiledOwn(val regex: Regex, val link: String?)

/** What one own pattern found: the underlined [range], and the address a tap opens, if any. */
data class OwnMatch(val range: IntRange, val url: String?)

/** What the chat and the notification may offer to copy, as the user set it up. */
data class CopyConfig(
    val otpOff: Set<OtpRule> = emptySet(),
    val own: List<OwnPattern> = emptyList(),
    /** The other types a tap copies (#29); all on by default. */
    val types: Set<CopyType> = CopyType.entries.toSet(),
    /** Copy automatically: a new text's best value goes to the clipboard (#29). Off by default. */
    val autoCopy: Boolean = false,
) {
    /**
     * The enabled own patterns, compiled. A pattern that no longer compiles,
     * or one that could hang (saved before that check, or restored), is left out.
     */
    val ownCompiled: List<CompiledOwn> by lazy {
        own.filter { it.enabled && !CopyPatterns.hasNestedRepeat(it.regex) }.mapNotNull { p ->
            CopyPatterns.compile(p.regex)?.let { re ->
                CompiledOwn(re, p.link?.takeIf { OwnLinks.problemOf(it, p.regex) == null })
            }
        }
    }
}

/** The current [CopyConfig], kept up to date by the repository. */
object CopySettings {
    private val _state = MutableStateFlow(CopyConfig())
    val state: StateFlow<CopyConfig> = _state.asStateFlow()
    val current: CopyConfig get() = _state.value
    fun publish(config: CopyConfig) { _state.value = config }
}

/** Rules for own patterns: validation, the limit, and matching that cannot hang the app. */
object CopyPatterns {
    const val MAX_OWN = 50

    /** Character reads one pattern may spend on one message before it is skipped. */
    internal const val STEP_BUDGET = 200_000

    /** Characters of one message an own pattern reads; codes sit near the start. */
    internal const val MAX_TEXT = 2_000

    enum class Problem { EMPTY, INVALID, MATCHES_EMPTY, TOO_SLOW }

    fun canAdd(count: Int): Boolean = count < MAX_OWN

    /**
     * The regex as saved: without spaces at its ends, which a keyboard adds
     * after a word and which would make "(INC\d+) " miss "INC4151865;" (#32).
     * A wanted space at the end is written as \s or [ ].
     */
    fun clean(regex: String): String = regex.trim()

    fun problemOf(regex: String): Problem? {
        if (regex.isBlank()) return Problem.EMPTY
        val compiled = compile(regex) ?: return Problem.INVALID
        if (hasNestedRepeat(regex)) return Problem.TOO_SLOW
        return if (compiled.matches("")) Problem.MATCHES_EMPTY else null
    }

    /**
     * True when a repeated group itself holds a repeat, as in "(a+)+" or
     * "(\w*\s?)*": the shape that makes a backtracking engine try
     * exponentially many splits of a text that almost matches. Android's
     * regex engine (ICU) copies the text before matching, so [Budgeted]
     * cannot stop it there; such patterns are refused instead.
     */
    fun hasNestedRepeat(regex: String): Boolean {
        val groups = ArrayDeque<Boolean>() // per open group: holds an unbounded repeat
        var lastGroupRepeats = false
        var i = 0
        fun unboundedAt(j: Int): Boolean = j < regex.length && when (regex[j]) {
            '*', '+' -> true
            '{' -> Regex("""\{\d*,}""").matchesAt(regex, j)
            else -> false
        }
        fun markRepeat() { if (groups.isNotEmpty()) { groups.removeLast(); groups.addLast(true) } }
        while (i < regex.length) {
            val c = regex[i]
            when {
                c == '\\' && regex.startsWith("Q", i + 1) -> {
                    val end = regex.indexOf("\\E", i + 2)
                    i = if (end < 0) regex.length else end + 2
                    lastGroupRepeats = false
                    if (unboundedAt(i)) markRepeat()
                    continue
                }
                c == '\\' -> { i += 2; lastGroupRepeats = false; if (unboundedAt(i)) markRepeat(); continue }
                c == '[' -> {
                    var j = i + 1
                    if (j < regex.length && regex[j] == '^') j++
                    if (j < regex.length && regex[j] == ']') j++
                    var depth = 1
                    while (j < regex.length && depth > 0) {
                        when (regex[j]) {
                            '\\' -> j++
                            '[' -> depth++
                            ']' -> depth--
                        }
                        j++
                    }
                    i = j
                    lastGroupRepeats = false
                    if (unboundedAt(i)) markRepeat()
                    continue
                }
                c == '(' -> groups.addLast(false)
                c == ')' -> {
                    lastGroupRepeats = groups.removeLastOrNull() ?: false
                    i++
                    if (unboundedAt(i)) {
                        if (lastGroupRepeats) return true
                        markRepeat()
                    } else if (lastGroupRepeats) {
                        markRepeat()
                    }
                    continue
                }
                unboundedAt(i) -> markRepeat()
            }
            i++
        }
        return false
    }

    fun compile(regex: String): Regex? = try {
        Regex(regex)
    } catch (_: Exception) {
        null
    }

    /**
     * The parts of [body] that [regex] copies: its first group when it has
     * one ("code:\s*(\d{4,8})" copies "4821" from "code: 4821"), the whole
     * match otherwise. A pattern that takes too long on this text is skipped.
     */
    fun ranges(body: String, regex: Regex): List<IntRange> {
        val v = Visible.of(body)
        return found(v.text, regex).mapNotNull { copyRange(it)?.let(v::original) }
    }

    /**
     * [body] without invisible characters (zero-width space, soft hyphen,
     * direction marks, and control characters such as NUL that some SMS
     * gateways leave in a text), which can sit inside a number. A pattern
     * sees the text a reader sees; [original] maps its ranges back.
     */
    private class Visible(val text: String, private val offsets: IntArray) {
        fun original(r: IntRange): IntRange = offsets[r.first]..offsets[r.last]

        companion object {
            private fun hidden(c: Char): Boolean = when (Character.getType(c)) {
                Character.FORMAT.toInt() -> true
                Character.CONTROL.toInt() -> c != '\n' && c != '\r' && c != '\t'
                else -> false
            }

            fun of(body: String): Visible {
                val head = body.take(MAX_TEXT)
                val out = StringBuilder(head.length)
                val offsets = IntArray(head.length)
                head.forEachIndexed { i, c ->
                    if (!hidden(c)) {
                        offsets[out.length] = i
                        out.append(c)
                    }
                }
                return Visible(out.toString(), offsets)
            }
        }
    }

    private fun copyRange(m: MatchResult): IntRange? =
        (m.groups.drop(1).firstOrNull { it != null }?.range ?: m.range).takeUnless { it.isEmpty() }

    internal fun found(body: String, regex: Regex): List<MatchResult> = try {
        regex.findAll(Budgeted(body.take(MAX_TEXT), STEP_BUDGET)).toList()
    } catch (_: TooSlow) {
        emptyList()
    } catch (_: StackOverflowError) {
        emptyList()
    }

    /** [range] without the spaces at its ends, or null when nothing else is left. */
    private fun trimmed(body: String, range: IntRange): IntRange? {
        var first = range.first
        var last = range.last
        while (first <= last && body[first].isWhitespace()) first++
        while (last >= first && body[last].isWhitespace()) last--
        return if (first <= last) first..last else null
    }

    /**
     * Everything the own patterns underline in [body], best first: by
     * pattern order, then by place in the text. A pattern with a link
     * underlines its whole match. Where two matches overlap, the longer one
     * stays, then the one higher in the list (#32).
     */
    fun ownMatches(body: String, own: List<CompiledOwn>): List<OwnMatch> {
        val v = Visible.of(body)
        val all = own.flatMapIndexed { i, p ->
            found(v.text, p.regex).mapNotNull { m ->
                if (p.link != null) {
                    trimmed(v.text, m.range)?.let { i to OwnMatch(v.original(it), OwnLinks.fill(p.link, m)) }
                } else {
                    copyRange(m)?.let { i to OwnMatch(v.original(it), null) }
                }
            }
        }
        val kept = mutableListOf<Pair<Int, OwnMatch>>()
        all.sortedWith(compareByDescending<Pair<Int, OwnMatch>> { it.second.range.last - it.second.range.first }.thenBy { it.first })
            .forEach { c ->
                val r = c.second.range
                if (kept.none { (_, k) -> k.range.first <= r.last && r.first <= k.range.last }) kept += c
            }
        return kept.sortedWith(compareBy({ it.first }, { it.second.range.first })).map { it.second }
    }

    /** What the test field shows: the copied text, or null when nothing matches. */
    fun sample(body: String, regex: String): String? {
        if (problemOf(regex) != null) return null
        val compiled = compile(regex) ?: return null
        return ranges(body, compiled).firstOrNull()?.let { body.substring(it) }
    }

    private class TooSlow : RuntimeException()

    /** A text that stops a runaway pattern after [budget] character reads. */
    private class Budgeted(private val text: String, private val budget: Int) : CharSequence {
        private var steps = 0
        override val length: Int get() = text.length
        override fun get(index: Int): Char {
            if (++steps > budget) throw TooSlow()
            return text[index]
        }
        override fun subSequence(startIndex: Int, endIndex: Int): CharSequence = text.subSequence(startIndex, endIndex)
        override fun toString(): String = text
    }
}
