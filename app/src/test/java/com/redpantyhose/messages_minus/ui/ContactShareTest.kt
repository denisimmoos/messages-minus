package com.redpantyhose.messages_minus.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A contact leaves as a vCard card, attached to an MMS.
 *
 * It used to leave as the card's text pasted into the message body, which the
 * receiving phone showed as a wall of `BEGIN:VCARD` properties: a text message,
 * not a contact. The card is now a file the send path reads, so its shape and
 * the name/number the bubble reads back out of it both matter.
 */
class ContactShareTest {

    @Test
    fun theCardIsVCard30() {
        val card = ContactShare.vCard("Dad", "+1555771010")
        assertTrue(card.startsWith("BEGIN:VCARD"))
        assertTrue(card.contains("VERSION:3.0"))
        assertTrue(card.contains("FN:Dad"))
        assertTrue(card.contains("TEL;TYPE=CELL:+1555771010"))
        assertTrue(card.endsWith("END:VCARD"))
    }

    @Test
    fun anUnnamedContactFallsBackToTheNumber() {
        val card = ContactShare.vCard("   ", "+1555771010")
        assertTrue(card.contains("FN:+1555771010"))
    }

    @Test
    fun numbersThatCannotBeSentAreRefused() {
        assertTrue(ContactShare.isSendable("+1555771010"))
        assertTrue(ContactShare.isSendable("555 7710"))
        assertFalse("fewer than seven digits", ContactShare.isSendable("12345"))
        assertFalse(ContactShare.isSendable(""))
        assertFalse(ContactShare.isSendable("12"))
        assertFalse("a line break would split the property", ContactShare.isSendable("555\n7710"))
    }

    @Test
    fun theCardHasNoStrayBlankLine() {
        // A blank line before END:VCARD makes some importers drop the phone row.
        val card = ContactShare.vCard("Dad", "+1555771010")
        assertEquals(0, Regex("\n\n").findAll(card).count())
    }

    @Test
    fun aLineBreakInTheNameCannotBreakTheCard() {
        // A newline inside a property ends it, so a two-line name would leave a
        // malformed card behind.
        val card = ContactShare.vCard("Alex\nRivera", "+15553334444")
        assertEquals(6, card.trimEnd().lines().size)
        assertTrue(card.contains("FN:Alex Rivera"))
    }

    @Test
    fun aSemicolonInTheNameCannotSplitTheProperty() {
        val card = ContactShare.vCard("Rivera; Alex", "+15553334444")
        assertTrue(card.contains("FN:Rivera  Alex"))
    }

    @Test
    fun theCardIsDeclaredAsAVCardOnTheWire() {
        assertEquals("text/x-vcard", ContactShare.MIME)
        assertEquals("contact.vcf", ContactShare.FILE_NAME)
    }

    @Test
    fun theCardReadsBackAsTheNameAndNumber() {
        val parsed = ContactShare.parse(ContactShare.vCard("Dad", "+1555771010"))
        assertEquals("Dad" to "+1555771010", parsed)
    }

    @Test
    fun aCardWithNoNumberReadsBackAsNothing() {
        assertNull(ContactShare.parse("BEGIN:VCARD\nVERSION:3.0\nFN:Dad\nEND:VCARD"))
        assertNull(ContactShare.parse(""))
    }

    @Test
    fun aNamelessCardIsNamedByItsNumber() {
        val card = "BEGIN:VCARD\nVERSION:3.0\nTEL;TYPE=CELL:+1555771010\nEND:VCARD"
        assertEquals("+1555771010" to "+1555771010", ContactShare.parse(card))
    }

    @Test
    fun withoutMmsAContactGoesAsTwoLinesOfText() {
        assertEquals("Anna Muster\n+41 79 123 45 67", ContactShare.asText(" Anna Muster ", "+41 79 123 45 67\n"))
        assertEquals("+41791234567", ContactShare.asText("", "+41791234567"))
        assertEquals("+41791234567", ContactShare.asText("+41791234567", "+41791234567"))
        assertEquals("A B\n123456", ContactShare.asText("A\nB", "123456"))
    }

    private fun card(vararg lines: String) =
        (listOf("BEGIN:VCARD") + lines + "END:VCARD").joinToString("\r\n")

    @Test
    fun parametersAndGroupPrefixesDoNotHideTheProperty() {
        assertEquals(
            "Anna Müller" to "+41791234567",
            ContactShare.parse(card("item1.FN;LANGUAGE=de:Anna Müller", "item2.TEL;TYPE=\"cell:x\":+41791234567"))
        )
    }

    @Test
    fun quotedPrintableIsDecodedAcrossSoftBreaks() {
        assertEquals(
            "Anna Müller" to "0791234567",
            ContactShare.parse(card("FN;CHARSET=UTF-8;ENCODING=QUOTED-PRINTABLE:Anna M=C3=", "=BCller", "TEL;CELL:0791234567"))
        )
        assertEquals(
            "José" to "0791234567",
            ContactShare.parse(card("FN;QUOTED-PRINTABLE;CHARSET=ISO-8859-1:Jos=E9", "TEL:0791234567"))
        )
    }

    @Test
    fun aDeclaredCharsetAppliesToRawBytes() {
        val bytes = card("FN;CHARSET=ISO-8859-1:José", "TEL:0791234567").toByteArray(Charsets.ISO_8859_1)
        assertEquals("José" to "0791234567", ContactShare.parse(bytes))
        val unknown = card("FN;CHARSET=no-such-set:José", "TEL:0791234567")
        assertEquals("José" to "0791234567", ContactShare.parse(unknown))
    }

    @Test
    fun foldedLinesAreJoined() {
        assertEquals(
            "Anna Müller" to "+41791234567",
            ContactShare.parse(card("FN:Anna Mül", " ler", "TEL:+4179", "\t1234567"))
        )
    }

    @Test
    fun aPictureEndingInEqualsDoesNotSwallowTheNextLine() {
        assertEquals(
            "Dad" to "+1555771010",
            ContactShare.parse(card("FN:Dad", "PHOTO;ENCODING=b;TYPE=JPEG:AAA=", "TEL:+1555771010"))
        )
    }

    @Test
    fun theStructuredNameStandsInForAMissingFormattedOne() {
        assertEquals("Anna Müller" to "123456", ContactShare.parse(card("N:Müller;Anna;;;", "TEL:123456")))
        assertEquals("Dad" to "123456", ContactShare.parse(card("N:Dad;;;;", "FN:", "TEL:123456")))
        assertEquals("A;B C" to "123456", ContactShare.parse(card("N:C;A\\;B;;;", "TEL:123456")))
    }

    @Test
    fun aTelUriIsReadAsItsNumber() {
        assertEquals(
            "Smith, Jo" to "+1-555-0100",
            ContactShare.parse(card("FN:Smith\\, Jo", "TEL;VALUE=uri:tel:+1-555-0100;ext=5"))
        )
    }
}
