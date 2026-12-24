package org.screamingsandals.bedwars.custom;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Chest;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Display;
import org.bukkit.entity.Egg;
import org.bukkit.entity.EnderDragon;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Fireball;
import org.bukkit.entity.IronGolem;
import org.bukkit.entity.LargeFireball;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Silverfish;
import org.bukkit.entity.Snowball;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.ExplosionPrimeEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerEggThrowEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.screamingsandals.bedwars.Main;
import org.screamingsandals.bedwars.api.Region;
import org.screamingsandals.bedwars.api.RunningTeam;
import org.screamingsandals.bedwars.api.events.BedwarsOpenShopEvent;
import org.screamingsandals.bedwars.api.events.BedwarsPlayerDeathMessageSendEvent;
import org.screamingsandals.bedwars.game.Game;
import org.screamingsandals.bedwars.game.GamePlayer;
import org.screamingsandals.bedwars.api.game.GameStore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Shop entry, permanent gear lifecycle and all custom item gameplay.
 */
public class GameplayListener implements Listener {

    private static final String CUSTOM_TAG = "bedwars_custom_entity";
    private static final long FIREBALL_COOLDOWN_MILLIS = 500L;
    /** 50% of TNT's explosion power (4.0). */
    private static final float FIREBALL_EXPLOSION_POWER = 2.0f;
    private static final double FIREBALL_KNOCKBACK_RADIUS = 3.5;
    private static final double SPAWN_PROTECTION_RADIUS = 5.0;
    private static final int SPAWN_PROTECTION_BELOW = 2;
    private static final int SPAWN_PROTECTION_ABOVE = 4;

    private static final class TrackedMonster {
        final Entity entity;
        final UUID owner;
        final String teamKey;
        final MatchSession session;
        final long expireAt;
        final String label;

        TrackedMonster(Entity entity, UUID owner, String teamKey, MatchSession session,
                       long expireAt, String label) {
            this.entity = entity;
            this.owner = owner;
            this.teamKey = teamKey;
            this.session = session;
            this.expireAt = expireAt;
            this.label = label;
        }
    }

    private static final class BedbugShot {
        final Projectile projectile;
        final MatchSession session;
        final UUID owner;
        final String teamKey;

        BedbugShot(Projectile projectile, MatchSession session, UUID owner, String teamKey) {
            this.projectile = projectile;
            this.session = session;
            this.owner = owner;
            this.teamKey = teamKey;
        }
    }

    private static final class BridgeEgg {
        final Projectile projectile;
        final MatchSession session;
        final UUID owner;
        final String teamKey;
        /** Difference between the egg's launch block layer and the first bridge layer. */
        final int heightOffset;
        int columns;
        int ticks;
        int lastBx = Integer.MIN_VALUE;
        int lastBz = Integer.MIN_VALUE;
        double lastY;
        int lastBridgeY;

        BridgeEgg(Projectile projectile, MatchSession session, UUID owner, String teamKey,
                  int baseY, double launchY, Location startLocation) {
            this.projectile = projectile;
            this.session = session;
            this.owner = owner;
            this.teamKey = teamKey;
            this.heightOffset = (int) Math.floor(launchY) - baseY;
            this.lastBridgeY = baseY;
            this.lastY = startLocation.getY();
        }
    }

    private static final class PendingThrow {
        final ShopCatalog.Item item;
        final long createdAt;

        PendingThrow(ShopCatalog.Item item, long createdAt) {
            this.item = item;
            this.createdAt = createdAt;
        }
    }

    private static final class DragonInfo {
        final MatchSession session;
        final String teamKey;
        final String label;

        DragonInfo(MatchSession session, String teamKey, String label) {
            this.session = session;
            this.teamKey = teamKey;
            this.label = label;
        }
    }

    private static final long RESPAWN_PROTECTION_MILLIS = 3000L;
    private static final int DEFAULT_RESPAWN_SECONDS = 5;
    public static final int RECONNECT_RESPAWN_SECONDS = 10;
    /** Hypixel 1.8.9 natural regeneration: +1 HP (half a heart) every 4 seconds. */
    public static final long NATURAL_REGEN_INTERVAL_MILLIS = 4_000L;
    public static final double NATURAL_REGEN_AMOUNT = 1.0;

    private final MatchRuntime runtime;
    private final ShopService shopService;
    private final ShopMenu shopMenu;
    private final UpgradeMenu upgradeMenu;

    private final Map<UUID, TrackedMonster> monsters = new HashMap<>();
    private final Map<UUID, BedbugShot> bedbugProjectiles = new HashMap<>();
    private final Map<UUID, BridgeEgg> bridgeEggs = new HashMap<>();
    private final Map<UUID, PendingThrow> pendingThrows = new HashMap<>();
    private final Map<UUID, Long> pendingPearls = new HashMap<>();
    private final Map<UUID, DragonInfo> dragons = new HashMap<>();
    private final FootstepTracker footstepTracker = new FootstepTracker();

    private BukkitTask tickTask;
    private BukkitTask monsterTask;

    public GameplayListener(MatchRuntime runtime, ShopService shopService,
                            ShopMenu shopMenu, UpgradeMenu upgradeMenu) {
        this.runtime = runtime;
        this.shopService = shopService;
        this.shopMenu = shopMenu;
        this.upgradeMenu = upgradeMenu;
    }

    public void start() {
        tickTask = Bukkit.getScheduler().runTaskTimer(runtime.main(), this::tick, 1L, 1L);
        monsterTask = Bukkit.getScheduler().runTaskTimer(runtime.main(), this::tickMonsters, 10L, 10L);
    }

    public void shutdown() {
        if (tickTask != null) {
            tickTask.cancel();
            tickTask = null;
        }
        if (monsterTask != null) {
            monsterTask.cancel();
            monsterTask = null;
        }
        cleanupAll();
    }

    // ------------------------------------------------------------------
    // Shop entry and match lifecycle
    // ------------------------------------------------------------------

    @EventHandler
    public void onOpenShop(BedwarsOpenShopEvent event) {
        Player player = event.getPlayer();
        if (!(event.getGame() instanceof Game game)) {
            return;
        }
        MatchSession session = runtime.activeSession(game);
        if (session == null) {
            if (ShopService.isGameEnding(game)) {
                event.setCancelled(true);
            }
            return;
        }
        if (player == null || !session.hasPlayer(player.getUniqueId())) {
            return;
        }
        event.setCancelled(true);
        if (ShopService.isMatchEnding(session) || ShopService.isGameEnding(game)) {
            return;
        }
        String storeName = event.getStore() == null ? null : event.getStore().getShopCustomName();
        boolean openUpgrades = "团队升级".equals(storeName);
        Bukkit.getScheduler().runTask(runtime.main(), () -> {
            if (!player.isOnline()) {
                return;
            }
            MatchSession current = runtime.activeSession(game);
            if (current == null || !current.hasPlayer(player.getUniqueId())
                    || ShopService.isMatchEnding(current)
                    || ShopService.isGameEnding(game)) {
                return;
            }
            if (openUpgrades) {
                upgradeMenu.open(player);
            } else {
                shopMenu.open(player, ShopCatalog.Category.QUICK_BUY);
            }
        });
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.LOWEST)
    public void onInteractShopEntity(PlayerInteractEntityEvent event) {
        cancelClosedShopInteraction(event.getPlayer(), event.getRightClicked(), event);
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.LOWEST)
    public void onInteractAtShopEntity(PlayerInteractAtEntityEvent event) {
        cancelClosedShopInteraction(event.getPlayer(), event.getRightClicked(), event);
    }

