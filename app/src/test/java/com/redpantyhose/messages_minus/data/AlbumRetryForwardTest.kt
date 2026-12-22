package com.redpantyhose.messages_minus.data

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Retrying or forwarding one picture of a multi-picture message has to act on
 * the whole message, not on the row that happened to be tapped (#364).
 *
 * The rows exist one per picture, sharing the provider id of the single MMS they
 * were sent as. Re-sending only the tapped row would deliver one picture of
 * three, and forwarding only it would leave the rest behind. Pinned at the
 * source level because the behaviour sits in `MainActivity`, which needs a live
 * Activity and ContentResolver to run.
 */
class AlbumRetryForwardTest {

    private val activity: String by lazy {
        locate("app/src/main/java/com/redpantyhose/messages_minus/MainActivity.kt")
    }
    private val chat: String by lazy {
        locate("app/src/main/java/com/redpantyhose/messages_minus/ui/ChatScreen.kt")
    }
    private val repo: String by lazy {
        locate("app/src/main/java/com/redpantyhose/messages_minus/data/Repository.kt")
    }

    @Test
    fun retryingAPictureResendsEveryPictureOfItsMessage() {
        val retry = section(locate("app/src/main/java/com/redpantyhose/messages_minus/sms/MessageResend.kt"), "suspend fun handOff(")
        assertTrue(
            "retry must resolve the album from the provider id",
            retry.contains("repo.messagesOfSameMms(message)"),
        )
        assertTrue(
            "every row must be linked to the resend",
            retry.contains("rows.map { it.id }"),
        )
        assertTrue(
            "every picture must travel in the one PDU",
            retry.contains("attachments.map { Uri.parse(it.mediaUri) }"),
        )
    }

    @Test
    fun aRefusedAlbumHandoffFailsEveryRow() {
        // A refusal happens before the provider links the rows, so the sys_id
        // cascade cannot reach the siblings; the hand-off itself has to mark
        // the whole album or the pictures sit at "sending" forever.
        val handOff = section(activity, "private suspend fun handOff(")
        assertTrue(
            "every handed-off row must be marked failed",
            handOff.contains("rowIds.forEach { repo.markMessageStatusSuspend(it, \"failed\") }"),
        )
        val unit = section(activity, "private suspend fun forwardOne(")
        assertTrue(
            "the forwarded album hands off all of its rows",
            unit.contains("handOff(stored.map { it.id }"),
        )
        assertTrue(
            "the album's caption travels as written (#36: no Hide links)",
            unit.contains("val caption = rows.firstOrNull { it.body.isNotBlank() }?.body ?: plan.caption"),
        )
    }

    @Test
    fun anAlbumReadsBackInTheOrderItWasStored() {
        val album = section(repo, "fun messagesOfSameMms(")
        assertTrue(
            "the album rows must be returned oldest first",
            section(repo, "private fun readMessages(").contains("ORDER BY id ASC"),
        )
        assertTrue(
            "an SMS can carry the same number, so the transport decides too",
            album.contains("sys_id=? AND transport=?"),
        )
    }

    /** From [anchor] to the next top-level `    }`, enough for an assertion. */
    private fun section(source: String, anchor: String): String {
        val start = source.indexOf(anchor)
        check(start >= 0) { "could not find $anchor" }
        val end = source.indexOf("\n    }\n", start)
        return source.substring(start, if (end < 0) source.length else end)
    }

    private fun locate(relative: String): String {
        var dir: File? = File(System.getProperty("user.dir")).absoluteFile
        while (dir != null) {
            val candidate = File(dir, relative)
            if (candidate.isFile) return candidate.readText()
            dir = dir.parentFile
        }
        error("could not locate $relative")
    }
}
