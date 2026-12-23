package org.screamingsandals.bedwars.custom;

import java.util.UUID;

/**
 * Per-player match state: permanent armor/tool tiers and trap immunity.
 */
public class PlayerState {

    /** Window in which the last enemy attacker is credited for a kill. */
    public static final long COMBAT_TAG_MILLIS = 10_000L;

    /** 0 = leather, 1 = chainmail, 2 = iron, 3 = diamond, 4 = netherite. */
    public int armorTier;
    /** 0 = none, 1 = wood, 2 = iron, 3 = gold, 4 = diamond. */
    public int pickaxeTier;
    /** 0 = none, 1 = wood, 2 = stone, 3 = iron, 4 = diamond. */
    public int axeTier;
    public boolean shears;
    /** Epoch millis until which traps are ignored (magic milk). */
    public long trapImmuneUntil;
    /** Epoch millis until which post-respawn damage is blocked. */
    public long respawnProtectedUntil;
    /** True while the invisibility potion hides the player's armor. */
    public boolean invisibilityArmorHidden;
    public int kills;
    public int finalKills;
    public int bedBreaks;
    /** Last enemy player credited for damaging this player. */
    public UUID lastAttacker;
    /** Epoch millis of the last recorded enemy attack. */
    public long lastAttackerAt;
    /** Epoch millis of the last fireball launch. */
    public long lastFireballAt;

    public boolean isTrapImmune(long now) {
        return now < trapImmuneUntil;
    }

    public void recordAttack(UUID attacker, long now) {
        if (attacker == null) {
            return;
        }
        lastAttacker = attacker;
        lastAttackerAt = now;
    }

    public UUID recentAttacker(long now) {
        if (lastAttacker == null || now - lastAttackerAt > COMBAT_TAG_MILLIS) {
            return null;
        }
        return lastAttacker;
    }

    public void clearAttack() {
        lastAttacker = null;
        lastAttackerAt = 0L;
    }
}