    private void cancelClosedShopInteraction(Player player, Entity clicked,
                                             org.bukkit.event.Cancellable event) {
        if (player == null || clicked == null) {
            return;
        }
        Game game;
        try {
            game = runtime.gameOf(player);
        } catch (Throwable ignored) {
            return;
        }
        if (game == null) {
            return;
        }
        MatchSession session = runtime.activeSession(game);
        boolean closed = session == null
                ? ShopService.isGameEnding(game)
                : ShopService.isMatchEnding(session);
        if (!closed) {
            return;
        }
        boolean shopEntity = false;
        try {
            shopEntity = game.isEntityShop(clicked);
        } catch (Throwable ignored) {
        }
        if (!shopEntity) {
            try {
                for (GameStore store : game.getGameStores()) {
                    if (store != null && clicked.equals(store.getEntity())) {
                        shopEntity = true;
                        break;
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        if (!shopEntity) {
            EntityType type = clicked.getType();
            shopEntity = type == EntityType.VILLAGER || type == EntityType.WANDERING_TRADER;
        }
        if (shopEntity) {
            event.setCancelled(true);
        }
    }

    public void handleGameStarted(MatchSession session) {
        if (session == null) {
            return;
        }
        session.markGameStarted();
        session.nextTimelineEvent = 0;
        runtime.upgradeService().applyGeneratorSpeed(session, Material.DIAMOND, 1);
        runtime.upgradeService().applyGeneratorSpeed(session, Material.EMERALD, 1);
        // ScreamingBedWars applies delayed join-lobby cleanup after BedwarsPlayerJoinedEvent
        // even when pauseCountdown is 0; defer starter gear so it cannot be wiped.
        Bukkit.getScheduler().runTaskLater(runtime.main(), () -> {
            if (runtime.activeSession(session.game) != session) {
                return;
            }
            for (UUID id : session.roster) {
                Player player = Bukkit.getPlayer(id);
                if (player != null && player.isOnline()) {
                    LobbyService lobby = runtime.lobbyService();
                    if (lobby != null) {
                        lobby.stripLobbyItem(player);
                    }
                    player.getEnderChest().clear();
                    shopService.giveStarterKit(player, session);
                }
            }
            prepareChests(session);
            runtime.refreshMatchmaking();
        }, 3L);
    }

    public void handleRespawned(Game game, Player player) {
        MatchSession session = runtime.activeSession(game);
        if (session == null) {
            return;
        }
        if (player == null || !session.hasPlayer(player.getUniqueId())) {
            return;
        }
        PlayerState state = session.playerState(player.getUniqueId());
        game.removeProtectedPlayer(player);
        state.respawnAt = 0L;
        state.lastRespawnSecond = -1;
        state.respawnProtectedUntil = System.currentTimeMillis() + RESPAWN_PROTECTION_MILLIS;
        state.nextNaturalRegenAt = 0L;
        state.clearAttack();
        player.setFireTicks(0);
        player.setFallDistance(0f);
        player.setFoodLevel(20);
        player.setExhaustion(0f);
        footstepTracker.clear(player.getUniqueId());
        shopService.rebuildRespawnKit(player, session);
        player.sendTitle(Messages.RESPAWNED_TITLE, "", 0, 30, 10);
        player.sendMessage(Messages.RESPAWNED);
    }

    public void startReconnectRespawn(Player player, MatchSession session) {
        if (player == null || session == null || !session.hasPlayer(player.getUniqueId())) {
            return;
        }
        PlayerState state = session.playerState(player.getUniqueId());
        state.respawnProtectedUntil = 0L;
        state.nextNaturalRegenAt = 0L;
        state.invisibilityArmorHidden = false;
        state.clearAttack();
        footstepTracker.clear(player.getUniqueId());
        state.respawnAt = System.currentTimeMillis() + RECONNECT_RESPAWN_SECONDS * 1000L;
        state.lastRespawnSecond = -1;
        player.sendMessage(Messages.fmt(Messages.RECONNECT_RESPAWN_START,
                "%s%", String.valueOf(RECONNECT_RESPAWN_SECONDS)));
        showRespawnCountdown(player, RECONNECT_RESPAWN_SECONDS, state);
    }

    public void handleKilled(Game game, Player victim, boolean finalKill) {
        MatchSession session = runtime.activeSession(game);
        if (session == null) {
            return;
        }
        if (victim == null || !session.hasPlayer(victim.getUniqueId())) {
            return;
        }
        PlayerState state = session.playerState(victim.getUniqueId());
        Player killer = session.recentKiller(victim);
        if (killer != null && !killer.getUniqueId().equals(victim.getUniqueId())
                && session.isEnemy(killer, victim)) {
            transferResources(victim, killer);
        }
        if (state.pickaxeTier > 1) {
            state.pickaxeTier--;
        }
        if (state.axeTier > 1) {
            state.axeTier--;
        }
        state.respawnProtectedUntil = 0L;
        state.nextNaturalRegenAt = 0L;
        state.invisibilityArmorHidden = false;
        state.clearAttack();
        footstepTracker.clear(victim.getUniqueId());
        if (finalKill) {
            state.respawnAt = 0L;
            state.lastRespawnSecond = -1;
            dropEnderChestAtTeamGenerator(session, victim);
            if (victim.isOnline()) {
                victim.sendTitle("§c§l你已阵亡！", "§f你现在是观战者。", 0, 60, 20);
            }
        } else {
            int seconds = respawnSeconds();
            state.respawnAt = System.currentTimeMillis() + seconds * 1000L;
            state.lastRespawnSecond = -1;
            showRespawnCountdown(victim, seconds, state);
        }
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.HIGHEST)
    public void onDeathMessage(BedwarsPlayerDeathMessageSendEvent event) {
        Player victim = event.getVictim();
        if (victim == null || !(event.getGame() instanceof Game game)) {
            return;
        }
        MatchSession session = runtime.activeSession(game);
        if (session == null) {
            return;
        }
        event.setMessage(buildDeathMessage(session, victim));
    }

    private String buildDeathMessage(MatchSession session, Player victim) {
        Player killer = session.recentKiller(victim);
        PlayerState state = session.playerState(victim.getUniqueId());
        String victimName = teamColor(session, victim) + victim.getName();
        String killerName = killer == null ? null : teamColor(session, killer) + killer.getName();
        String cause = state.lastDamageCause == null ? "OTHER" : state.lastDamageCause;
        String kind = System.currentTimeMillis() - state.lastDamageAt <= PlayerState.COMBAT_TAG_MILLIS
                ? state.lastDamageKind : "OTHER";
        String mob = state.lastDamageMobName;
        String message;
        if ("VOID".equals(cause)) {
            message = killer == null
                    ? Messages.fmt(Messages.DEATH_VOID_SELF, "%victim%", victimName)
                    : Messages.fmt(Messages.DEATH_VOID_KILLER,
                    "%victim%", victimName, "%killer%", killerName);
        } else if ("FALL".equals(cause)) {
            message = killer == null
                    ? Messages.fmt(Messages.DEATH_FALL_SELF, "%victim%", victimName)
                    : Messages.fmt(Messages.DEATH_FALL_KILLER,
                    "%victim%", victimName, "%killer%", killerName);
        } else if ("MOB".equals(kind) && mob != null) {
            message = killer == null
                    ? Messages.fmt(Messages.DEATH_MOB_SELF,
                    "%victim%", victimName, "%mob%", mob)
                    : Messages.fmt(Messages.DEATH_MOB_KILLER,
                    "%victim%", victimName, "%killer%", killerName, "%mob%", mob);
        } else if (killer == null) {
            message = Messages.fmt(Messages.DEATH_SELF, "%victim%", victimName);
        } else if ("BOW".equals(kind)) {
            message = Messages.fmt(Messages.DEATH_BOW_KILLER,
                    "%victim%", victimName, "%killer%", killerName);
        } else if ("EXPLOSION".equals(kind)) {
            message = Messages.fmt(Messages.DEATH_EXPLOSION_KILLER,
                    "%victim%", victimName, "%killer%", killerName);
        } else {
            message = Messages.fmt(Messages.DEATH_KILLED,
                    "%killer%", killerName, "%victim%", victimName);
        }
        RunningTeam victimTeam = session.runningTeam(session.teamKey(victim));
        if (victimTeam == null || !victimTeam.isTargetBlockExists()) {
            message += Messages.DEATH_FINAL_SUFFIX;
        }
        return message;
    }

    private int respawnSeconds() {
        try {
            return Math.max(1, Main.getConfigurator().config.getInt("respawn-cooldown.time",
                    DEFAULT_RESPAWN_SECONDS));
        } catch (Throwable ignored) {
            return DEFAULT_RESPAWN_SECONDS;
        }
    }

    private void showRespawnCountdown(Player player, int seconds, PlayerState state) {
        if (player == null || !player.isOnline()) {
            return;
        }
        state.lastRespawnSecond = seconds;
        String subtitle = Messages.fmt(Messages.RESPAWN_COUNTDOWN,
                "%s%", String.valueOf(seconds));
        player.sendTitle(Messages.RESPAWN_COUNTDOWN_TITLE, subtitle, 0, 30, 0);
        player.sendMessage(subtitle);
    }

    private static String teamColor(MatchSession session, Player player) {
        String teamKey = session.teamKey(player);
        if ("Red".equals(teamKey)) {
            return "§c";
        }
        if ("Blue".equals(teamKey)) {
            return "§9";
        }
        return "§7";
    }

    private void transferResources(Player victim, Player killer) {
        Material[] materials = {Material.IRON_INGOT, Material.GOLD_INGOT, Material.DIAMOND, Material.EMERALD};
        String[] names = {"铁锭", "金锭", "钻石", "绿宝石"};
        String[] colors = {"§f", "§6", "§b", "§2"};
        for (int i = 0; i < materials.length; i++) {
            int amount = ShopService.countMaterial(victim, materials[i]);
            if (amount <= 0) {
                continue;
            }
            ShopService.removeMaterial(victim, materials[i], amount);
            for (ItemStack leftover : killer.getInventory().addItem(new ItemStack(materials[i], amount)).values()) {
                killer.getWorld().dropItem(killer.getLocation(), leftover);
            }
            killer.sendMessage(Messages.fmt(Messages.KILL_RESOURCE_GAIN,
                    "%color%", colors[i], "%n%", String.valueOf(amount), "%item%", names[i]));
        }
    }

    private void dropEnderChestAtTeamGenerator(MatchSession session, Player victim) {
        Inventory enderChest = victim.getEnderChest();
        List<ItemStack> contents = new ArrayList<>();
        for (ItemStack stack : enderChest.getContents()) {
            if (stack != null && !stack.getType().isAir() && stack.getAmount() > 0) {
                contents.add(stack.clone());
            }
        }
        enderChest.clear();
        if (contents.isEmpty()) {
            return;
        }
        String teamKey = session.teamKey(victim);
        Location dropLocation = teamGeneratorLocation(session, teamKey);
        if (dropLocation == null || dropLocation.getWorld() == null) {
            return;
        }
        Location target = dropLocation.clone().add(0.0, 0.5, 0.0);
        for (ItemStack stack : contents) {
            target.getWorld().dropItemNaturally(target, stack);
        }
        String notice = Messages.fmt(Messages.ENDER_CHEST_DROPPED,
                "%player%", teamColor(session, victim) + victim.getName());
        for (UUID id : session.roster) {
            if (id.equals(victim.getUniqueId()) || !teamKey.equals(session.teamKey(id))) {
                continue;
            }
            Player teammate = Bukkit.getPlayer(id);
            if (teammate != null && teammate.isOnline()
                    && runtime.gameOf(teammate) == session.game
                    && session.game.getTeamOfPlayer(teammate) != null) {
                teammate.sendMessage(notice);
            }
        }
    }

    private Location teamGeneratorLocation(MatchSession session, String teamKey) {
        if (session == null || teamKey == null) {
            return null;
        }
        for (org.screamingsandals.bedwars.api.game.ItemSpawner spawner : session.game.getItemSpawners()) {
            if (spawner == null || spawner.getLocation() == null || spawner.getTeam() == null) {
                continue;
            }
            if (teamKey.equals(MatchSession.teamKeyOf(spawner.getTeam()))) {
                return spawner.getLocation().clone();
            }
        }
        Location spawn = session.teamSpawn(teamKey);
        if (spawn != null && spawn.getWorld() != null) {
            Location nearest = null;
            double bestDistance = 16.0 * 16.0;
            for (org.screamingsandals.bedwars.api.game.ItemSpawner spawner : session.game.getItemSpawners()) {
                if (spawner == null || spawner.getLocation() == null || spawner.getItemSpawnerType() == null) {
                    continue;
                }
                Material material = spawner.getItemSpawnerType().getMaterial();
                if (material != Material.IRON_INGOT && material != Material.GOLD_INGOT) {
                    continue;
                }
                Location loc = spawner.getLocation();
                if (!spawn.getWorld().equals(loc.getWorld())) {
                    continue;
                }
                double distance = spawn.distanceSquared(loc);
                if (distance <= bestDistance) {
                    bestDistance = distance;
                    nearest = loc.clone();
                }
            }
            if (nearest != null) {
                return nearest;
            }
        }
        return spawn;
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.HIGHEST)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        if (player == null) {
            return;
        }
        MatchSession session = shopService.sessionOf(player);
        if (session == null) {
            return;
        }
        session.playerState(player.getUniqueId()).respawnProtectedUntil = 0L;
        event.getDrops().clear();
        event.setDroppedExp(0);
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.HIGHEST)
    public void onMonsterDeath(EntityDeathEvent event) {
        if (event.getEntity() instanceof EnderDragon) {
            dragons.remove(event.getEntity().getUniqueId());
            if (event.getEntity().getScoreboardTags().contains(CUSTOM_TAG)) {
                event.getDrops().clear();
                event.setDroppedExp(0);
            }
        }
        TrackedMonster tracked = monsters.remove(event.getEntity().getUniqueId());
        if (tracked != null) {
            event.getDrops().clear();
            event.setDroppedExp(0);
        }
    }

    /**
     * Waiting-stage attacks are silently cancelled. During a match this also
     * enforces the 3-second Hypixel respawn protection; attacking an enemy
     * immediately ends the attacker's own protection.
     */
    @EventHandler(priority = org.bukkit.event.EventPriority.LOWEST)
    public void onDamageEarly(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        MatchSession session = shopService.sessionOf(victim);
        if (event instanceof EntityDamageByEntityEvent by) {
            Player attacker = resolvePlayer(by.getDamager());
            if (attacker != null && !attacker.getUniqueId().equals(victim.getUniqueId())) {
                MatchSession attackerSession = shopService.sessionOf(attacker);
                boolean startedSameMatch = session != null && attackerSession == session
                        && session.gameStarted;
                if (!startedSameMatch) {
                    // Waiting rooms, arena waiting platforms and lobbies: silent PvP block.
                    event.setCancelled(true);
                    return;
                }
                if (session.isEnemy(attacker, victim)) {
                    session.playerState(attacker.getUniqueId()).respawnProtectedUntil = 0L;
                }
            }
        }
        if (session == null) {
            return;
        }
        if (session.gameStarted && event.getCause() != EntityDamageEvent.DamageCause.VOID) {
            PlayerState state = session.playerState(victim.getUniqueId());
            if (state.respawnProtectedUntil > System.currentTimeMillis()) {
                event.setCancelled(true);
            }
        }
    }

    /**
     * Any effective damage immediately ends invisibility; armor is restored on
     * the next tick by {@link #tickInvisibility(long)}.
     */
    @EventHandler(priority = org.bukkit.event.EventPriority.MONITOR, ignoreCancelled = true)
    public void onInvisibilityDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        if (event.getFinalDamage() <= 0) {
            return;
        }
        MatchSession session = shopService.sessionOf(victim);
        if (session == null) {
            return;
        }
        PlayerState state = session.playerState(victim.getUniqueId());
        if (state.invisibilityArmorHidden && victim.hasPotionEffect(PotionEffectType.INVISIBILITY)) {
            victim.removePotionEffect(PotionEffectType.INVISIBILITY);
            footstepTracker.clear(victim.getUniqueId());
        }
    }

    /**
     * Team chest access control, personal ender-chest opening and left-click
     * item deposit (Hypixel punching chests to store items).
     */
    @EventHandler(priority = org.bukkit.event.EventPriority.LOWEST)
    public void onChestInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Block block = event.getClickedBlock();
        if (block == null || !isChestBlock(block.getType())) {
            return;
        }
        Player player = event.getPlayer();
        MatchSession session = shopService.sessionOf(player);
        if (session == null) {
            return;
        }
        Action action = event.getAction();
        Material type = block.getType();
        String teamKey = session.teamKey(player);
        if (type == Material.CHEST || type == Material.TRAPPED_CHEST) {
            String owner = teamChestOwner(session, block);
            if (owner != null && !owner.equals(teamKey) && isTeamAlive(session, owner)) {
                event.setCancelled(true);
                if (action == Action.LEFT_CLICK_BLOCK || action == Action.RIGHT_CLICK_BLOCK) {
                    player.sendMessage(Messages.TEAM_CHEST_LOCKED);
                }
                return;
            }
        }
        if (action == Action.RIGHT_CLICK_BLOCK && type == Material.ENDER_CHEST) {
            event.setCancelled(true);
            Bukkit.getScheduler().runTask(runtime.main(), () -> {
                if (player.isOnline()) {
                    player.openInventory(player.getEnderChest());
                }
            });
            return;
        }
        if (action == Action.LEFT_CLICK_BLOCK) {
            event.setCancelled(true);
            if (!session.gameStarted) {
                return;
            }
            depositHeldIntoChest(player, session, block, type);
        }
    }

    private static boolean isChestBlock(Material type) {
        return type == Material.CHEST || type == Material.TRAPPED_CHEST || type == Material.ENDER_CHEST;
    }

    private String teamChestOwner(MatchSession session, Block block) {
        Location location = block.getLocation();
        String bestTeam = null;
        double bestDistance = 12.0 * 12.0;
        for (String key : new String[]{"Red", "Blue"}) {
            Location spawn = session.teamSpawn(key);
            if (spawn == null || spawn.getWorld() == null || !spawn.getWorld().equals(location.getWorld())) {
                continue;
            }
            double distance = spawn.distanceSquared(location);
            if (distance <= bestDistance) {
                bestDistance = distance;
                bestTeam = key;
            }
        }
        return bestTeam;
    }

    private static boolean isTeamAlive(MatchSession session, String teamKey) {
        RunningTeam team = session.runningTeam(teamKey);
        return team != null && team.isAlive();
    }

    private void depositHeldIntoChest(Player player, MatchSession session, Block block, Material type) {
        ItemStack held = player.getInventory().getItemInMainHand();
        if (held == null || held.getType() == Material.AIR) {
            return;
        }
        // Never quick-deposit any sword via left-click (prevents accidental
        // deposits while fighting near an ender chest); players can still
        // place non-wooden swords inside by opening the ender chest GUI.
        if (held.getType().name().endsWith("_SWORD")) {
            return;
        }
        boolean enderChest = type == Material.ENDER_CHEST;
        if (isChestDepositBlocked(held, enderChest)) {
            player.sendMessage(Messages.CHEST_DEPOSIT_BLOCKED);
            return;
        }
        Inventory target;
        String targetName;
        if (type == Material.ENDER_CHEST) {
            target = player.getEnderChest();
            targetName = Messages.CHEST_NAME_ENDER;
        } else {
            if (!(block.getState() instanceof Chest chest)) {
                return;
            }
            target = chest.getInventory();
            targetName = Messages.CHEST_NAME_TEAM;
        }
        ItemStack reference = held.clone();
        reference.setAmount(1);
        PlayerInventory inventory = player.getInventory();
        int moved = 0;
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack == null || !stack.isSimilar(reference)) {
                continue;
            }
            int original = stack.getAmount();
            Map<Integer, ItemStack> leftovers = target.addItem(stack.clone());
            int left = 0;
            for (ItemStack leftover : leftovers.values()) {
                left += leftover.getAmount();
            }
            int accepted = original - left;
            if (accepted <= 0) {
                continue;
            }
            moved += accepted;
            if (left == 0) {
                inventory.setItem(slot, null);
            } else {
                ItemStack remainder = stack.clone();
                remainder.setAmount(left);
                inventory.setItem(slot, remainder);
            }
            if (left > 0) {
                break;
            }
        }
        if (moved > 0) {
            if (held.getType().name().endsWith("_SWORD")) {
                scheduleEnsureSword(player, session);
            }
            player.playSound(player.getLocation(), Sound.BLOCK_CHEST_CLOSE, 1.0f, 1.0f);
            player.sendMessage(Messages.fmt(Messages.CHEST_DEPOSITED,
                    "%n%", String.valueOf(moved), "%name%", targetName));
        } else {
            player.sendMessage(Messages.CHEST_DEPOSIT_FULL);
        }
    }

    /**
     * Permanent tools/equipment and items with left-click actions must never be
     * deposited into chests. Non-wooden swords may be stored in an ender chest,
     * while the starter wooden sword stays blocked everywhere.
     */
    private static boolean isChestDepositBlocked(ItemStack stack, boolean enderChest) {
        if (stack == null || stack.getType() == Material.AIR) {
            return false;
        }
        Material material = stack.getType();
        if (material.name().endsWith("_SWORD")) {
            return !enderChest || material == Material.WOODEN_SWORD;
        }
        if (ShopService.isPermanentGear(stack)) {
            return true;
        }
        String name = material.name();
        if (name.endsWith("_PICKAXE") || name.endsWith("_AXE")
                || name.endsWith("_SHOVEL") || name.endsWith("_HOE")
                || name.endsWith("_HELMET") || name.endsWith("_CHESTPLATE")
                || name.endsWith("_LEGGINGS") || name.endsWith("_BOOTS")) {
            return true;
        }
        if (material == Material.BOW || material == Material.CROSSBOW || material == Material.TRIDENT
                || material == Material.SHEARS || material == Material.SHIELD) {
            return true;
        }
        if (material.getMaxDurability() > 0) {
            return true;
        }
        ItemMeta meta = stack.getItemMeta();
        return material == Material.STICK && meta != null && meta.hasEnchant(Enchantment.KNOCKBACK);
    }

    /**
     * Clears map chest inventories for a fresh match and adds holograms above
     * every team chest and ender chest.
     */
    private void prepareChests(MatchSession session) {
        World world = session.game.getGameWorld();
        if (world == null) {
            return;
        }
        Set<String> seen = new HashSet<>();
        for (String teamKey : new String[]{"Red", "Blue"}) {
            Location anchor = session.teamSpawn(teamKey);
            if (anchor == null || anchor.getWorld() == null || !anchor.getWorld().equals(world)) {
                anchor = session.teamCenter(teamKey);
            }
            if (anchor == null || anchor.getWorld() == null || !anchor.getWorld().equals(world)) {
                continue;
            }
            int ax = anchor.getBlockX();
            int ay = anchor.getBlockY();
            int az = anchor.getBlockZ();
            for (int dx = -16; dx <= 16; dx++) {
                for (int dz = -16; dz <= 16; dz++) {
                    for (int dy = -6; dy <= 6; dy++) {
                        Block block = world.getBlockAt(ax + dx, ay + dy, az + dz);
                        Material type = block.getType();
                        if (!isChestBlock(type)) {
                            continue;
                        }
                        String key = block.getX() + ":" + block.getY() + ":" + block.getZ();
                        if (!seen.add(key)) {
                            continue;
                        }
                        if (type == Material.CHEST || type == Material.TRAPPED_CHEST) {
                            if (block.getState() instanceof Chest chest) {
                                chest.getInventory().clear();
                            }
                        }
                        spawnChestHologram(world, block, type);
                    }
                }
            }
        }
    }

    private void spawnChestHologram(World world, Block block, Material type) {
        boolean ender = type == Material.ENDER_CHEST;
        String label = ender ? Messages.CHEST_NAME_ENDER : Messages.CHEST_NAME_TEAM;
        Location at = block.getLocation().add(0.5, 1.55, 0.5);
        TextDisplay display = world.spawn(at, TextDisplay.class, CreatureSpawnEvent.SpawnReason.CUSTOM);
        display.text(Component.text(label).color(ender ? NamedTextColor.LIGHT_PURPLE : NamedTextColor.AQUA));
        display.setBillboard(Display.Billboard.CENTER);
        display.setShadowed(true);
        display.setSeeThrough(false);
        display.setDefaultBackground(false);
        display.setLineWidth(200);
        display.setAlignment(TextDisplay.TextAlignment.CENTER);
        display.setPersistent(false);
        display.addScoreboardTag(CUSTOM_TAG);
    }

    public void cleanupGame(Game game) {
        if (game == null) {
            return;
        }
        Iterator<Map.Entry<UUID, TrackedMonster>> monstersIt = monsters.entrySet().iterator();
        while (monstersIt.hasNext()) {
            TrackedMonster tracked = monstersIt.next().getValue();
            if (tracked.session.game.equals(game)) {
                if (tracked.entity.isValid()) {
                    tracked.entity.remove();
                }
                monstersIt.remove();
            }
        }
        Iterator<Map.Entry<UUID, BedbugShot>> bugIt = bedbugProjectiles.entrySet().iterator();
        while (bugIt.hasNext()) {
            BedbugShot shot = bugIt.next().getValue();
            if (shot.session.game.equals(game)) {
                if (shot.projectile.isValid()) {
                    shot.projectile.remove();
                }
                bugIt.remove();
            }
        }
        Iterator<Map.Entry<UUID, BridgeEgg>> eggIt = bridgeEggs.entrySet().iterator();
        while (eggIt.hasNext()) {
            BridgeEgg egg = eggIt.next().getValue();
            if (egg.session.game.equals(game)) {
                if (egg.projectile.isValid()) {
                    egg.projectile.remove();
                }
                eggIt.remove();
            }
        }
        Iterator<Map.Entry<UUID, DragonInfo>> dragonIt = dragons.entrySet().iterator();
        while (dragonIt.hasNext()) {
            DragonInfo dragon = dragonIt.next().getValue();
            if (dragon.session.game.equals(game)) {
                dragonIt.remove();
            }
        }
        World world = game.getGameWorld();
        if (world != null) {
            for (Entity entity : new ArrayList<>(world.getEntities())) {
                if (entity.getScoreboardTags().contains(CUSTOM_TAG)) {
                    entity.remove();
                }
            }
        }
        footstepTracker.clear();
    }

    private void cleanupAll() {
        for (TrackedMonster tracked : monsters.values()) {
            if (tracked.entity.isValid()) {
                tracked.entity.remove();
            }
        }
        monsters.clear();
        for (BedbugShot shot : bedbugProjectiles.values()) {
            if (shot.projectile.isValid()) {
                shot.projectile.remove();
            }
        }
        bedbugProjectiles.clear();
        for (BridgeEgg egg : bridgeEggs.values()) {
            if (egg.projectile.isValid()) {
                egg.projectile.remove();
            }
        }
        bridgeEggs.clear();
        dragons.clear();
        pendingThrows.clear();
        pendingPearls.clear();
        footstepTracker.clear();
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : new ArrayList<>(world.getEntities())) {
                if (entity.getScoreboardTags().contains(CUSTOM_TAG)) {
                    entity.remove();
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Custom items
    // ------------------------------------------------------------------

    @EventHandler(priority = org.bukkit.event.EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Player player = event.getPlayer();
        Block clicked = event.getClickedBlock();
        if (clicked != null && isChestBlock(clicked.getType())) {
            return;
        }
        ItemStack item = event.getItem();
        if (item == null || item.getType().isAir()) {
            item = player.getInventory().getItemInMainHand();
        }
        if (item == null || item.getType().isAir()) {
            return;
        }
        String shopId = shopService.shopId(item);
        if (shopId == null) {
            return;
        }
        boolean rightClick = event.getAction() == org.bukkit.event.block.Action.RIGHT_CLICK_AIR
                || event.getAction() == org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK;
        if (!rightClick) {
            return;
        }
        MatchSession session = shopService.sessionOf(player);
        if (session == null) {
            return;
        }
        switch (shopId) {
            case "FIREBALL" -> {
                event.setCancelled(true);
                PlayerState state = session.playerState(player.getUniqueId());
                long now = System.currentTimeMillis();
                long remaining = FIREBALL_COOLDOWN_MILLIS - (now - state.lastFireballAt);
                if (remaining > 0) {
                    long tenths = (remaining + 99L) / 100L;
                    player.sendMessage(Messages.fmt(Messages.FIREBALL_COOLDOWN, "%time%",
                            (tenths / 10) + "." + (tenths % 10)));
                    return;
                }
                if (!consumeCustomOne(player, ShopCatalog.Item.FIREBALL)) {
                    return;
                }
                Vector direction = player.getEyeLocation().getDirection().normalize();
                LargeFireball fireball = player.launchProjectile(LargeFireball.class, direction);
                if (fireball != null) {
                    fireball.setIsIncendiary(false);
                    fireball.setYield(FIREBALL_EXPLOSION_POWER);
                    fireball.addScoreboardTag(CUSTOM_TAG);
                }
                state.lastFireballAt = now;
            }
            case "DREAM_DEFENDER" -> {
                event.setCancelled(true);
                if (!consumeCustomOne(player, ShopCatalog.Item.DREAM_DEFENDER)) {
                    return;
                }
                Location spawnLocation;
                if (event.getClickedBlock() != null && event.getBlockFace() != null) {
                    spawnLocation = event.getClickedBlock().getRelative(event.getBlockFace())
                            .getLocation().add(0.5, 0.0, 0.5);
                } else {
                    spawnLocation = player.getLocation();
                }
                IronGolem golem = player.getWorld().spawn(
                        spawnLocation, IronGolem.class, CreatureSpawnEvent.SpawnReason.CUSTOM);
                golem.setPlayerCreated(false);
                golem.setRemoveWhenFarAway(false);
                golem.setPersistent(true);
                golem.setMaxHealth(30.0);
                golem.setHealth(30.0);
                golem.addScoreboardTag(CUSTOM_TAG);
                TrackedMonster tracked = new TrackedMonster(
                        golem, player.getUniqueId(), session.teamKey(player), session,
                        System.currentTimeMillis() + 240_000L, "梦境守卫");
                monsters.put(golem.getUniqueId(), tracked);
                updateMonsterName(tracked, System.currentTimeMillis());
            }
            case "BEDBUG", "BRIDGE_EGG" -> pendingThrows.put(player.getUniqueId(),
                    new PendingThrow(ShopCatalog.Item.valueOf(shopId), System.currentTimeMillis()));
            default -> {
            }
        }
    }

    @EventHandler
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        Projectile projectile = event.getEntity();
        if (projectile == null || !(projectile.getShooter() instanceof Player player)) {
            return;
        }
        if (projectile instanceof org.bukkit.entity.EnderPearl
                && shopService.sessionOf(player) != null) {
            pendingPearls.put(player.getUniqueId(), System.currentTimeMillis());
        }
        PendingThrow pending = pendingThrows.get(player.getUniqueId());
        if (pending == null) {
            String handId = shopService.shopId(player.getInventory().getItemInMainHand());
            if ("BRIDGE_EGG".equals(handId) && projectile instanceof Egg) {
                pending = new PendingThrow(ShopCatalog.Item.BRIDGE_EGG, System.currentTimeMillis());
            } else if ("BEDBUG".equals(handId) && projectile instanceof Snowball) {
                pending = new PendingThrow(ShopCatalog.Item.BEDBUG, System.currentTimeMillis());
            }
        }
        if (pending == null) {
            return;
        }
        if (System.currentTimeMillis() - pending.createdAt > 1500L) {
            pendingThrows.remove(player.getUniqueId());
            return;
        }
        MatchSession session = shopService.sessionOf(player);
        if (session == null) {
            return;
        }
        if (pending.item == ShopCatalog.Item.BEDBUG && projectile instanceof Snowball) {
            pendingThrows.remove(player.getUniqueId());
            bedbugProjectiles.put(projectile.getUniqueId(), new BedbugShot(
                    projectile, session, player.getUniqueId(), session.teamKey(player)));
            projectile.addScoreboardTag(CUSTOM_TAG);
        } else if (pending.item == ShopCatalog.Item.BRIDGE_EGG && projectile instanceof Egg) {
            pendingThrows.remove(player.getUniqueId());
            Location start = player.getLocation();
            Location launch = projectile.getLocation();
            int baseY = start.getBlockY() - 1;
            BridgeEgg egg = new BridgeEgg(
                    projectile, session, player.getUniqueId(), session.teamKey(player),
                    baseY, launch.getY(), launch);
            egg.lastBx = start.getBlockX();
            egg.lastBz = start.getBlockZ();
            bridgeEggs.put(projectile.getUniqueId(), egg);
            projectile.addScoreboardTag(CUSTOM_TAG);
        }
    }

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent event) {
        Projectile projectile = event.getEntity();
        if (projectile == null) {
            return;
        }
        UUID id = projectile.getUniqueId();
        BedbugShot shot = bedbugProjectiles.remove(id);
        if (shot != null) {
            Location hit;
            if (event.getHitEntity() != null) {
                hit = event.getHitEntity().getLocation();
            } else if (event.getHitBlock() != null) {
                Block block = event.getHitBlock();
                BlockFace face = event.getHitBlockFace();
                Block target = face == null ? block : block.getRelative(face);
                hit = target.getLocation().add(0.5, 0.0, 0.5);
            } else {
                hit = projectile.getLocation();
            }
            if (projectile.getWorld() != null) {
                Silverfish bug = projectile.getWorld().spawn(
                        hit, Silverfish.class, CreatureSpawnEvent.SpawnReason.CUSTOM);
                bug.addScoreboardTag(CUSTOM_TAG);
                bug.setRemoveWhenFarAway(false);
                bug.setPersistent(true);
                TrackedMonster tracked = new TrackedMonster(
                        bug, shot.owner, shot.teamKey, shot.session,
                        System.currentTimeMillis() + 15_000L, "蠹虫");
                monsters.put(bug.getUniqueId(), tracked);
                updateMonsterName(tracked, System.currentTimeMillis());
            }
            event.setCancelled(true);
            projectile.remove();
            return;
        }
        if (bridgeEggs.remove(id) != null) {
            event.setCancelled(true);
            projectile.remove();
        }
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        MatchSession session = shopService.sessionOf(player);
        if (session != null && isSpawnProtected(session, event.getBlockPlaced().getLocation())) {
            event.setCancelled(true);
            player.sendMessage(Messages.SPAWN_PROTECTED);
            return;
        }
        ItemStack item = event.getItemInHand();
        String shopId = shopService.shopId(item);
        if (shopId == null) {
            return;
        }
        if (session == null) {
            event.setCancelled(true);
            return;
        }
        switch (shopId) {
            case "TNT" -> {
                event.setCancelled(true);
                if (!consumeCustomOne(player, ShopCatalog.Item.TNT)) {
                    return;
                }
                Location location = event.getBlockPlaced().getLocation().add(0.5, 0.0, 0.5);
                TNTPrimed tnt = player.getWorld().spawn(location, TNTPrimed.class,
                        CreatureSpawnEvent.SpawnReason.CUSTOM);
                tnt.setFuseTicks(52);
                tnt.setIsIncendiary(false);
                tnt.setSource(player);
                tnt.addScoreboardTag(CUSTOM_TAG);
            }
            case "SPONGE" -> {
                event.setCancelled(true);
                if (!consumeCustomOne(player, ShopCatalog.Item.SPONGE)) {
                    return;
                }
                Block placed = event.getBlockPlaced();
                Bukkit.getScheduler().runTask(runtime.main(), () -> {
                    if (!runtime.main().isEnabled() || runtime.activeSession(session.game) == null) {
                        return;
                    }
                    placed.setType(Material.SPONGE, false);
                    try {
                        Region region = session.game.getRegion();
                        if (region != null) {
                            region.addBuiltDuringGame(placed.getLocation());
                        }
                    } catch (Throwable ignored) {
                    }
                    startSpongeAbsorb(placed, session);
                });
            }
            default -> {
            }
        }
    }

    private void startSpongeAbsorb(Block spongeBlock, MatchSession session) {
        World world = spongeBlock.getWorld();
        Location center = spongeBlock.getLocation().add(0.5, 0.5, 0.5);
        new BukkitRunnable() {
            int stage;

            @Override
            public void run() {
                if (!runtime.main().isEnabled() || runtime.activeSession(session.game) == null) {
                    cancel();
                    return;
                }
                Material currentSponge = world.getBlockAt(spongeBlock.getLocation()).getType();
                if (currentSponge != Material.SPONGE && currentSponge != Material.WET_SPONGE) {
                    cancel();
                    return;
                }
                stage++;
                int radius = Math.min(4, stage);
                Region region = session.game.getRegion();
                boolean absorbed = false;
                for (int dx = -radius; dx <= radius; dx++) {
                    for (int dy = -radius; dy <= radius; dy++) {
                        for (int dz = -radius; dz <= radius; dz++) {
                            Block block = world.getBlockAt(
                                    spongeBlock.getX() + dx, spongeBlock.getY() + dy, spongeBlock.getZ() + dz);
                            boolean removedWater = false;
                            if (block.getType() == Material.WATER) {
                                block.setType(Material.AIR, true);
                                removedWater = true;
                            } else if (block.getBlockData() instanceof Waterlogged waterlogged
                                    && waterlogged.isWaterlogged()) {
                                waterlogged.setWaterlogged(false);
                                block.setBlockData(waterlogged, true);
                                removedWater = true;
                            }
                            if (!removedWater) {
                                continue;
                            }
                            if (region != null) {
                                try {
                                    region.removeBlockBuiltDuringGame(block.getLocation());
                                } catch (Throwable ignored) {
                                }
                            }
                            world.spawnParticle(Particle.SPLASH,
                                    block.getLocation().add(0.5, 0.5, 0.5), 3, 0.25, 0.25, 0.25, 0.02);
                            absorbed = true;
                        }
                    }
                }
                if (absorbed) {
                    world.playSound(center, Sound.BLOCK_SPONGE_ABSORB, 0.8f, 1.0f);
                }
                if (stage >= 6) {
                    world.spawnParticle(Particle.CLOUD, center, 24, 0.45, 0.45, 0.45, 0.02);
                    world.playSound(center, Sound.BLOCK_SPONGE_BREAK, 1.0f, 1.0f);
                    world.getBlockAt(spongeBlock.getLocation()).setType(Material.AIR, true);
                    if (region != null) {
                        try {
                            region.removeBlockBuiltDuringGame(spongeBlock.getLocation());
                        } catch (Throwable ignored) {
                        }
                    }
                    cancel();
                }
            }
        }.runTaskTimer(runtime.main(), 1L, 10L);
    }

    @EventHandler
    public void onFoodLevelChange(FoodLevelChangeEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (event.getFoodLevel() < 20) {
            event.setCancelled(true);
            player.setFoodLevel(20);
            player.setExhaustion(0f);
        }
    }

    @EventHandler
    public void onConsume(PlayerItemConsumeEvent event) {
        Player player = event.getPlayer();
        ItemStack item = event.getItem();
        String shopId = shopService.shopId(item);
        if (shopId == null) {
            return;
        }
        MatchSession session = shopService.sessionOf(player);
        if (session == null) {
            event.setCancelled(true);
            return;
        }
        PlayerState state = session.playerState(player.getUniqueId());
        switch (shopId) {
            case "MAGIC_MILK" -> {
                event.setCancelled(true);
                if (!consumeCustomOne(player, ShopCatalog.Item.MAGIC_MILK)) {
                    return;
                }
                state.trapImmuneUntil = System.currentTimeMillis() + 30_000L;
                player.sendActionBar(Messages.MILK_IMMUNITY_ACTIONBAR);
            }
            case "SPEED_POTION" -> {
                player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 45 * 20, 1));
                removeBottleNextTick(player);
            }
            case "JUMP_POTION" -> {
                player.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 45 * 20, 4));
                removeBottleNextTick(player);
            }
            case "INVISIBILITY_POTION" -> {
                player.removePotionEffect(PotionEffectType.INVISIBILITY);
                player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 30 * 20, 0,
                        false, false, true));
                player.getInventory().setArmorContents(new ItemStack[4]);
                state.invisibilityArmorHidden = true;
                footstepTracker.clear(player.getUniqueId());
                removeBottleNextTick(player);
            }
            default -> {
            }
        }
    }

    private void removeBottleNextTick(Player player) {
        Bukkit.getScheduler().runTask(runtime.main(), () ->
                ShopService.removeMaterial(player, Material.GLASS_BOTTLE, 1));
    }

    private boolean consumeCustomOne(Player player, ShopCatalog.Item kind) {
        ItemStack[] contents = player.getInventory().getContents();
        for (int i = 0; i < contents.length; i++) {
            ItemStack stack = contents[i];
            if (stack == null) {
                continue;
            }
            if (!kind.name().equals(shopService.shopId(stack))) {
                continue;
            }
            if (stack.getAmount() <= 1) {
                player.getInventory().setItem(i, null);
            } else {
                stack.setAmount(stack.getAmount() - 1);
                player.getInventory().setItem(i, stack);
            }
            return true;
        }
        return false;
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        String title = event.getView().getTitle();
        if (Messages.SHOP_TITLE.equals(title) || Messages.UPGRADE_TITLE.equals(title)) {
            event.setCancelled(true);
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        MatchSession session = shopService.sessionOf(player);
        if (session == null) {
            return;
        }
        InventoryType type = top.getType();
        if (type != InventoryType.CHEST && type != InventoryType.ENDER_CHEST) {
            return;
        }
        Inventory clicked = event.getClickedInventory();
        if (clicked == null) {
            return;
        }
        boolean enderChest = type == InventoryType.ENDER_CHEST;
        boolean clickedTop = clicked.equals(top);
        if (event.isShiftClick()) {
            if (!clickedTop && isChestDepositBlocked(event.getCurrentItem(), enderChest)) {
                event.setCancelled(true);
                return;
            }
            if (enderChest) {
                scheduleEnsureSword(player, session);
            }
            return;
        }
        if (event.getAction() == InventoryAction.HOTBAR_SWAP) {
            if (clickedTop) {
                int hotbar = event.getHotbarButton();
                if (hotbar >= 0 && isChestDepositBlocked(player.getInventory().getItem(hotbar), enderChest)) {
                    event.setCancelled(true);
                    return;
                }
            }
            if (enderChest) {
                scheduleEnsureSword(player, session);
            }
            return;
        }
        if (clickedTop && isChestDepositBlocked(event.getCursor(), enderChest)) {
            event.setCancelled(true);
            return;
        }
        if (enderChest) {
            scheduleEnsureSword(player, session);
        }
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChestDrag(InventoryDragEvent event) {
        Inventory top = event.getView().getTopInventory();
        InventoryType type = top.getType();
        if (type != InventoryType.CHEST && type != InventoryType.ENDER_CHEST) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        MatchSession session = shopService.sessionOf(player);
        if (session == null) {
            return;
        }
        boolean enderChest = type == InventoryType.ENDER_CHEST;
        if (isChestDepositBlocked(event.getOldCursor(), enderChest)) {
            int topSize = top.getSize();
            for (int rawSlot : event.getRawSlots()) {
                if (rawSlot < topSize) {
                    event.setCancelled(true);
                    return;
                }
            }
        }
        if (enderChest) {
            scheduleEnsureSword(player, session);
        }
    }

    @EventHandler
    public void onEnderChestClose(InventoryCloseEvent event) {
        if (event.getInventory().getType() != InventoryType.ENDER_CHEST) {
            return;
        }
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        MatchSession session = shopService.sessionOf(player);
        if (session != null) {
            scheduleEnsureSword(player, session);
        }
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        ItemStack dropped = event.getItemDrop().getItemStack();
        if (ShopService.isPermanentGear(dropped)) {
            event.setCancelled(true);
            return;
        }
        if (dropped.getType().name().endsWith("_SWORD")) {
            Player player = event.getPlayer();
            MatchSession session = shopService.sessionOf(player);
            if (session != null) {
                scheduleEnsureSword(player, session);
            }
        }
    }

    private void scheduleEnsureSword(Player player, MatchSession session) {
        if (player == null || session == null) {
            return;
        }
        Bukkit.getScheduler().runTask(runtime.main(), () -> {
            if (!player.isOnline() || player.isDead()) {
                return;
            }
            if (!session.gameStarted || ShopService.isMatchEnding(session)) {
                return;
            }
            if (runtime.gameOf(player) != session.game
                    || session.game.isSpectator(player)
                    || session.game.getTeamOfPlayer(player) == null) {
                return;
            }
            shopService.ensureStarterSword(player, session);
        });
    }

    @EventHandler
    public void onTeleport(PlayerTeleportEvent event) {
        Player player = event.getPlayer();
        MatchSession session = shopService.sessionOf(player);
        if (session == null) {
            return;
        }
        Long launchedAt = pendingPearls.get(player.getUniqueId());
        boolean pearl = event.getCause() == PlayerTeleportEvent.TeleportCause.ENDER_PEARL
                || (launchedAt != null && System.currentTimeMillis() - launchedAt < 5000L);
        if (!pearl) {
            return;
        }
        pendingPearls.remove(player.getUniqueId());
        Location to = event.getTo();
        if (to == null || to.getWorld() == null || !to.getWorld().equals(session.game.getGameWorld())
                || !session.game.isLocationInArena(to)) {
            event.setCancelled(true);
            return;
        }
        Bukkit.getScheduler().runTask(runtime.main(), () -> applyPearlDamage(player, session));
    }

    private void applyPearlDamage(Player player, MatchSession session) {
        if (player == null || !player.isOnline() || player.isDead()
                || runtime.activeSession(session.game) == null) {
            return;
        }
        player.setFallDistance(0f);
        double remaining = 4.0;
        double absorption = player.getAbsorptionAmount();
        if (absorption > 0) {
            double taken = Math.min(absorption, remaining);
            player.setAbsorptionAmount(absorption - taken);
            remaining -= taken;
        }
        if (remaining <= 0) {
            return;
        }
        double health = player.getHealth();
        if (health > remaining) {
            player.setHealth(health - remaining);
        } else {
            player.setHealth(0.0);
        }
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_HURT, 1.0f, 1.0f);
    }

    // ------------------------------------------------------------------
    // Water buckets, sponge and explosions
    // ------------------------------------------------------------------

    @EventHandler(priority = org.bukkit.event.EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        Player player = event.getPlayer();
        MatchSession session = shopService.sessionOf(player);
        if (session == null) {
            return;
        }
        Location target = event.getBlockClicked().getRelative(event.getBlockFace()).getLocation();
        if (isSpawnProtected(session, target)) {
            event.setCancelled(true);
            player.sendMessage(Messages.SPAWN_PROTECTED);
            return;
        }
        if (!isCustomWaterBucket(player, event)) {
            return;
        }
        if (!session.game.isLocationInArena(target)) {
            event.setCancelled(true);
            return;
        }
        EquipmentSlot hand = event.getHand();
        Bukkit.getScheduler().runTask(runtime.main(), () -> clearUsedBucket(player, hand));
    }

    private boolean isCustomWaterBucket(Player player, PlayerBucketEmptyEvent event) {
        String id = shopService.shopId(event.getItemStack());
        if (id == null && player != null) {
            ItemStack hand = event.getHand() == EquipmentSlot.OFF_HAND
                    ? player.getInventory().getItemInOffHand()
                    : player.getInventory().getItemInMainHand();
            id = shopService.shopId(hand);
        }
        return "WATER_BUCKET".equals(id);
    }

    private void clearUsedBucket(Player player, EquipmentSlot hand) {
        if (player == null || !player.isOnline()) {
            return;
        }
        ItemStack held = hand == EquipmentSlot.OFF_HAND
                ? player.getInventory().getItemInOffHand()
                : player.getInventory().getItemInMainHand();
        if (held != null && held.getType() == Material.BUCKET) {
            if (hand == EquipmentSlot.OFF_HAND) {
                player.getInventory().setItemInOffHand(null);
            } else {
                player.getInventory().setItemInMainHand(null);
            }
        } else {
            ShopService.removeMaterial(player, Material.BUCKET, 1);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onLiquidFlow(BlockFromToEvent event) {
        Material flowType = event.getBlock().getType();
        if (flowType != Material.WATER && flowType != Material.LAVA) {
            return;
        }
        MatchSession session = runtime.activeSessionByWorld(event.getToBlock().getWorld());
        if (session == null || !session.gameStarted) {
            return;
        }
        World world = session.game.getGameWorld();
        if (world == null || !world.equals(event.getToBlock().getWorld())) {
            return;
        }
        if (isSpawnProtected(session, event.getToBlock().getLocation())) {
            event.setCancelled(true);
        }
    }

    private boolean isSpawnProtected(MatchSession session, Location location) {
        if (session == null || location == null || location.getWorld() == null) {
            return false;
        }
        World world = session.game.getGameWorld();
        if (world == null || !world.equals(location.getWorld())) {
            return false;
        }
        double radiusSquared = SPAWN_PROTECTION_RADIUS * SPAWN_PROTECTION_RADIUS;
        for (String teamKey : new String[]{"Red", "Blue"}) {
            Location spawn = session.teamSpawn(teamKey);
            if (spawn == null || spawn.getWorld() == null
                    || !spawn.getWorld().equals(location.getWorld())) {
                continue;
            }
            double dx = (location.getBlockX() + 0.5) - spawn.getX();
            double dz = (location.getBlockZ() + 0.5) - spawn.getZ();
            if (dx * dx + dz * dz > radiusSquared) {
                continue;
            }
            int dy = location.getBlockY() - spawn.getBlockY();
            if (dy >= -SPAWN_PROTECTION_BELOW && dy <= SPAWN_PROTECTION_ABOVE) {
                return true;
            }
        }
        return false;
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        if (shopService.sessionOf(event.getPlayer()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onEggThrow(PlayerEggThrowEvent event) {
        if (event.getEgg() != null && event.getEgg().getScoreboardTags().contains(CUSTOM_TAG)) {
            event.setHatching(false);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDragonChangeBlock(EntityChangeBlockEvent event) {
        if (event.getEntity() instanceof EnderDragon dragon
                && dragons.containsKey(dragon.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onExplosionPrime(ExplosionPrimeEvent event) {
        MatchSession session = runtime.activeSessionByWorld(event.getEntity().getWorld());
        if (session != null && event.getEntity().getWorld().equals(session.game.getGameWorld())) {
            event.setFire(false);
        }
    }

    // ------------------------------------------------------------------
    // Explosions, friendly fire and monster AI
    // ------------------------------------------------------------------

    @EventHandler(priority = org.bukkit.event.EventPriority.HIGH, ignoreCancelled = true)
    public void onExplosionDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        if (shopService.sessionOf(victim) == null) {
            return;
        }
        EntityDamageEvent.DamageCause cause = event.getCause();
        if (cause == EntityDamageEvent.DamageCause.ENTITY_EXPLOSION
                || cause == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION) {
            event.setDamage(Math.min(event.getDamage(), 10.0));
        }
    }

    @EventHandler
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        if (event.isCancelled()) {
            return;
        }
        Entity victim = event.getEntity();
        Entity damager = event.getDamager();

        if (victim instanceof Player dragonVictim && damager instanceof EnderDragon) {
            DragonInfo dragon = dragons.get(damager.getUniqueId());
            if (dragon != null) {
                String teamKey = dragon.session.teamKey(dragonVictim);
                if (teamKey != null && teamKey.equals(dragon.teamKey)) {
                    event.setCancelled(true);
                    return;
                }
            }
        }

        TrackedMonster victimMonster = monsters.get(victim.getUniqueId());
        if (victimMonster != null) {
            Player attacker = resolvePlayer(damager);
            if (attacker != null) {
                String teamKey = victimMonster.session.teamKey(attacker);
                if (teamKey != null && teamKey.equals(victimMonster.teamKey)) {
                    event.setCancelled(true);
                    return;
                }
            }
        }

        TrackedMonster damagerMonster = monsters.get(damager.getUniqueId());
        if (damagerMonster != null) {
            if (victim instanceof Player target) {
                String teamKey = damagerMonster.session.teamKey(target);
                if (teamKey != null && teamKey.equals(damagerMonster.teamKey)) {
                    event.setCancelled(true);
                    return;
                }
            }
            if (damager instanceof IronGolem) {
                event.setDamage(Math.min(event.getDamage(), 4.5));
            }
        }

        Player owner = resolvePlayer(damager);
        if (owner != null && victim instanceof Player target) {
            MatchSession session = shopService.sessionOf(owner);
            if (session != null && session.hasPlayer(target.getUniqueId())) {
                String ownerTeam = session.teamKey(owner);
                String victimTeam = session.teamKey(target);
                if (ownerTeam != null && ownerTeam.equals(victimTeam)) {
                    if (owner.getUniqueId().equals(target.getUniqueId())
                            && (damager instanceof TNTPrimed || damager instanceof Fireball)) {
                        if (damager instanceof TNTPrimed) {
                            event.setDamage(Math.min(event.getDamage() * 0.4, 6.0));
                        } else {
                            event.setDamage(Math.min(event.getDamage() * 0.25, 2.5));
                        }
                    } else {
                        event.setCancelled(true);
                        return;
                    }
                } else if (damager instanceof TNTPrimed) {
                    event.setDamage(Math.min(event.getDamage(), 10.0));
                } else if (damager instanceof Fireball) {
                    event.setDamage(Math.min(event.getDamage(), 6.0));
                }
            }
        }
    }

    private Player resolvePlayer(Entity entity) {
        if (entity instanceof Player player) {
            return player;
        }
        if (entity instanceof Projectile projectile && projectile.getShooter() instanceof Player player) {
            return player;
        }
        if (entity instanceof TNTPrimed tnt && tnt.getSource() instanceof Player player) {
            return player;
        }
        if (entity instanceof Fireball fireball && fireball.getShooter() instanceof Player player) {
            return player;
        }
        return null;
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.HIGH, ignoreCancelled = true)
    public void onDamageRecord(EntityDamageEvent event) {
        if (event.getFinalDamage() <= 0) {
            return;
        }
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        MatchSession session = shopService.sessionOf(victim);
        if (session == null || !session.gameStarted) {
            return;
        }
        PlayerState state = session.playerState(victim.getUniqueId());
        long now = System.currentTimeMillis();
        state.lastDamageAt = now;
        state.lastDamageCause = event.getCause().name();
        state.lastDamageKind = "OTHER";
        state.lastDamageMobName = null;

        if (!(event instanceof EntityDamageByEntityEvent by)) {
            if (event.getCause() == EntityDamageEvent.DamageCause.FALL) {
                state.lastDamageKind = "FALL";
            } else if (event.getCause() == EntityDamageEvent.DamageCause.VOID) {
                state.lastDamageKind = "VOID";
            }
            return;
        }

        Entity damager = by.getDamager();
        Player attacker = resolvePlayer(damager);
        TrackedMonster monster = monsters.get(damager.getUniqueId());
        if (attacker == null && monster != null && monster.session == session) {
            state.lastDamageMobName = monster.label;
            state.lastDamageKind = "MOB";
            Player owner = Bukkit.getPlayer(monster.owner);
            if (owner != null && owner.isOnline()) {
                attacker = owner;
            }
        }
        if (attacker == null && damager instanceof EnderDragon) {
            DragonInfo dragon = dragons.get(damager.getUniqueId());
            if (dragon != null && dragon.session == session) {
                state.lastDamageMobName = dragon.label;
            } else {
                state.lastDamageMobName = "末影龙";
            }
            state.lastDamageKind = "MOB";
        }
        if (state.lastDamageKind.equals("OTHER")) {
            if (damager instanceof org.bukkit.entity.Arrow) {
                state.lastDamageKind = "BOW";
            } else if (damager instanceof Fireball || damager instanceof TNTPrimed
                    || event.getCause() == EntityDamageEvent.DamageCause.ENTITY_EXPLOSION
                    || event.getCause() == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION) {
                state.lastDamageKind = "EXPLOSION";
            } else if (damager instanceof LivingEntity) {
                state.lastDamageKind = "MOB";
            } else if (damager instanceof Player) {
                state.lastDamageKind = "MELEE";
            }
        }
        if (attacker == null) {
            return;
        }
        if (shopService.sessionOf(attacker) != session || !session.isEnemy(attacker, victim)) {
            return;
        }
        state.recordAttack(attacker.getUniqueId(), now);
    }

    @EventHandler
    public void onTarget(EntityTargetEvent event) {
        DragonInfo dragon = dragons.get(event.getEntity().getUniqueId());
        if (dragon != null) {
            if (event.getTarget() == null) {
                return;
            }
            if (!(event.getTarget() instanceof Player player)
                    || !dragon.session.gameStarted
                    || !dragon.session.hasPlayer(player.getUniqueId())
                    || dragon.teamKey.equals(dragon.session.teamKey(player))) {
                event.setCancelled(true);
            }
            return;
        }
        TrackedMonster monster = monsters.get(event.getEntity().getUniqueId());
        if (monster == null || !(event.getTarget() instanceof Player player)) {
            return;
        }
        String teamKey = monster.session.teamKey(player);
        if (teamKey == null || teamKey.equals(monster.teamKey)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onExplode(EntityExplodeEvent event) {
        MatchSession session = runtime.activeSessionByWorld(event.getEntity().getWorld());
        if (session == null) {
            return;
        }
        World world = event.getEntity().getWorld();
        World gameWorld = session.game.getGameWorld();
        if (gameWorld != null && !world.equals(gameWorld)) {
            return;
        }
        boolean fireball = event.getEntity() instanceof Fireball;
        Region region = session.game.getRegion();
        event.blockList().removeIf(block -> {
            Material type = block.getType();
            if (type.name().endsWith("_BED")) {
                return true;
            }
            if (isBlastProof(type)) {
                return true;
            }
            return region == null || !region.isBlockAddedDuringGame(block.getLocation());
        });
        if (fireball && runtime.activeSession(session.game) == session) {
            Location center = event.getLocation().clone();
            Bukkit.getScheduler().runTask(runtime.main(), () -> applyFireballKnockback(session, center));
        }
    }

    private static boolean isBlastProof(Material type) {
        if (type == Material.GLASS || type == Material.OBSIDIAN || type == Material.END_STONE) {
            return true;
        }
        return type.name().endsWith("_STAINED_GLASS");
    }

    private void applyFireballKnockback(MatchSession session, Location center) {
        if (runtime.activeSession(session.game) != session) {
            return;
        }
        long now = System.currentTimeMillis();
        for (UUID id : session.roster) {
            Player player = Bukkit.getPlayer(id);
            if (player == null || !player.isOnline() || player.isDead()
                    || player.getGameMode() == GameMode.SPECTATOR
                    || session.game.isSpectator(player)) {
                continue;
            }
            PlayerState state = session.playerState(id);
            if (state.respawnProtectedUntil > now) {
                continue;
            }
            if (center.getWorld() == null || !player.getWorld().equals(center.getWorld())) {
                continue;
            }
            Location l = player.getLocation().add(0, 0.6, 0);
            double d = l.distance(center);
            if (d > FIREBALL_KNOCKBACK_RADIUS) {
                continue;
            }
            double f = 1.0 - d / FIREBALL_KNOCKBACK_RADIUS;
            Vector dir = l.toVector().subtract(center.toVector());
            if (dir.lengthSquared() < 1.0E-4) {
                dir = new Vector(0, 1, 0);
            }
            dir = dir.normalize();
            double h = 1.90 * f;
            double v = 0.60 + 0.45 * f * Math.max(0.2, dir.getY());
            Vector vel = new Vector(dir.getX() * h, Math.min(1.1, v), dir.getZ() * h);
            player.setVelocity(player.getVelocity().multiply(0.2).add(vel));
        }
    }

    // ------------------------------------------------------------------
    // Tick tasks
    // ------------------------------------------------------------------

    private void tickNaturalRegen(long now) {
        for (MatchSession session : runtime.activeSessions()) {
            if (!session.gameStarted || ShopService.isMatchEnding(session)) {
                continue;
            }
            for (UUID id : session.roster) {
                PlayerState state = session.playerState(id);
                Player player = Bukkit.getPlayer(id);
                if (player == null || !player.isOnline() || player.isDead()
                        || player.getGameMode() == GameMode.SPECTATOR
                        || runtime.gameOf(player) != session.game
                        || session.game.isSpectator(player)
                        || session.game.getTeamOfPlayer(player) == null) {
                    state.nextNaturalRegenAt = 0L;
                    continue;
                }
                if (player.getFoodLevel() < 20) {
                    player.setFoodLevel(20);
                    player.setExhaustion(0f);
                }
                double maxHealth = maxHealthOf(player);
                double health = player.getHealth();
                if (health <= 0.0 || health >= maxHealth) {
                    state.nextNaturalRegenAt = 0L;
                    continue;
                }
                if (state.nextNaturalRegenAt <= 0L) {
                    state.nextNaturalRegenAt = now + NATURAL_REGEN_INTERVAL_MILLIS;
                    continue;
                }
                if (now >= state.nextNaturalRegenAt) {
                    double healed = Math.min(maxHealth, health + NATURAL_REGEN_AMOUNT);
                    player.setHealth(healed);
                    state.nextNaturalRegenAt = healed >= maxHealth ? 0L : now + NATURAL_REGEN_INTERVAL_MILLIS;
                }
            }
        }
    }

    private static double maxHealthOf(Player player) {
        AttributeInstance attr = player.getAttribute(Attribute.MAX_HEALTH);
        return attr == null ? 20.0 : attr.getValue();
    }

    private void tickRespawns(long now) {
        for (MatchSession session : runtime.activeSessions()) {
            if (!session.gameStarted || ShopService.isMatchEnding(session)) {
                continue;
            }
            for (UUID id : session.roster) {
                PlayerState state = session.playerState(id);
                if (state.respawnAt <= 0L) {
                    continue;
                }
                Player player = Bukkit.getPlayer(id);
                if (player == null || !player.isOnline() || runtime.gameOf(player) != session.game) {
                    state.respawnAt = 0L;
                    state.lastRespawnSecond = -1;
                    continue;
                }
                if (now >= state.respawnAt) {
                    state.respawnAt = 0L;
                    state.lastRespawnSecond = -1;
                    GamePlayer gamePlayer = Main.getPlayerGameProfile(player);
                    if (gamePlayer != null && gamePlayer.isInGame()
                            && gamePlayer.getGame() == session.game && gamePlayer.isSpectator) {
                        session.game.makePlayerFromSpectator(gamePlayer);
                    }
                    continue;
                }
                int seconds = (int) Math.ceil((state.respawnAt - now) / 1000.0);
                if (seconds != state.lastRespawnSecond) {
                    showRespawnCountdown(player, seconds, state);
                }
            }
        }
    }

    private void tickTimeline() {
        for (MatchSession session : new ArrayList<>(runtime.activeSessions())) {
            if (!session.gameStarted || ShopService.isMatchEnding(session)) {
                continue;
            }
            int elapsed = session.elapsedSeconds();
            while (session.nextTimelineEvent < BedwarsTimeline.EVENTS.length) {
                BedwarsTimeline.Event event = BedwarsTimeline.EVENTS[session.nextTimelineEvent];
                if (elapsed < event.seconds()) {
                    break;
                }
                session.nextTimelineEvent++;
                applyTimelineEvent(session, event);
                if (!session.gameStarted || ShopService.isMatchEnding(session)
                        || runtime.activeSession(session.game) != session) {
                    break;
                }
            }
        }
    }

    private void applyTimelineEvent(MatchSession session, BedwarsTimeline.Event event) {
        switch (event.kind()) {
            case DIAMOND_TIER -> {
                runtime.upgradeService().applyGeneratorSpeed(session, Material.DIAMOND, event.tier());
                broadcastSession(session, "§r");
                broadcastSession(session, Messages.fmt(Messages.TIMELINE_GENERATOR_UPGRADE,
                        "%resource%", "钻石", "%tier%", event.level()));
                broadcastSession(session, "§r");
            }
            case EMERALD_TIER -> {
                runtime.upgradeService().applyGeneratorSpeed(session, Material.EMERALD, event.tier());
                broadcastSession(session, "§r");
                broadcastSession(session, Messages.fmt(Messages.TIMELINE_GENERATOR_UPGRADE,
                        "%resource%", "绿宝石", "%tier%", event.level()));
                broadcastSession(session, "§r");
            }
            case BED_DESTRUCTION -> {
                for (String teamKey : new String[]{"Red", "Blue"}) {
                    RunningTeam team = session.runningTeam(teamKey);
                    if (team != null && team.isTargetBlockExists()) {
                        try {
                            session.game.targetBlockExplode(team);
                        } catch (Throwable throwable) {
                            runtime.logger().warning("Failed to destroy target block for "
                                    + teamKey + " in '" + session.mapName + "': " + throwable);
                        }
                    }
                }
                broadcastSession(session, "§r");
                broadcastSession(session, Messages.TIMELINE_BEDS_DESTROYED);
                broadcastSession(session, "§r");
                for (UUID id : session.roster) {
                    Player player = Bukkit.getPlayer(id);
                    if (player != null && player.isOnline()) {
                        player.sendTitle(Messages.TIMELINE_BEDS_DESTROYED,
                                Messages.TIMELINE_BEDS_DESTROYED_SUBTITLE, 10, 60, 20);
                        player.playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 1.0f, 1.0f);
                    }
                }
            }
            case SUDDEN_DEATH -> {
                broadcastSession(session, "§r");
                broadcastSession(session, Messages.TIMELINE_SUDDEN_DEATH);
                for (String teamKey : new String[]{"Red", "Blue"}) {
                    RunningTeam team = session.runningTeam(teamKey);
                    if (team == null || !team.isAlive()) {
                        continue;
                    }
                    int dragonsForTeam = session.teamState(teamKey).dragonBuff > 0 ? 2 : 1;
                    for (int i = 0; i < dragonsForTeam; i++) {
                        spawnDragon(session, teamKey);
                    }
                    broadcastSession(session, "  " + Messages.fmt(Messages.TIMELINE_DRAGON_LINE,
                            "%team%", session.teamDisplay(teamKey),
                            "%n%", String.valueOf(dragonsForTeam)));
                }
                broadcastSession(session, "§r");
                for (UUID id : session.roster) {
                    Player player = Bukkit.getPlayer(id);
                    if (player != null && player.isOnline()) {
                        player.sendTitle("§c§l突然死亡", Messages.TIMELINE_SUDDEN_DEATH_SUBTITLE, 10, 50, 20);
                        player.playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 1.0f, 1.0f);
                    }
                }
            }
            case GAME_END -> finishTimeline(session);
        }
    }

    private void finishTimeline(MatchSession session) {
        RunningTeam winner = null;
        int aliveTeams = 0;
        for (String teamKey : new String[]{"Red", "Blue"}) {
            RunningTeam team = session.runningTeam(teamKey);
            if (team != null && team.isAlive()) {
                aliveTeams++;
                winner = team;
            }
        }
        if (aliveTeams != 1) {
            winner = null;
        }
        RunningTeam finalWinner = winner;
        for (UUID id : session.roster) {
            Player player = Bukkit.getPlayer(id);
            if (player == null || !player.isOnline()) {
                continue;
            }
            String winnerKey = finalWinner == null ? null : MatchSession.teamKeyOf(finalWinner);
            boolean won = winnerKey != null && winnerKey.equals(session.teamKey(player));
            player.sendTitle(won ? "§6§l胜利！" : Messages.TIMELINE_GAME_END_TITLE,
                    won ? "§f你赢得了本场对局！" : "§f本场对局已结束。", 5, 80, 20);
        }
        session.game.forceEndGame(finalWinner);
    }

    private void spawnDragon(MatchSession session, String teamKey) {
        World world = session.game.getGameWorld();
        if (world == null) {
            return;
        }
        Location center = arenaCenter(session, world);
        if (center == null) {
            return;
        }
        String teamName = "Red".equals(teamKey) ? "红队" : "蓝队";
        String teamColor = "Red".equals(teamKey) ? "§c" : "§9";
        String label = teamColor + teamName + "末影龙";
        EnderDragon dragon = world.spawn(center, EnderDragon.class, CreatureSpawnEvent.SpawnReason.CUSTOM);
        if (dragon == null) {
            return;
        }
        dragon.setCustomName(label);
        dragon.setCustomNameVisible(true);
        dragon.setRemoveWhenFarAway(false);
        dragon.setPersistent(true);
        dragon.addScoreboardTag(CUSTOM_TAG);
        dragons.put(dragon.getUniqueId(), new DragonInfo(session, teamKey, label));
    }

    private Location arenaCenter(MatchSession session, World world) {
        Location pos1 = session.game.getPos1();
        Location pos2 = session.game.getPos2();
        if (pos1 != null && pos2 != null) {
            return new Location(world,
                    (pos1.getX() + pos2.getX()) / 2.0,
                    Math.max(pos1.getY(), pos2.getY()) + 12.0,
                    (pos1.getZ() + pos2.getZ()) / 2.0);
        }
        Location red = session.teamSpawn("Red");
        Location blue = session.teamSpawn("Blue");
        if (red != null && blue != null) {
            return new Location(world,
                    (red.getX() + blue.getX()) / 2.0,
                    Math.max(red.getY(), blue.getY()) + 12.0,
                    (red.getZ() + blue.getZ()) / 2.0);
        }
        return world.getSpawnLocation().clone().add(0, 12, 0);
    }

    private void broadcastSession(MatchSession session, String message) {
        if (session == null || message == null) {
            return;
        }
        for (UUID id : session.roster) {
            Player player = Bukkit.getPlayer(id);
            if (player != null && player.isOnline()) {
                player.sendMessage(message);
            }
        }
    }

    private void updateMonsterName(TrackedMonster monster, long now) {
        if (monster == null || monster.entity == null || !monster.entity.isValid()) {
            return;
        }
        long remaining = Math.max(0L, monster.expireAt - now);
        int seconds = (int) ((remaining + 999L) / 1000L);
        String teamColor = "Red".equals(monster.teamKey) ? "§c" : "§9";
        String teamName = monster.session.teamDisplay(monster.teamKey);
        monster.entity.setCustomName("§8[§e" + seconds + "s§8] " + teamColor + teamName
                + " §f" + monster.label);
        monster.entity.setCustomNameVisible(true);
    }

    private void tickMonsters() {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, TrackedMonster>> iterator = monsters.entrySet().iterator();
        while (iterator.hasNext()) {
            TrackedMonster monster = iterator.next().getValue();
            Entity entity = monster.entity;
            if (!entity.isValid() || now >= monster.expireAt) {
                if (entity.isValid()) {
                    entity.remove();
                }
                iterator.remove();
                continue;
            }
            updateMonsterName(monster, now);
            if (!(entity instanceof Mob mob)) {
                continue;
            }
            Player nearest = null;
            double best = Double.MAX_VALUE;
            World world = entity.getWorld();
            for (UUID id : monster.session.roster) {
                Player player = Bukkit.getPlayer(id);
                if (player == null || !player.isOnline() || player.isDead()) {
                    continue;
                }
                if (!player.getWorld().equals(world)) {
                    continue;
                }
                if (player.getGameMode() == GameMode.SPECTATOR
                        || monster.session.game.isSpectator(player)) {
                    continue;
                }
                String teamKey = monster.session.teamKey(player);
                if (teamKey == null || teamKey.equals(monster.teamKey)) {
                    continue;
                }
                double distance = player.getLocation().distanceSquared(entity.getLocation());
                if (distance < best) {
                    best = distance;
                    nearest = player;
                }
            }
            mob.setTarget(nearest);
        }
    }

    private void tickInvisibility(long now) {
        for (MatchSession session : runtime.activeSessions()) {
            for (UUID id : session.roster) {
                Player player = Bukkit.getPlayer(id);
                if (player == null || !player.isOnline() || player.isDead()) {
                    footstepTracker.clear(id);
                    continue;
                }
                PlayerState state = session.playerState(id);
                if (state.invisibilityArmorHidden && !player.hasPotionEffect(PotionEffectType.INVISIBILITY)) {
                    state.invisibilityArmorHidden = false;
                    footstepTracker.clear(id);
                    if (player.getGameMode() != GameMode.SPECTATOR
                            && !session.game.isSpectator(player)) {
                        shopService.applyArmor(player, session);
                    }
                    continue;
                }
                if (!state.invisibilityArmorHidden
                        || !player.hasPotionEffect(PotionEffectType.INVISIBILITY)
                        || !session.gameStarted
                        || player.getGameMode() == GameMode.SPECTATOR
                        || session.game.isSpectator(player)) {
                    footstepTracker.clear(id);
                    continue;
                }
                if (!player.isOnGround()) {
                    continue;
                }
                Location location = player.getLocation();
                World world = location.getWorld();
                if (world == null) {
                    footstepTracker.clear(id);
                    continue;
                }
                FootstepTracker.Step step = footstepTracker.advance(
                        id, world.getUID().toString(),
                        location.getX(), location.getY(), location.getZ());
                if (step != null) {
                    world.spawnParticle(Particle.DUST,
                            new Location(world, step.x(), step.y(), step.z()),
                            1, 0.0, 0.0, 0.0, 0.0,
                            new Particle.DustOptions(Color.fromRGB(105, 105, 105), 0.8f));
                }
            }
        }
    }

    private void tick() {
        long now = System.currentTimeMillis();
        tickRespawns(now);
        tickNaturalRegen(now);
        tickTimeline();
        tickInvisibility(now);
        pendingThrows.entrySet().removeIf(entry -> now - entry.getValue().createdAt > 1500L);

        Iterator<Map.Entry<UUID, BridgeEgg>> iterator = bridgeEggs.entrySet().iterator();
        while (iterator.hasNext()) {
            BridgeEgg egg = iterator.next().getValue();
            Projectile projectile = egg.projectile;
            if (!projectile.isValid() || projectile.isDead() || egg.ticks++ > 80) {
                if (projectile.isValid()) {
                    projectile.remove();
                }
                iterator.remove();
                continue;
            }
            if (egg.columns >= 40) {
                if (projectile.isValid()) {
                    projectile.remove();
                }
                iterator.remove();
                continue;
            }
            MatchSession session = egg.session;
            World world = session.game.getGameWorld();
            if (world == null || !world.equals(projectile.getWorld())) {
                continue;
            }
            Location location = projectile.getLocation();
            int bx = location.getBlockX();
            int bz = location.getBlockZ();
            if (bx == egg.lastBx && bz == egg.lastBz) {
                egg.lastY = location.getY();
                continue;
            }
            int totalSteps = Math.abs(bx - egg.lastBx) + Math.abs(bz - egg.lastBz);
            int step = 0;
            while ((bx != egg.lastBx || bz != egg.lastBz) && egg.columns < 40) {
                int dx = bx - egg.lastBx;
                int dz = bz - egg.lastBz;
                boolean moveX = Math.abs(dx) >= Math.abs(dz);
                if (moveX) {
                    egg.lastBx += Integer.signum(dx);
                } else {
                    egg.lastBz += Integer.signum(dz);
                }
                step++;
                double fraction = totalSteps <= 1 ? 1.0 : step / (double) totalSteps;
                double interpolatedY = egg.lastY + (location.getY() - egg.lastY) * fraction;
                int bridgeY = (int) Math.floor(interpolatedY) - egg.heightOffset;
                int fromY = Math.min(egg.lastBridgeY, bridgeY);
                int toY = Math.max(egg.lastBridgeY, bridgeY);
                for (int y = fromY; y <= toY; y++) {
                    placeBridgeColumn(world, session, egg.teamKey, egg.lastBx, y, egg.lastBz, moveX);
                }
                egg.lastBridgeY = bridgeY;
                egg.columns++;
            }
            egg.lastY = location.getY();
        }
    }

    private void placeBridgeColumn(World world, MatchSession session, String teamKey,
                                   int centerX, int columnY, int centerZ, boolean moveX) {
        Material wool = "Red".equals(teamKey) ? Material.RED_WOOL : Material.BLUE_WOOL;
        Region region = session.game.getRegion();
        for (int offset = -1; offset <= 1; offset++) {
            int x = moveX ? centerX : centerX + offset;
            int z = moveX ? centerZ + offset : centerZ;
            Location target = new Location(world, x, columnY, z);
            if (!session.game.isLocationInArena(target)) {
                continue;
            }
            Block block = world.getBlockAt(target);
            Material type = block.getType();
            if (type != Material.AIR && type != Material.WATER) {
                continue;
            }
            block.setType(wool, false);
            if (region != null) {
                region.addBuiltDuringGame(target);
            }
        }
    }
}
