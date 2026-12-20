package com.redpantyhose.messages_minus.data

/** What happens to a new message from a number the user marked as spam. */
enum class SpamMode(val key: String) {
    /** Dropped on arrival: never stored, never notified. */
    DELETE("delete"),

    /** Stored silently in the Blocked folder, which empties itself. */
    KEEP("keep");

    companion object {
        /** The choice the Mark as spam dialog starts on. */
        val DEFAULT = DELETE

        /** Rows written before modes existed were plain blocks, and a plain
         *  block kept its messages, so an unknown key means [KEEP]. */
        fun fromKey(key: String?): SpamMode = entries.firstOrNull { it.key == key } ?: KEEP
    }
}

/** Where an inbound message from a possibly marked sender goes. */
object SpamArrival {
    enum class Route { DELIVER, KEEP_BLOCKED, DROP }

    /** Our own messages are never filtered; an unmarked sender is delivered. */
    fun route(isMe: Boolean, mode: SpamMode?): Route = when {
        isMe || mode == null -> Route.DELIVER
        mode == SpamMode.DELETE -> Route.DROP
        else -> Route.KEEP_BLOCKED
    }

    /** True when a sender marked "delete on arrival" sent [isMe]=false traffic
     *  that has not been stored yet, so it must be dropped. */
    fun shouldDrop(isMe: Boolean, mode: SpamMode?, alreadyStored: Boolean): Boolean =
        !alreadyStored && route(isMe, mode) == Route.DROP
}
