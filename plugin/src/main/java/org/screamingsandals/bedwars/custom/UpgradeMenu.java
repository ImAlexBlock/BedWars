package org.screamingsandals.bedwars.custom;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 45-slot "Upgrades & Traps" GUI.
 */
public class UpgradeMenu implements Listener {

    public static final int[] UPGRADE_SLOTS = {10, 11, 12, 19, 20, 21};
    public static final int[] TRAP_SLOTS = {14, 15, 16, 23};
    public static final int[] TRAP_QUEUE_SLOTS = {39, 40, 41};

    private static final UpgradeCatalog.Upgrade[] UPGRADE_ORDER = {
            UpgradeCatalog.Upgrade.SHARPNESS,
            UpgradeCatalog.Upgrade.PROTECTION,
            UpgradeCatalog.Upgrade.HASTE,
            UpgradeCatalog.Upgrade.FORGE,
            UpgradeCatalog.Upgrade.HEAL_POOL,
            UpgradeCatalog.Upgrade.DRAGON_BUFF,
    };

    private static final Material FILLER_MATERIAL = Material.GRAY_STAINED_GLASS_PANE;

    private static final class UpgradeHolder implements InventoryHolder {
        Inventory inventory;
        final Map<Integer, UpgradeCatalog.Upgrade> upgradesBySlot = new HashMap<>();
        final Map<Integer, UpgradeCatalog.Trap> trapsBySlot = new HashMap<>();

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final ShopService shopService;
    private final UpgradeService upgradeService;

    public UpgradeMenu(ShopService shopService, UpgradeService upgradeService) {
        this.shopService = shopService;
        this.upgradeService = upgradeService;
    }

    public void open(Player player) {
        UpgradeHolder holder = new UpgradeHolder();
        Inventory inventory = Bukkit.createInventory(holder, 45, Messages.UPGRADE_TITLE);
        holder.inventory = inventory;
        render(player, holder);
        player.openInventory(inventory);
    }

    private void render(Player player, UpgradeHolder holder) {
        Inventory inventory = holder.inventory;
        holder.upgradesBySlot.clear();
        holder.trapsBySlot.clear();
        for (int slot = 0; slot < 45; slot++) {
            inventory.setItem(slot, filler());
        }
        MatchSession session = shopService.sessionOf(player);
        TeamState team = null;
        boolean big = false;
        if (session != null) {
            String teamKey = session.teamKey(player);
            if (teamKey != null) {
                team = session.teamState(teamKey);
            }
            big = session.isBigMode();
        }
        for (int i = 0; i < UPGRADE_ORDER.length && i < UPGRADE_SLOTS.length; i++) {
            int slot = UPGRADE_SLOTS[i];
            UpgradeCatalog.Upgrade upgrade = UPGRADE_ORDER[i];
            inventory.setItem(slot, upgradeIcon(player, team, upgrade, big));
            holder.upgradesBySlot.put(slot, upgrade);
        }
        for (int i = 0; i < UpgradeCatalog.Trap.values().length && i < TRAP_SLOTS.length; i++) {
            int slot = TRAP_SLOTS[i];
            UpgradeCatalog.Trap trap = UpgradeCatalog.Trap.values()[i];
            inventory.setItem(slot, trapIcon(player, team, trap));
            holder.trapsBySlot.put(slot, trap);
        }
        int queued = team == null ? 0 : team.traps.size();
        int index = 0;
        for (int slot : TRAP_QUEUE_SLOTS) {
            if (index < queued) {
                String trapId = new ArrayList<>(team.traps).get(index);
                UpgradeCatalog.Trap trap = UpgradeCatalog.trapById(trapId);
                if (trap != null) {
                    ItemStack stack = new ItemStack(material(trap.iconMaterial, Material.TNT));
                    ItemMeta meta = stack.getItemMeta();
                    if (meta != null) {
                        meta.setDisplayName("§6" + trap.displayName);
                        meta.setLore(List.of("§7队列第 " + (index + 1) + " 个陷阱"));
                        stack.setItemMeta(meta);
                    }
                    inventory.setItem(slot, stack);
                }
            } else {
                ItemStack stack = new ItemStack(FILLER_MATERIAL);
                ItemMeta meta = stack.getItemMeta();
                if (meta != null) {
                    meta.setDisplayName("§7" + Messages.UPGRADE_EMPTY_TRAP_SLOT);
                    stack.setItemMeta(meta);
                }
                inventory.setItem(slot, stack);
            }
            index++;
        }
    }

