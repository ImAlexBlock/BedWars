package org.screamingsandals.bedwars.custom;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Pure position logic for alternating left/right invisibility footsteps.
 * Tracks one baseline per player and emits a step every {@link #STRIDE} blocks.
 */
public class FootstepTracker {

    public static final double STRIDE = 0.6;
    public static final double SIDE_OFFSET = 0.14;

    public record Step(double x, double y, double z, boolean left) {
    }

    private static final class PlayerTrack {
        String worldId;
        double x;
        double z;
        boolean left;
        boolean hasBaseline;
    }

    private final Map<UUID, PlayerTrack> tracks = new HashMap<>();

    public Step advance(UUID playerId, String worldId, double x, double y, double z) {
        PlayerTrack track = tracks.computeIfAbsent(playerId, key -> new PlayerTrack());
        if (!track.hasBaseline || !track.worldId.equals(worldId)) {
            track.worldId = worldId;
            track.x = x;
            track.z = z;
            track.hasBaseline = true;
            return null;
        }
        double dx = x - track.x;
        double dz = z - track.z;
        double dist = Math.hypot(dx, dz);
        if (dist < STRIDE) {
            return null;
        }
        double nx = dx / dist;
        double nz = dz / dist;
        boolean left = track.left;
        double side = left ? SIDE_OFFSET : -SIDE_OFFSET;
        Step step = new Step(x - nz * side, y + 0.02, z + nx * side, left);
        track.left = !left;
        track.x = x;
        track.z = z;
        return step;
    }

    public void clear(UUID playerId) {
        tracks.remove(playerId);
    }

    public void clear() {
        tracks.clear();
    }
}
