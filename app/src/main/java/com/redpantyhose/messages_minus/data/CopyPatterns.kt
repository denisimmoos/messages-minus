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

/** A pattern the user wrote: whatever it matches is underlined and copied (#3). */
data class OwnPattern(
    val id: Long,
    val name: String,
    val regex: String,
    val enabled: Boolean = true,
)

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
    val ownRegexes: List<Regex> by lazy {
        own.filter { it.enabled && !CopyPatterns.hasNestedRepeat(it.regex) }.mapNotNull { CopyPatterns.compile(it.regex) }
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
    fun ranges(body: String, regex: Regex): List<IntRange> = try {
        regex.findAll(Budgeted(body.take(MAX_TEXT), STEP_BUDGET)).mapNotNull { m ->
            val r = m.groups.drop(1).firstOrNull { it != null }?.range ?: m.range
            r.takeUnless { it.isEmpty() }
        }.toList()
    } catch (_: TooSlow) {
        emptyList()
    } catch (_: StackOverflowError) {
        emptyList()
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
