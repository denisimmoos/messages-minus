package com.redpantyhose.messages_minus.share

/**
 * Where an arriving intent goes and when the content it carries may reach a
 * chat. The chat that happens to be open is never a destination: shared content
 * goes to the chat the intent names, or to the picker.
 */
object ShareRoute {

    /** Screens a share passes through on its way to a chat. */
    private val CARRYING = setOf("opening", "new", "new-group", "group-name", "chat")

    /**
     * An open chat stays on screen while the named one is looked up, so opening
     * the same chat again keeps what was being written there.
     */
    fun routeFor(current: String, hasAddress: Boolean, hasContent: Boolean): String = when {
        hasAddress && current == "chat" -> current
        hasAddress && (hasContent || current == "list") -> "opening"
        !hasAddress && hasContent -> "new"
        else -> current
    }

    /** False while the named chat is still being looked up, and on a chat that
     *  is only fading out behind the picker. */
    fun reachesChat(route: String, lookupPending: Boolean): Boolean =
        route == "chat" && !lookupPending

    /**
     * A shared file is read with this app's own rights, so a sender could name
     * one it can't read itself: a path, or a file this app hands out.
     */
    fun accepts(scheme: String?, authority: String?, ownAuthority: String): Boolean =
        scheme == "content" && authority?.substringAfterLast('@') != ownAuthority

    /** Leaving for any other screen abandons the share, so it cannot turn up in
     *  a chat opened later. */
    fun keepsShare(route: String): Boolean = route in CARRYING
}
