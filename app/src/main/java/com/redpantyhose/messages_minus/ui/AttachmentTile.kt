package com.redpantyhose.messages_minus.ui

import com.redpantyhose.messages_minus.data.MmsSupport

/** What the composer draws for an attachment waiting to be sent. */
internal enum class AttachmentTile {
    PICTURE, VIDEO, AUDIO;

    companion object {
        fun of(mime: String?): AttachmentTile = when {
            mime == null -> PICTURE
            MmsSupport.isAudio(mime) -> AUDIO
            MmsSupport.mime(mime).startsWith("video/") -> VIDEO
            else -> PICTURE
        }
    }
}
