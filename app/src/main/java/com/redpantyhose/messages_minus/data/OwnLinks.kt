package com.redpantyhose.messages_minus.data

import java.net.URLEncoder

/**
 * The "Open as link" address of an own pattern (#32):
 * "https://tickets.example.com/{match}" or ".../{1}". Only web addresses,
 * and the website's name is always typed by the user, never taken from a
 * message.
 */
object OwnLinks {
    const val MAX_LENGTH = 500

    enum class Problem { NOT_WEB, HOST_FROM_TEXT, MISSING_GROUP }

    private val PLACEHOLDER = Regex("""\{(match|\d+)\}""")
    private val WEB = Regex("""(?i)https?://([^/?#]+)(?:[/?#].*)?""")

    /** The saved form of a typed address: trimmed, null when empty. */
    fun normalize(link: String?): String? = link?.trim()?.takeIf { it.isNotEmpty() }
        ?.replace(SCHEME) { it.value.lowercase() }

    private val SCHEME = Regex("(?i)^https?://")

    fun problemOf(link: String, regex: String): Problem? {
        val m = WEB.matchEntire(link)
        if (m == null || link.any { it.isWhitespace() } || link.length > MAX_LENGTH) return Problem.NOT_WEB
        val host = m.groupValues[1]
        if ('{' in host || '}' in host || '@' in host) return Problem.HOST_FROM_TEXT
        return if (missingGroup(link, regex) != null) Problem.MISSING_GROUP else null
    }

    /** The first {N} in [link] that [regex] has no bracket for, or null. */
    fun missingGroup(link: String, regex: String): Int? {
        val groups = CopyPatterns.compile(regex)?.toPattern()?.matcher("")?.groupCount() ?: 0
        return PLACEHOLDER.findAll(link).map { it.groupValues[1] }
            .filter { it != "match" }
            .map { it.toIntOrNull() ?: Int.MAX_VALUE }
            .firstOrNull { it > groups }
    }

    /** [link] with the placeholders filled from [match], each part URL-encoded. */
    fun fill(link: String, match: MatchResult): String = PLACEHOLDER.replace(link) { p ->
        val key = p.groupValues[1]
        val value = if (key == "match") match.value
        else key.toIntOrNull()?.takeIf { it < match.groups.size }?.let { match.groups[it]?.value }.orEmpty()
        encode(value)
    }

    fun encode(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    /** What the test field shows: the address the first match opens, or null. */
    fun sample(body: String, regex: String, link: String): String? {
        if (CopyPatterns.problemOf(regex) != null || problemOf(link, regex) != null) return null
        val compiled = CopyPatterns.compile(regex) ?: return null
        return CopyPatterns.ownMatches(body, listOf(CompiledOwn(compiled, link))).firstOrNull()?.url
    }

    /** The address as the pattern list shows it, without "https://". */
    fun shown(link: String): String = link.replaceFirst(Regex("(?i)^https?://"), "")
}
