package dev.redfox.alarmzy.domain

import dev.redfox.alarmzy.domain.model.AccentColor
import dev.redfox.alarmzy.domain.model.DarkVariant
import org.junit.Assert.assertEquals
import org.junit.Test

/** Theme choices saved by Alarmzy 2.x must survive the update to the Bedrock app. */
class SavedThemeTest {

    @Test
    fun `accents saved by 2_x map to the nearest accent`() {
        assertEquals(AccentColor.RED, AccentColor.fromName("CRIMSON"))
        assertEquals(AccentColor.TIDE, AccentColor.fromName("ELECTRIC"))
        assertEquals(AccentColor.SAND, AccentColor.fromName("SOLAR"))
        assertEquals(AccentColor.MOSS, AccentColor.fromName("EMERALD"))
        assertEquals(AccentColor.DEFAULT, AccentColor.fromName("LUMINOUS"))
    }

    @Test
    fun `AMOLED black saved by 2_x stays pitch black`() {
        assertEquals(DarkVariant.PITCH, DarkVariant.fromName("DARKEST"))
        assertEquals(DarkVariant.DEFAULT, DarkVariant.fromName("DARK"))
    }

    @Test
    fun `current names round-trip and unknown ones fall back`() {
        AccentColor.entries.forEach { assertEquals(it, AccentColor.fromName(it.name)) }
        DarkVariant.entries.forEach { assertEquals(it, DarkVariant.fromName(it.name)) }
        assertEquals(AccentColor.DEFAULT, AccentColor.fromName(null))
        assertEquals(DarkVariant.DEFAULT, DarkVariant.fromName("nope"))
    }
}
