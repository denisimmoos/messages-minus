package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Findings from the pre-release review of "Open as link" (#32). */
class OwnLinksReviewTest {

    private val linked = CopyConfig(
        autoCopy = true,
        own = listOf(OwnPattern(1, "Ticket", """REF (\d{3} \d{3} \d{2} \d{2})""", link = "https://tickets.example.com/{1}")),
    )

    @Test
    fun copyAutomaticallySkipsANumberInsideAnOwnLinkMatch() {
        // The chat shows "REF 079 123 45 67" as one link, not as a phone number.
        assertNull(CopyableDetector.autoCopyValue("Ihr Ticket REF 079 123 45 67 ist offen", "CH", linked))
    }

    @Test
    fun copyAutomaticallyStillCopiesANumberOutsideTheMatch() {
        assertEquals(
            "0791234567",
            CopyableDetector.autoCopyValue("REF 079 555 00 11 offen, Fragen an 079 123 45 67", "CH", linked)
        )
    }

    @Test
    fun overlappingOwnMatchesKeepTheLongerOne() {
        val own = listOf(
            CompiledOwn(Regex("""INC\d{3}"""), null),
            CompiledOwn(Regex("""INC\d+"""), "https://t.example.com/{match}"),
        )
        val found = CopyPatterns.ownMatches("see INC123456 now", own)
        assertEquals(1, found.size)
        assertEquals("https://t.example.com/INC123456", found[0].url)
    }
}
