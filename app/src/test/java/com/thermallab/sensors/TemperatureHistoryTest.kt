package com.thermallab.sensors

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TemperatureHistoryTest {
    @Test
    fun rereadingAnUnchangedValueDoesNotRefreshIt() {
        val history = TemperatureHistory()
        history.observe(312, time(0))
        assertEquals(Validity.UNVERIFIED, history.reading("312", "source", time(0), time(0)).validity)

        history.observe(312, time(119))
        val stale = history.reading("312", "source", time(119), time(120))
        assertEquals(Validity.STALE, stale.validity)
        assertEquals(31.2, stale.value!!, 0.00001)
        assertEquals("312", stale.raw)
        assertEquals(time(119), stale.observedAt)
        assertNull(stale.lastChangedAt)
    }

    @Test
    fun changeRestoresFreshnessAndUsesMonotonicTime() {
        val history = TemperatureHistory()
        history.observe(312, time(0))
        val changedAt = time(130).copy(wallTimeMillis = -10_000)
        history.observe(313, changedAt)
        val reading = history.reading("313", "source", changedAt, time(140))
        assertEquals(Validity.AVAILABLE, reading.validity)
        assertEquals(changedAt, reading.lastChangedAt)
        assertEquals(Validity.STALE, history.reading("313", "source", changedAt, time(250)).validity)
    }

    @Test
    fun missingObservationResetsFreshnessAndKeepsInvalidRawValue() {
        val history = TemperatureHistory()
        history.observe(312, time(0))
        history.observe(313, time(1))
        history.observe(null, time(2))
        val missing = history.reading("error", "source", time(2), time(2))
        assertEquals(Validity.UNAVAILABLE, missing.validity)
        assertEquals("error", missing.raw)
        assertNull(missing.value)

        history.observe(314, time(3))
        assertEquals(Validity.UNVERIFIED, history.reading("314", "source", time(3), time(3)).validity)
    }

    @Test
    fun decodesSignedTenthsAndRejectsImplausibleValues() {
        assertEquals(-2.5, batteryCelsius(-25)!!, 0.00001)
        assertEquals(0.0, batteryCelsius(0)!!, 0.00001)
        assertNull(batteryCelsius(31_200))
    }

    private fun time(seconds: Long) = ObservationTime(seconds * 1_000, seconds * 1_000_000_000L)
}
