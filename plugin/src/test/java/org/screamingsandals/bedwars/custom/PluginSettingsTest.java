package org.screamingsandals.bedwars.custom;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PluginSettingsTest {

    @Test
    void waitingCountdownScalesByPlayerCount() {
        assertEquals(180, PluginSettings.countdownForPlayers(2, 180, 60, 30, 10));
        assertEquals(60, PluginSettings.countdownForPlayers(4, 180, 60, 30, 10));
        assertEquals(30, PluginSettings.countdownForPlayers(6, 180, 60, 30, 10));
        assertEquals(10, PluginSettings.countdownForPlayers(8, 180, 60, 30, 10));
        assertEquals(180, PluginSettings.countdownForPlayers(1, 180, 60, 30, 10));
        assertEquals(60, PluginSettings.countdownForPlayers(3, 180, 60, 30, 10));
        assertEquals(30, PluginSettings.countdownForPlayers(5, 180, 60, 30, 10));
        assertEquals(10, PluginSettings.countdownForPlayers(7, 180, 60, 30, 10));
    }

    @Test
    void countdownAnnouncementsOnlyAtMilestonesAndFinalTenSeconds() {
        for (int s = 1; s <= 10; s++) {
            assertTrue(PluginSettings.shouldAnnounceCountdown(s), "last ten seconds: " + s);
        }
        assertTrue(PluginSettings.shouldAnnounceCountdown(15));
        for (int s = 30; s <= 300; s += 30) {
            assertTrue(PluginSettings.shouldAnnounceCountdown(s), "30s milestone: " + s);
        }
        for (int s : new int[]{11, 12, 13, 14, 16, 17, 20, 25, 29, 31, 45, 59, 61, 179}) {
            assertFalse(PluginSettings.shouldAnnounceCountdown(s), "quiet second: " + s);
        }
        assertFalse(PluginSettings.shouldAnnounceCountdown(0));
    }

    @Test
    void lobbyChannelFallsBackForInvalidNamesAndKeepsValidOverrides() {
        assertEquals("BungeeCord", PluginSettings.normalizeLobbyChannel("BungeeCord"));
        assertEquals("BungeeCord", PluginSettings.normalizeLobbyChannel("bungeecord"));
        assertEquals("BungeeCord", PluginSettings.normalizeLobbyChannel("mychannel"));
        assertEquals("BungeeCord", PluginSettings.normalizeLobbyChannel("My:Channel"));
        assertEquals("BungeeCord", PluginSettings.normalizeLobbyChannel("  "));
        assertEquals("BungeeCord", PluginSettings.normalizeLobbyChannel(null));
        assertEquals("myproxy:lobby", PluginSettings.normalizeLobbyChannel(" myproxy:lobby "));
        assertTrue(PluginSettings.isValidPluginChannel("myproxy:lobby"));
        assertFalse(PluginSettings.isValidPluginChannel("mychannel"));
        assertFalse(PluginSettings.isValidPluginChannel("minecraft:register"));
        assertFalse(PluginSettings.isValidPluginChannel("minecraft:unregister"));
        String tooLong = "proxy:" + "a".repeat(PluginSettings.MAX_CHANNEL_LENGTH);
        assertFalse(PluginSettings.isValidPluginChannel(tooLong));
        assertEquals("BungeeCord", PluginSettings.normalizeLobbyChannel("minecraft:register"));
        assertEquals("BungeeCord", PluginSettings.normalizeLobbyChannel(tooLong));
    }
}
