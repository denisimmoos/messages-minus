package com.redpantyhose.messages_minus.ci

import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every release on main follows its own review of the whole code (.agents/skills/main-release-review). */
class ReleaseReviewTest {
    private val root = LocaleCatalog.repoRoot()
    private val reviewLink = Regex("""blob/main/docs/reviews/([\w.-]+\.md)""")

    // Released before the rule.
    private val exempt = setOf("v1.0.1.md", "v1.2.0.md")

    private val reviews = File(root, "docs/release-notes").listFiles().orEmpty()
        .filter { it.name.matches(Regex("""v\d+\.\d+\.\d+\.md""")) && it.name !in exempt }
        .associate { it.name to reviewLink.find(it.readText())?.groupValues?.get(1) }

    @Test
    fun `the release skill requires the review`() {
        assertTrue(File(root, ".agents/skills/main-release-review/SKILL.md").isFile)
        val release = File(root, ".agents/skills/release/SKILL.md").readText()
        assertTrue(release.contains(".agents/skills/main-release-review"))
    }

    @Test
    fun `the notes of every stable release link its review`() {
        reviews.forEach { (notes, review) ->
            assertTrue("$notes must link its review in docs/reviews", review != null)
            assertTrue("$notes links a missing review: $review", File(root, "docs/reviews/$review").isFile)
        }
    }

    @Test
    fun `no review counts for two releases`() {
        assertEquals(reviews.size, reviews.values.toSet().size)
    }
}
