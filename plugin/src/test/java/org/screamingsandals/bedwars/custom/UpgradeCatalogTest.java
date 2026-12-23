package org.screamingsandals.bedwars.custom;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class UpgradeCatalogTest {

    @Test
    void upgradeCostsMatchSmallAndBigMode() {
        UpgradeCatalog.Upgrade sharpness = UpgradeCatalog.Upgrade.SHARPNESS;
        assertEquals(1, sharpness.maxLevel());
        assertEquals(4, sharpness.cost(1, false));
        assertEquals(8, sharpness.cost(1, true));

        UpgradeCatalog.Upgrade protection = UpgradeCatalog.Upgrade.PROTECTION;
        assertEquals(4, protection.maxLevel());
        assertArrayEquals(new int[]{2, 4, 8, 16},
                costs(protection, false, protection.maxLevel()));
        assertArrayEquals(new int[]{5, 10, 20, 30},
                costs(protection, true, protection.maxLevel()));

        UpgradeCatalog.Upgrade haste = UpgradeCatalog.Upgrade.HASTE;
        assertEquals(2, haste.maxLevel());
        assertArrayEquals(new int[]{2, 4}, costs(haste, false, haste.maxLevel()));
        assertArrayEquals(new int[]{4, 6}, costs(haste, true, haste.maxLevel()));

        UpgradeCatalog.Upgrade forge = UpgradeCatalog.Upgrade.FORGE;
        assertEquals(4, forge.maxLevel());
        assertArrayEquals(new int[]{2, 4, 6, 8}, costs(forge, false, forge.maxLevel()));
        assertArrayEquals(new int[]{4, 8, 12, 16}, costs(forge, true, forge.maxLevel()));

        UpgradeCatalog.Upgrade healPool = UpgradeCatalog.Upgrade.HEAL_POOL;
        assertEquals(1, healPool.maxLevel());
        assertEquals(1, healPool.cost(1, false));
        assertEquals(3, healPool.cost(1, true));

        UpgradeCatalog.Upgrade dragonBuff = UpgradeCatalog.Upgrade.DRAGON_BUFF;
        assertEquals(1, dragonBuff.maxLevel());
        assertEquals(5, dragonBuff.cost(1, false));
        assertEquals(5, dragonBuff.cost(1, true));
    }

    private int[] costs(UpgradeCatalog.Upgrade upgrade, boolean big, int levels) {
        int[] result = new int[levels];
        for (int level = 1; level <= levels; level++) {
            result[level - 1] = upgrade.cost(level, big);
        }
        return result;
    }

    @Test
    void trapCostsAndQueueLimit() {
        assertEquals(3, UpgradeCatalog.MAX_TRAPS);
        assertEquals(1, UpgradeCatalog.trapCost(0));
        assertEquals(2, UpgradeCatalog.trapCost(1));
        assertEquals(4, UpgradeCatalog.trapCost(2));
        assertEquals(4, UpgradeCatalog.trapCost(3));
        assertEquals("陷阱！", UpgradeCatalog.Trap.TRAP.displayName);
        assertEquals("反击陷阱", UpgradeCatalog.Trap.COUNTER.displayName);
        assertEquals("警报陷阱", UpgradeCatalog.Trap.ALARM.displayName);
        assertEquals("挖掘疲劳陷阱", UpgradeCatalog.Trap.FATIGUE.displayName);
        assertSame(UpgradeCatalog.Trap.ALARM, UpgradeCatalog.trapById("alarm"));
        assertNull(UpgradeCatalog.trapById("missing"));
    }

    @Test
    void forgeAndUpgradeNamesAreChinese() {
        UpgradeCatalog.Upgrade forge = UpgradeCatalog.Upgrade.FORGE;
        assertEquals("铁锻炉", forge.purchaseName(1));
        assertEquals("金锻炉", forge.purchaseName(2));
        assertEquals("绿宝石锻炉", forge.purchaseName(3));
        assertEquals("熔岩锻炉", forge.purchaseName(4));
        assertEquals("+50% 资源", UpgradeCatalog.forgeDescription(1));
        assertEquals("+100% 资源", UpgradeCatalog.forgeDescription(2));
        assertEquals("生成绿宝石", UpgradeCatalog.forgeDescription(3));
        assertEquals("+200% 资源", UpgradeCatalog.forgeDescription(4));

        assertEquals("锋利之剑", UpgradeCatalog.Upgrade.SHARPNESS.displayName);
        assertEquals("强化护甲", UpgradeCatalog.Upgrade.PROTECTION.displayName);
        assertEquals("疯狂矿工", UpgradeCatalog.Upgrade.HASTE.displayName);
        assertEquals("治疗池", UpgradeCatalog.Upgrade.HEAL_POOL.displayName);
        assertEquals("全队剑与斧永久获得锋利 I！", UpgradeCatalog.Upgrade.SHARPNESS.description);
        assertEquals("全队护甲永久获得保护 I/II/III/IV！", UpgradeCatalog.Upgrade.PROTECTION.description);
        assertEquals("全队永久获得急迫 I/II！", UpgradeCatalog.Upgrade.HASTE.description);
        assertEquals("在己方基地内持续获得生命恢复效果！", UpgradeCatalog.Upgrade.HEAL_POOL.description);
    }
}
