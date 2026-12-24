package org.screamingsandals.bedwars.custom;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockCanBuildEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerAttemptPickupItemEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerExpChangeEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerPickupArrowEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.screamingsandals.bedwars.game.Game;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Enforces Hypixel / BedWars1058-style pseudo-spectator isolation: spectators
 * stay in Adventure mode with flight and invisibility so they can right-click
 * hotbar items and use chest GUIs, while being completely invisible to alive
 * players and unable to interact with blocks, shops, items, mobs, projectiles,
 * or block placement.
 */
public class SpectatorListener implements Listener {

    private final MatchRuntime runtime;

    public SpectatorListener(MatchRuntime runtime) {
        this.runtime = runtime;
    }

    public boolean isSpectator(Player player) {
        if (player == null) {
            return false;
        }
        Game game = runtime.gameOf(player);
        return game != null && game.isSpectator(player);
    }

    // ------------------------------------------------------------------
    // Visibility sync on join
    // ------------------------------------------------------------------

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player joining = event.getPlayer();
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.equals(joining)) {
                continue;
            }
            if (isSpectator(online)) {
                joining.hidePlayer(runtime.main(), online);
            }
        }
    }

    // ------------------------------------------------------------------
    // Block & world interaction
    // ------------------------------------------------------------------

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBlockBreak(BlockBreakEvent event) {
        if (isSpectator(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (isSpectator(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBlockCanBuild(BlockCanBuildEvent event) {
        if (event.isBuildable()) {
            return;
        }
        Block block = event.getBlock();
        World world = block.getWorld();
        BoundingBox box = BoundingBox.of(block);
        Collection<Entity> nearby = world.getNearbyEntities(box);
        if (nearby.isEmpty()) {
            return;
        }
        List<Player> blockingSpectators = new ArrayList<>();
        for (Entity entity : nearby) {
            if (!(entity instanceof LivingEntity)) {
                continue;
            }
            if (entity instanceof Player p && isSpectator(p)) {
                blockingSpectators.add(p);
            } else {
                // An alive player or mob is actually occupying this block space.
                return;
            }
        }
        if (blockingSpectators.isEmpty()) {
            return;
        }
        for (Player spectator : blockingSpectators) {
            Location nudged = spectator.getLocation().add(0.0, 1.5, 0.0);
            spectator.teleport(nudged);
            spectator.setVelocity(new Vector(0.0, 0.15, 0.0));
        }
        event.setBuildable(true);
    }

    /**
     * Runs at LOW (after LobbyService.onLobbyInteract at LOWEST) so custom
     * spectator hotbar items work via right-click while every block, chest,
     * door, button, pressure plate, tripwire and bed interaction is blocked.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (isSpectator(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        if (isSpectator(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBucketFill(PlayerBucketFillEvent event) {
        if (isSpectator(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    // ------------------------------------------------------------------
    // Entity, shop NPC, combat & projectile isolation
    // ------------------------------------------------------------------

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (isSpectator(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteractAtEntity(PlayerInteractAtEntityEvent event) {
        if (isSpectator(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onEntityDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && isSpectator(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if (event.getEntity() instanceof Player victim && isSpectator(victim)) {
            event.setCancelled(true);
            return;
        }
        Player attacker = attackerOf(event.getDamager());
        if (attacker != null && isSpectator(attacker)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onEntityCombust(EntityCombustEvent event) {
        if (event.getEntity() instanceof Player player && isSpectator(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onEntityTarget(EntityTargetEvent event) {
        if (event.getTarget() instanceof Player player && isSpectator(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onEntityTargetLiving(EntityTargetLivingEntityEvent event) {
        if (event.getTarget() instanceof Player player && isSpectator(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        if (event.getEntity().getShooter() instanceof Player shooter && isSpectator(shooter)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onProjectileHit(ProjectileHitEvent event) {
        if (event.getHitEntity() instanceof Player player && isSpectator(player)) {
            event.setCancelled(true);
        }
    }

    // ------------------------------------------------------------------
    // Item pickup, drop, XP & inventory isolation
    // ------------------------------------------------------------------

    @EventHandler(priority = EventPriority.LOWEST)
    public void onEntityPickupItem(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player player && isSpectator(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onAttemptPickupItem(PlayerAttemptPickupItemEvent event) {
        if (isSpectator(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPickupArrow(PlayerPickupArrowEvent event) {
        if (isSpectator(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDropItem(PlayerDropItemEvent event) {
        if (isSpectator(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onSwapHandItems(PlayerSwapHandItemsEvent event) {
        if (isSpectator(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onExpChange(PlayerExpChangeEvent event) {
        if (isSpectator(event.getPlayer())) {
            event.setAmount(0);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player) || !isSpectator(player)) {
            return;
        }
        Inventory top = event.getView().getTopInventory();
        if (top.getHolder() instanceof ReconnectMenu.ReconnectHolder) {
            return;
        }
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player) || !isSpectator(player)) {
            return;
        }
        Inventory top = event.getView().getTopInventory();
        if (top.getHolder() instanceof ReconnectMenu.ReconnectHolder) {
            return;
        }
        event.setCancelled(true);
    }

    // ------------------------------------------------------------------
    // Void safety for flying Adventure spectators
    // ------------------------------------------------------------------

    @EventHandler
    public void onSpectatorMove(PlayerMoveEvent event) {
        Location to = event.getTo();
        if (to == null || to.getWorld() == null) {
            return;
        }
        Player player = event.getPlayer();
        Game game = runtime.gameOf(player);
        if (game == null || !game.isSpectator(player)) {
            return;
        }
        if (to.getY() < to.getWorld().getMinHeight() + 5.0) {
            Location spec = game.getSpectatorSpawn();
            if (spec != null) {
                player.setFallDistance(0f);
                player.teleport(spec);
                player.setAllowFlight(true);
                player.setFlying(true);
            }
        }
    }

    private static Player attackerOf(Entity entity) {
        if (entity instanceof Player player) {
            return player;
        }
        if (entity instanceof Projectile projectile && projectile.getShooter() instanceof Player player) {
            return player;
        }
        return null;
    }
}
