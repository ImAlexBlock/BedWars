package org.screamingsandals.bedwars.custom;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Per-player Quick Buy layouts persisted to a small YAML file.
 *
 * <p>Each layout has {@link ShopCatalog#QUICK_BUY_SLOTS} slots; a {@code null}
 * slot is empty and serialized as {@code -}. Players without a stored layout
 * get the default layout.</p>
 */
public class QuickBuyStore {

    private final File file;
    private final Map<UUID, ShopCatalog.Item[]> players = new LinkedHashMap<>();

    public QuickBuyStore(File file) {
        this.file = file;
        load();
    }

    public ShopCatalog.Item[] get(UUID id) {
        if (id == null) {
            return ShopCatalog.defaultQuickBuy();
        }
        ShopCatalog.Item[] stored = players.get(id);
        if (stored == null) {
            return ShopCatalog.defaultQuickBuy();
        }
        return stored.clone();
    }

    public void setSlot(UUID id, int slot, ShopCatalog.Item item) {
        if (id == null || slot < 0 || slot >= ShopCatalog.QUICK_BUY_SLOTS) {
            return;
        }
        ShopCatalog.Item[] layout = players.get(id);
        ShopCatalog.Item[] updated = layout == null
                ? ShopCatalog.defaultQuickBuy()
                : layout.clone();
        updated[slot] = item;
        players.put(id, updated);
        save();
    }

    public void save() {
        StringBuilder out = new StringBuilder("players:\n");
        for (Map.Entry<UUID, ShopCatalog.Item[]> entry : players.entrySet()) {
            out.append("  ").append(entry.getKey()).append(":\n");
            out.append("    slots: \"");
            ShopCatalog.Item[] layout = entry.getValue();
            for (int i = 0; i < ShopCatalog.QUICK_BUY_SLOTS; i++) {
                if (i > 0) {
                    out.append(',');
                }
                ShopCatalog.Item item = layout != null && i < layout.length ? layout[i] : null;
                out.append(item == null ? "-" : item.name());
            }
            out.append("\"\n");
        }
        try {
            File parent = file.getParentFile();
            if (parent != null) {
                parent.mkdirs();
            }
            Files.writeString(file.toPath(), out.toString(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            System.err.println("BedWarsMatch: failed to save quick buy layout to " + file + ": " + ex.getMessage());
        }
    }

    private void load() {
        if (!file.isFile()) {
            return;
        }
        try {
            List<String> lines = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
            UUID current = null;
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
                        current = UUID.fromString(uuidText);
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
                    if (!key.equals("slots")) {
                        continue;
                    }
                    String value = unquote(trimmed.substring(colon + 1).trim());
                    players.put(current, parseSlots(value));
                }
            }
        } catch (IOException ex) {
            System.err.println("BedWarsMatch: failed to load quick buy layout from " + file + ": " + ex.getMessage());
        }
    }

    private static ShopCatalog.Item[] parseSlots(String value) {
        ShopCatalog.Item[] layout = new ShopCatalog.Item[ShopCatalog.QUICK_BUY_SLOTS];
        if (value == null || value.isEmpty()) {
            return layout;
        }
        String[] parts = value.split(",", -1);
        for (int i = 0; i < ShopCatalog.QUICK_BUY_SLOTS && i < parts.length; i++) {
            String token = parts[i].trim();
            if (token.isEmpty() || token.equals("-")) {
                continue;
            }
            try {
                layout[i] = ShopCatalog.Item.valueOf(token);
            } catch (IllegalArgumentException ex) {
                layout[i] = null;
            }
        }
        return layout;
    }

    private static String unquote(String value) {
        if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }
}
