package org.screamingsandals.bedwars.custom;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class QuickBuyStoreTest {

    @Test
    void missingFileReturnsCopyOfDefaultLayout(@TempDir Path dir) {
        QuickBuyStore store = new QuickBuyStore(dir.resolve("quickbuy.yml").toFile());
        UUID id = UUID.randomUUID();

        ShopCatalog.Item[] first = store.get(id);
        ShopCatalog.Item[] expected = ShopCatalog.defaultQuickBuy();
        assertArrayEquals(expected, first);

        first[0] = ShopCatalog.Item.TNT;
        first[20] = ShopCatalog.Item.WOOL;
        assertArrayEquals(expected, store.get(id));
        assertSame(ShopCatalog.Item.WOOL, store.get(id)[0]);
        assertNull(store.get(id)[20]);

        assertArrayEquals(expected, store.get(null));
    }

    @Test
    void setSlotPersistsAllSlotsIncludingNulls(@TempDir Path dir) {
        Path file = dir.resolve("quickbuy.yml");
        QuickBuyStore store = new QuickBuyStore(file.toFile());
        UUID id = UUID.randomUUID();
        store.setSlot(id, 0, null);
        store.setSlot(id, 3, ShopCatalog.Item.TNT);
        store.setSlot(id, 20, ShopCatalog.Item.WOOL);
        store.save();

        ShopCatalog.Item[] expected = ShopCatalog.defaultQuickBuy();
        expected[0] = null;
        expected[3] = ShopCatalog.Item.TNT;
        expected[20] = ShopCatalog.Item.WOOL;

        QuickBuyStore reloaded = new QuickBuyStore(file.toFile());
        ShopCatalog.Item[] loaded = reloaded.get(id);
        assertEquals(ShopCatalog.QUICK_BUY_SLOTS, loaded.length);
        assertArrayEquals(expected, loaded);

        reloaded.setSlot(id, -1, ShopCatalog.Item.TNT);
        reloaded.setSlot(id, ShopCatalog.QUICK_BUY_SLOTS, ShopCatalog.Item.TNT);
        reloaded.setSlot(null, 0, null);
        assertArrayEquals(expected, reloaded.get(id));
    }

    @Test
    void malformedAndShortSlotListsAreTolerated(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("quickbuy.yml");
        UUID id = UUID.randomUUID();
        Files.writeString(file,
                "players:\n"
                        + "  " + id + ":\n"
                        + "    slots: \"WOOL,NOT_AN_ITEM,STONE_SWORD,-,TNT\"\n",
                StandardCharsets.UTF_8);

        QuickBuyStore store = new QuickBuyStore(file.toFile());
        ShopCatalog.Item[] loaded = store.get(id);
        assertEquals(ShopCatalog.QUICK_BUY_SLOTS, loaded.length);
        assertSame(ShopCatalog.Item.WOOL, loaded[0]);
        assertNull(loaded[1]);
        assertSame(ShopCatalog.Item.STONE_SWORD, loaded[2]);
        assertNull(loaded[3]);
        assertSame(ShopCatalog.Item.TNT, loaded[4]);
        for (int i = 5; i < ShopCatalog.QUICK_BUY_SLOTS; i++) {
            assertNull(loaded[i]);
        }
    }

    @Test
    void extraSlotFieldsAreTruncated(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("quickbuy.yml");
        UUID id = UUID.randomUUID();
        StringBuilder longList = new StringBuilder();
        for (int i = 0; i < ShopCatalog.QUICK_BUY_SLOTS + 4; i++) {
            if (i > 0) {
                longList.append(',');
            }
            longList.append("WOOL");
        }
        Files.writeString(file,
                "players:\n"
                        + "  " + id + ":\n"
                        + "    slots: \"" + longList + "\"\n",
                StandardCharsets.UTF_8);

        QuickBuyStore store = new QuickBuyStore(file.toFile());
        ShopCatalog.Item[] loaded = store.get(id);
        assertEquals(ShopCatalog.QUICK_BUY_SLOTS, loaded.length);
        for (ShopCatalog.Item item : loaded) {
            assertSame(ShopCatalog.Item.WOOL, item);
        }
    }
}
