package org.screamingsandals.bedwars.custom;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BedwarsLevelsTest {

    private static String strip(String value) {
        return value.replaceAll("§.", "");
    }

    @Test
    void totalXpFollowsHypixel2020Curve() {
        assertEquals(0L, BedwarsLevels.totalAt(0));
        assertEquals(500L, BedwarsLevels.totalAt(1));
        assertEquals(1_500L, BedwarsLevels.totalAt(2));
        assertEquals(3_500L, BedwarsLevels.totalAt(3));
        assertEquals(7_000L, BedwarsLevels.totalAt(4));
        assertEquals(12_000L, BedwarsLevels.totalAt(5));
        assertEquals(487_000L, BedwarsLevels.totalAt(100));
        assertEquals(487_500L, BedwarsLevels.totalAt(101));
        assertEquals(494_000L, BedwarsLevels.totalAt(104));
    }

    @Test
    void starBoundariesAndProgress() {
        assertEquals(0, BedwarsLevels.starAt(0));
        assertEquals(0, BedwarsLevels.starAt(499));
        assertEquals(1, BedwarsLevels.starAt(500));
        assertEquals(1, BedwarsLevels.starAt(1_499));
        assertEquals(2, BedwarsLevels.starAt(1_500));
        assertEquals(3, BedwarsLevels.starAt(3_500));
        assertEquals(4, BedwarsLevels.starAt(7_000));
        assertEquals(5, BedwarsLevels.starAt(12_000));

        assertEquals(1, BedwarsLevels.levelForXp(0));
        assertEquals(1, BedwarsLevels.levelForXp(1_000));
        assertEquals(500L, BedwarsLevels.progressForXp(1_000));
        assertEquals(1_000L, BedwarsLevels.requiredForXp(1_000));
        assertEquals(2, BedwarsLevels.levelForXp(1_500));
        assertEquals(0L, BedwarsLevels.progressForXp(1_500));
    }

    @Test
    void badgeUsesPrestigeFormatting() {
        String star1 = strip(BedwarsLevels.formatStar(1));
        String star100 = strip(BedwarsLevels.formatStar(100));
        String star1100 = strip(BedwarsLevels.formatStar(1100));
        assertEquals("[1✫]", star1);
        assertEquals("[100✫]", star100);
        assertEquals("[1100✪]", star1100);
        assertTrue(BedwarsLevels.formatStar(100).contains("§"));
        assertEquals("[10000✥]", strip(BedwarsLevels.formatStar(10000)));
    }
}
