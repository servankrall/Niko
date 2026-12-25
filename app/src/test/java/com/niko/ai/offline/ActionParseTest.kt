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
}
