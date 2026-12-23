package org.screamingsandals.bedwars.custom;

/**
 * Hypixel-style Bed Wars level progression.
 *
 * <p>Each prestige is 100 stars / 487,000 XP. The first four stars of a
 * prestige cost 500 / 1,000 / 2,000 / 3,500 XP, then every star costs 5,000 XP.
 * The existing player rating is treated as cumulative Bed Wars XP so no new
 * persisted player statistic is required.</p>
 */
public final class BedwarsLevels {

    public static final long XP_PER_PRESTIGE = 487_000L;
    private static final long[] EARLY = {0L, 500L, 1_500L, 3_500L, 7_000L};

    private static final String[] PRESTIGE_COLORS = {
            "77777777", "ffffffff", "66666666", "bbbbbbbb", "22222222",
            "33333333", "44444444", "dddddddd", "99999999", "55555555",
            "c6eabbd5", "7fffff77", "7eeeee67", "7bbbbb37", "7aaaaa27",
            "73333397", "7ccccc47", "7ddddd57", "79999917", "75555587",
            "87ff7778", "77ee6666", "66ffbb33", "55dd66ee", "bbff7778",
            "77aa2222", "44ccddd5", "eeff8888", "aa22666e", "bb339991",
            "ee66ccc4", "9933666e", "c47744cc", "999dccc4", "2add5552",
            "cc4422aa", "aaab9991", "44ccbb33", "119555d1", "ccaa3399",
            "55cc666e", "ee6cddd5", "193bff77", "05885550", "22ae665d",
            "ffbb3333", "3bee66d5", "f4cc9919", "55c666b3", "2affffa2",
            "44599910", "4cc6eef4", "193bffe1", "5defeed5", "3a2822a3",
            "2aefbbd5", "4cefeec4", "46239958", "5c6fbb39", "7087fff7",
            "cfffffcf", "6effffb3", "efe666fe", "aeeeeea2", "bbccccaa",
            "33aaffa3", "9dddddb9", "5dddddf5", "066eeeff", "aaaa2228",
            "3bbbbbf3", "4c6ecc6e", "2af2aaf8", "233bbba2", "888888d8",
            "6622ffff", "fff777c8", "dccccc6d", "87ffffe8", "6f2622f6",
            "2aaacc42", "87fb3391", "ffffffaf", "8844ccc8", "fdddaaaf",
            "366666e3", "dfffffed", "86666668", "444cccff", "9bbb3339",
            "dddddd58", "0c66ccc4", "2ddddda2", "f88888ff", "e6488888",
            "0088777f", "eee000e0", "dddeeebe", "08888880", "87ffffef",
            "9bffffc4"
    };

    private BedwarsLevels() {
    }

    /** Total cumulative XP required to reach the given star. */
    public static long totalAt(int star) {
        if (star < 0) {
            throw new IllegalArgumentException("Negative Bed Wars star: " + star);
        }
        int part = star % 100;
        return (long) (star / 100) * XP_PER_PRESTIGE
                + (part <= 4 ? EARLY[part] : 7_000L + (part - 4) * 5_000L);
    }

    /** Highest star reached for cumulative XP. Values below 500 XP return 0. */
    public static int starAt(long xp) {
        if (xp < 0) {
            throw new IllegalArgumentException("Negative Bed Wars XP: " + xp);
        }
        int low = 0;
        int high = 1_000_000;
        while (low < high) {
            int mid = low + (high - low + 1) / 2;
            if (totalAt(mid) <= xp) {
                low = mid;
            } else {
                high = mid - 1;
            }
        }
        return low;
    }

    /** Display level, clamped to at least 1 star like Hypixel. */
    public static int levelForXp(long xp) {
        return Math.max(1, starAt(Math.max(0L, xp)));
    }

    /** XP earned toward the next star. */
    public static long progressForXp(long xp) {
        int level = levelForXp(xp);
        return Math.max(0L, xp - totalAt(level));
    }

    /** XP required to advance from the current star to the next. */
    public static long requiredForXp(long xp) {
        int level = levelForXp(xp);
        return totalAt(level + 1) - totalAt(level);
    }

    /** Hypixel 2020 chat badge, e.g. [1✫]. */
    public static String formatStar(int star) {
        int level = Math.max(1, star);
        String colors = PRESTIGE_COLORS[Math.min(100, level / 100)];
        char symbol = level < 1100 ? '✫' : level < 2100 ? '✪' : level < 3100 ? '⚝' : '✥';
        String digits = Integer.toString(level);
        String text = "[" + digits + symbol + "]";
        int digitSlots = colors.length() - 3;
        StringBuilder result = new StringBuilder();
        char previousColor = 0;
        for (int i = 0; i < text.length(); i++) {
            boolean bracket = i == 0 || i == text.length() - 1;
            int digitIndex = i - 1;
            int colorIndex = bracket
                    ? (i == 0 ? 0 : colors.length() - 1)
                    : (digitIndex == digits.length() ? colors.length() - 2
                    : 1 + Math.min(digitSlots - 1, digitIndex));
            char color = colors.charAt(colorIndex);
            if (color != previousColor) {
                result.append('§').append(color);
            }
            result.append(text.charAt(i));
            previousColor = color;
        }
        return result.toString();
    }
}
