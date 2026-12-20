package com.redpantyhose.messages_minus.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * On a fresh install the first import runs before the address book can be
 * read, so every conversation is stored under its number. Granting Contacts
 * must rewrite those names at once, not at the next resume five minutes on.
 */
class ContactNamesAfterGrantTest {

    private val main: File by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus") }
            .firstOrNull { it.isDirectory } ?: error("sources not found")
    }

    @Test
    fun grantingContactsRewritesTheStoredNames() {
        val activity = File(main, "MainActivity.kt").readText()
        val grant = activity.substringAfter("if (grants[Manifest.permission.READ_CONTACTS] == true) {")
            .substringBefore("reloadContacts()")
        assertTrue("names are re-resolved after the grant", grant.contains("refreshContactNames()"))
        assertTrue("the stale cache goes first", grant.indexOf("invalidateContactNames()") < grant.indexOf("refreshContactNames()"))
        assertTrue("later contact edits are watched too", grant.contains("observeContactChanges()"))
    }

    @Test
    fun theInboxIsHeadedWithTheAppName() {
        val list = File(main, "ui/ConversationsScreen.kt").readText()
        assertTrue(list.contains("stringResource(R.string.app_name),\n                            style = MaterialTheme.typography.headlineSmall"))
    }
}
