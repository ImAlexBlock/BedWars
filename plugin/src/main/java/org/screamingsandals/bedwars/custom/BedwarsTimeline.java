package org.screamingsandals.bedwars.custom;

/**
 * Single source of truth for the match event timeline and generator tuning.
 *
 * <p>The event cadence follows AncientHypixel: Diamond II at 6m, Emerald II
 * at 12m, Diamond III at 18m, Emerald III at 24m, bed destruction, sudden
 * death and game end. Bed destruction is intentionally delayed to 45 minutes;
 * the final two milestones follow at 50 and 55 minutes so the match still
 * finishes inside the default 60-minute arena game time.</p>
 */
public final class BedwarsTimeline {

    public static final int DIAMOND_TWO_SECONDS = 6 * 60;
    public static final int EMERALD_TWO_SECONDS = 12 * 60;
    public static final int DIAMOND_THREE_SECONDS = 18 * 60;
    public static final int EMERALD_THREE_SECONDS = 24 * 60;
    public static final int BED_DESTRUCTION_SECONDS = 45 * 60;
    public static final int SUDDEN_DEATH_SECONDS = 50 * 60;
    public static final int GAME_END_SECONDS = 55 * 60;

    public static final double BASELINE_GENERATOR_SPEED = 1.15;
    private static final double TIER_TWO_SPEED = 1.30;
    private static final double DIAMOND_TIER_THREE_SPEED = 2.50;
    private static final double EMERALD_TIER_THREE_SPEED = 13.0 / 6.0;

    public enum Kind {
        DIAMOND_TIER,
        EMERALD_TIER,
        BED_DESTRUCTION,
        SUDDEN_DEATH,
        GAME_END
    }

    public record Event(int seconds, Kind kind, int tier, String name, String level) {
    }

    public static final Event[] EVENTS = {
            new Event(DIAMOND_TWO_SECONDS, Kind.DIAMOND_TIER, 2, "钻石生成点", "II"),
            new Event(EMERALD_TWO_SECONDS, Kind.EMERALD_TIER, 2, "绿宝石生成点", "II"),
            new Event(DIAMOND_THREE_SECONDS, Kind.DIAMOND_TIER, 3, "钻石生成点", "III"),
            new Event(EMERALD_THREE_SECONDS, Kind.EMERALD_TIER, 3, "绿宝石生成点", "III"),
            new Event(BED_DESTRUCTION_SECONDS, Kind.BED_DESTRUCTION, 0, "床已被摧毁", ""),
            new Event(SUDDEN_DEATH_SECONDS, Kind.SUDDEN_DEATH, 0, "突然死亡", ""),
            new Event(GAME_END_SECONDS, Kind.GAME_END, 0, "游戏结束", "")
    };

    private BedwarsTimeline() {
    }

    public static int adjustedGeneratorInterval(int baseSeconds, boolean diamond, int tier) {
        if (baseSeconds <= 0) {
            return baseSeconds;
        }
        double tierMultiplier = switch (Math.max(1, tier)) {
            case 1 -> 1.0;
            case 2 -> TIER_TWO_SPEED;
            default -> diamond ? DIAMOND_TIER_THREE_SPEED : EMERALD_TIER_THREE_SPEED;
        };
        double speed = BASELINE_GENERATOR_SPEED * tierMultiplier;
        return Math.max(1, (int) Math.round(baseSeconds / speed));
    }
}
