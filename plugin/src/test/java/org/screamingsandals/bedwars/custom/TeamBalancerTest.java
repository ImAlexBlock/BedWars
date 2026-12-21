package org.screamingsandals.bedwars.custom;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TeamBalancerTest {

    private static final class Fixture {
        final List<TeamBalancer.Entry> entries = new ArrayList<>();
        final Map<UUID, Integer> ratings = new HashMap<>();

        Fixture(int... values) {
            for (int i = 0; i < values.length; i++) {
                UUID id = UUID.randomUUID();
                entries.add(new TeamBalancer.Entry(id, values[i], i));
                ratings.put(id, values[i]);
            }
        }

        List<Integer> ratingsOf(List<UUID> ids) {
            List<Integer> result = new ArrayList<>();
            for (UUID id : ids) {
                result.add(ratings.get(id));
            }
            return result;
        }
    }

    private static Set<UUID> combined(TeamBalancer.Assignment assignment) {
        Set<UUID> all = new HashSet<>(assignment.getRed());
        all.addAll(assignment.getBlue());
        return all;
    }

    private static List<UUID> allUuids(Fixture fixture) {
        List<UUID> ids = new ArrayList<>();
        for (TeamBalancer.Entry entry : fixture.entries) {
            ids.add(entry.getUuid());
        }
        return ids;
    }

    @Test
    void threePlayersHighestGetsSmallerTeam() {
        Fixture fixture = new Fixture(1200, 1100, 1000);
        TeamBalancer.Assignment assignment = TeamBalancer.balance(fixture.entries);
        assertEquals(1, assignment.getRed().size());
        assertEquals(2, assignment.getBlue().size());
        assertEquals(Set.of(1200), new HashSet<>(fixture.ratingsOf(assignment.getRed())));
        assertEquals(Set.of(1100, 1000), new HashSet<>(fixture.ratingsOf(assignment.getBlue())));
        assertEquals(fixture.entries.get(0).getUuid(), assignment.getRed().get(0));
    }

    @Test
    void fourPlayersBalanceLowestToLighterTeam() {
        Fixture fixture = new Fixture(1100, 1050, 1000, 950);
        TeamBalancer.Assignment assignment = TeamBalancer.balance(fixture.entries);
        assertEquals(List.of(1100, 950), fixture.ratingsOf(assignment.getRed()));
        assertEquals(List.of(1050, 1000), fixture.ratingsOf(assignment.getBlue()));
        assertEquals(2, assignment.getRed().size());
        assertEquals(2, assignment.getBlue().size());
    }

    @Test
    void twoPlayersSplitOneEach() {
        Fixture fixture = new Fixture(1000, 900);
        TeamBalancer.Assignment assignment = TeamBalancer.balance(fixture.entries);
        assertEquals(List.of(1000), fixture.ratingsOf(assignment.getRed()));
        assertEquals(List.of(900), fixture.ratingsOf(assignment.getBlue()));
    }

    @Test
    void sixPlayersBalanceThreeEach() {
        Fixture fixture = new Fixture(1200, 1150, 1100, 1050, 1000, 950);
        TeamBalancer.Assignment assignment = TeamBalancer.balance(fixture.entries);
        assertEquals(3, assignment.getRed().size());
        assertEquals(3, assignment.getBlue().size());
        assertEquals(List.of(1200, 1050, 1000), fixture.ratingsOf(assignment.getRed()));
        assertEquals(List.of(1150, 1100, 950), fixture.ratingsOf(assignment.getBlue()));
        int redSum = fixture.ratingsOf(assignment.getRed()).stream().mapToInt(Integer::intValue).sum();
        int blueSum = fixture.ratingsOf(assignment.getBlue()).stream().mapToInt(Integer::intValue).sum();
        assertTrue(Math.abs(redSum - blueSum) <= 50);
    }

    @Test
    void equalSizesAndSumsPutNextPlayerOnRed() {
        Fixture fixture = new Fixture(1000, 1000);
        TeamBalancer.Assignment assignment = TeamBalancer.balance(fixture.entries);
        assertEquals(List.of(1000), fixture.ratingsOf(assignment.getRed()));
        assertEquals(List.of(1000), fixture.ratingsOf(assignment.getBlue()));
        // Queue order breaks equal-rating ties: first queued went to Red.
        assertEquals(fixture.entries.get(0).getUuid(), assignment.getRed().get(0));
        assertEquals(fixture.entries.get(1).getUuid(), assignment.getBlue().get(0));
    }

    @Test
    void fivePlayersSeededOddSplit() {
        Fixture fixture = new Fixture(1000, 900, 800, 700, 600);
        TeamBalancer.Assignment assignment = TeamBalancer.balance(fixture.entries, new Random(17L));
        assertEquals(2, assignment.getRed().size());
        assertEquals(3, assignment.getBlue().size());
        assertTrue(assignment.getRed().contains(fixture.entries.get(0).getUuid()));
        assertEquals(new HashSet<>(allUuids(fixture)), combined(assignment));
        assertEquals(5, combined(assignment).size());
    }

    @Test
    void sevenPlayersSeededOddSplit() {
        Fixture fixture = new Fixture(1500, 1400, 1300, 1200, 1100, 1000, 900);
        TeamBalancer.Assignment assignment = TeamBalancer.balance(fixture.entries, new Random(23L));
        assertEquals(3, assignment.getRed().size());
        assertEquals(4, assignment.getBlue().size());
        assertTrue(assignment.getRed().contains(fixture.entries.get(0).getUuid()));
        assertEquals(new HashSet<>(allUuids(fixture)), combined(assignment));
        assertEquals(7, combined(assignment).size());
    }

    @Test
    void tiedHighestRatingsFivePlayersSeeded() {
        Fixture fixture = new Fixture(1200, 1200, 1000, 900, 800);
        TeamBalancer.Assignment assignment = TeamBalancer.balance(fixture.entries, new Random(5L));
        assertEquals(2, assignment.getRed().size());
        assertEquals(3, assignment.getBlue().size());
        assertEquals(new HashSet<>(allUuids(fixture)), combined(assignment));
        assertEquals(5, combined(assignment).size());
        int redMax = fixture.ratingsOf(assignment.getRed()).stream()
                .mapToInt(Integer::intValue).max().orElse(0);
        assertEquals(1200, redMax);
    }

    @Test
    void equalRatingsOddCountIsDeterministicAndValid() {
        Fixture fixture = new Fixture(1000, 1000, 1000, 1000, 1000);
        TeamBalancer.Assignment first = TeamBalancer.balance(fixture.entries, new Random(99L));
        TeamBalancer.Assignment second = TeamBalancer.balance(fixture.entries, new Random(99L));
        assertEquals(first.getRed(), second.getRed());
        assertEquals(first.getBlue(), second.getBlue());
        assertEquals(2, first.getRed().size());
        assertEquals(3, first.getBlue().size());
        assertEquals(new HashSet<>(allUuids(fixture)), combined(first));
        assertEquals(5, combined(first).size());
    }

    @Test
    void singlePlayerGoesToRedOnly() {
        Fixture fixture = new Fixture(1000);
        TeamBalancer.Assignment assignment = TeamBalancer.balance(fixture.entries, new Random(1L));
        assertEquals(1, assignment.getRed().size());
        assertEquals(0, assignment.getBlue().size());
        assertEquals(fixture.entries.get(0).getUuid(), assignment.getRed().get(0));
    }
}
