package com.redpantyhose.messages_minus.ci

import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class ReviewIndexTest {
    @Test
    fun `the index lists every saved review`() {
        val folder = File(LocaleCatalog.repoRoot(), "docs/reviews")
        val reviews = folder.list()!!.filter { it != "README.md" }.sorted()
        val linked = Regex("""\]\(([^)]+\.md)\)""").findAll(File(folder, "README.md").readText())
            .map { it.groupValues[1] }.sorted().toList()
        assertEquals(reviews, linked)
    }
}
