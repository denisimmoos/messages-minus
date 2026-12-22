package com.redpantyhose.messages_minus.mms.pdu

/**
 * Thrown when a PDU cannot be decoded. `PduParser` catches this and reports a
 * null PDU rather than letting it escape, because the input is whatever a
 * carrier pushed at us.
 */
class MalformedPduException(message: String) : RuntimeException(message)

/**
 * WSP (WAP-230) primitive encoding, the layer MMS PDUs are built on.
 *
 * A writer never back-patches in place: a length-prefixed value is built in a
 * nested writer so the prefix width can be chosen after the length is known.
 * That costs one extra copy of a bounded value and removes the class of bug
 * where a placeholder prefix turns out to be the wrong width.
 */
class WspWriter {
    private val out = java.io.ByteArrayOutputStream(256)

    val size: Int get() = out.size()

    fun appendOctet(value: Int) {
        out.write(value and 0xFF)
    }

    /** 7-bit value carried in the low bits of one byte, high bit set. */
    fun appendShortInteger(value: Int) {
        if (value < 0 || value > 0x7F) {
            throw IllegalArgumentException("short-integer out of range: $value")
        }
        out.write((value or 0x80) and 0xFF)
    }

    /** Integer-value: a short-integer when it fits, else a long-integer (UTF-16 is 1015). */
    fun appendIntegerValue(value: Int) =
        if (value <= 0x7F) appendShortInteger(value) else appendLongInteger(value.toLong())

    fun appendValueLength(value: Int) {
        if (value < 0) throw IllegalArgumentException("value-length out of range: $value")
        if (value < LENGTH_QUOTE) {
            out.write(value)
        } else {
            out.write(LENGTH_QUOTE)
            appendUintvar(value.toLong())
        }
    }

    fun appendUintvar(value: Long) {
        if (value < 0) throw IllegalArgumentException("uintvar out of range: $value")
        // WAP-230 §3.1: the first octet carries the most significant 7-bit
        // group, so a receiver can size the value while it is still arriving.
        var octets = 1
        var probe = value ushr 7
        while (probe > 0L) {
            probe = probe ushr 7
            octets++
        }
        for (shift in (octets - 1) downTo 0) {
            var byte = ((value ushr (shift * 7)) and 0x7F).toInt()
            if (shift > 0) byte = byte or 0x80
            out.write(byte)
        }
    }

    fun appendLongInteger(value: Long) {
        if (value < 0) throw IllegalArgumentException("long-integer out of range: $value")
        var octets = 1
        var probe = value
        while (probe > 0xFF) {
            probe = probe ushr 8
            octets++
        }
        if (octets > MAX_LONG_INTEGER_OCTETS) {
            throw IllegalArgumentException("long-integer needs $octets octets")
        }
        out.write(octets)
        for (shift in (octets - 1) downTo 0) {
            out.write(((value ushr (shift * 8)) and 0xFF).toInt())
        }
    }

    /** A 0x7F quote is required when the first byte would otherwise read as a token. */
    fun appendTextString(value: String) = appendTextStringBytes(value.toByteArray(Charsets.UTF_8))

    fun appendTextStringBytes(bytes: ByteArray) {
        if (bytes.isNotEmpty() && (bytes[0].toInt() and 0xFF) > 0x7F) out.write(TEXT_STRING_QUOTE)
        out.write(bytes, 0, bytes.size)
        out.write(0x00)
    }

    fun appendQuotedString(value: String) {
        out.write(QUOTED_STRING_START)
        out.write(value.toByteArray(Charsets.UTF_8))
        out.write(0x00)
    }

    fun appendEncodedStringValue(value: EncodedStringValue) {
        appendValueLength(value.encodedLength())
        appendIntegerValue(value.charsetMibEnum)
        appendTextStringBytes(value.textBytes)
    }

    fun appendConstrainedMedia(contentType: String) {
        val index = ContentTypes.indexOf(contentType)
        if (index == null) appendTextString(contentType) else appendShortInteger(index)
    }

    fun appendBytes(bytes: ByteArray) = out.write(bytes, 0, bytes.size)

    /** Builds `value-length(value())` in one step. */
    fun <T> appendValueLengthPrefixed(block: WspWriter.() -> T): T {
        val nested = WspWriter()
        val result = nested.block()
        val bytes = nested.toByteArray()
        appendValueLength(bytes.size)
        appendBytes(bytes)
        return result
    }

    fun toByteArray(): ByteArray = out.toByteArray()

