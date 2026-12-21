package com.redpantyhose.messages_minus.data

import androidx.annotation.ChecksSdkIntAtLeast

/**
 * What the app may do, decided in one place (#28): the Permissions page, the
 * first-start setup, the scheduling warning and Diagnostics all read this, so
 * none of them can report a state the others disagree with.
 */
object PermissionStatus {

    enum class Permission(val needed: Boolean) {
        DEFAULT_SMS(true),
        NOTIFICATIONS(true),
        EXACT_ALARMS(true),
        FULL_SCREEN(true),
        CONTACTS(false),
        PHONE(false),
        LOCATION(false)
    }

    /** [partial]: allowed, but only in part (location without Precise). */
    data class Row(val permission: Permission, val allowed: Boolean, val partial: Boolean = false)

    /** Every permission in page order: needed first, then optional. */
    fun rows(
        partial: (Permission) -> Boolean = { false },
        allowed: (Permission) -> Boolean
    ): List<Row> =
        Permission.entries.map { Row(it, allowed(it), allowed(it) && partial(it)) }

    enum class LocationAccess { NONE, APPROXIMATE, PRECISE }

    /**
     * Android grants location as Approximate (about 2 km) or Precise. Only
     * Precise is good enough for a location someone should find.
     */
    fun locationAccess(coarse: Boolean, fine: Boolean): LocationAccess = when {
        fine -> LocationAccess.PRECISE
        coarse -> LocationAccess.APPROXIMATE
        else -> LocationAccess.NONE
    }

    fun missingNeeded(rows: List<Row>): List<Permission> =
        rows.filter { it.permission.needed && !it.allowed }.map { it.permission }

    /** Exact alarms need no grant before Android 12. */
    @ChecksSdkIntAtLeast(api = 31, lambda = 1)
    fun exactAlarmsAllowed(sdk: Int, canScheduleExact: () -> Boolean): Boolean =
        sdk < 31 || canScheduleExact()

    /** Full-screen pop-ups need no grant before Android 14. */
    @ChecksSdkIntAtLeast(api = 34, lambda = 1)
    fun fullScreenAllowed(sdk: Int, canUseFullScreen: () -> Boolean): Boolean =
        sdk < 34 || canUseFullScreen()

    /** Without exact alarms Android may hold a scheduled send back while idle. */
    fun warnBeforeScheduling(exactAllowed: Boolean): Boolean = !exactAllowed

    /** The setup page shows once, on the first start after it exists. */
    fun showSetup(setupSeen: Boolean): Boolean = !setupSeen
}
