package com.redpantyhose.messages_minus.sms

import android.app.role.RoleManager
import android.content.Context
import android.provider.Telephony

/**
 * When to ask to become the default SMS app. Without the role the app can
 * still send, but every incoming message lands in another app, so the check
 * runs each time the app comes to the front, not once per install. "Not now"
 * holds it off for [SNOOZE_MS], which also keeps the return from the
 * system's own role dialog from asking again straight away. The same rule
 * paces the warning that notifications are off (#10), with isDefault being
 * "notifications are on".
 */
object DefaultSmsCheck {
    const val SNOOZE_MS = 5 * 60_000L

    /** True when this app is the default SMS app: the role itself, or the older
     *  setting, which can lag behind the role or be all a build offers. */
    fun isDefault(context: Context): Boolean =
        context.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_SMS) == true ||
            Telephony.Sms.getDefaultSmsPackage(context) == context.packageName

    fun shouldAsk(isDefault: Boolean, lastAskedAt: Long, now: Long): Boolean =
        !isDefault && (lastAskedAt == 0L || now - lastAskedAt >= SNOOZE_MS)
}
