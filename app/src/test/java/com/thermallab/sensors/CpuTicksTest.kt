package com.thermallab.sensors

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CpuTicksTest {
    @Test
    fun treatsIoWaitAsIdleAndAvoidsDoubleCountingGuestTicks() {
        val start = CpuTicks.parse("cpu  10 5 4 80 5 0 0 0 3 1")!!
        val end = CpuTicks.parse("cpu  30 5 4 105 10 0 0 0 13 1")!!
        assertEquals(40.0, start.utilizationTo(end)!!, 0.00001)
    }

    @Test
    fun rejectsMissingProgressOrDecreasingCounters() {
        val start = CpuTicks.parse("cpu 10 5 4 80 5 0 0 0")!!
        val reset = CpuTicks.parse("cpu 9 5 4 105 10 0 0 0")!!
        assertNull(start.utilizationTo(start))
        assertNull(start.utilizationTo(reset))
    }

    @Test
    fun rejectsMalformedOrNonAggregateRows() {
        assertNull(CpuTicks.parse("cpu0 10 5 4 80 5 0 0 0"))
        assertNull(CpuTicks.parse("cpu 10 5 4"))
        assertNull(CpuTicks.parse("cpu 10 5 4 -80 5 0 0 0"))
    }
}
