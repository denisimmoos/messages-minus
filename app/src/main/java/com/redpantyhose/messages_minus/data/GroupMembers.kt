package com.redpantyhose.messages_minus.data

/**
 * The recipients of conversation `c`, for [memberList], in insertion order: the
 * order `ensureGroupTitle` joined them into the generated name, so the group's
 * avatar pairs each picture with the right initial. The unit separator cannot
 * occur in an address.
 */
internal const val MEMBERS_SQL =
    "COALESCE((SELECT group_concat(address, char(31)) FROM " +
        "(SELECT address FROM conversation_recipients r WHERE r.conversation_id=c.id " +
        "ORDER BY rowid)), '')"

internal fun memberList(value: String?): List<String> =
    value.orEmpty().split('\u001F').filter { it.isNotBlank() }
