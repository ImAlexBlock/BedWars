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
    public boolean shield;
    /** Epoch millis until which traps are ignored (magic milk). */
    public long trapImmuneUntil;
    /** Epoch millis until which post-respawn damage is blocked. */
    public long respawnProtectedUntil;
    /** Epoch millis when the next respawn completes; 0 when not waiting. */
    public long respawnAt;
    /** Last whole second announced for the respawn countdown. */
    public int lastRespawnSecond = -1;
    /** True while the invisibility potion hides the player's armor. */
    public boolean invisibilityArmorHidden;
    public int kills;
    public int finalKills;
    public int bedBreaks;
    /** Last enemy player credited for damaging this player. */
    public UUID lastAttacker;
    /** Epoch millis of the last recorded enemy attack. */
    public long lastAttackerAt;
    /** Last damage classification for Hypixel-style death messages. */
    public String lastDamageCause = "OTHER";
    public String lastDamageKind = "OTHER";
    public String lastDamageMobName;
    public long lastDamageAt;
    /** Epoch millis of the last fireball launch. */
    public long lastFireballAt;
    /** True once the player explicitly chose rematch/play-again and opted out of reconnecting. */
    public boolean reconnectOptedOut;
    /** Epoch millis when the next 1.8.9-style natural regen tick heals +1 HP; 0 when at full health. */
    public long nextNaturalRegenAt;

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
