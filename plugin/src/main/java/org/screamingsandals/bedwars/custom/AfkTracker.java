package org.screamingsandals.bedwars.custom;

/**
 * Bukkit-free idle timer for the anti-AFK flow: one minute without activity
 * triggers a warning, and five more seconds without activity triggers a kick.
 */
final class AfkTracker {

    static final long IDLE_TIMEOUT_MILLIS = 60_000L;
    static final long WARNING_DURATION_MILLIS = 5_000L;

    enum Action {
        NONE,
        WARN,
        KICK
    }

    private long lastActivityMillis;
    private long warningStartedMillis = -1L;

    AfkTracker(long nowMillis) {
        this.lastActivityMillis = nowMillis;
    }

    void activity(long nowMillis) {
        lastActivityMillis = nowMillis;
        warningStartedMillis = -1L;
    }

    boolean isWarningActive() {
        return warningStartedMillis >= 0L;
    }

    Action poll(long nowMillis) {
        if (warningStartedMillis >= 0L) {
            return nowMillis - warningStartedMillis >= WARNING_DURATION_MILLIS
                    ? Action.KICK : Action.NONE;
        }
        if (nowMillis - lastActivityMillis >= IDLE_TIMEOUT_MILLIS) {
            warningStartedMillis = nowMillis;
            return Action.WARN;
        }
        return Action.NONE;
    }
}
