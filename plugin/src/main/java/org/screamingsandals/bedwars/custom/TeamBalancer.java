package org.screamingsandals.bedwars.custom;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;

/**
 * Splits queued players into Red and Blue teams.
 *
 * <p>Even groups are processed from highest rating to lowest (ties broken by
 * queue order). Whenever team sizes are unequal, the next highest-rated
 * remaining player is placed on the smaller team. When sizes are equal, the
 * player goes to the team with the lower rating sum; on a tie the player goes
 * to Red.</p>
 *
 * <p>Odd groups always start with the smaller team (Red): the highest-rated
 * player is reserved, the remaining players are shuffled and split evenly,
 * then the highest-rated player from the higher-sum side is moved to the
 * lower-sum side before the reserved player is added to the higher-sum side.
 * The result is Red = {@code (n - 1) / 2} players and Blue =
 * {@code (n + 1) / 2} players.</p>
 */
public final class TeamBalancer {

    private TeamBalancer() {
    }

    public static final class Entry {
        private final UUID uuid;
        private final int rating;
        private final int queueOrder;

        public Entry(UUID uuid, int rating, int queueOrder) {
            this.uuid = Objects.requireNonNull(uuid, "uuid");
            this.rating = rating;
            this.queueOrder = queueOrder;
        }

        public UUID getUuid() {
            return uuid;
        }

        public int getRating() {
            return rating;
        }

        public int getQueueOrder() {
            return queueOrder;
        }
    }

    public static final class Assignment {
        private final List<UUID> red;
        private final List<UUID> blue;

        public Assignment(List<UUID> red, List<UUID> blue) {
            this.red = List.copyOf(red);
            this.blue = List.copyOf(blue);
        }

        public List<UUID> getRed() {
            return red;
        }

        public List<UUID> getBlue() {
            return blue;
        }
    }

    public static Assignment balance(List<Entry> players) {
        return balance(players, new Random());
    }

    public static Assignment balance(List<Entry> players, Random random) {
        Objects.requireNonNull(players, "players");
        Objects.requireNonNull(random, "random");
        if (players.size() % 2 == 0) {
            return balanceEven(players);
        }
        return balanceOdd(players, random);
    }

    private static Assignment balanceEven(List<Entry> players) {
        List<Entry> sorted = new ArrayList<>(players);
        sorted.sort((a, b) -> {
            int byRating = Integer.compare(b.rating, a.rating);
            if (byRating != 0) {
                return byRating;
            }
            return Integer.compare(a.queueOrder, b.queueOrder);
        });

        List<UUID> red = new ArrayList<>();
        List<UUID> blue = new ArrayList<>();
        int redSum = 0;
        int blueSum = 0;

        for (Entry entry : sorted) {
            boolean toRed;
            if (red.size() < blue.size()) {
                toRed = true;
            } else if (blue.size() < red.size()) {
                toRed = false;
            } else if (redSum < blueSum) {
                toRed = true;
            } else if (blueSum < redSum) {
                toRed = false;
            } else {
                toRed = true;
            }
            if (toRed) {
                red.add(entry.uuid);
                redSum += entry.rating;
            } else {
                blue.add(entry.uuid);
                blueSum += entry.rating;
            }
        }
        return new Assignment(red, blue);
    }

    private static Assignment balanceOdd(List<Entry> players, Random random) {
        if (players.size() == 1) {
            Entry single = players.get(0);
            return new Assignment(List.of(single.uuid), List.of());
        }

        List<Entry> pool = new ArrayList<>(players);
        int maxRating = Integer.MIN_VALUE;
        for (Entry entry : pool) {
            if (entry.rating > maxRating) {
                maxRating = entry.rating;
            }
        }
        List<Entry> maxEntries = new ArrayList<>();
        for (Entry entry : pool) {
            if (entry.rating == maxRating) {
                maxEntries.add(entry);
            }
        }
        Entry middle = maxEntries.get(random.nextInt(maxEntries.size()));
        pool.remove(middle);

        Collections.shuffle(pool, random);
        int a = (players.size() - 1) / 2;
        List<Entry> teamA = new ArrayList<>(pool.subList(0, a));
        List<Entry> teamB = new ArrayList<>(pool.subList(a, pool.size()));

        int sumA = sum(teamA);
        int sumB = sum(teamB);
        boolean aHigh = sumA > sumB || (sumA == sumB && random.nextBoolean());
        List<Entry> high = aHigh ? teamA : teamB;
        List<Entry> low = aHigh ? teamB : teamA;

        int highMax = Integer.MIN_VALUE;
        for (Entry entry : high) {
            if (entry.rating > highMax) {
                highMax = entry.rating;
            }
        }
        List<Entry> highMaxEntries = new ArrayList<>();
        for (Entry entry : high) {
            if (entry.rating == highMax) {
                highMaxEntries.add(entry);
            }
        }
        Entry moved = highMaxEntries.get(random.nextInt(highMaxEntries.size()));
        high.remove(moved);
        low.add(moved);
        high.add(middle);

        List<UUID> red = new ArrayList<>();
        for (Entry entry : high) {
            red.add(entry.uuid);
        }
        List<UUID> blue = new ArrayList<>();
        for (Entry entry : low) {
            blue.add(entry.uuid);
        }
        return new Assignment(red, blue);
    }

    private static int sum(List<Entry> entries) {
        int total = 0;
        for (Entry entry : entries) {
            total += entry.rating;
        }
        return total;
    }
}
