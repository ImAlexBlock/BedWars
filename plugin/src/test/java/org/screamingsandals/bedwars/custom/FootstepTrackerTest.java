package org.screamingsandals.bedwars.custom;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FootstepTrackerTest {

    @Test
    void firstSampleOnlySetsBaseline() {
        FootstepTracker tracker = new FootstepTracker();
        UUID player = UUID.randomUUID();
        assertNull(tracker.advance(player, "world", 0.0, 64.0, 0.0));
        assertNull(tracker.advance(player, "world", 0.59, 64.0, 0.0));
    }

    @Test
    void subStrideSamplesKeepBaselineUntilStrideReached() {
        FootstepTracker tracker = new FootstepTracker();
        UUID player = UUID.randomUUID();
        assertNull(tracker.advance(player, "world", 0.0, 64.0, 0.0));
        assertNull(tracker.advance(player, "world", 0.3, 64.0, 0.0));
        assertNotNull(tracker.advance(player, "world", 0.6, 64.0, 0.0));
        assertNull(tracker.advance(player, "world", 1.0, 64.0, 0.0));
    }

    @Test
    void strideEmitsAlternatingFootOffsets() {
        FootstepTracker tracker = new FootstepTracker();
        UUID player = UUID.randomUUID();
        assertNull(tracker.advance(player, "world", 0.0, 64.0, 0.0));

        FootstepTracker.Step first = tracker.advance(player, "world", 0.6, 64.0, 0.0);
        assertNotNull(first);
        assertFalse(first.left());
        assertEquals(0.6, first.x(), 1.0E-9);
        assertEquals(64.02, first.y(), 1.0E-9);
        assertEquals(-0.14, first.z(), 1.0E-9);

        FootstepTracker.Step second = tracker.advance(player, "world", 1.2, 64.0, 0.0);
        assertNotNull(second);
        assertTrue(second.left());
        assertEquals(1.2, second.x(), 1.0E-9);
        assertEquals(64.02, second.y(), 1.0E-9);
        assertEquals(0.14, second.z(), 1.0E-9);
    }

    @Test
    void worldChangeResetsBaseline() {
        FootstepTracker tracker = new FootstepTracker();
        UUID player = UUID.randomUUID();
        assertNull(tracker.advance(player, "world-a", 10.0, 64.0, 0.0));
        assertNull(tracker.advance(player, "world-b", 0.0, 80.0, 0.0));
        FootstepTracker.Step step = tracker.advance(player, "world-b", 0.6, 80.0, 0.0);
        assertNotNull(step);
        assertEquals(0.6, step.x(), 1.0E-9);
        assertEquals(80.02, step.y(), 1.0E-9);
    }

    @Test
    void clearRemovesBaselineAndAlternation() {
        FootstepTracker tracker = new FootstepTracker();
        UUID player = UUID.randomUUID();
        assertNull(tracker.advance(player, "world", 0.0, 64.0, 0.0));
        assertNotNull(tracker.advance(player, "world", 0.6, 64.0, 0.0));

        tracker.clear(player);
        assertNull(tracker.advance(player, "world", 2.0, 64.0, 0.0));
        FootstepTracker.Step step = tracker.advance(player, "world", 2.6, 64.0, 0.0);
        assertNotNull(step);
        assertFalse(step.left());
    }

    @Test
    void clearAllRemovesEveryPlayerBaseline() {
        FootstepTracker tracker = new FootstepTracker();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        assertNull(tracker.advance(first, "world", 0.995, 64.0, 0.0));
        assertNull(tracker.advance(second, "world", 0.0, 64.0, 0.0));

        tracker.clear();
        assertNull(tracker.advance(first, "world", 1.595, 64.0, 0.0));
        assertNull(tracker.advance(second, "world", 0.6, 64.0, 0.0));
    }
}
