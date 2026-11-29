package com.grupo.trilhos

import com.grupo.trilhos.util.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Testes do cálculo de pace e da formatação (Lab 10). Correm no PC, sem emulador. */
class FormattersTest {

    @Test
    fun paceOf10kmIn45m50s() {
        val pace = Formatters.paceSecondsPerKm(10_000.0, 45 * 60 + 50)
        assertEquals(275, pace)
        assertEquals("4:35 /km", Formatters.pace(pace!!))
    }

    @Test
    fun paceNeedsDistanceAndTime() {
        assertNull(Formatters.paceSecondsPerKm(null, 600))
        assertNull(Formatters.paceSecondsPerKm(5000.0, null))
        assertNull(Formatters.paceSecondsPerKm(0.0, 600))
    }

    @Test
    fun durationFormatting() {
        assertEquals("45:50", Formatters.duration(2750))
        assertEquals("2:45:30", Formatters.duration(9930))
    }
}
