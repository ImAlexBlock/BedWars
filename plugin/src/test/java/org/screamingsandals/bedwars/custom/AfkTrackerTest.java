package org.screamingsandals.bedwars.custom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AfkTrackerTest {

    @Test
    void warnsAfterOneMinuteIdle() {
        AfkTracker tracker = new AfkTracker(1_000L);
        assertEquals(AfkTracker.Action.NONE, tracker.poll(1_000L + 59_999L));
        assertFalse(tracker.isWarningActive());
        assertEquals(AfkTracker.Action.WARN, tracker.poll(1_000L + 60_000L));
        assertTrue(tracker.isWarningActive());
    }

    @Test
    void kicksFiveSecondsAfterWarning() {
        AfkTracker tracker = new AfkTracker(0L);
        assertEquals(AfkTracker.Action.WARN, tracker.poll(60_000L));
        assertEquals(AfkTracker.Action.NONE, tracker.poll(64_999L));
        assertEquals(AfkTracker.Action.KICK, tracker.poll(65_000L));
    }

    @Test
    void activityDuringWarningCancelsKickAndRestartsTimer() {
        AfkTracker tracker = new AfkTracker(0L);
        assertEquals(AfkTracker.Action.WARN, tracker.poll(60_000L));
        assertTrue(tracker.isWarningActive());
        tracker.activity(62_000L);
        assertFalse(tracker.isWarningActive());
        assertEquals(AfkTracker.Action.NONE, tracker.poll(65_000L));
        assertEquals(AfkTracker.Action.NONE, tracker.poll(121_999L));
        assertEquals(AfkTracker.Action.WARN, tracker.poll(122_000L));
    }

    @Test
    void activityBeforeTimeoutDelaysWarning() {
        AfkTracker tracker = new AfkTracker(0L);
        tracker.activity(30_000L);
        assertEquals(AfkTracker.Action.NONE, tracker.poll(89_999L));
        assertEquals(AfkTracker.Action.WARN, tracker.poll(90_000L));
    }

    @Test
    void exemptionNeverWarnsOrKicksAndResetsIdleTimer() {
        AfkTracker tracker = new AfkTracker(0L);
        assertEquals(AfkTracker.Action.NONE, tracker.poll(60_000L, true));
        assertEquals(AfkTracker.Action.NONE, tracker.poll(125_000L, true));
        assertFalse(tracker.isWarningActive());
        assertEquals(AfkTracker.Action.NONE, tracker.poll(184_999L, false));
        assertEquals(AfkTracker.Action.WARN, tracker.poll(185_000L, false));
    }

    @Test
    void exemptionCancelsActiveWarning() {
        AfkTracker tracker = new AfkTracker(0L);
        assertEquals(AfkTracker.Action.WARN, tracker.poll(60_000L));
        assertTrue(tracker.isWarningActive());
        assertEquals(AfkTracker.Action.NONE, tracker.poll(62_000L, true));
        assertFalse(tracker.isWarningActive());
        assertEquals(AfkTracker.Action.NONE, tracker.poll(80_000L, false));
        assertEquals(AfkTracker.Action.WARN, tracker.poll(122_000L, false));
    }
}
