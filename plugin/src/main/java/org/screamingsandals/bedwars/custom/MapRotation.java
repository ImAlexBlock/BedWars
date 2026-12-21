package org.screamingsandals.bedwars.custom;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Shuffled deck rotation over all arena maps.
 *
 * <p>Each deck is a complete permutation of the map names, so every aligned
 * block of {@code maps.size()} draws contains every map once. At a deck
 * boundary the first map of the new deck is swapped away from the last drawn
 * map so there is never an immediate repeat.</p>
 */
public class MapRotation {
    private final List<String> maps;
    private final Random random;
    private final Deque<String> deck = new ArrayDeque<>();
    private String lastDrawn;

    public MapRotation(List<String> maps) {
        this(maps, new Random());
    }

    public MapRotation(List<String> maps, Random random) {
        if (maps == null || maps.isEmpty()) {
            throw new IllegalArgumentException("maps must not be empty");
        }
        this.maps = List.copyOf(maps);
        this.random = Objects.requireNonNull(random, "random");
    }

    private void ensureDeck() {
        if (!deck.isEmpty()) {
            return;
        }
        List<String> shuffled = new ArrayList<>(maps);
        Collections.shuffle(shuffled, random);
        if (lastDrawn != null && shuffled.size() > 1 && shuffled.get(0).equals(lastDrawn)) {
            int swapIndex = 1;
            while (swapIndex < shuffled.size() && shuffled.get(swapIndex).equals(lastDrawn)) {
                swapIndex++;
            }
            if (swapIndex < shuffled.size()) {
                Collections.swap(shuffled, 0, swapIndex);
            } else {
                Collections.swap(shuffled, 0, 1);
            }
        }
        deck.addAll(shuffled);
    }

    /** Returns the next map without consuming it. */
    public String peek() {
        ensureDeck();
        return deck.peekFirst();
    }

    /** Consumes and returns the next map. */
    public String advance() {
        ensureDeck();
        String next = deck.removeFirst();
        lastDrawn = next;
        return next;
    }

    /** Returns the deck in draw order without consuming it. */
    public List<String> order() {
        ensureDeck();
        return List.copyOf(deck);
    }

    /** Removes the first occurrence of the given map from the deck. */
    public boolean consume(String map) {
        if (map == null) {
            return false;
        }
        ensureDeck();
        if (deck.removeFirstOccurrence(map)) {
            lastDrawn = map;
            return true;
        }
        return false;
    }

    public int size() {
        return maps.size();
    }
}
