package org.screamingsandals.bedwars.custom;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Persistent per-player ratings and match statistics.
 *
 * <p>Ratings are updated immediately in memory so the next match sees them, and
 * written to a small YAML file consumed by the plugin only.</p>
 */
public class RatingStore {

    public static final class PlayerData {
        private final UUID uuid;
        private String name;
        private int rating;
        private int kills;
        private int finalKills;
        private int bedBreaks;
        private int wins;

        private PlayerData(UUID uuid, String name, int rating) {
            this.uuid = uuid;
            this.name = name == null ? "" : name;
            this.rating = rating;
        }

        public UUID getUuid() {
            return uuid;
        }

        public String getName() {
            return name;
        }

        public int getRating() {
            return rating;
        }

        public int getKills() {
            return kills;
        }

        public int getFinalKills() {
            return finalKills;
        }

        public int getBedBreaks() {
            return bedBreaks;
        }

        public int getWins() {
            return wins;
        }

        /** Hypixel-style Bed Wars star derived from the existing rating as cumulative XP. */
        public int getBedwarsLevel() {
            return BedwarsLevels.levelForXp(Math.max(0, rating));
        }

        public long getBedwarsExp() {
            return BedwarsLevels.progressForXp(Math.max(0, rating));
        }

        public long getBedwarsExpRequired() {
            return BedwarsLevels.requiredForXp(Math.max(0, rating));
        }

        public String getBedwarsLevelBadge() {
            return BedwarsLevels.formatStar(getBedwarsLevel());
        }
    }

    private final File file;
    private final int initialRating;
    private final int killPoints;
    private final int finalKillPoints;
    private final int bedBreakPoints;
    private final int winPoints;
    private final Map<UUID, PlayerData> players = new LinkedHashMap<>();

    public RatingStore(File file, int initialRating, int killPoints, int finalKillPoints,
                       int bedBreakPoints, int winPoints) {
        this.file = file;
        this.initialRating = initialRating;
        this.killPoints = killPoints;
        this.finalKillPoints = finalKillPoints;
        this.bedBreakPoints = bedBreakPoints;
        this.winPoints = winPoints;
        load();
    }

    public PlayerData get(UUID uuid) {
        return players.computeIfAbsent(uuid, id -> new PlayerData(id, "", initialRating));
    }

    public void setName(UUID uuid, String name) {
        if (uuid == null || name == null || name.isBlank()) {
            return;
        }
        get(uuid).name = name;
    }

    /**
     * Adds the normal-kill or final-kill weight (never both) and increments the
     * matching counter. Returns the rating delta applied.
     */
    public int addKill(UUID uuid, boolean finalKill) {
        PlayerData data = get(uuid);
        if (finalKill) {
            data.finalKills++;
            data.rating += finalKillPoints;
            return finalKillPoints;
        }
        data.kills++;
        data.rating += killPoints;
        return killPoints;
    }

    /** Returns the rating delta applied. */
    public int addBedBreak(UUID uuid) {
        PlayerData data = get(uuid);
        data.bedBreaks++;
        data.rating += bedBreakPoints;
        return bedBreakPoints;
    }

    /** Returns the rating delta applied. */
    public int addWin(UUID uuid) {
        PlayerData data = get(uuid);
        data.wins++;
        data.rating += winPoints;
        return winPoints;
    }

    public PlayerData findByName(String name) {
        if (name == null) {
            return null;
        }
        for (PlayerData data : players.values()) {
            if (data.name != null && data.name.equalsIgnoreCase(name)) {
                return data;
            }
        }
        return null;
    }

    public List<PlayerData> top(int limit) {
        if (limit <= 0) {
            return List.of();
        }
        List<PlayerData> sorted = sortedAll();
        if (sorted.size() <= limit) {
            return sorted;
        }
        return new ArrayList<>(sorted.subList(0, limit));
    }

