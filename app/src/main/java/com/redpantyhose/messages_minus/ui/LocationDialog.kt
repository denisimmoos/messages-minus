package com.redpantyhose.messages_minus.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.redpantyhose.messages_minus.R
import com.redpantyhose.messages_minus.data.PermissionProbe
import com.redpantyhose.messages_minus.data.PermissionStatus

/**
 * The "share your location" dialog.
 *
 * It asks the device for a fix when it opens, shows how good that fix is, and
 * lets the user ask again — instead of filling a text field from whatever stale
 * position the OS happened to hold and calling it "my location". A link is what
 * is sent, so nothing here needs a map or a network.
 *
 * Send stays a tap: a position that leaves the phone on its own is not something
 * a person forgives discovering later.
 */
@Composable
internal fun LocationDialog(
    onDismiss: () -> Unit,
    onSend: (String) -> Unit,
    provider: com.redpantyhose.messages_minus.data.MapProvider =
        com.redpantyhose.messages_minus.data.MapProvider.DEFAULT,
    template: String = ""
) {
    val context = LocalContext.current
    var state by remember { mutableStateOf<LocationFixState>(LocationFixState.Idle) }
    var cancel by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun locate() {
        cancel?.invoke()
        cancel = LocationShare.requestFix(context) { state = it }
    }

    var access by remember { mutableStateOf(PermissionProbe.locationAccess(context)) }

    // Precise and approximate are asked together: Android then offers its own
    // Precise / Approximate choice, and only Precise is good enough to be found.
    val askBoth = arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    )
    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        access = PermissionProbe.locationAccess(context)
        if (access != PermissionStatus.LocationAccess.NONE) locate() else state = LocationFixState.Failed
    }

    LaunchedEffect(Unit) {
        if (LocationShare.hasPermission(context)) locate()
        else permission.launch(askBoth)
    }

    // Back from Android's permission page with Precise switched on: ask for a
    // fresh fix, since the one on screen came from the approximate provider.
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycle) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                val now = PermissionProbe.locationAccess(context)
                if (now != access) {
                    access = now
                    if (now == PermissionStatus.LocationAccess.PRECISE) locate()
                }
            }
        }
        lifecycle.lifecycle.addObserver(observer)
        onDispose { lifecycle.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(Unit) {
        onDispose { cancel?.invoke() }
    }

    LocationDialogContent(
        state = state,
        onReload = {
            if (LocationShare.hasPermission(context)) locate()
            else permission.launch(askBoth)
        },
        onSend = { fix ->
            onSend(com.redpantyhose.messages_minus.data.MapLinks.link(provider, fix.latitude, fix.longitude, template))
            onDismiss()
        },
        onDismiss = onDismiss,
        mapName = provider.brand ?: stringResource(R.string.settings_map_custom),
        approximate = access == PermissionStatus.LocationAccess.APPROXIMATE,
        onTurnOnPrecise = { PermissionProbe.open(context, PermissionStatus.Permission.LOCATION) }
    )
}

/**
 * The dialog's surface, without the fix request: the states it can be in are
 * plain values, which is what makes it previewable and keeps the acquisition
 * out of the layout.
 */
@Composable
internal fun LocationDialogContent(
    state: LocationFixState,
    onReload: () -> Unit,
    onSend: (LocationFix) -> Unit,
    onDismiss: () -> Unit,
    /** The map the link opens in, as Settings › Location links names it. */
    mapName: String,
    /** Only approximate location is allowed, so the fix can be ~2 km off. */
    approximate: Boolean = false,
    onTurnOnPrecise: () -> Unit = {}
) {
    val ready = state as? LocationFixState.Ready
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.chat_location_title)) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    stringResource(R.string.chat_location_body, mapName),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    stringResource(R.string.location_precision_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (approximate) {
                    Spacer(Modifier.height(12.dp))
                    PreciseLocationWarning(onTurnOn = onTurnOnPrecise)
                }
                Spacer(Modifier.height(16.dp))
                LocationStatusCard(state = state, onReload = onReload)
            }
        },
        confirmButton = {
            TextButton(
                enabled = ready != null,
                onClick = { ready?.let { onSend(it.fix) } }
            ) { Text(stringResource(R.string.chat_location_send)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}

/** Shown while only approximate location is allowed, with the way to fix it. */
@Composable
internal fun PreciseLocationWarning(onTurnOn: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(start = 12.dp, top = 12.dp, end = 4.dp, bottom = 4.dp)) {
            Text(
                stringResource(R.string.location_approximate_warning),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(end = 8.dp)
            )
            TextButton(onClick = onTurnOn, modifier = Modifier.align(Alignment.End)) {
                Text(stringResource(R.string.location_turn_on_precise))
            }
        }
    }
}

/** The coordinates, how good they are, and the one control that asks again. */
@Composable
internal fun LocationStatusCard(state: LocationFixState, onReload: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.padding(start = 16.dp, top = 12.dp, end = 4.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                when (state) {
                    is LocationFixState.Ready -> {
                        val fix = state.fix
                        Text(
                            text = "${LocationFixRules.formatCoordinate(fix.latitude)}, " +
                                LocationFixRules.formatCoordinate(fix.longitude),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (LocationFixRules.isPrecise(fix)) {
                                stringResource(
                                    R.string.location_accuracy,
                                    LocationFixRules.accuracyLabel(fix.accuracyMeters)
                                )
                            } else {
                                stringResource(R.string.location_imprecise)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    is LocationFixState.Locating -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    stringResource(R.string.location_locating),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                // Reloading keeps the last fix on screen: a
                                // refresh should not take away the coordinates
                                // the user was about to send.
                                Text(
                                    text = state.previous?.let {
                                        "${LocationFixRules.formatCoordinate(it.latitude)}, " +
                                            LocationFixRules.formatCoordinate(it.longitude)
                                    } ?: stringResource(R.string.location_waiting),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    else -> {
                        Text(
                            stringResource(R.string.chat_location_unavailable),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            IconButton(onClick = onReload) {
                Icon(
                    Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.location_reload),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
