package com.redpantyhose.messages_minus.data

/** The name a group goes by. */
internal object GroupTitle {

    /**
     * [current] when the user typed it, else every member's name, joined with
     * ", " as Android does. Blank once a single member is left: the chat is then
     * a private one and goes by that person's name.
     */
    fun of(current: String, custom: Boolean, members: List<String>, nameOf: (String) -> String): String = when {
        members.size <= 1 -> ""
        custom -> current
        else -> members.joinToString(", ", transform = nameOf)
    }
}
