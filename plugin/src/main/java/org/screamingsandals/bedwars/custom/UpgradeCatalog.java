package org.screamingsandals.bedwars.custom;

/**
 * Pure data for the five team upgrades and four traps (Hypixel 2020 pricing).
 */
public final class UpgradeCatalog {

    private UpgradeCatalog() {
    }

    public static final int MAX_TRAPS = 3;

    public enum Upgrade {
        SHARPNESS("sharpness", "锋利之剑", "IRON_SWORD",
                "全队剑与斧永久获得锋利 I！",
                new int[]{4}, new int[]{8}, new String[]{"锋利 I"}),
        PROTECTION("protection", "强化护甲", "IRON_CHESTPLATE",
                "全队护甲永久获得保护 I/II/III/IV！",
                new int[]{2, 4, 8, 16}, new int[]{5, 10, 20, 30},
                new String[]{"保护 I", "保护 II", "保护 III", "保护 IV"}),
        HASTE("haste", "疯狂矿工", "GOLDEN_PICKAXE",
                "全队永久获得急迫 I/II！",
                new int[]{2, 4}, new int[]{4, 6}, new String[]{"急迫 I", "急迫 II"}),
        FORGE("forge", "熔炉", "FURNACE",
                "升级队伍的资源生成速度！",
                new int[]{2, 4, 6, 8}, new int[]{4, 8, 12, 16},
                new String[]{"铁锻炉", "金锻炉", "绿宝石锻炉", "熔岩锻炉"}),
        HEAL_POOL("heal_pool", "治疗池", "BEACON",
                "在己方基地内持续获得生命恢复效果！",
                new int[]{1}, new int[]{3}, new String[]{"治疗池"}),
        DRAGON_BUFF("dragon_buff", "龙之增益", "DRAGON_EGG",
                "突然死亡阶段每队末影龙数量从 1 条提升到 2 条！",
                new int[]{5}, new int[]{5}, new String[]{"龙之增益"});

        public final String id;
        public final String displayName;
        public final String iconMaterial;
        public final String description;
        public final int[] smallCosts;
        public final int[] bigCosts;
        public final String[] tierNames;

        Upgrade(String id, String displayName, String iconMaterial, String description,
                int[] smallCosts, int[] bigCosts, String[] tierNames) {
            this.id = id;
            this.displayName = displayName;
            this.iconMaterial = iconMaterial;
            this.description = description;
            this.smallCosts = smallCosts;
            this.bigCosts = bigCosts;
            this.tierNames = tierNames;
        }

        public int maxLevel() {
            return smallCosts.length;
        }

        /** Diamond cost of reaching {@code level} (1-based). */
        public int cost(int level, boolean big) {
            int[] costs = big ? bigCosts : smallCosts;
            int index = Math.max(0, Math.min(costs.length - 1, level - 1));
            return costs[index];
        }

        /** Name announced on purchase for the given new level. */
        public String purchaseName(int level) {
            int index = Math.max(0, Math.min(tierNames.length - 1, level - 1));
            if (this == FORGE) {
                return tierNames[index];
            }
            if (maxLevel() == 1) {
                return displayName;
            }
            return displayName + " " + tierNames[index];
        }
    }

    public enum Trap {
        TRAP("trap", "陷阱！", "TNT",
                "敌人进入基地时给予失明 I 与缓慢 I 8 秒。"),
        COUNTER("counter", "反击陷阱", "IRON_SWORD",
                "敌人进入基地时，基地内队友获得速度 I 与跳跃提升 II 15 秒。"),
        ALARM("alarm", "警报陷阱", "BELL",
                "敌人进入基地时，向全队揭示入侵者并移除其隐身。"),
        FATIGUE("fatigue", "挖掘疲劳陷阱", "IRON_PICKAXE",
                "敌人进入基地时给予挖掘疲劳 I 10 秒。");

        public final String id;
        public final String displayName;
        public final String iconMaterial;
        public final String description;

        Trap(String id, String displayName, String iconMaterial, String description) {
            this.id = id;
            this.displayName = displayName;
            this.iconMaterial = iconMaterial;
            this.description = description;
        }
    }

    public static final String[] FORGE_DESCRIPTIONS = {
            "+50% 资源", "+100% 资源", "生成绿宝石", "+200% 资源"
    };

    /** Trap cost by number of traps already queued (1 / 2 / 4 diamonds). */
    public static int trapCost(int queuedCount) {
        if (queuedCount <= 0) {
            return 1;
        }
        if (queuedCount == 1) {
            return 2;
        }
        return 4;
    }

    public static Trap trapById(String id) {
        if (id == null) {
            return null;
        }
        for (Trap trap : Trap.values()) {
            if (trap.id.equalsIgnoreCase(id)) {
                return trap;
            }
        }
        return null;
    }

    public static String forgeDescription(int level) {
        if (level <= 0) {
            return FORGE_DESCRIPTIONS[0];
        }
        int index = Math.max(0, Math.min(FORGE_DESCRIPTIONS.length - 1, level - 1));
        return FORGE_DESCRIPTIONS[index];
    }
}
