package io.demonad.monolith.shift

import com.noop.analytics.CircadianEngine
import org.junit.Assert.assertEquals
import org.junit.Test

class ShiftWorkTest {
    @Test fun signedShiftTakesTheShortWay() {
        assertEquals(-9.0, ShiftWork.signedShiftHours(23.0, 8.0), 0.0)    // nights: 9 h later -> delay
        assertEquals(9.0, ShiftWork.signedShiftHours(8.0, 23.0), 0.0)     // back to days: 9 h earlier
        assertEquals(2.0, ShiftWork.signedShiftHours(23.0, 21.0), 0.0)
        assertEquals(-1.5, ShiftWork.signedShiftHours(22.5, 0.0), 0.0)    // across midnight
        assertEquals(-12.0, ShiftWork.signedShiftHours(0.0, 12.0), 0.0)   // a tie is a delay
        assertEquals(0.0, ShiftWork.signedShiftHours(7.0, 7.0), 0.0)
    }

    @Test fun planIsUpstreamPlanShift() {
        val plan = ShiftWork.plan(23.0, 7.5, 8.0)
        val upstream = CircadianEngine.planShift(-9.0, 23.0, 6.5)
        assertEquals(upstream, plan)
        assertEquals(CircadianEngine.ShiftDirection.DELAY, plan.direction)
        assertEquals(8.0, plan.days.last().targetSleepHour, 1e-9)
    }

    @Test fun clockFormats() {
        assertEquals("07:30", ShiftWork.clock(7.5))
        assertEquals("00:00", ShiftWork.clock(24.0))
        assertEquals("23:30", ShiftWork.clock(-0.5))
    }
}
