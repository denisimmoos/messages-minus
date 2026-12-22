package com.redpantyhose.messages_minus.share

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareRouteTest {

    @Test
    fun contentWithoutARecipientAlwaysOpensThePicker() {
        for (current in listOf("list", "chat", "settings", "details", "new", "group-name")) {
            assertEquals(current, "new", ShareRoute.routeFor(current, hasAddress = false, hasContent = true))
        }
    }

    @Test
    fun contentWithARecipientGoesToThatChat() {
        for (current in listOf("list", "settings", "new")) {
            assertEquals(current, "opening", ShareRoute.routeFor(current, hasAddress = true, hasContent = true))
        }
    }

    @Test
    fun anOpenChatStaysWhileTheNamedOneIsLookedUpButGetsNothing() {
        assertEquals("chat", ShareRoute.routeFor("chat", hasAddress = true, hasContent = true))
        assertFalse(ShareRoute.reachesChat("chat", lookupPending = true))
        assertTrue(ShareRoute.reachesChat("chat", lookupPending = false))
    }

    @Test
    fun aChatFadingOutBehindThePickerGetsNothing() {
        assertFalse(ShareRoute.reachesChat("new", lookupPending = false))
        assertFalse(ShareRoute.reachesChat("opening", lookupPending = false))
    }

    @Test
    fun aNotificationKeepsTheScreenItArrivedOn() {
        assertEquals("opening", ShareRoute.routeFor("list", hasAddress = true, hasContent = false))
        assertEquals("settings", ShareRoute.routeFor("settings", hasAddress = true, hasContent = false))
        assertEquals("settings", ShareRoute.routeFor("settings", hasAddress = false, hasContent = false))
    }

    @Test
    fun leavingTheShareFlowAbandonsTheShare() {
        for (route in listOf("opening", "new", "new-group", "group-name", "chat")) {
            assertTrue(route, ShareRoute.keepsShare(route))
        }
        for (route in listOf("list", "settings", "trash", "details")) {
            assertFalse(route, ShareRoute.keepsShare(route))
        }
    }

    @Test
    fun onlyFilesTheSenderCouldReadAreTaken() {
        val own = "app.fileprovider"
        assertTrue(ShareRoute.accepts("content", "media", own))
        assertFalse("a path is read with our rights", ShareRoute.accepts("file", "", own))
        assertFalse("our own files", ShareRoute.accepts("content", own, own))
        assertFalse("our own files, with a user in front", ShareRoute.accepts("content", "0@$own", own))
        assertFalse(ShareRoute.accepts(null, null, own))
    }
}
