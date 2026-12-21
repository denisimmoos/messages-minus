package com.redpantyhose.messages_minus.data

/** #18: after a backup file is picked, one tap picks how it is applied. */
enum class ImportChoice(val mode: ImportMode, val needsConfirm: Boolean) {
    ADD(ImportMode.MERGE, needsConfirm = false),
    REPLACE_ALL(ImportMode.REPLACE, needsConfirm = true),
}
