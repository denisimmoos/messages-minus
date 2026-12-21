package com.redpantyhose.messages_minus.data

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.redpantyhose.messages_minus.data.PermissionStatus.Permission

/** Reads each [Permission] from Android and opens the page that changes it. */
object PermissionProbe {

    fun allowed(context: Context, permission: Permission): Boolean = when (permission) {
        Permission.DEFAULT_SMS ->
            context.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_SMS) == true
        Permission.NOTIFICATIONS -> NotificationManagerCompat.from(context).areNotificationsEnabled()
        Permission.EXACT_ALARMS -> exactAlarmsAllowed(context)
        Permission.FULL_SCREEN -> PermissionStatus.fullScreenAllowed(Build.VERSION.SDK_INT) {
            context.getSystemService(NotificationManager::class.java)?.canUseFullScreenIntent() == true
        }
        Permission.CONTACTS -> granted(context, Manifest.permission.READ_CONTACTS)
        Permission.PHONE -> granted(context, Manifest.permission.READ_PHONE_STATE)
        Permission.LOCATION -> granted(context, Manifest.permission.ACCESS_COARSE_LOCATION)
    }

    fun rows(context: Context): List<PermissionStatus.Row> =
        PermissionStatus.rows(
            allowed = { allowed(context, it) },
            partial = {
                it == Permission.LOCATION &&
                    locationAccess(context) == PermissionStatus.LocationAccess.APPROXIMATE
            }
        )

    fun locationAccess(context: Context): PermissionStatus.LocationAccess =
        PermissionStatus.locationAccess(
            coarse = granted(context, Manifest.permission.ACCESS_COARSE_LOCATION),
            fine = granted(context, Manifest.permission.ACCESS_FINE_LOCATION)
        )

    fun exactAlarmsAllowed(context: Context): Boolean =
        PermissionStatus.exactAlarmsAllowed(Build.VERSION.SDK_INT) {
            context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true
        }

    private fun granted(context: Context, name: String): Boolean =
        context.checkSelfPermission(name) == PackageManager.PERMISSION_GRANTED

    /** Android's own page for [permission], where it can be allowed or removed. */
    fun open(context: Context, permission: Permission) {
        val pkg = context.packageName
        val intent = when (permission) {
            Permission.DEFAULT_SMS -> Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
            Permission.NOTIFICATIONS -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, pkg)
            Permission.EXACT_ALARMS -> if (Build.VERSION.SDK_INT >= 31) {
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$pkg"))
            } else {
                appDetails(pkg)
            }
            Permission.FULL_SCREEN -> if (Build.VERSION.SDK_INT >= 34) {
                Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$pkg"))
            } else {
                appDetails(pkg)
            }
            Permission.CONTACTS, Permission.PHONE, Permission.LOCATION -> appDetails(pkg)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: android.content.ActivityNotFoundException) {
            // Some builds lack the specific page; App info always exists.
            context.startActivity(appDetails(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun appDetails(pkg: String): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
}
