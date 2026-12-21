package com.redpantyhose.messages_minus.data

/**
 * #18: after a backup file is picked, one tap picks how it is applied.
 * Replace all asks first, from its own confirm dialog in SettingsScreen.
 */
enum class ImportChoice(val mode: ImportMode) {
    ADD(ImportMode.MERGE),
    REPLACE_ALL(ImportMode.REPLACE),
}
