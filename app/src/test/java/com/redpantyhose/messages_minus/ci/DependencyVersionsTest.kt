package com.redpantyhose.messages_minus.ci

import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The 0.9.1-beta dependency update (Dependabot #31 and the rest to their
 * latest stable versions). Kotlin 2.5 refuses a reified type inferred to an
 * intersection, so database argument arrays with mixed types are typed.
 */
class DependencyVersionsTest {

    private val root = LocaleCatalog.repoRoot()
    private val catalog = File(root, "gradle/libs.versions.toml").readText()

    private fun version(key: String): List<Int> =
        Regex("""(?m)^$key = "([^"]+)"""").find(catalog)!!.groupValues[1]
            .split('.').map { it.toInt() }

    private fun atLeast(key: String, vararg min: Int) {
        val v = version(key)
        val ok = v.zip(min.toList()).firstOrNull { (a, b) -> a != b }?.let { (a, b) -> a > b } ?: true
        assertTrue("$key $v is older than ${min.toList()}", ok)
    }

    @Test
    fun noDependencyFallsBehindTheReleaseUpdate() {
        atLeast("kotlin", 2, 5, 0)
        atLeast("coreKtx", 1, 20, 0)
        atLeast("lifecycle", 2, 11, 1)
        atLeast("activityCompose", 1, 13, 1)
        atLeast("coroutines", 1, 11, 0)
        atLeast("libphone", 9, 0, 46)
        atLeast("coil", 3, 7, 0)
        atLeast("work", 2, 12, 0)
        atLeast("fragmentKtx", 1, 9, 2)
        atLeast("orgJson", 20261213)
    }

    @Test
    fun mixedDatabaseArgumentsAreTyped() {
        val repo = File(root, "app/src/main/java/com/redpantyhose/messages_minus/data/Repository.kt").readText()
        assertFalse(repo.contains("arrayOf(convoId, target)"))
        assertTrue(repo.contains("arrayOf<Any>(convoId, target)"))
    }
}
