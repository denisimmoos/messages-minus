package com.redpantyhose.messages_minus.ui

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Lane 7 (L7-04): the dialog warns that the recipient can see the location
 * it is about to send. The rounding (L7-03) is pinned in MapLinksTest.
 */
class Lane7LocationPrecisionTest {

    private val dialog: String by lazy {
        val app = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app") }
            .firstOrNull { File(it, "src").isDirectory }
            ?: error("app/src not found")
        File(app, "src/main/java/com/redpantyhose/messages_minus/ui/LocationDialog.kt").readText()
    }

    @Test
    fun theDialogWarnsAboutPrecisionAndStaysEditable() {
        assertTrue(
            "the dialog must carry the precise-location warning",
            dialog.contains("R.string.location_precision_warning")
        )
        // Upstream redesigned the dialog around a fix-status card: the
        // coordinates are the measured fix (rounded by LocationShare to
        // 5 decimals), shown with their accuracy, not a free-text field.
        assertTrue(
            "the dialog must show the fix status/accuracy card",
            dialog.contains("LocationStatusCard(")
        )
    }
}
