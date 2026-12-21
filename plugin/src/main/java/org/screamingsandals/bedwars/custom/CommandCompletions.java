package org.screamingsandals.bedwars.custom;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

final class CommandCompletions {

    private CommandCompletions() {
    }

    static List<String> queueSubcommands(boolean player, boolean admin, String prefix) {
        String lower = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
        List<String> result = new ArrayList<>();
        if (player && "leave".startsWith(lower)) {
            result.add("leave");
        }
        if ("stats".startsWith(lower)) {
            result.add("stats");
        }
        if ("top".startsWith(lower)) {
            result.add("top");
        }
        if (admin && "force".startsWith(lower)) {
            result.add("force");
        }
        return result;
    }

    static List<String> playerNames(Collection<String> names, String prefix) {
        String lower = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
        List<String> result = new ArrayList<>();
        for (String name : names) {
            if (name != null && name.toLowerCase(Locale.ROOT).startsWith(lower)) {
                result.add(name);
            }
        }
        result.sort(String.CASE_INSENSITIVE_ORDER);
        return result;
    }

    static boolean isBwStartCommand(String message) {
        if (message == null) {
            return false;
        }
        String trimmed = message.trim();
        if (!trimmed.startsWith("/")) {
            return false;
        }
        String[] parts = trimmed.substring(1).trim().split("\\s+");
        return parts.length == 2
                && (parts[0].equalsIgnoreCase("bw") || parts[0].equalsIgnoreCase("bedwars"))
                && parts[1].equalsIgnoreCase("start");
    }

    static List<String> addBwStartCompletion(boolean admin, String buffer, List<String> current) {
        if (!admin || buffer == null || !buffer.startsWith("/")) {
            return current;
        }
        String raw = buffer.substring(1).stripLeading();
        int separator = -1;
        for (int i = 0; i < raw.length(); i++) {
            if (Character.isWhitespace(raw.charAt(i))) {
                separator = i;
                break;
            }
        }
        if (separator < 0) {
            return current;
        }
        String command = raw.substring(0, separator);
        if (!command.equalsIgnoreCase("bw") && !command.equalsIgnoreCase("bedwars")) {
            return current;
        }
        String prefix = raw.substring(separator + 1).stripLeading();
        if (!prefix.isEmpty() && prefix.chars().anyMatch(Character::isWhitespace)) {
            return current;
        }
        prefix = prefix.toLowerCase(Locale.ROOT);
        if (!"start".startsWith(prefix)) {
            return current;
        }
        for (String completion : current) {
            if ("start".equalsIgnoreCase(completion)) {
                return current;
            }
        }
        List<String> result = new ArrayList<>(current);
        result.add("start");
        result.sort(String.CASE_INSENSITIVE_ORDER);
        return result;
    }
}