    private ItemStack upgradeIcon(Player player, TeamState team, UpgradeCatalog.Upgrade upgrade, boolean big) {
        int current = team == null ? 0 : level(team, upgrade);
        int max = upgrade.maxLevel();
        boolean maxed = current >= max;
        int next = Math.min(max, current + 1);
        int cost = upgrade.cost(next, big);
        String displayName = upgrade == UpgradeCatalog.Upgrade.FORGE
                ? upgrade.purchaseName(next)
                : upgrade.displayName;
        Material material = material(upgrade.iconMaterial, Material.STONE);
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§6" + displayName);
            List<String> lore = new ArrayList<>();
            lore.add(upgrade.description);
            if (upgrade == UpgradeCatalog.Upgrade.FORGE) {
                lore.add(UpgradeCatalog.forgeDescription(next));
            }
            lore.add("");
            lore.add(Messages.fmt(
                    Messages.UPGRADE_LEVEL_FORMAT,
                    "%level%", String.valueOf(current),
                    "%max%", String.valueOf(max)));
            if (maxed) {
                lore.add(Messages.UPGRADE_OWNED);
            } else {
                lore.add(Messages.fmt(Messages.UPGRADE_PRICE_FORMAT, "%cost%", String.valueOf(cost)));
                lore.add("");
                lore.add(Messages.UPGRADE_CLICK_TO_BUY);
                if (!ShopService.hasCurrency(player, ShopCatalog.Currency.DIAMOND, cost)) {
                    lore.add("§c钻石不足！需要 " + cost + " 个钻石");
                }
            }
            meta.setLore(lore);
            meta.setEnchantmentGlintOverride(maxed || current > 0);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack trapIcon(Player player, TeamState team, UpgradeCatalog.Trap trap) {
        int queued = team == null ? 0 : team.traps.size();
        boolean full = queued >= UpgradeCatalog.MAX_TRAPS;
        int cost = UpgradeCatalog.trapCost(queued);
        ItemStack stack = new ItemStack(material(trap.iconMaterial, Material.TNT));
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§c" + trap.displayName);
            List<String> lore = new ArrayList<>();
            lore.add(trap.description);
            lore.add("");
            if (full) {
                lore.add("§c陷阱队列已满（最多 3 个）");
            } else {
                lore.add(Messages.fmt(Messages.TRAP_PRICE_FORMAT, "%cost%", String.valueOf(cost)));
                lore.add("");
                lore.add(Messages.UPGRADE_CLICK_TO_BUY);
                if (!ShopService.hasCurrency(player, ShopCatalog.Currency.DIAMOND, cost)) {
                    lore.add("§c钻石不足！需要 " + cost + " 个钻石");
                }
            }
            meta.setLore(lore);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack filler() {
        ItemStack stack = new ItemStack(FILLER_MATERIAL);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§r ");
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private int level(TeamState team, UpgradeCatalog.Upgrade upgrade) {
        return switch (upgrade) {
            case SHARPNESS -> team.sharpness;
            case PROTECTION -> team.protection;
            case HASTE -> team.haste;
            case FORGE -> team.forge;
            case HEAL_POOL -> team.healPool;
            case DRAGON_BUFF -> team.dragonBuff;
        };
    }

    private Material material(String name, Material fallback) {
        if (name == null) {
            return fallback;
        }
        Material material = Material.getMaterial(name);
        return material == null ? fallback : material;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof UpgradeHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!shopService.canInteract(player)) {
            player.closeInventory();
            return;
        }
        if (event.getClickedInventory() == null || !(event.getClickedInventory().getHolder() instanceof UpgradeHolder)) {
            return;
        }
        int slot = event.getRawSlot();
        UpgradeCatalog.Upgrade upgrade = holder.upgradesBySlot.get(slot);
        if (upgrade != null) {
            upgradeService.purchaseUpgrade(player, upgrade);
            render(player, holder);
            return;
        }
        UpgradeCatalog.Trap trap = holder.trapsBySlot.get(slot);
        if (trap != null) {
            upgradeService.purchaseTrap(player, trap);
            render(player, holder);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof UpgradeHolder) {
            event.setCancelled(true);
        }
    }
}
