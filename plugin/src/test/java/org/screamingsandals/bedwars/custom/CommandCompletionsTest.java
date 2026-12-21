package org.screamingsandals.bedwars.custom;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandCompletionsTest {

    @Test
    void queueSubcommandsFollowPlayerAndAdminPermissions() {
        assertEquals(List.of("leave", "stats", "top"), CommandCompletions.queueSubcommands(true, false, ""));
        assertEquals(List.of("leave", "stats", "top", "force"), CommandCompletions.queueSubcommands(true, true, ""));
        assertEquals(List.of("stats", "top", "force"), CommandCompletions.queueSubcommands(false, true, ""));
        assertEquals(List.of("stats"), CommandCompletions.queueSubcommands(true, false, "s"));
        assertEquals(List.of("force"), CommandCompletions.queueSubcommands(true, true, "F"));
        assertEquals(List.of(), CommandCompletions.queueSubcommands(true, false, "force"));
        assertEquals(List.of(), CommandCompletions.queueSubcommands(true, true, "unknown"));
    }

    @Test
    void statsPlayerNamesAreFilteredCaseInsensitivelyAndSorted() {
        List<String> online = List.of("FullDisaber", "ImAlexBlock", "alexTwo");
        assertEquals(List.of("alexTwo", "FullDisaber", "ImAlexBlock"),
                CommandCompletions.playerNames(online, ""));
        assertEquals(List.of("alexTwo"),
                CommandCompletions.playerNames(online, "a"));
        assertEquals(List.of("FullDisaber"),
                CommandCompletions.playerNames(online, "f"));
        assertEquals(List.of("ImAlexBlock"),
                CommandCompletions.playerNames(online, "imalex"));
        assertEquals(List.of(), CommandCompletions.playerNames(online, "zzz"));
    }

    @Test
    void bwStartCommandRecognitionRequiresExactAdminSyntax() {
        assertTrue(CommandCompletions.isBwStartCommand("/bw start"));
        assertTrue(CommandCompletions.isBwStartCommand("  /BW   START  "));
        assertTrue(CommandCompletions.isBwStartCommand("/bedwars start"));
        assertFalse(CommandCompletions.isBwStartCommand("/bw start now"));
        assertFalse(CommandCompletions.isBwStartCommand("/bw admin"));
        assertFalse(CommandCompletions.isBwStartCommand("/bwqueue start"));
        assertFalse(CommandCompletions.isBwStartCommand("bw start"));
    }

    @Test
    void bwStartCompletionOnlyAugmentsAdminCommandPrefixes() {
        List<String> base = new ArrayList<>(List.of("admin", "help"));
        List<String> withStart = CommandCompletions.addBwStartCompletion(true, "/bw ", base);
        assertEquals(List.of("admin", "help", "start"), withStart);
        assertEquals(List.of("start"),
                CommandCompletions.addBwStartCompletion(true, "/bw st", List.of()));
        assertEquals(List.of("start"),
                CommandCompletions.addBwStartCompletion(true, "/bedwars ", List.of()));
        assertSame(base, CommandCompletions.addBwStartCompletion(false, "/bw ", base));
        assertSame(base, CommandCompletions.addBwStartCompletion(true, "/bw admin ", base));
        assertSame(base, CommandCompletions.addBwStartCompletion(true, "/bwqueue ", base));
        assertSame(base, CommandCompletions.addBwStartCompletion(true, "/bw zz", base));
        assertEquals(List.of("start"),
                CommandCompletions.addBwStartCompletion(true, "/bw   st", List.of()));
        List<String> existing = List.of("start", "admin");
        assertSame(existing, CommandCompletions.addBwStartCompletion(true, "/bw ", existing));
    }
}
