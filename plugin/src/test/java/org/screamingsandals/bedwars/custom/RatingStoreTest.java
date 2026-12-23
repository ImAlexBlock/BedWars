package org.screamingsandals.bedwars.custom;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RatingStoreTest {

    private static final int INITIAL = 1000;
    private static final int KILL = 1;
    private static final int FINAL_KILL = 4;
    private static final int BED_BREAK = 8;
    private static final int WIN = 20;

    private RatingStore newStore(Path dir) {
        return new RatingStore(dir.resolve("players.yml").toFile(), INITIAL, KILL, FINAL_KILL, BED_BREAK, WIN);
    }

    @Test
    void deltasAndCumulativeStats(@TempDir Path dir) {
        RatingStore store = newStore(dir);
        UUID id = UUID.randomUUID();

        RatingStore.PlayerData data = store.get(id);
        assertEquals(INITIAL, data.getRating());
        assertEquals(0, data.getKills());
        assertEquals(0, data.getFinalKills());
        assertEquals(0, data.getBedBreaks());
        assertEquals(0, data.getWins());
        assertEquals(1, data.getBedwarsLevel());
        assertEquals(500L, data.getBedwarsExp());
        assertEquals(1_000L, data.getBedwarsExpRequired());

        assertEquals(KILL, store.addKill(id, false));
        assertEquals(INITIAL + KILL, store.get(id).getRating());
        assertEquals(1, store.get(id).getKills());
        assertEquals(0, store.get(id).getFinalKills());

        // Final kill adds only the final-kill weight, never also the normal kill weight.
        assertEquals(FINAL_KILL, store.addKill(id, true));
        assertEquals(INITIAL + KILL + FINAL_KILL, store.get(id).getRating());
        assertEquals(1, store.get(id).getKills());
        assertEquals(1, store.get(id).getFinalKills());

        assertEquals(BED_BREAK, store.addBedBreak(id));
        assertEquals(INITIAL + KILL + FINAL_KILL + BED_BREAK, store.get(id).getRating());
        assertEquals(1, store.get(id).getBedBreaks());

        assertEquals(WIN, store.addWin(id));
        assertEquals(INITIAL + KILL + FINAL_KILL + BED_BREAK + WIN, store.get(id).getRating());
        assertEquals(1, store.get(id).getWins());
    }

    @Test
    void persistedValuesReload(@TempDir Path dir) {
        RatingStore store = newStore(dir);
        UUID id = UUID.randomUUID();
        store.setName(id, "Alice");
        store.addKill(id, false);
        store.addKill(id, true);
        store.addBedBreak(id);
        store.addWin(id);
        store.save();

        RatingStore reloaded = newStore(dir);
        RatingStore.PlayerData data = reloaded.get(id);
        assertEquals("Alice", data.getName());
        assertEquals(INITIAL + KILL + FINAL_KILL + BED_BREAK + WIN, data.getRating());
        assertEquals(1, data.getKills());
        assertEquals(1, data.getFinalKills());
        assertEquals(1, data.getBedBreaks());
        assertEquals(1, data.getWins());
    }

    @Test
    void topAndFindByName(@TempDir Path dir) {
        RatingStore store = newStore(dir);
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID c = UUID.randomUUID();
        store.setName(a, "Alice");
        store.setName(b, "Bob");
        store.setName(c, "Carol");
        store.addWin(a);
        store.addWin(a);
        store.addWin(b);
        store.addBedBreak(c);

        List<RatingStore.PlayerData> top = store.top(2);
        assertEquals(2, top.size());
        assertEquals(a, top.get(0).getUuid());
        assertEquals(1040, top.get(0).getRating());
        assertEquals(b, top.get(1).getUuid());
        assertEquals(1020, top.get(1).getRating());

        assertNotNull(store.findByName("alice"));
        assertEquals(a, store.findByName("ALICE").getUuid());
        assertNull(store.findByName("Nobody"));
        assertTrue(store.top(10).size() == 3);
    }
}