    companion object {
        const val LENGTH_QUOTE = 0x1F
        const val MAX_SHORT_LENGTH = 30
        const val MAX_LONG_INTEGER_OCTETS = 8
        const val TEXT_STRING_QUOTE = 0x7F
        const val QUOTED_STRING_START = 0x22
    }
}

/**
 * Cursor over a PDU's bytes. Every read is bounds-checked and throws
 * [MalformedPduException] rather than reading past the end, and nothing is
 * allocated from a length that has not been checked against [remaining].
 */
class WspReader(private val data: ByteArray, start: Int = 0, private val end: Int = data.size) {
    var index: Int = start
        private set

    val remaining: Int get() = end - index
    val exhausted: Boolean get() = index >= end

    fun mark(): Int = index

    fun reset(to: Int) {
        index = to
    }

    fun seek(to: Int) {
        require(to in 0..end) { "seek out of range: $to" }
        index = to
    }

    fun peekOctet(): Int {
        if (exhausted) throw MalformedPduException("peek past end at $index")
        return data[index].toInt() and 0xFF
    }

    fun readOctet(): Int {
        if (exhausted) throw MalformedPduException("octet past end at $index")
        return data[index++].toInt() and 0xFF
    }

    /**
     * Tolerant of a missing high bit: some carriers emit short-integers without
     * it, and rejecting those would drop messages that other clients accept.
     */
    fun readShortInteger(): Int = readOctet() and 0x7F

    fun readShortLength(): Int {
        val value = readOctet()
        if (value > MAX_SHORT_LENGTH) throw MalformedPduException("short-length $value > $MAX_SHORT_LENGTH")
        return value
    }

    fun readValueLength(): Int {
        val first = readOctet()
        if (first < LENGTH_QUOTE) return first
        if (first != LENGTH_QUOTE) throw MalformedPduException("value-length quote $first invalid")
        val value = readUintvar()
        if (value > Int.MAX_VALUE) throw MalformedPduException("value-length $value out of range")
        return value.toInt()
    }

    fun readUintvar(): Long {
        var result = 0L
        var count = 0
        while (true) {
            if (count == 5) throw MalformedPduException("uintvar longer than 5 octets")
            val byte = readOctet()
            // WAP-230 §3.1: the most significant group arrives first.
            result = (result shl 7) or (byte and 0x7F).toLong()
            if ((byte and 0x80) == 0) return result
            count++
        }
    }

    fun readLongInteger(): Long {
        val octets = readShortLength()
        if (octets > MAX_LONG_INTEGER_OCTETS) throw MalformedPduException("long-integer $octets octets")
        var value = 0L
        repeat(octets) { value = (value shl 8) or readOctet().toLong() }
        return value
    }

    fun readIntegerValue(): Long =
        if (peekOctet() > 0x7F) readShortInteger().toLong() else readLongInteger()

    /**
     * A charset is an integer-value: one octet for the small codes, a
     * long-integer for UTF-16, UCS-2 and Big5. No charset needs more than two
     * octets, so a first octet of 1 or 2 is that length; anything else is a
     * short-integer, with or without its high bit.
     */
    fun readCharset(): Int =
        if (peekOctet() in 1..MAX_CHARSET_OCTETS) readLongInteger().toInt() else readShortInteger()

    fun readTextString(): String = String(readTextStringBytes(), Charsets.UTF_8)

    fun readQuotedString(): String = String(readWapStringBytes(QUOTED_STRING_START), Charsets.UTF_8)

    fun readTextStringBytes(): ByteArray = readWapStringBytes(TEXT_STRING_QUOTE)

    private fun readWapStringBytes(quote: Int): ByteArray {
        if (exhausted) throw MalformedPduException("string past end at $index")
        if ((data[index].toInt() and 0xFF) == quote) index++
        val start = index
        while (index < end) {
            if (data[index].toInt() == 0x00) {
                val slice = data.copyOfRange(start, index)
                index++
                return slice
            }
            index++
        }
        throw MalformedPduException("unterminated string from $start")
    }

