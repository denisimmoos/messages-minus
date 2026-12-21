package com.redpantyhose.messages_minus.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.staticCompositionLocalOf

/** The system animator duration scale: 0 when the user turned animations off. */
fun systemAnimatorDurationScale(context: Context): Float = try {
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f
    )
} catch (_: Exception) {
    1f
}

/** True when animations are off system-wide (Android's "Remove animations"). */
internal fun reduceMotionFromScale(animatorDurationScale: Float): Boolean = animatorDurationScale == 0f

/** Reduce motion as the theme applies it: Android's own animation switch, nothing else. */
fun systemReduceMotion(context: Context): Boolean =
    reduceMotionFromScale(systemAnimatorDurationScale(context))

val LocalReduceMotion = staticCompositionLocalOf { false }
