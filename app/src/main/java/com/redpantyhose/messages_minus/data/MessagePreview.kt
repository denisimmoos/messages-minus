package com.redpantyhose.messages_minus.data

/** The one line a message is shown as outside its chat: the inbox, Trash,
 *  Archive and Spam. A locked message never gives its content away there. */
object MessagePreview {

    const val LOCKED = "@Lock"

    fun of(body: String, mediaType: String, locked: Boolean): String = when {
        locked -> LOCKED
        body.isNotBlank() || mediaType == "text" -> body
        else -> MmsSupport.previewFor(mediaType)
    }

    /** [of] in SQL, for updating every chat at once. */
    val SQL: String = buildString {
        append("CASE WHEN locked=1 THEN '$LOCKED' WHEN trim(body)<>'' OR media_type='text' THEN body")
        for (kind in listOf("image", "video", "audio", MmsSupport.KIND_CONTACT)) {
            append(" WHEN media_type='$kind' THEN '${MmsSupport.previewFor(kind)}'")
        }
        append(" ELSE '${MmsSupport.previewFor("file")}' END")
    }
}
