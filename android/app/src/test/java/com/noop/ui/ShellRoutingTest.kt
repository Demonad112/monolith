package com.noop.ui

import io.demonad.monolith.ui.MonolithTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The shell's root route and the Coach redirect, as the pure decisions `AppRoot` makes from them.
 * A toggled shell must root on its own Today, and a Coach screen must not stay open with Coach off.
 */
class ShellRoutingTest {

    @Test fun toggledShellRootsOnItsOwnToday() {
        assertEquals(MonolithTab.TODAY.route, shellStartRoute(monolith = true))
        assertEquals(Destination.Today.route, shellStartRoute(monolith = false))
    }

    @Test fun coachRoutesRedirectHomeWhenCoachIsOff() {
        for (monolith in listOf(true, false)) {
            for (route in listOf(MonolithTab.COACH.route, Destination.Coach.route)) {
                assertEquals(shellStartRoute(monolith), coachRedirect(coachEnabled = false, route = route, monolith = monolith))
                assertNull(coachRedirect(coachEnabled = true, route = route, monolith = monolith))
            }
        }
    }

    @Test fun otherRoutesAndCoachSettingsStay() {
        assertNull(coachRedirect(coachEnabled = false, route = Destination.CoachSettings.route, monolith = true))
        assertNull(coachRedirect(coachEnabled = false, route = MonolithTab.TODAY.route, monolith = true))
        assertNull(coachRedirect(coachEnabled = false, route = null, monolith = false))
    }
}
