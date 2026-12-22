package com.redpantyhose.messages_minus.mms.pdu

/**
 * The IANA MIBenum values MMS uses for `Encoded-string-value`, and the MIME
 * charset names they map to. The one table for the whole app. It is sparse: only
 * the encodings handsets and carriers declare are listed, and anything else falls
 * back to UTF-8 on decode rather than failing the whole PDU.
 */
object CharacterSets {
    const val ANY_CHARSET = 0x00
    const val US_ASCII = 0x03
    const val ISO_8859_1 = 0x04
    const val ISO_8859_2 = 0x05
    const val ISO_8859_3 = 0x06
    const val ISO_8859_4 = 0x07
    const val ISO_8859_5 = 0x08
    const val ISO_8859_6 = 0x09
    const val ISO_8859_7 = 0x0A
    const val ISO_8859_8 = 0x0B
    const val ISO_8859_9 = 0x0C
    const val SHIFT_JIS = 0x11
    const val EUC_JP = 0x12
    const val ISO_2022_KR = 0x25
    const val EUC_KR = 0x26
    const val ISO_2022_JP = 0x27
    const val ISO_2022_JP_2 = 0x28
    const val UTF_8 = 0x6A
    const val GBK = 0x71
    const val GB18030 = 0x72
    const val GB2312 = 0x07E9
    const val BIG5 = 0x07EA
    const val BIG5_HKSCS = 0x0835
    const val UCS2 = 0x03E8
    const val UTF_16BE = 0x03F5
    const val UTF_16LE = 0x03F6
    const val UTF_16 = 0x03F7

    const val DEFAULT_CHARSET = UTF_8

    const val NAME_ANY = "*"
    const val NAME_US_ASCII = "us-ascii"
    const val NAME_ISO_8859_1 = "iso-8859-1"
    const val NAME_ISO_8859_2 = "iso-8859-2"
    const val NAME_ISO_8859_3 = "iso-8859-3"
    const val NAME_ISO_8859_4 = "iso-8859-4"
    const val NAME_ISO_8859_5 = "iso-8859-5"
    const val NAME_ISO_8859_6 = "iso-8859-6"
    const val NAME_ISO_8859_7 = "iso-8859-7"
    const val NAME_ISO_8859_8 = "iso-8859-8"
    const val NAME_ISO_8859_9 = "iso-8859-9"
    const val NAME_SHIFT_JIS = "shift_JIS"
    const val NAME_UTF_8 = "utf-8"
    const val NAME_BIG5 = "big5"
    const val NAME_UCS2 = "iso-10646-ucs-2"
    const val NAME_UTF_16 = "utf-16"

    const val DEFAULT_CHARSET_NAME = NAME_UTF_8

    private val MIBENUM_TO_NAME = mapOf(
        ANY_CHARSET to NAME_ANY,
        US_ASCII to NAME_US_ASCII,
        ISO_8859_1 to NAME_ISO_8859_1,
        ISO_8859_2 to NAME_ISO_8859_2,
        ISO_8859_3 to NAME_ISO_8859_3,
        ISO_8859_4 to NAME_ISO_8859_4,
        ISO_8859_5 to NAME_ISO_8859_5,
        ISO_8859_6 to NAME_ISO_8859_6,
        ISO_8859_7 to NAME_ISO_8859_7,
        ISO_8859_8 to NAME_ISO_8859_8,
        ISO_8859_9 to NAME_ISO_8859_9,
        SHIFT_JIS to NAME_SHIFT_JIS,
        EUC_JP to "euc-jp",
        ISO_2022_KR to "iso-2022-kr",
        EUC_KR to "euc-kr",
        ISO_2022_JP to "iso-2022-jp",
        ISO_2022_JP_2 to "iso-2022-jp-2",
        UTF_8 to NAME_UTF_8,
        GBK to "gbk",
        GB18030 to "gb18030",
        GB2312 to "gb2312",
        BIG5 to NAME_BIG5,
        BIG5_HKSCS to "big5-hkscs",
        UCS2 to NAME_UCS2,
        UTF_16BE to "utf-16be",
        UTF_16LE to "utf-16le",
        UTF_16 to NAME_UTF_16,
    )

    private val NAME_TO_MIBENUM = MIBENUM_TO_NAME.entries.associate { (k, v) -> v.lowercase() to k }

    fun mimeName(mibEnum: Int): String =
        MIBENUM_TO_NAME[mibEnum] ?: DEFAULT_CHARSET_NAME

    fun mibEnum(mimeName: String): Int =
        NAME_TO_MIBENUM[mimeName.trim().lowercase()] ?: DEFAULT_CHARSET

    /** Two octets per character, so its text can hold 0x00 octets. */
    fun isWide(mibEnum: Int): Boolean = mibEnum in listOf(UCS2, UTF_16BE, UTF_16LE, UTF_16)

    /**
     * Resolves the Charset for a MIBenum, falling back to UTF-8 for a value this
     * table does not carry. A carrier declaring a charset we lack must not stop
     * the message from being read.
     */
    fun charsetFor(mibEnum: Int): java.nio.charset.Charset =
        runCatching { java.nio.charset.Charset.forName(mimeName(mibEnum)) }
            .getOrDefault(java.nio.charset.StandardCharsets.UTF_8)

    /**
     * A text part as readable text. Undeclared text, and text declared as ASCII,
     * is usually UTF-8; bytes that are not valid UTF-8 are read as Latin-1, which
     * loses nothing.
     */
    fun decodeText(bytes: ByteArray, mibEnum: Int?): String {
        val charset = textCharset(mibEnum)
        if (charset != Charsets.UTF_8) return String(bytes, charset)
        return runCatching { bytes.decodeToString(throwOnInvalidSequence = true) }
            .getOrElse { String(bytes, Charsets.ISO_8859_1) }
    }

    /** The reverse of [decodeText]. */
    fun encodeText(text: String, mibEnum: Int?): ByteArray = text.toByteArray(textCharset(mibEnum))

    private fun textCharset(mibEnum: Int?): java.nio.charset.Charset =
        if (mibEnum == null || mibEnum == ANY_CHARSET || mibEnum == US_ASCII) Charsets.UTF_8
        else charsetFor(mibEnum)
}
