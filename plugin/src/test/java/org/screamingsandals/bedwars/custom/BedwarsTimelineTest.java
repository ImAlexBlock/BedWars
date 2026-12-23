package org.screamingsandals.bedwars.custom;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BedwarsTimelineTest {

    @Test
    void eventScheduleUsesAncientCadenceWithDelayedBedDestruction() {
        int[] seconds = new int[BedwarsTimeline.EVENTS.length];
        for (int i = 0; i < seconds.length; i++) {
            seconds[i] = BedwarsTimeline.EVENTS[i].seconds();
        }
        int[] expected = {360, 720, 1080, 1440, 2700, 3000, 3300};
        for (int i = 0; i < expected.length; i++) {
            assertEquals(expected[i], seconds[i], "event " + i);
        }
        assertEquals(BedwarsTimeline.Kind.BED_DESTRUCTION,
                BedwarsTimeline.EVENTS[4].kind());
        assertEquals(BedwarsTimeline.Kind.SUDDEN_DEATH,
                BedwarsTimeline.EVENTS[5].kind());
        assertEquals(BedwarsTimeline.Kind.GAME_END,
                BedwarsTimeline.EVENTS[6].kind());
    }

    @Test
    void generatorIntervalsAccelerateBaselineAndTimelineTiers() {
        assertEquals(26, BedwarsTimeline.adjustedGeneratorInterval(30, true, 1));
        assertEquals(20, BedwarsTimeline.adjustedGeneratorInterval(30, true, 2));
        assertEquals(10, BedwarsTimeline.adjustedGeneratorInterval(30, true, 3));
        assertEquals(57, BedwarsTimeline.adjustedGeneratorInterval(65, false, 1));
        assertEquals(43, BedwarsTimeline.adjustedGeneratorInterval(65, false, 2));
        assertEquals(26, BedwarsTimeline.adjustedGeneratorInterval(65, false, 3));
        assertEquals(1, BedwarsTimeline.adjustedGeneratorInterval(1, true, 3));
        assertEquals(0, BedwarsTimeline.adjustedGeneratorInterval(0, true, 3));
    }
}
