package org.screamingsandals.bedwars.custom;

import org.bukkit.configuration.file.FileConfiguration;

import java.util.Set;
import java.util.regex.Pattern;

/**
 * Typed view over config.yml so every subsystem reads the same defaults.
 */
public final class PluginSettings {

    /** Legacy proxy channel accepted verbatim by Bukkit's plugin messenger. */
    public static final String DEFAULT_LOBBY_CHANNEL = "BungeeCord";
    private static final Pattern NAMESPACED_PLUGIN_CHANNEL =
            Pattern.compile("[a-z0-9_.-]+:[a-z0-9/._-]+");
    private static final Set<String> RESERVED_PLUGIN_CHANNELS =
            Set.of("minecraft:register", "minecraft:unregister");
    /** Same default and system property as Paper's Messenger.MAX_CHANNEL_SIZE. */
    static final int MAX_CHANNEL_LENGTH = Integer.getInteger("paper.maxCustomChannelName", 32767);

    public final int initialRating;
    public final int killPoints;
    public final int finalKillPoints;
    public final int bedBreakPoints;
    public final int winPoints;

    public final int countdown2;
    public final int countdown4;
    public final int countdown6;
    public final int countdown8;
    public final int maxPlayers;

    public final String lobbyServer;
    public String lobbyChannel;
    public boolean lobbyChannelInvalid;
    public final String scoreboardServer;
    public final boolean tabListEnabled;

    private PluginSettings(FileConfiguration config) {
        this.initialRating = config.getInt("rating.initial", 1000);
        this.killPoints = config.getInt("rating.kill", 1);
        this.finalKillPoints = config.getInt("rating.final-kill", 4);
        this.bedBreakPoints = config.getInt("rating.bed-break", 8);
        this.winPoints = config.getInt("rating.win", 20);

        this.countdown2 = Math.max(1, config.getInt("queue.countdown-2", 180));
        this.countdown4 = Math.max(1, config.getInt("queue.countdown-4", 60));
        this.countdown6 = Math.max(1, config.getInt("queue.countdown-6", 30));
        this.countdown8 = Math.max(1, config.getInt("queue.countdown-8", 10));
        this.maxPlayers = Math.max(2, config.getInt("queue.max-players", 8));

        String configuredLobbyServer = config.getString("lobby.server", "lobby");
        this.lobbyServer = configuredLobbyServer == null ? "" : configuredLobbyServer.trim();
        String configuredChannel = config.getString("lobby.channel", DEFAULT_LOBBY_CHANNEL);
        String trimmedChannel = configuredChannel == null ? "" : configuredChannel.trim();
        this.lobbyChannel = normalizeLobbyChannel(trimmedChannel);
        this.lobbyChannelInvalid = !trimmedChannel.isEmpty()
                && !"BungeeCord".equalsIgnoreCase(trimmedChannel)
                && !isValidPluginChannel(trimmedChannel);
        this.scoreboardServer = config.getString("hud.server-address", "§6§l何意味");
        this.tabListEnabled = config.getBoolean("hud.tablist", false);
    }

    public static boolean isValidPluginChannel(String channel) {
        if (channel == null || channel.isEmpty()) {
            return false;
        }
        if (channel.length() > MAX_CHANNEL_LENGTH) {
            return false;
        }
        if (DEFAULT_LOBBY_CHANNEL.equals(channel)) {
            return true;
        }
        if (RESERVED_PLUGIN_CHANNELS.contains(channel)) {
            return false;
        }
        return NAMESPACED_PLUGIN_CHANNEL.matcher(channel).matches();
    }

    static String normalizeLobbyChannel(String configured) {
        if (configured == null || configured.isBlank()) {
            return DEFAULT_LOBBY_CHANNEL;
        }
        String trimmed = configured.trim();
        if (DEFAULT_LOBBY_CHANNEL.equalsIgnoreCase(trimmed)) {
            return DEFAULT_LOBBY_CHANNEL;
        }
        return isValidPluginChannel(trimmed) ? trimmed : DEFAULT_LOBBY_CHANNEL;
    }

    public static PluginSettings load(FileConfiguration config) {
        return new PluginSettings(config);
    }

    /**
     * Hypixel-style waiting countdown: 1v1 (2 players) 180s, 2v2 (4 players)
     * 60s, 3v3 (6 players) 30s, 4v4 (8 players) 10s. Odd counts use the lower
     * even threshold.
     */
    public int countdownForPlayers(int players) {
        return countdownForPlayers(players, countdown2, countdown4, countdown6, countdown8);
    }

    public static int countdownForPlayers(int players, int c2, int c4, int c6, int c8) {
        if (players <= 2) {
            return c2;
        }
        if (players <= 4) {
            return c4;
        }
        if (players <= 6) {
            return c6;
        }
        return c8;
    }

    /**
     * Last 10 seconds tick every second; longer waits announce at 15s and
     * every 30s (30, 60, 90, 120, ...).
     */
    public static boolean shouldAnnounceCountdown(int seconds) {
        if (seconds <= 0) {
            return false;
        }
        if (seconds <= 10) {
            return true;
        }
        return seconds == 15 || seconds % 30 == 0;
    }

    /**
     * Parses "x;y;z;yaw;pitch" (also accepts "x;y;z") into a five-element array.
     */
    public static double[] parseLocation(String text, double[] fallback) {
        if (text == null || text.isBlank()) {
            return fallback.clone();
        }
        String[] parts = text.trim().split(";");
        if (parts.length != 3 && parts.length != 5) {
            return fallback.clone();
        }
        double[] result = fallback.clone();
        try {
            for (int i = 0; i < parts.length; i++) {
                result[i] = Double.parseDouble(parts[i].trim());
            }
        } catch (NumberFormatException ex) {
            return fallback.clone();
        }
        if (parts.length == 3) {
            result[3] = 0.0;
            result[4] = 0.0;
        }
        return result;
    }
}
