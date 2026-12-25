package org.screamingsandals.bedwars.custom;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure data for the Hypixel 2020 BedWars item shop: categories, prices,
 * quantities and the default Quick Buy layout. No Bukkit types here so it can
 * be unit tested directly.
 */
public final class ShopCatalog {

    private ShopCatalog() {
    }

    public enum Currency {
        IRON("§f", "铁锭"),
        GOLD("§6", "金锭"),
        DIAMOND("§b", "钻石"),
        EMERALD("§2", "绿宝石");

        public final String color;
        public final String displayName;

        Currency(String color, String displayName) {
            this.color = color;
            this.displayName = displayName;
        }
    }

    public enum Category {
        QUICK_BUY("快捷购买", "NETHER_STAR"),
        BLOCKS("方块", "STONE_BRICKS"),
        MELEE("近战", "STONE_SWORD"),
        ARMOR("盔甲", "IRON_CHESTPLATE"),
        TOOLS("工具", "IRON_PICKAXE"),
        RANGED("远程", "BOW"),
        POTIONS("药水", "POTION"),
        UTILITY("实用物品", "TNT");

        public final String displayName;
        public final String iconMaterial;

        Category(String displayName, String iconMaterial) {
            this.displayName = displayName;
            this.iconMaterial = iconMaterial;
        }

        public int slot() {
            return ordinal();
        }
    }

    public static final class Price {
        public final Currency currency;
        public final int cost;

        public Price(Currency currency, int cost) {
            this.currency = currency;
            this.cost = cost;
        }

        /** "§74 铁锭" style cost text without the "§7价格: " prefix. */
        public String display() {
            return currency.color + cost + " " + currency.displayName;
        }
    }

    public static final class ToolTier {
        public final String name;
        public final String material;
        public final Currency currency;
        public final int cost;
        public final int efficiency;
        public final int sharpness;

        public ToolTier(String name, String material, Currency currency, int cost, int efficiency, int sharpness) {
            this.name = name;
            this.material = material;
            this.currency = currency;
            this.cost = cost;
            this.efficiency = efficiency;
            this.sharpness = sharpness;
        }

        public Price price() {
            return new Price(currency, cost);
        }
    }

    public static final ToolTier[] PICKAXES = {
            new ToolTier("木镐", "WOODEN_PICKAXE", Currency.IRON, 10, 1, 0),
            new ToolTier("铁镐", "IRON_PICKAXE", Currency.IRON, 10, 2, 0),
            new ToolTier("金镐", "GOLDEN_PICKAXE", Currency.GOLD, 3, 3, 2),
            new ToolTier("钻石镐", "DIAMOND_PICKAXE", Currency.GOLD, 6, 3, 0),
    };

    public static final ToolTier[] AXES = {
            new ToolTier("木斧", "WOODEN_AXE", Currency.IRON, 24, 1, 0),
            new ToolTier("石斧", "STONE_AXE", Currency.GOLD, 6, 1, 0),
            new ToolTier("铁斧", "IRON_AXE", Currency.GOLD, 12, 2, 0),
            new ToolTier("钻石斧", "DIAMOND_AXE", Currency.EMERALD, 3, 3, 0),
    };

    public enum Item {
        WOOL(Category.BLOCKS, "羊毛", 16, Currency.IRON, 4, "WHITE_WOOL"),
        HARDENED_CLAY(Category.BLOCKS, "硬化粘土", 16, Currency.IRON, 12, "TERRACOTTA"),
        BLAST_PROOF_GLASS(Category.BLOCKS, "防爆玻璃", 4, Currency.IRON, 12, "GLASS"),
        END_STONE(Category.BLOCKS, "末石", 12, Currency.IRON, 24, "END_STONE"),
        LADDER(Category.BLOCKS, "梯子", 8, Currency.IRON, 4, "LADDER"),
        OAK_PLANKS(Category.BLOCKS, "橡木木板", 16, Currency.GOLD, 4, "OAK_PLANKS"),
        OBSIDIAN(Category.BLOCKS, "黑曜石", 4, Currency.EMERALD, 4, "OBSIDIAN"),

        STONE_SWORD(Category.MELEE, "石剑", 1, Currency.IRON, 10, "STONE_SWORD"),
        IRON_SWORD(Category.MELEE, "铁剑", 1, Currency.GOLD, 7, "IRON_SWORD"),
        DIAMOND_SWORD(Category.MELEE, "钻石剑", 1, Currency.EMERALD, 4, "DIAMOND_SWORD"),
        NETHERITE_SWORD(Category.MELEE, "下界合金剑", 1, Currency.EMERALD, 8, "NETHERITE_SWORD"),
        MACE(Category.MELEE, "重锤", 1, Currency.EMERALD, 10, "MACE"),
        KNOCKBACK_STICK(Category.MELEE, "击退棒", 1, Currency.GOLD, 5, "STICK"),
        SHIELD(Category.MELEE, "盾牌", 1, Currency.EMERALD, 1, "SHIELD"),

        CHAINMAIL_ARMOR(Category.ARMOR, "锁链护甲", 1, Currency.IRON, 24, "CHAINMAIL_CHESTPLATE"),
        IRON_ARMOR(Category.ARMOR, "铁护甲", 1, Currency.GOLD, 12, "IRON_CHESTPLATE"),
        DIAMOND_ARMOR(Category.ARMOR, "钻石护甲", 1, Currency.EMERALD, 6, "DIAMOND_CHESTPLATE"),
        NETHERITE_ARMOR(Category.ARMOR, "下界合金装备", 1, Currency.EMERALD, 16, "NETHERITE_CHESTPLATE"),

