package app.simplesnakes.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsTest {

    private val id = "1AbCdEfGhIjKlMnOpQrStUvWxYz0123456789-_abcde"

    @Test
    fun noSheetGivesTheDefaults() {
        val report = SheetSettings.parse(null)
        assertEquals(Settings(Opponent.Tablet, Pace.Normal, Accent.Rose, true), report.settings)
        assertFalse(report.recognised)
        assertTrue(report.lines.none { it.fromSheet })
        assertEquals(SettingKey.entries, report.lines.map { it.key })
    }

    @Test
    fun readsEverySetting() {
        val csv = """
            "setting","value"
            "opponent","person"
            "pace","slow"
            "colour","plum"
            "sounds","no"
        """.trimIndent()
        val report = SheetSettings.parse(csv)
        assertEquals(Settings(Opponent.Person, Pace.Slow, Accent.Plum, false), report.settings)
        assertTrue(report.recognised)
        assertTrue(report.lines.all { it.fromSheet && it.rejected == null })
    }

    @Test
    fun parsingIsForgiving() {
        val csv = "Setting,Value\r\n  Opponent , PERSON \r\nPACE,Slow\r\ncolor,LAVENDER\r\nSounds,Off\r\nsomething_else,42\r\n,\r\n"
        assertEquals(Settings(Opponent.Person, Pace.Slow, Accent.Lavender, false), SheetSettings.parse(csv).settings)
        for ((word, expected) in listOf("TRUE" to true, "false" to false, "On" to true, "0" to false, "1" to true, "yes" to true, "No" to false)) {
            assertEquals(word, expected, SheetSettings.parse("setting,value\nsounds,$word\n").settings.sounds)
        }
    }

    @Test
    fun anInvalidValueFallsBackAndIsReported() {
        val report = SheetSettings.parse("setting,value\nopponent,computer\npace,slow\ncolour,\n")
        assertEquals(Settings(pace = Pace.Slow), report.settings)
        assertEquals(
            SettingLine(SettingKey.Opponent, "tablet", fromSheet = false, rejected = "computer"),
            report.lines.first { it.key == SettingKey.Opponent },
        )
        assertEquals("", report.lines.first { it.key == SettingKey.Colour }.rejected)
        assertTrue(report.lines.first { it.key == SettingKey.Pace }.fromSheet)
        assertNull(report.lines.first { it.key == SettingKey.Sounds }.rejected)
    }

    @Test
    fun aTabWithNoSettingsIsNotRecognised() {
        assertFalse(SheetSettings.parse("Type,Label,Link\nApp,,WhatsApp\n").recognised)
    }

    @Test
    fun findsTheSheetIdInAnyLink() {
        val expected = "https://docs.google.com/spreadsheets/d/$id/gviz/tq?tqx=out:csv&sheet=Snakes&headers=1"
        for (link in listOf(
            "https://docs.google.com/spreadsheets/d/$id/edit?usp=sharing",
            "https://docs.google.com/spreadsheets/d/$id/edit#gid=123",
            "docs.google.com/spreadsheets/d/$id",
            "https://docs.google.com/spreadsheets/u/0/d/$id/htmlview",
            "  https://docs.google.com/spreadsheets/d/$id/gviz/tq?tqx=out:csv&sheet=Snakes ",
            id,
        )) assertEquals(link, expected, SheetSettings.fetchUrl(link))
    }

    @Test
    fun rejectsWhatIsNotASheetLink() {
        for (link in listOf("", "hello", "https://example.com/sheet", "https://docs.google.com/spreadsheets/d/e/2PACX-1vQ/pubhtml")) {
            assertNull(link, SheetSettings.fetchUrl(link))
        }
    }

    @Test
    fun csvHandlesQuotes() {
        assertEquals(
            listOf(listOf("a", "b,c", "d\"e"), listOf("f", "")),
            SheetSettings.parseCsv(Char(0xFEFF) + "a,\"b,c\",\"d\"\"e\"\nf,"),
        )
    }
}
