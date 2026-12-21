package org.screamingsandals.bedwars.custom;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ItemMergeEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.BoundingBox;
import org.screamingsandals.bedwars.api.game.ItemSpawner;

import java.util.Map;
import java.util.UUID;

/**
 * Tags iron/gold dropped by team generators and shares pickups with teammates
 * who can pick up the item.
 */
public class GeneratorSplit implements Listener {

    // Paper's vanilla item-pickup scan in Player.aiStep inflates the player
    // bounding box by (1.0, 0.5, 1.0) before testing item overlap.
    private static final double PICKUP_REACH_HORIZONTAL = 1.0;
    private static final double PICKUP_REACH_VERTICAL = 0.5;
    /** Keep spawned resources visible before they can be collected. */
    private static final int SPAWN_VISIBLE_TICKS = 10;

    private final MatchRuntime runtime;
    private final ShopService shopService;
    private final NamespacedKey generatorTeamKey;
    private final NamespacedKey generatorResourceKey;

    public GeneratorSplit(MatchRuntime runtime, ShopService shopService) {
        this.runtime = runtime;
        this.shopService = shopService;
        this.generatorTeamKey = new NamespacedKey(runtime.main(), "generator_team");
        this.generatorResourceKey = new NamespacedKey(runtime.main(), "generator_resource");
    }

    public ItemStack prepareResource(MatchSession session, ItemSpawner spawner, ItemStack resource) {
        if (session == null || resource == null) {
            return resource;
        }
        Material type = resource.getType();
        if (type != Material.IRON_INGOT && type != Material.GOLD_INGOT
                && type != Material.DIAMOND && type != Material.EMERALD) {
            return resource;
        }
        int amount = resource.getAmount();
        if (amount <= 0) {
            return resource;
        }
        // ScreamingBedWars spawns resources with a colored display name. Strip it
        // so generator pickups are plain items that stack with kill transfers.
        ItemStack clean = new ItemStack(type, amount);
        ItemMeta meta = clean.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(
                    generatorResourceKey, PersistentDataType.STRING, "1");
            boolean shareable = type == Material.IRON_INGOT || type == Material.GOLD_INGOT;
            if (shareable && spawner != null && spawner.getTeam() != null) {
                String teamKey = MatchSession.teamKeyOf(spawner.getTeam());
                if (teamKey != null) {
                    meta.getPersistentDataContainer().set(
                            generatorTeamKey, PersistentDataType.STRING, teamKey);
                }
            }
            clean.setItemMeta(meta);
        }
        return clean;
    }

    /**
     * Moves the temporary stack marker onto the dropped item entity and leaves
     * the ground ItemStack completely plain (no display name, no PDC).
     */
    public void applyDropMarker(Item item) {
        if (item == null) {
            return;
        }
        ItemStack stack = item.getItemStack();
        if (!isGeneratorStack(stack)) {
            return;
        }
        String teamKey = taggedTeam(stack);
        item.setItemStack(new ItemStack(stack.getType(), stack.getAmount()));
        item.getPersistentDataContainer().set(
                generatorResourceKey, PersistentDataType.STRING, "1");
        if (teamKey != null) {
            item.getPersistentDataContainer().set(
                    generatorTeamKey, PersistentDataType.STRING, teamKey);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onItemMerge(ItemMergeEvent event) {
        String entityTeam = markerOf(event.getEntity());
        String targetTeam = markerOf(event.getTarget());
        if (entityTeam == null && targetTeam == null) {
            return;
        }
        if (entityTeam != null && entityTeam.equals(targetTeam)) {
            return;
        }
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPickupDelay(EntityPickupItemEvent event) {
        Item item = event.getItem();
        if (item == null || !isGeneratorItem(item)) {
            return;
        }
        if (item.getTicksLived() < SPAWN_VISIBLE_TICKS) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        Item item = event.getItem();
        if (item == null) {
            return;
        }
        String teamKey = resolveTeam(item);
        if (teamKey == null) {
            return;
        }
        ItemStack stack = item.getItemStack();
        // Bukkit trims the stack to the amount the picker can hold before firing this event.
        int picked = stack.getAmount();
        if (picked <= 0) {
            return;
        }

        MatchSession session = shopService.sessionOf(player);
        if (session == null || !teamKey.equals(session.teamKey(player))) {
            return;
        }
        BoundingBox itemBox = item.getBoundingBox().clone();
        World pickupWorld = item.getWorld();
        Material type = stack.getType();
        for (UUID id : session.roster) {
            if (id.equals(player.getUniqueId())) {
                continue;
            }
            Player teammate = Bukkit.getPlayer(id);
            if (teammate == null || !teammate.isOnline() || teammate.isDead()) {
                continue;
            }
            if (!teamKey.equals(session.teamKey(teammate))) {
                continue;
            }
            if (pickupWorld == null || !pickupWorld.equals(teammate.getWorld())) {
                continue;
            }
            if (!teammate.getCanPickupItems()
                    || teammate.getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            if (!teammate.getBoundingBox()
                    .expand(PICKUP_REACH_HORIZONTAL, PICKUP_REACH_VERTICAL, PICKUP_REACH_HORIZONTAL)
                    .overlaps(itemBox)) {
                continue;
            }
            giveOrDrop(teammate, new ItemStack(type, picked));
        }
    }

    private String resolveTeam(Item item) {
        String key = markerOf(item);
        if (key != null && item.getPersistentDataContainer().get(generatorTeamKey, PersistentDataType.STRING) == null) {
            item.getPersistentDataContainer().set(generatorTeamKey, PersistentDataType.STRING, key);
        }
        return key;
    }

    private String markerOf(Item item) {
        if (item == null) {
            return null;
        }
        String key = item.getPersistentDataContainer().get(generatorTeamKey, PersistentDataType.STRING);
        if (key != null) {
            return key;
        }
        return taggedTeam(item.getItemStack());
    }

    private boolean isGeneratorItem(Item item) {
        if (item == null) {
            return false;
        }
        String key = item.getPersistentDataContainer().get(generatorResourceKey, PersistentDataType.STRING);
        return key != null || isGeneratorStack(item.getItemStack());
    }

    private boolean isGeneratorStack(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return false;
        }
        return meta.getPersistentDataContainer().get(generatorResourceKey, PersistentDataType.STRING) != null;
    }

    private String taggedTeam(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) {
            return null;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return null;
        }
        return meta.getPersistentDataContainer().get(generatorTeamKey, PersistentDataType.STRING);
    }

    private void giveOrDrop(Player player, ItemStack stack) {
        Map<Integer, ItemStack> leftovers = player.getInventory().addItem(stack);
        for (ItemStack leftover : leftovers.values()) {
            World world = player.getWorld();
            if (world != null) {
                world.dropItem(player.getLocation(), leftover);
            }
        }
    }
}
