package com.redpantyhose.messages_minus.data

/**
 * Where an inbound MMS goes. SMS has always filtered blocked numbers before
 * storing; a downloaded MMS once skipped that, landed in the inbox with an
 * unread badge and posted a notification. This is the same decision for the
 * MMS import path, kept pure so the wiring in the repository cannot drift
 * from the SMS rule. A sender marked "delete on arrival" is dropped before
 * this is asked, see [SpamArrival].
 */
object MmsBlockRouting {

    enum class Decision { DELIVER, BLOCKED_NUMBER }

    /** A [group] is delivered whoever wrote: marking one member as spam must not
     *  hide everybody's chat. */
    fun decide(isMe: Boolean, addressBlocked: Boolean, group: Boolean = false): Decision =
        when (InboundIngest.classify(addressBlocked && !group, isMe)) {
            InboundKind.BLOCKED_NUMBER -> Decision.BLOCKED_NUMBER
            InboundKind.NORMAL -> Decision.DELIVER
        }

    /** Only a delivered message earns a notification and an unread badge. */
    fun shouldNotify(decision: Decision): Boolean = decision == Decision.DELIVER

    fun shouldCountUnread(decision: Decision): Boolean = decision == Decision.DELIVER
}