        SHEARS(Category.TOOLS, "剪刀", 1, Currency.IRON, 20, "SHEARS"),
        PICKAXE(Category.TOOLS, "镐", 1, Currency.IRON, 10, "WOODEN_PICKAXE"),
        AXE(Category.TOOLS, "斧", 1, Currency.IRON, 10, "WOODEN_AXE"),

        ARROW(Category.RANGED, "箭", 6, Currency.GOLD, 2, "ARROW"),
        BOW(Category.RANGED, "弓", 1, Currency.GOLD, 12, "BOW"),
        POWER_BOW(Category.RANGED, "力量 I 弓", 1, Currency.GOLD, 20, "BOW"),
        PUNCH_BOW(Category.RANGED, "力量 I + 冲击 I 弓", 1, Currency.EMERALD, 6, "BOW"),

        SPEED_POTION(Category.POTIONS, "速度 II 药水（45 秒）", 1, Currency.EMERALD, 1, "POTION"),
        JUMP_POTION(Category.POTIONS, "跳跃提升 V 药水（45 秒）", 1, Currency.EMERALD, 1, "POTION"),
        INVISIBILITY_POTION(Category.POTIONS, "隐身药水（30 秒）", 1, Currency.EMERALD, 2, "POTION"),

        GOLDEN_APPLE(Category.UTILITY, "金苹果", 1, Currency.GOLD, 3, "GOLDEN_APPLE"),
        BEDBUG(Category.UTILITY, "蠹虫", 1, Currency.IRON, 24, "SNOWBALL"),
        DREAM_DEFENDER(Category.UTILITY, "梦境守卫", 1, Currency.IRON, 120, "IRON_GOLEM_SPAWN_EGG"),
        FIREBALL(Category.UTILITY, "火球", 1, Currency.IRON, 40, "FIRE_CHARGE"),
        TNT(Category.UTILITY, "TNT", 1, Currency.GOLD, 4, "TNT"),
        ENDER_PEARL(Category.UTILITY, "末影珍珠", 1, Currency.EMERALD, 4, "ENDER_PEARL"),
        WATER_BUCKET(Category.UTILITY, "水桶", 1, Currency.GOLD, 2, "WATER_BUCKET"),
        BRIDGE_EGG(Category.UTILITY, "搭桥蛋", 1, Currency.EMERALD, 1, "EGG"),
        MAGIC_MILK(Category.UTILITY, "魔法牛奶", 1, Currency.GOLD, 4, "MILK_BUCKET"),
        SPONGE(Category.UTILITY, "海绵", 4, Currency.GOLD, 2, "SPONGE"),
        WIND_CHARGE(Category.UTILITY, "风弹", 1, Currency.IRON, 64, "WIND_CHARGE");

        public final Category category;
        public final String displayName;
        public final int amount;
        public final Currency currency;
        public final int cost;
        public final String iconMaterial;

        Item(Category category, String displayName, int amount, Currency currency, int cost, String iconMaterial) {
            this.category = category;
            this.displayName = displayName;
            this.amount = amount;
            this.currency = currency;
            this.cost = cost;
            this.iconMaterial = iconMaterial;
        }
    }

    /** Mode-specific price for a non-tool item. Big mode only changes labelled entries. */
    public static Price price(Item item, boolean bigMode) {
        if (bigMode) {
            switch (item) {
                case DIAMOND_SWORD:
                    return new Price(Currency.EMERALD, 3);
                case TNT:
                    return new Price(Currency.GOLD, 8);
                case WATER_BUCKET:
                    return new Price(Currency.GOLD, 3);
                case SPONGE:
                    return new Price(Currency.GOLD, 3);
                default:
                    break;
            }
        }
        return new Price(item.currency, item.cost);
    }

    public static List<Item> items(Category category) {
        List<Item> result = new ArrayList<>();
        for (Item item : Item.values()) {
            if (item.category == category) {
                result.add(item);
            }
        }
        return result;
    }

    public static final int QUICK_BUY_SLOTS = 21;

    private static final Item[] DEFAULT_QUICK_BUY = {
            Item.WOOL, Item.STONE_SWORD, Item.CHAINMAIL_ARMOR, Item.PICKAXE,
            Item.BOW, Item.SPEED_POTION, Item.TNT,
            Item.OAK_PLANKS, Item.IRON_SWORD, Item.IRON_ARMOR, Item.SHEARS,
            Item.ARROW, Item.JUMP_POTION, Item.WATER_BUCKET,
            Item.HARDENED_CLAY, Item.GOLDEN_APPLE, Item.FIREBALL,
            Item.ENDER_PEARL, Item.AXE, Item.INVISIBILITY_POTION, null
    };

    /** Default 2020 Quick Buy layout ({@link #QUICK_BUY_SLOTS} slots, last slot empty). */
    public static Item[] defaultQuickBuy() {
        return java.util.Arrays.copyOf(DEFAULT_QUICK_BUY, QUICK_BUY_SLOTS);
    }

    public static int armorTier(Item item) {
        return switch (item) {
            case CHAINMAIL_ARMOR -> 1;
            case IRON_ARMOR -> 2;
            case DIAMOND_ARMOR -> 3;
            case NETHERITE_ARMOR -> 4;
            default -> 0;
        };
    }

    public static boolean isTool(Item item) {
        return item == Item.PICKAXE || item == Item.AXE;
    }
}
