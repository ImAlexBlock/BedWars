package org.screamingsandals.bedwars.custom;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MapRotationTest {

    private static final List<String> MAPS = List.of(
            "Cryptic", "Frost", "Gardens", "Lions Temple", "Picnic", "Ruins");

    @Test
    void peekDoesNotConsumeAndAdvanceConsumesPeek() {
        MapRotation rotation = new MapRotation(MAPS, new Random(7L));
        String firstPeek = rotation.peek();
        assertEquals(firstPeek, rotation.peek());
        assertEquals(firstPeek, rotation.advance());
        assertNotEquals(firstPeek, rotation.peek());
    }

    @Test
    void sixtyDrawsContainEveryMapInAlignedBlocksAndNoConsecutiveRepeat() {
        for (long seed = 1; seed <= 20; seed++) {
            MapRotation rotation = new MapRotation(MAPS, new Random(seed));
            List<String> draws = new ArrayList<>();
            for (int i = 0; i < 60; i++) {
                String peeked = rotation.peek();
                String drawn = rotation.advance();
                assertEquals(peeked, drawn);
                draws.add(drawn);
            }
            for (int i = 1; i < draws.size(); i++) {
                assertNotEquals(draws.get(i - 1), draws.get(i),
                        "consecutive duplicate at index " + i + " for seed " + seed);
            }
            for (int start = 0; start < draws.size(); start += MAPS.size()) {
                Set<String> block = new HashSet<>(draws.subList(start, start + MAPS.size()));
                assertEquals(new HashSet<>(MAPS), block,
                        "block starting at " + start + " for seed " + seed + " was " + block);
            }
        }
    }

    @Test
    void sixDrawsCoverAllMaps() {
        MapRotation rotation = new MapRotation(MAPS, new Random(42L));
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < MAPS.size(); i++) {
            seen.add(rotation.advance());
        }
        assertEquals(new HashSet<>(MAPS), seen);
        assertTrue(MAPS.size() == 6);
    }

    @Test
    void orderMatchesSuccessiveAdvanceWithoutConsuming() {
        MapRotation rotation = new MapRotation(MAPS, new Random(123L));
        List<String> order = rotation.order();
        assertEquals(MAPS.size(), order.size());
        List<String> draws = new ArrayList<>();
        for (int i = 0; i < MAPS.size(); i++) {
            draws.add(rotation.advance());
        }
        assertEquals(order, draws);
    }

    @Test
    void consumeRemovesOnlyMatchingMapAndKeepsOrder() {
        MapRotation rotation = new MapRotation(MAPS, new Random(7L));
        List<String> before = rotation.order();
        String second = before.get(1);
        assertTrue(rotation.consume(second));
        List<String> after = rotation.order();
        assertEquals(before.size() - 1, after.size());
        assertEquals(before.get(0), after.get(0));
        assertTrue(!after.contains(second));
        for (int i = 2; i < before.size(); i++) {
            assertEquals(before.get(i), after.get(i - 1));
        }
        assertEquals(before.get(0), rotation.advance());
        assertEquals(before.get(2), rotation.peek());
    }
}