    /** 1-based rank of the player using the same ordering as {@link #top(int)}. */
    public int rankOf(UUID uuid) {
        if (uuid == null) {
            return 0;
        }
        get(uuid);
        List<PlayerData> sorted = sortedAll();
        for (int i = 0; i < sorted.size(); i++) {
            if (sorted.get(i).getUuid().equals(uuid)) {
                return i + 1;
            }
        }
        return sorted.size();
    }

    private List<PlayerData> sortedAll() {
        List<PlayerData> sorted = new ArrayList<>(players.values());
        sorted.sort(Comparator
                .comparingInt(PlayerData::getRating).reversed()
                .thenComparing(Comparator.comparingInt(PlayerData::getWins).reversed())
                .thenComparing(d -> d.getName() == null ? "" : d.getName(), String.CASE_INSENSITIVE_ORDER));
        return sorted;
    }

    public void save() {
        StringBuilder out = new StringBuilder("players:\n");
        for (PlayerData data : players.values()) {
            out.append("  ").append(data.uuid).append(":\n");
            out.append("    name: \"").append(escape(data.name == null ? "" : data.name)).append("\"\n");
            out.append("    rating: ").append(data.rating).append('\n');
            out.append("    kills: ").append(data.kills).append('\n');
            out.append("    final-kills: ").append(data.finalKills).append('\n');
            out.append("    bed-breaks: ").append(data.bedBreaks).append('\n');
            out.append("    wins: ").append(data.wins).append('\n');
        }
        try {
            File parent = file.getParentFile();
            if (parent != null) {
                parent.mkdirs();
            }
            Files.writeString(file.toPath(), out.toString(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            System.err.println("BedWarsMatch: failed to save ratings to " + file + ": " + ex.getMessage());
        }
    }

    private void load() {
        if (!file.isFile()) {
            return;
        }
        try {
            List<String> lines = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
            PlayerData current = null;
            for (String rawLine : lines) {
                if (rawLine == null || rawLine.isEmpty()) {
                    continue;
                }
                String trimmed = rawLine.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.equals("players:")) {
                    continue;
                }
                int indent = 0;
                while (indent < rawLine.length() && rawLine.charAt(indent) == ' ') {
                    indent++;
                }
                if (indent == 2 && trimmed.endsWith(":")) {
                    String uuidText = trimmed.substring(0, trimmed.length() - 1).trim();
                    try {
                        UUID uuid = UUID.fromString(uuidText);
                        current = new PlayerData(uuid, "", initialRating);
                        players.put(uuid, current);
                    } catch (IllegalArgumentException ex) {
                        current = null;
                    }
                    continue;
                }
                if (indent == 4 && current != null) {
                    int colon = trimmed.indexOf(':');
                    if (colon <= 0) {
                        continue;
                    }
                    String key = trimmed.substring(0, colon).trim();
                    String value = trimmed.substring(colon + 1).trim();
                    switch (key) {
                        case "name" -> current.name = unquote(value);
                        case "rating" -> current.rating = parseInt(value, current.rating);
                        case "kills" -> current.kills = parseInt(value, current.kills);
                        case "final-kills" -> current.finalKills = parseInt(value, current.finalKills);
                        case "bed-breaks" -> current.bedBreaks = parseInt(value, current.bedBreaks);
                        case "wins" -> current.wins = parseInt(value, current.wins);
                        default -> {
                            // Ignore unknown keys so the file can be extended safely.
                        }
                    }
                }
            }
        } catch (IOException ex) {
            System.err.println("BedWarsMatch: failed to load ratings from " + file + ": " + ex.getMessage());
        }
    }

    private static int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private static String escape(String value) {
        StringBuilder b = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\\' || c == '"') {
                b.append('\\');
            }
            b.append(c);
        }
        return b.toString();
    }

    private static String unquote(String value) {
        if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
            String inner = value.substring(1, value.length() - 1);
            StringBuilder b = new StringBuilder(inner.length());
            for (int i = 0; i < inner.length(); i++) {
                char c = inner.charAt(i);
                if (c == '\\' && i + 1 < inner.length()) {
                    b.append(inner.charAt(++i));
                } else {
                    b.append(c);
                }
            }
            return b.toString();
        }
        return value;
    }
}
