package com.niko.ai

import com.niko.ai.offline.AppTarget
import com.niko.ai.offline.OfflineCommand
import com.niko.ai.offline.OfflineCommandParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineCommandParserTest {

    private val parser = OfflineCommandParser()

    @Test
    fun timeQuery() {
        assertTrue(parser.parse("Niko, saat kaç?") is OfflineCommand.TimeQuery)
    }

    @Test
    fun dateQuery() {
        assertTrue(parser.parse("Bugün günlerden ne?") is OfflineCommand.DateQuery)
    }

    @Test
    fun openCalculator() {
        val cmd = parser.parse("hesap makinesini aç")
        assertTrue(cmd is OfflineCommand.OpenExternalApp)
        assertEquals(AppTarget.CALCULATOR, (cmd as OfflineCommand.OpenExternalApp).target)
    }

    @Test
    fun createReminder() {
        assertTrue(parser.parse("bana yarın saat 9'da toplantıyı hatırlat") is OfflineCommand.CreateReminder)
    }

    @Test
    fun showProjectsEvenWithRememberWord() {
        // "kaydettiğim" contains "kaydet" but the project rule must win.
        assertTrue(parser.parse("kaydettiğim projeleri göster") is OfflineCommand.ShowProjects)
    }

    @Test
    fun rememberPreviousProjectIsProjectLookup() {
        assertTrue(parser.parse("Önceki projemi hatırla") is OfflineCommand.ShowProjects)
    }

    @Test
    fun goOffline() {
        assertTrue(parser.parse("interneti kapat") is OfflineCommand.GoOffline)
    }

    @Test
    fun flashlightOn() {
        val cmd = parser.parse("feneri aç")
        assertTrue(cmd is OfflineCommand.Flashlight)
        assertTrue((cmd as OfflineCommand.Flashlight).on)
    }

    @Test
    fun arithmeticIsCalculate() {
        assertTrue(parser.parse("12 * 7") is OfflineCommand.Calculate)
    }

    @Test
    fun smallTalkGoesToAi() {
        assertNull(parser.parse("merhaba, bugün nasılsın?"))
    }
}
