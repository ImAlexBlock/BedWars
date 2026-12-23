package org.screamingsandals.bedwars.custom;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Per-team match state: upgrades, queued traps and trap tracking.
 */
public class TeamState {

    public final String teamKey;

    /** Sharpness I unlocked (0 or 1). */
    public int sharpness;
    /** Protection tier 0..4. */
    public int protection;
    /** Haste tier 0..2. */
    public int haste;
    /** Forge tier 0..4. */
    public int forge;
    /** Heal pool unlocked (0 or 1). */
    public int healPool;
    /** Dragon Buff unlocked (0 or 1): two Ender Dragons during sudden death. */
    public int dragonBuff;

    /** Up to three queued trap ids, first in queue triggers first. */
    public final Deque<String> traps = new ArrayDeque<>();
    /** Enemy UUIDs currently inside the team's base detection radius. */
    public final Set<UUID> intruders = new HashSet<>();
    /** Epoch millis of the last trap trigger (5 second cooldown). */
    public long lastTrapTick;
    /** Half-unit forge resource accumulators keyed by resource type. */
    public final Map<String, Integer> forgeRemainder = new HashMap<>();
    /** Ticks accumulated since the last emerald forge drop. */
    public int emeraldTimer;

    public TeamState(String teamKey) {
        this.teamKey = teamKey;
    }
}
