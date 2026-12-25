package com.niko.ai.offline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ActionParseTest {

    @Test fun durations() {
        assertEquals(600, ActionParse.durationToSeconds("10 dakika"))
        assertEquals(7200, ActionParse.durationToSeconds("2 saat"))
        assertEquals(5400, ActionParse.durationToSeconds("1 saat 30 dakika"))
        assertEquals(90, ActionParse.durationToSeconds("90 saniye"))
        assertNull(ActionParse.durationToSeconds("biraz sonra"))
    }

    @Test fun phoneNumbers() {
        assertEquals("05551234567", ActionParse.phoneNumberIn("05551234567 ara"))
        assertEquals("+905551234567", ActionParse.phoneNumberIn("+90 555 123 45 67 numarasını ara"))
        assertNull(ActionParse.phoneNumberIn("150 lira 3 kişi böl"))
        assertNull(ActionParse.phoneNumberIn("2024 roma rakamı"))
    }

    @Test fun bodyAfterColon() {
        assertEquals("geliyorum", ActionParse.bodyAfterColon("Ali'ye mesaj at: geliyorum"))
        assertNull(ActionParse.bodyAfterColon("mesaj at"))
    }

    @Test fun stripAccusative() {
        assertEquals("ali", ActionParse.stripAccusative("ali'yi"))
        assertEquals("annem", ActionParse.stripAccusative("annemi"))
    }

    @Test fun stripGenitive() {
        assertEquals("Ahmet", ActionParse.stripGenitive("Ahmet'in"))
        assertEquals("annem", ActionParse.stripGenitive("annemin"))
        assertEquals("Ayşe", ActionParse.stripGenitive("Ayşe'nin"))
        // A name without a genitive suffix is returned unchanged.
        assertEquals("Mehmet", ActionParse.stripGenitive("Mehmet"))
    }

    @Test fun contactNameFrom() {
        assertEquals("Ahmet", ActionParse.contactNameFrom("kişi ekle: Ahmet 0555 123 45 67"))
        assertEquals("Ayşe Yılmaz", ActionParse.contactNameFrom("rehbere ekle Ayşe Yılmaz 05551234567"))
    }

    @Test fun stripDative() {
        assertEquals("Ahmet", ActionParse.stripDative("Ahmet'e"))
        assertEquals("Ali", ActionParse.stripDative("Ali'ye"))
        assertEquals("Ela", ActionParse.stripDative("Ela'ya"))
        // Bare names (incl. ones that end in a vowel) must be left untouched.
        assertEquals("Ela", ActionParse.stripDative("Ela"))
        assertEquals("Mehmet", ActionParse.stripDative("Mehmet"))
    }

    @Test fun toWhatsAppNumber() {
        // Local Turkish forms gain the +90 country code (wa.me rejects a leading 0).
        assertEquals("905551234567", ActionParse.toWhatsAppNumber("05551234567"))
        assertEquals("905551234567", ActionParse.toWhatsAppNumber("0555 123 45 67"))
        assertEquals("905551234567", ActionParse.toWhatsAppNumber("5551234567"))
        // Already international forms are kept (country code / 00 prefix / + sign).
        assertEquals("905551234567", ActionParse.toWhatsAppNumber("+90 555 123 45 67"))
        assertEquals("905551234567", ActionParse.toWhatsAppNumber("905551234567"))
        assertEquals("905551234567", ActionParse.toWhatsAppNumber("00905551234567"))
        // A non-Turkish international number is passed through unchanged.
        assertEquals("15551234567", ActionParse.toWhatsAppNumber("+1 555 123 4567"))
        // Too few digits → not a number.
        assertNull(ActionParse.toWhatsAppNumber("123"))
    }

    @Test fun messageBody() {
        assertEquals("selam", ActionParse.messageBody("Ahmet'e yaz: selam"))
        assertEquals("selam nasılsın", ActionParse.messageBody("Ahmet'e whatsapptan yaz selam nasılsın"))
        assertEquals("gelsene", ActionParse.messageBody("Ali'ye gönder gelsene"))
        // No colon and no body after the verb → null.
        assertNull(ActionParse.messageBody("Ahmet'e yaz"))
        assertNull(ActionParse.messageBody("Ahmet'e whatsapptan mesaj at"))
    }
}