    fun readEncodedStringValue(): EncodedStringValue {
        // Encoded-string-value = Value-length Char-set Text-string | Text-string
        // (OMA-MMS-ENC). A first octet below 0x20 is a length, anything else is
        // already the text — both forms are on the wire and the reference
        // accepts both, defaulting a bare one's charset. A leading 0x00 is the
        // empty value.
        val first = peekOctet()
        if (first == 0x00) {
            skip(1)
            return EncodedStringValue(CharacterSets.UTF_8, ByteArray(0))
        }
        if (first >= 0x20) {
            return EncodedStringValue(CharacterSets.UTF_8, readTextStringBytes())
        }
        val length = readValueLength()
        // Checked against the bytes that actually remain, before any index
        // arithmetic: a forged length near Int.MAX_VALUE would otherwise
        // overflow the stop index negative and slip past a bound check.
        if (length > remaining) {
            throw MalformedPduException("encoded-string-value length $length overruns $remaining")
        }
        val stop = index + length
        val charset = readCharset()
        if (index > stop) throw MalformedPduException("charset overruns encoded-string-value")
        // Every other octet of UTF-16 text can be 0x00, so its end is the
        // value-length and not the first zero.
        val textBytes =
            if (CharacterSets.isWide(charset)) wideText(data.copyOfRange(index, stop))
            else readTextStringBytes()
        index = stop
        return EncodedStringValue(charset, textBytes)
    }

    /**
     * Two-octet text without its quote and its terminator.
     *
     * Text whose first octet is above 0x7F is sent with a 0x7F quote in front, but
     * 0x7F is also the first octet of characters such as U+7F8E. A byte-order mark
     * behind it settles that. Otherwise the octet count does: text and quote make
     * an odd count, and so do text and a one-octet terminator.
     */
    private fun wideText(bytes: ByteArray): ByteArray {
        val quoted = bytes.size >= 3 && octetAt(bytes, 0) == TEXT_STRING_QUOTE &&
            octetAt(bytes, 1) > TEXT_STRING_QUOTE &&
            (startsWithByteOrderMark(bytes, 1) || (bytes.size - terminatorOf(bytes)) % 2 == 1)
        return withoutWideTerminator(if (quoted) bytes.copyOfRange(1, bytes.size) else bytes)
    }

    private fun octetAt(bytes: ByteArray, at: Int): Int = bytes[at].toInt() and 0xFF

    private fun startsWithByteOrderMark(bytes: ByteArray, at: Int): Boolean =
        octetAt(bytes, at) + octetAt(bytes, at + 1) == 0xFE + 0xFF &&
            octetAt(bytes, at) in 0xFE..0xFF

    /** How many of the last two octets are the zeros that end a text. */
    private fun terminatorOf(bytes: ByteArray): Int =
        bytes.takeLast(2).reversed().takeWhile { it.toInt() == 0 }.size

    private fun withoutWideTerminator(bytes: ByteArray): ByteArray {
        fun zeroAt(fromEnd: Int) = bytes.size >= fromEnd && bytes[bytes.size - fromEnd].toInt() == 0
        return when {
            bytes.size % 2 == 1 && zeroAt(1) -> bytes.copyOf(bytes.size - 1)
            bytes.size % 2 == 0 && zeroAt(1) && zeroAt(2) -> bytes.copyOf(bytes.size - 2)
            else -> bytes
        }
    }

    /**
     * An index past the end of the constrained-media table means the sender used
     * a code this version does not know; [ContentTypes.WILDCARD] is the
     * spec-defined fallback.
     */
    fun readConstrainedMedia(): String {
        val first = peekOctet()
        return if (first > TEXT_STRING_QUOTE) {
            ContentTypes.at(readShortInteger())
        } else {
            readTextString()
        }
    }

    fun readBytes(count: Int): ByteArray {
        if (count < 0 || count > remaining) throw MalformedPduException("read $count bytes, $remaining left")
        val slice = data.copyOfRange(index, index + count)
        index += count
        return slice
    }

    fun skip(count: Int) {
        if (count < 0 || count > remaining) throw MalformedPduException("skip $count bytes, $remaining left")
        index += count
    }

    /**
     * Skips one WSP value of unknown shape (WAP-230 §8.4.1.2): a leading octet
     * up to 0x1F is a length with that many octets behind it, one above 0x7F is
     * the whole value, and anything else begins a text-string. Returns -1 when
     * the data ends first, which is the caller's signal to abandon the
     * structure rather than guess at a length.
     */
    fun skipWapValue(): Int {
        if (exhausted) return -1
        return try {
            val first = peekOctet()
            when {
                first <= LENGTH_QUOTE -> skip(readValueLength())
                first > TEXT_STRING_QUOTE -> skip(1)
                else -> readTextStringBytes()
            }
            1
        } catch (_: MalformedPduException) {
            -1
        }
    }

    companion object {
        const val LENGTH_QUOTE = 0x1F
        const val MAX_SHORT_LENGTH = 30
        const val MAX_CHARSET_OCTETS = 2
        const val MAX_LONG_INTEGER_OCTETS = 8
        const val TEXT_STRING_QUOTE = 0x7F
        const val QUOTED_STRING_START = 0x22
    }
}
