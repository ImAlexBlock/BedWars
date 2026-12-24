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

import java.util.List;

/**
 * 27-slot chest GUI offered to players reconnecting to an ongoing match whose
 * team still has a bed: lets them rejoin (with a 10-second respawn countdown)
 * or rematch into a new queue. Closing the GUI leaves the player spectating.
 */
public class ReconnectMenu implements Listener {

    static final int SIZE = 27;
    static final int REJOIN_SLOT = 11;
    static final int REMATCH_SLOT = 15;

    static final class ReconnectHolder implements InventoryHolder {
        Inventory inventory;
        final MatchSession session;

        ReconnectHolder(MatchSession session) {
            this.session = session;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final MatchRuntime runtime;

    public ReconnectMenu(MatchRuntime runtime) {
        this.runtime = runtime;
    }

    public void open(Player player, MatchSession session) {
        if (player == null || !player.isOnline() || session == null) {
            return;
        }
        ReconnectHolder holder = new ReconnectHolder(session);
        Inventory inventory = Bukkit.createInventory(holder, SIZE, Messages.RECONNECT_MENU_TITLE);
        holder.inventory = inventory;

        ItemStack filler = filler();
        for (int slot = 0; slot < SIZE; slot++) {
            inventory.setItem(slot, filler);
        }
        inventory.setItem(REJOIN_SLOT, rejoinIcon(player, session));
        inventory.setItem(REMATCH_SLOT, rematchIcon());
        player.openInventory(inventory);
    }

    public static boolean isReconnectInventory(Inventory inventory) {
        return inventory != null && inventory.getHolder() instanceof ReconnectHolder;
    }

    public boolean isViewing(Player player, MatchSession session) {
        if (player == null || !player.isOnline()) {
            return false;
        }
        Inventory top = player.getOpenInventory().getTopInventory();
        if (!(top.getHolder() instanceof ReconnectHolder holder)) {
            return false;
        }
        return session == null || holder.session == session;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof ReconnectHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() != top) {
            return;
        }
        int slot = event.getRawSlot();
        if (slot == REJOIN_SLOT) {
            player.closeInventory();
            QueueManager queueManager = runtime.queueManager();
            if (queueManager != null) {
                queueManager.rejoinMatch(player, holder.session);
            }
        } else if (slot == REMATCH_SLOT) {
            player.closeInventory();
            QueueManager queueManager = runtime.queueManager();
            if (queueManager != null) {
                queueManager.rematchFromReconnect(player, holder.session);
            }
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof ReconnectHolder) {
            event.setCancelled(true);
        }
    }

    private static ItemStack filler() {
        ItemStack pane = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = pane.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(" ");
            pane.setItemMeta(meta);
        }
        return pane;
    }

    private static ItemStack rejoinIcon(Player player, MatchSession session) {
        ItemStack item = new ItemStack(Material.LIME_BED);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(Messages.RECONNECT_REJOIN_NAME);
            String teamKey = session.teamKey(player.getUniqueId());
            String teamLabel = session.teamDisplay(teamKey);
            meta.setLore(List.of(
                    Messages.RECONNECT_REJOIN_LORE,
                    "§7地图: §f" + session.mapName,
                    "§7队伍: " + ("Red".equals(teamKey) ? "§c" : "Blue".equals(teamKey) ? "§9" : "§f") + teamLabel
            ));
            item.setItemMeta(meta);
        }
        return item;
    }

    private static ItemStack rematchIcon() {
        ItemStack item = new ItemStack(Material.PAPER);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(Messages.RECONNECT_REMATCH_NAME);
            meta.setLore(List.of(Messages.RECONNECT_REMATCH_LORE));
            item.setItemMeta(meta);
        }
        return item;
    }
}
