package com.redpantyhose.messages_minus.data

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

    data class Row(val permission: Permission, val allowed: Boolean)

    /** Every permission in page order: needed first, then optional. */
    fun rows(allowed: (Permission) -> Boolean): List<Row> =
        Permission.entries.map { Row(it, allowed(it)) }

    fun missingNeeded(rows: List<Row>): List<Permission> =
        rows.filter { it.permission.needed && !it.allowed }.map { it.permission }

    /** Exact alarms need no grant before Android 12. */
    fun exactAlarmsAllowed(sdk: Int, canScheduleExact: () -> Boolean): Boolean =
        sdk < 31 || canScheduleExact()

    /** Full-screen pop-ups need no grant before Android 14. */
    fun fullScreenAllowed(sdk: Int, canUseFullScreen: () -> Boolean): Boolean =
        sdk < 34 || canUseFullScreen()

    /** Without exact alarms Android may hold a scheduled send back while idle. */
    fun warnBeforeScheduling(exactAllowed: Boolean): Boolean = !exactAllowed

    /** The setup page shows once, on the first start after it exists. */
    fun showSetup(setupSeen: Boolean): Boolean = !setupSeen
}
