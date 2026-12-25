package org.screamingsandals.bedwars.custom;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class ShopCatalogTest {

    @Test
    void bigModeOnlyChangesLabelledPrices() {
        assertPrice(ShopCatalog.Item.TNT, ShopCatalog.Currency.GOLD, 4, 8);
        assertPrice(ShopCatalog.Item.WATER_BUCKET, ShopCatalog.Currency.GOLD, 2, 3);
        assertPrice(ShopCatalog.Item.SPONGE, ShopCatalog.Currency.GOLD, 2, 3);
        assertPrice(ShopCatalog.Item.DIAMOND_SWORD, ShopCatalog.Currency.EMERALD, 4, 3);
        assertPrice(ShopCatalog.Item.NETHERITE_SWORD, ShopCatalog.Currency.EMERALD, 8, 8);
        assertPrice(ShopCatalog.Item.MACE, ShopCatalog.Currency.EMERALD, 10, 10);
        assertPrice(ShopCatalog.Item.NETHERITE_ARMOR, ShopCatalog.Currency.EMERALD, 16, 16);
        assertPrice(ShopCatalog.Item.WIND_CHARGE, ShopCatalog.Currency.IRON, 64, 64);
        assertPrice(ShopCatalog.Item.WOOL, ShopCatalog.Currency.IRON, 4, 4);
        assertPrice(ShopCatalog.Item.IRON_SWORD, ShopCatalog.Currency.GOLD, 7, 7);
        assertPrice(ShopCatalog.Item.ARROW, ShopCatalog.Currency.GOLD, 2, 2);
        assertPrice(ShopCatalog.Item.PUNCH_BOW, ShopCatalog.Currency.EMERALD, 6, 6);
        assertEquals(4, ShopCatalog.Item.SPONGE.amount);
    }

    private void assertPrice(ShopCatalog.Item item, ShopCatalog.Currency currency, int smallCost, int bigCost) {
        ShopCatalog.Price small = ShopCatalog.price(item, false);
        ShopCatalog.Price big = ShopCatalog.price(item, true);
        assertEquals(currency, small.currency);
        assertEquals(smallCost, small.cost);
        assertEquals(currency, big.currency);
        assertEquals(bigCost, big.cost);
    }

    @Test
    void toolTierTablesMatchHypixelPricing() {
        assertEquals(4, ShopCatalog.PICKAXES.length);
        assertTier(ShopCatalog.PICKAXES[0], "WOODEN_PICKAXE", ShopCatalog.Currency.IRON, 10, 1, 0);
        assertTier(ShopCatalog.PICKAXES[1], "IRON_PICKAXE", ShopCatalog.Currency.IRON, 10, 2, 0);
        assertTier(ShopCatalog.PICKAXES[2], "GOLDEN_PICKAXE", ShopCatalog.Currency.GOLD, 3, 3, 2);
        assertTier(ShopCatalog.PICKAXES[3], "DIAMOND_PICKAXE", ShopCatalog.Currency.GOLD, 6, 3, 0);

        assertEquals(4, ShopCatalog.AXES.length);
        assertTier(ShopCatalog.AXES[0], "WOODEN_AXE", ShopCatalog.Currency.IRON, 24, 1, 0);
        assertTier(ShopCatalog.AXES[1], "STONE_AXE", ShopCatalog.Currency.GOLD, 6, 1, 0);
        assertTier(ShopCatalog.AXES[2], "IRON_AXE", ShopCatalog.Currency.GOLD, 12, 2, 0);
        assertTier(ShopCatalog.AXES[3], "DIAMOND_AXE", ShopCatalog.Currency.EMERALD, 3, 3, 0);
    }

    private void assertTier(ShopCatalog.ToolTier tier, String material, ShopCatalog.Currency currency,
                            int cost, int efficiency, int sharpness) {
        assertEquals(material, tier.material);
        assertEquals(currency, tier.currency);
        assertEquals(cost, tier.cost);
        assertEquals(efficiency, tier.efficiency);
        assertEquals(sharpness, tier.sharpness);
    }

    @Test
    void defaultQuickBuyHas21FixedSlots() {
        ShopCatalog.Item[] quickBuy = ShopCatalog.defaultQuickBuy();
        assertEquals(21, quickBuy.length);
        assertSame(ShopCatalog.Item.WOOL, quickBuy[0]);
        assertSame(ShopCatalog.Item.STONE_SWORD, quickBuy[1]);
        assertSame(ShopCatalog.Item.CHAINMAIL_ARMOR, quickBuy[2]);
        assertSame(ShopCatalog.Item.PICKAXE, quickBuy[3]);
        assertSame(ShopCatalog.Item.SHEARS, quickBuy[10]);
        assertSame(ShopCatalog.Item.WATER_BUCKET, quickBuy[13]);
        assertSame(ShopCatalog.Item.FIREBALL, quickBuy[16]);
        assertSame(ShopCatalog.Item.AXE, quickBuy[18]);
        assertSame(ShopCatalog.Item.INVISIBILITY_POTION, quickBuy[19]);
        assertNull(quickBuy[20]);
    }

    @Test
    void categoriesAndItemsCoverShop() {
        assertEquals(8, ShopCatalog.Category.values().length);
        assertEquals(7, ShopCatalog.items(ShopCatalog.Category.BLOCKS).size());
        assertEquals(7, ShopCatalog.items(ShopCatalog.Category.MELEE).size());
        assertEquals("击退棒", ShopCatalog.Item.KNOCKBACK_STICK.displayName);
        assertEquals("盾牌", ShopCatalog.Item.SHIELD.displayName);
        assertEquals(ShopCatalog.Currency.EMERALD, ShopCatalog.price(ShopCatalog.Item.SHIELD, false).currency);
        assertEquals(1, ShopCatalog.price(ShopCatalog.Item.SHIELD, false).cost);
        assertEquals(4, ShopCatalog.items(ShopCatalog.Category.ARMOR).size());
        assertEquals(3, ShopCatalog.items(ShopCatalog.Category.TOOLS).size());
        assertEquals(4, ShopCatalog.items(ShopCatalog.Category.RANGED).size());
        assertEquals(3, ShopCatalog.items(ShopCatalog.Category.POTIONS).size());
        assertEquals(11, ShopCatalog.items(ShopCatalog.Category.UTILITY).size());
        List<ShopCatalog.Item> utility = ShopCatalog.items(ShopCatalog.Category.UTILITY);
        assertEquals(ShopCatalog.Item.GOLDEN_APPLE, utility.get(0));
        assertEquals(ShopCatalog.Item.SPONGE, utility.get(9));
        assertEquals(1, ShopCatalog.armorTier(ShopCatalog.Item.CHAINMAIL_ARMOR));
        assertEquals(2, ShopCatalog.armorTier(ShopCatalog.Item.IRON_ARMOR));
        assertEquals(3, ShopCatalog.armorTier(ShopCatalog.Item.DIAMOND_ARMOR));
        assertEquals(4, ShopCatalog.armorTier(ShopCatalog.Item.NETHERITE_ARMOR));
    }
}
