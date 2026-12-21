package com.redpantyhose.messages_minus.ci

import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Only development (betas) and main (stable releases) are long-lived. */
class BranchesSkillTest {

    private val skill = File(LocaleCatalog.repoRoot(), ".agents/skills/branches/SKILL.md").readText()

    @Test
    fun onlyDevelopmentAndMainAreKept() {
        assertFalse(Regex("""\bDevelop\b""").containsMatchIn(skill))
        assertTrue(skill.contains("Never delete `main` or `development`"))
    }
}
