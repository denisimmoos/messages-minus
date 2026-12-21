package com.redpantyhose.messages_minus.ui.previews

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import com.redpantyhose.messages_minus.ui.LocationDialog
import com.redpantyhose.messages_minus.ui.LocationDialogContent
import com.redpantyhose.messages_minus.ui.LocationFix
import com.redpantyhose.messages_minus.ui.LocationFixState
import com.redpantyhose.messages_minus.ui.LocationStatusCard
import com.redpantyhose.messages_minus.ui.PreciseLocationWarning

/**
 * The location dialog in each state it can be in: waiting for a signal, holding
 * a fix, and having failed. The card is previewed on its own as well, because
 * that is where the accuracy wording lives.
 */
@PreviewLightDark
@Preview(widthDp = 393)
@Composable
private fun LocationDialogLocatingPreview() {
    Stage {
        LocationDialogContent(
            state = LocationFixState.Locating(previous = null),
            onReload = {},
            onSend = {},
            onDismiss = {},
            mapName = "OpenStreetMap"
        )
    }
}

@PreviewLightDark
@Preview(widthDp = 393)
@Composable
private fun LocationDialogReadyPreview() {
    Stage {
        LocationDialogContent(
            state = LocationFixState.Ready(LocationFix(12.9716, 77.5946, accuracyMeters = 8f)),
            onReload = {},
            onSend = {},
            onDismiss = {},
            mapName = "OpenStreetMap"
        )
    }
}

@PreviewLightDark
@Preview(widthDp = 393)
@Composable
private fun LocationDialogFailedPreview() {
    Stage {
        LocationDialogContent(
            state = LocationFixState.Failed,
            onReload = {},
            onSend = {},
            onDismiss = {},
            mapName = "OpenStreetMap"
        )
    }
}

@PreviewLightDark
@Composable
private fun LocationStatusCardImprecisePreview() {
    Stage {
        LocationStatusCard(
            state = LocationFixState.Ready(LocationFix(12.9716, 77.5946, accuracyMeters = 1_400f)),
            onReload = {}
        )
    }
}

@PreviewLightDark
@Composable
private fun LocationDialogPreview() {
    Stage {
        LocationDialog(onDismiss = {}, onSend = {})
    }
}

@PreviewLightDark
@Preview(widthDp = 393)
@Composable
private fun LocationDialogApproximatePreview() {
    Stage {
        LocationDialogContent(
            state = LocationFixState.Locating(previous = null),
            onReload = {},
            onSend = {},
            onDismiss = {},
            mapName = "OpenStreetMap",
            approximate = true
        )
    }
}

@PreviewLightDark
@Preview(widthDp = 393)
@Composable
private fun PreciseLocationWarningPreview() {
    Stage {
        PreciseLocationWarning(onTurnOn = {})
    }
}
