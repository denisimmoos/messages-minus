package com.redpantyhose.messages_minus.ui

import android.content.Context
import android.content.pm.ApplicationInfo
import com.redpantyhose.messages_minus.R

/**
 * Troubleshooting screens (Diagnostics, the import and export log) are for the
 * debug app only: a release keeps Advanced settings to what a user changes.
 */
object DevTools {

    /** The Advanced rows that only a debug build lists. */
    val ROWS = setOf(R.string.transfer_log_title, R.string.diagnostics_title)

    fun shown(applicationFlags: Int): Boolean =
        (applicationFlags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    fun shown(context: Context): Boolean = shown(context.applicationInfo.flags)
}
