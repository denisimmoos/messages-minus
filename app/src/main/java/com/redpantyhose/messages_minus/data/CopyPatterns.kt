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
    /** The enabled own patterns, compiled; a pattern that no longer compiles is left out. */
    val ownRegexes: List<Regex> by lazy {
        own.filter { it.enabled }.mapNotNull { CopyPatterns.compile(it.regex) }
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

    enum class Problem { EMPTY, INVALID, MATCHES_EMPTY }

    fun canAdd(count: Int): Boolean = count < MAX_OWN

    fun problemOf(regex: String): Problem? {
        if (regex.isBlank()) return Problem.EMPTY
        val compiled = compile(regex) ?: return Problem.INVALID
        return if (compiled.matches("")) Problem.MATCHES_EMPTY else null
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
        regex.findAll(Budgeted(body, STEP_BUDGET)).mapNotNull { m ->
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
