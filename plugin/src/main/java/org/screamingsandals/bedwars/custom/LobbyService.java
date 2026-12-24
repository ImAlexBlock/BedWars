package org.screamingsandals.bedwars.custom;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.screamingsandals.bedwars.api.RunningTeam;
import org.screamingsandals.bedwars.game.Game;
import org.screamingsandals.bedwars.api.game.GameStatus;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Waiting platforms in the arena maps replace the old separate lobby world.
 * Players join directly on the platform of the next arena and the platform is
 * removed when that game starts, then rebuilt for the following match.
 */
public class LobbyService implements Listener {

    private static final String LOBBY_ITEM_MARKER = "lobby";
    private static final String PLAY_AGAIN_MARKER = "play_again";
    private static final String RECONNECT_MENU_MARKER = "reconnect_menu";
    private static final int MAX_PLATFORM_BLOCKS = 4096;
    /** PDC namespace written by the old BedWarsMatch plugin; kept so old items stay recognizable. */
    private static final String LEGACY_KEY_NAMESPACE = "bedwarsmatch";

    private final MatchRuntime runtime;
    private final PluginSettings settings;
    private final NamespacedKey lobbyItemKey;
    private final NamespacedKey playAgainKey;
    private final NamespacedKey reconnectMenuKey;
    private final Map<String, Map<Location, BlockData>> removedPlatforms = new HashMap<>();
    private final Map<UUID, Long> transferringToLobby = new HashMap<>();

    public LobbyService(MatchRuntime runtime, PluginSettings settings) {
        this.runtime = runtime;
        this.settings = settings;
        this.lobbyItemKey = new NamespacedKey(LEGACY_KEY_NAMESPACE, "lobby_item");
        this.playAgainKey = new NamespacedKey(LEGACY_KEY_NAMESPACE, "play_again_item");
        this.reconnectMenuKey = new NamespacedKey(LEGACY_KEY_NAMESPACE, "reconnect_menu_item");
    }

    /** Removes blocks left by the old plugin-built waiting platform at y=200. */
    public void initialize() {
        int removed = 0;
        for (String worldName : MatchRuntime.LEGACY_ARENA_WORLDS) {
            World world = Bukkit.getWorld(worldName);
            if (world == null) {
                continue;
            }
            for (int x = -12; x <= 12; x++) {
                for (int z = -12; z <= 12; z++) {
                    for (int y = LEGACY_WAITING_Y; y <= LEGACY_WAITING_Y + 3; y++) {
                        Block block = world.getBlockAt(x, y, z);
                        if (block.getType() != Material.AIR) {
                            block.setType(Material.AIR, false);
                            removed++;
                        }
                    }
                }
            }
        }
        if (removed > 0) {
            runtime.logger().info("Removed " + removed + " legacy waiting-platform blocks from arena worlds.");
        }
    }

    private static final int LEGACY_WAITING_Y = 200;

    /**
     * Waiting spawn is the native waiting platform built into each arena map,
     * read from the arena's lobbySpawn/lobbySpawnWorld configuration.
     */
    public Location waitingSpawn(String mapName) {
        if (mapName == null) {
            return null;
        }
        try {
            Game game = runtime.gameByName(mapName);
            if (game == null || game.getLobbySpawn() == null) {
                return null;
            }
            return game.getLobbySpawn().clone();
        } catch (Throwable throwable) {
            runtime.logger().warning("Could not read native lobby spawn for '" + mapName + "': " + throwable);
            return null;
        }
    }

    public World arenaWorld(String mapName) {
        Game game = runtime.gameByName(mapName);
        return game == null ? null : game.getGameWorld();
    }

    public Location spawn() {
        String mapName = nextWaitingMap();
        if (mapName == null) {
            return null;
        }
        return waitingSpawn(mapName);
    }

    public Location arenaLobbySpawn() {
        return spawn();
    }

    /**
     * First WAITING arena in rotation order that has no active match session
     * and exposes a lobby spawn.
     */
    public String nextWaitingMap() {
        return nextWaitingMap(Set.of());
    }

    public String nextWaitingMap(Collection<String> excluded) {
        MapRotation rotation = runtime.mapRotation();
        if (rotation == null) {
            return null;
        }
        try {
            for (String name : rotation.order()) {
                if (excluded != null && excluded.contains(name)) {
                    continue;
                }
                Game game = runtime.gameByName(name);
                if (game == null) {
                    continue;
                }
                if (runtime.activeSession(game) != null) {
                    continue;
                }
                if (game.getStatus() != GameStatus.WAITING) {
                    continue;
                }
                if (game.getLobbySpawn() == null) {
                    continue;
                }
                return name;
            }
        } catch (Throwable throwable) {
            runtime.logger().warning("Could not resolve next waiting arena: " + throwable);
        }
        return null;
    }

    /** True when the player stands within 32 blocks horizontally of the given waiting arena's spawn. */
    public boolean isAtWaitingPlatform(Player player, String mapName) {
        if (player == null || player.getWorld() == null || mapName == null) {
            return false;
        }
        try {
            Game game = runtime.gameByName(mapName);
            if (game == null || game.getStatus() != GameStatus.WAITING) {
                return false;
            }
            Location spawn = game.getLobbySpawn();
            if (spawn == null || spawn.getWorld() == null || !spawn.getWorld().equals(player.getWorld())) {
                return false;
            }
            double dx = player.getLocation().getX() - spawn.getX();
            double dz = player.getLocation().getZ() - spawn.getZ();
            return dx * dx + dz * dz <= 32.0 * 32.0;
        } catch (Throwable throwable) {
            return false;
        }
    }

    /** True when the player stands within 32 blocks horizontally of a WAITING arena's lobby spawn. */
    public boolean isAtAnyWaitingPlatform(Player player) {
        if (player == null || player.getWorld() == null) {
            return false;
        }
        List<Game> games;
        try {
            games = runtime.loadedGames();
        } catch (Throwable throwable) {
            return false;
        }
        if (games == null) {
            return false;
        }
        for (Game game : games) {
            if (game == null || game.getStatus() != GameStatus.WAITING) {
                continue;
            }
            Location spawn = game.getLobbySpawn();
            if (spawn == null || spawn.getWorld() == null) {
                continue;
            }
            if (!spawn.getWorld().equals(player.getWorld())) {
                continue;
            }
            double dx = player.getLocation().getX() - spawn.getX();
            double dz = player.getLocation().getZ() - spawn.getZ();
            if (dx * dx + dz * dz <= 32.0 * 32.0) {
                return true;
            }
        }
        return false;
    }

    public void teleportToWaiting(Player player, String mapName) {
        teleportToWaiting(player, mapName, true);
    }

    public void teleportToWaiting(Player player, String mapName, boolean resetPlayer) {
        if (player == null || !player.isOnline()) {
            return;
        }
        Location target = waitingSpawn(mapName);
        if (target == null) {
            player.sendMessage(Messages.LOBBY_TELEPORT_FAILED);
            runtime.logger().severe("Cannot teleport " + player.getName() + " to waiting platform '" + mapName + "'.");
            return;
        }
        player.teleport(target);
        if (resetPlayer) {
            resetWaitingPlayer(player);
        }
    }

    public void teleportToLobby(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        QueueManager queueManager = runtime.queueManager();
        String mapName = queueManager == null ? null : queueManager.waitingMapFor(player.getUniqueId());
        if (mapName == null) {
            mapName = nextWaitingMap();
        }
        if (mapName == null) {
            giveLobbyItem(player);
            return;
        }
        teleportToWaiting(player, mapName);
    }

    private void resetWaitingPlayer(Player player) {
        player.setGameMode(GameMode.ADVENTURE);
        player.getInventory().clear();
        player.getInventory().setArmorContents(null);
        for (PotionEffect effect : new ArrayList<>(player.getActivePotionEffects())) {
            player.removePotionEffect(effect.getType());
        }
        player.setAllowFlight(false);
        player.setFlying(false);
        player.setFireTicks(0);
        player.setFallDistance(0f);
        player.setHealth(20.0);
        player.setFoodLevel(20);
        player.setVelocity(player.getVelocity().zero());
        giveLobbyItem(player);
    }

    // ------------------------------------------------------------------
    // Waiting-stage bed item
    // ------------------------------------------------------------------

    public void giveLobbyItem(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        stripPlayAgainItem(player);
        stripReconnectMenuItem(player);
        PlayerInventory inventory = player.getInventory();
        for (ItemStack stack : inventory.getContents()) {
            if (isLobbyItem(stack)) {
                return;
            }
        }
        inventory.setItem(8, createLobbyItem());
    }

    private ItemStack createLobbyItem() {
        ItemStack bed = new ItemStack(Material.RED_BED);
        ItemMeta meta = bed.getItemMeta();
        if (meta != null) {
            meta.displayName(LegacyComponentSerializer.legacySection().deserialize(Messages.LOBBY_ITEM_NAME));
            meta.lore(List.of(LegacyComponentSerializer.legacySection().deserialize(Messages.LOBBY_ITEM_LORE)));
            meta.getPersistentDataContainer().set(lobbyItemKey, PersistentDataType.STRING, LOBBY_ITEM_MARKER);
            bed.setItemMeta(meta);
        }
        return bed;
    }

    private ItemStack createPlayAgainItem() {
        ItemStack paper = new ItemStack(Material.PAPER);
        ItemMeta meta = paper.getItemMeta();
        if (meta != null) {
            meta.displayName(LegacyComponentSerializer.legacySection().deserialize(Messages.PLAY_AGAIN_ITEM_NAME));
            meta.lore(List.of(LegacyComponentSerializer.legacySection().deserialize(Messages.PLAY_AGAIN_ITEM_LORE)));
            meta.getPersistentDataContainer().set(playAgainKey, PersistentDataType.STRING, PLAY_AGAIN_MARKER);
            paper.setItemMeta(meta);
        }
        return paper;
    }

    private ItemStack createReconnectMenuItem() {
        ItemStack item = new ItemStack(Material.RECOVERY_COMPASS);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(LegacyComponentSerializer.legacySection().deserialize(Messages.RECONNECT_ITEM_NAME));
            meta.lore(List.of(LegacyComponentSerializer.legacySection().deserialize(Messages.RECONNECT_ITEM_LORE)));
            meta.getPersistentDataContainer().set(reconnectMenuKey, PersistentDataType.STRING, RECONNECT_MENU_MARKER);
            item.setItemMeta(meta);
        }
        return item;
    }

    private void stripPlayAgainItem(Player player) {
        PlayerInventory inventory = player.getInventory();
        ItemStack[] contents = inventory.getContents();
        for (int i = 0; i < contents.length; i++) {
            if (isPlayAgainItem(contents[i])) {
                inventory.setItem(i, null);
            }
        }
    }

    private void stripReconnectMenuItem(Player player) {
        PlayerInventory inventory = player.getInventory();
        ItemStack[] contents = inventory.getContents();
        for (int i = 0; i < contents.length; i++) {
            if (isReconnectMenuItem(contents[i])) {
                inventory.setItem(i, null);
            }
        }
    }

    public void stripLobbyItem(Player player) {
        if (player == null) {
            return;
        }
        PlayerInventory inventory = player.getInventory();
        ItemStack[] contents = inventory.getContents();
        for (int i = 0; i < contents.length; i++) {
            if (isLobbyItem(contents[i]) || isPlayAgainItem(contents[i]) || isReconnectMenuItem(contents[i])) {
                inventory.setItem(i, null);
            }
        }
    }

    public void giveFinalDeathItems(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        PlayerInventory inventory = player.getInventory();
        inventory.clear();
        inventory.setArmorContents(null);
        inventory.setItem(0, createPlayAgainItem());
        inventory.setItem(8, createLobbyItem());
    }

    public void giveReconnectSpectatorItems(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        PlayerInventory inventory = player.getInventory();
        inventory.clear();
        inventory.setArmorContents(null);
        inventory.setItem(0, createPlayAgainItem());
        inventory.setItem(4, createReconnectMenuItem());
        inventory.setItem(8, createLobbyItem());
    }

    private boolean isLobbyItem(ItemStack stack) {
        return hasMarker(stack, lobbyItemKey, LOBBY_ITEM_MARKER);
    }

    private boolean isPlayAgainItem(ItemStack stack) {
        return hasMarker(stack, playAgainKey, PLAY_AGAIN_MARKER);
    }

    private boolean isReconnectMenuItem(ItemStack stack) {
        return hasMarker(stack, reconnectMenuKey, RECONNECT_MENU_MARKER);
    }

    private static boolean hasMarker(ItemStack stack, NamespacedKey key, String marker) {
        if (stack == null || stack.getType().isAir() || !stack.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return false;
        }
        return marker.equals(meta.getPersistentDataContainer().get(key, PersistentDataType.STRING));
    }

    private void playAgain(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        stripLobbyItem(player);
        runtime.queueManager().playAgain(player);
    }

    private void openReconnectMenu(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        Game game = runtime.gameOf(player);
        MatchSession session = runtime.activeSession(game);
        if (session == null || !session.gameStarted || ShopService.isMatchEnding(session)) {
            player.sendMessage(Messages.RECONNECT_MATCH_ENDED);
            return;
        }
        QueueManager queueManager = runtime.queueManager();
        if (queueManager == null || !queueManager.canRejoinMatch(session, player.getUniqueId())) {
            player.sendMessage(Messages.RECONNECT_BED_LOST);
            giveFinalDeathItems(player);
            return;
        }
        ReconnectMenu menu = runtime.reconnectMenu();
        if (menu != null) {
            menu.open(player, session);
        }
    }

    public void markTransferringToLobby(UUID playerId) {
        if (playerId != null) {
            transferringToLobby.put(playerId, System.currentTimeMillis() + 5_000L);
        }
    }

    public boolean isTransferringToLobby(UUID playerId) {
        if (playerId == null) {
            return false;
        }
        Long until = transferringToLobby.get(playerId);
        if (until == null) {
            return false;
        }
        if (System.currentTimeMillis() >= until) {
            transferringToLobby.remove(playerId);
            return false;
        }
        return true;
    }

    @EventHandler
    public void onPlayerJoinClearTransfer(PlayerJoinEvent event) {
        transferringToLobby.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onPlayerQuitClearTransfer(PlayerQuitEvent event) {
        transferringToLobby.remove(event.getPlayer().getUniqueId());
    }

    public void transferToLobby(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        String server = settings.lobbyServer == null ? "" : settings.lobbyServer.trim();
        if (server.isEmpty()) {
            transferringToLobby.remove(player.getUniqueId());
            player.sendMessage(Messages.LOBBY_TRANSFER_DISABLED);
            return;
        }
        markTransferringToLobby(player.getUniqueId());
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            out.writeUTF("Connect");
            out.writeUTF(server);
            out.flush();
            player.sendPluginMessage(runtime.main(), settings.lobbyChannel, bytes.toByteArray());
            player.sendMessage(Messages.fmt(Messages.LOBBY_TRANSFER_SENDING, "%server%", server));
        } catch (IOException | RuntimeException ex) {
            transferringToLobby.remove(player.getUniqueId());
            runtime.logger().warning("Failed to transfer " + player.getName()
                    + " to lobby server '" + server + "' via " + settings.lobbyChannel + ": " + ex.getMessage());
            player.sendMessage(Messages.LOBBY_TRANSFER_FAILED);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onLobbyInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        EquipmentSlot hand = event.getHand();
        if (hand != null && hand != EquipmentSlot.HAND) {
            return;
        }
        ItemStack item = player.getInventory().getItemInMainHand();
        Action action = event.getAction();
        if (isReconnectMenuItem(item)) {
            if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
                return;
            }
            event.setCancelled(true);
            openReconnectMenu(player);
            return;
        }
        if (isPlayAgainItem(item)) {
            if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
                return;
            }
            event.setCancelled(true);
            playAgain(player);
            return;
        }
        if (!isLobbyItem(item)) {
            return;
        }
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        event.setCancelled(true);
        transferToLobby(player);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onSpectatorInventoryClick(InventoryClickEvent event) {
        if (event.getClickedInventory() == null || event.getClickedInventory().getType() != InventoryType.PLAYER) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        ItemStack item = event.getCurrentItem();
        if (isReconnectMenuItem(item)) {
            event.setCancelled(true);
            player.closeInventory();
            runtime.server().getScheduler().runTaskLater(runtime.main(), () -> openReconnectMenu(player), 1L);
        } else if (isPlayAgainItem(item)) {
            event.setCancelled(true);
            player.closeInventory();
            runtime.server().getScheduler().runTaskLater(runtime.main(), () -> playAgain(player), 1L);
        } else if (isLobbyItem(item)) {
            event.setCancelled(true);
            player.closeInventory();
            transferToLobby(player);
        }
    }

    @EventHandler
    public void onLobbyItemPlace(BlockPlaceEvent event) {
        ItemStack item = event.getItemInHand();
        if (isLobbyItem(item) || isPlayAgainItem(item) || isReconnectMenuItem(item)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onLobbyItemDrop(PlayerDropItemEvent event) {
        ItemStack item = event.getItemDrop().getItemStack();
        if (isLobbyItem(item) || isPlayAgainItem(item) || isReconnectMenuItem(item)) {
            event.setCancelled(true);
        }
    }

    // ------------------------------------------------------------------
    // Waiting-platform snapshot and restore
    // ------------------------------------------------------------------

    private static String gameKey(Game game) {
        if (game == null || game.getName() == null) {
            return null;
        }
        return game.getName().toLowerCase(Locale.ROOT);
    }

    public void removeWaitingPlatform(MatchSession session) {
        if (session == null) {
            return;
        }
        Game game = session.game;
        String key = gameKey(game);
        if (key == null || removedPlatforms.containsKey(key)) {
            return;
        }
        Location spawn = game.getLobbySpawn();
        if (spawn == null || spawn.getWorld() == null) {
            return;
        }
        World world = spawn.getWorld();
        int columnX = (int) Math.floor(spawn.getX());
        int columnZ = (int) Math.floor(spawn.getZ());
        Block start = null;
        for (int y = (int) Math.floor(spawn.getY()) - 1; y >= world.getMinHeight(); y--) {
            Block candidate = world.getBlockAt(columnX, y, columnZ);
            if (candidate.getType().isAir() || candidate.isLiquid()) {
                continue;
            }
            start = candidate;
            break;
        }
        if (start == null) {
            runtime.logger().severe("No waiting platform block found below lobby spawn on arena '"
                    + session.mapName + "'; leaving platform intact.");
            return;
        }

        int originX = start.getX();
        int originY = start.getY();
        int originZ = start.getZ();
        int[][] offsets = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        Map<Location, BlockData> snapshot = new LinkedHashMap<>();
        Deque<Location> open = new ArrayDeque<>();
        Set<Location> seen = new HashSet<>();
        Location origin = new Location(world, originX, originY, originZ);
        open.add(origin);
        seen.add(origin);
        boolean overflow = false;
        while (!open.isEmpty()) {
            Location loc = open.poll();
            int x = loc.getBlockX();
            int y = loc.getBlockY();
            int z = loc.getBlockZ();
            Block block = world.getBlockAt(x, y, z);
            if (block.getType().isAir() || block.isLiquid()) {
                continue;
            }
            if (snapshot.size() >= MAX_PLATFORM_BLOCKS) {
                overflow = true;
                break;
            }
            snapshot.put(loc, block.getBlockData().clone());
            for (int[] offset : offsets) {
                int nx = x + offset[0];
                int ny = y + offset[1];
                int nz = z + offset[2];
                if (Math.abs(nx - originX) > 32 || Math.abs(nz - originZ) > 32
                        || Math.abs(ny - originY) > 8) {
                    continue;
                }
                Location next = new Location(world, nx, ny, nz);
                if (seen.add(next)) {
                    open.add(next);
                }
            }
        }
        if (overflow) {
            runtime.logger().severe("Waiting platform on arena '" + session.mapName
                    + "' exceeds " + MAX_PLATFORM_BLOCKS + " blocks; leaving it intact.");
            return;
        }

        Location fallback = relocationTarget(game);
        for (Player online : world.getPlayers()) {
            if (session.roster.contains(online.getUniqueId())) {
                continue;
            }
            if (!withinBlocks(online.getLocation(), snapshot.keySet(), 2.0)) {
                continue;
            }
            if (fallback != null) {
                online.teleport(fallback);
            }
        }

        BlockData air = Material.AIR.createBlockData();
        for (Location loc : snapshot.keySet()) {
            world.getBlockAt(loc).setBlockData(air, false);
        }
        removedPlatforms.put(key, snapshot);
    }

    private static boolean withinBlocks(Location location, Set<Location> blocks, double radius) {
        if (location == null || location.getWorld() == null) {
            return false;
        }
        double radiusSquared = radius * radius;
        for (Location block : blocks) {
            if (block.getWorld() == null || !block.getWorld().equals(location.getWorld())) {
                continue;
            }
            double dx = location.getX() - (block.getBlockX() + 0.5);
            double dy = location.getY() - (block.getBlockY() + 0.5);
            double dz = location.getZ() - (block.getBlockZ() + 0.5);
            if (dx * dx + dy * dy + dz * dz <= radiusSquared) {
                return true;
            }
        }
        return false;
    }

    private Location relocationTarget(Game game) {
        String waitingMap = nextWaitingMap();
        if (waitingMap != null) {
            Location waiting = waitingSpawn(waitingMap);
            if (waiting != null) {
                return waiting;
            }
        }
        Location spectator = game.getSpectatorSpawn();
        if (spectator != null) {
            return spectator;
        }
        List<World> worlds = Bukkit.getWorlds();
        return worlds.isEmpty() ? null : worlds.get(0).getSpawnLocation();
    }

    public void restoreWaitingPlatform(Game game) {
        String key = gameKey(game);
        if (key == null) {
            return;
        }
        Map<Location, BlockData> snapshot = removedPlatforms.remove(key);
        if (snapshot == null) {
            return;
        }
        restoreSnapshot(snapshot);
    }

    public void restoreAllWaitingPlatforms() {
        for (String key : new ArrayList<>(removedPlatforms.keySet())) {
            Map<Location, BlockData> snapshot = removedPlatforms.remove(key);
            if (snapshot != null) {
                restoreSnapshot(snapshot);
            }
        }
    }

    private void restoreSnapshot(Map<Location, BlockData> snapshot) {
        for (Map.Entry<Location, BlockData> entry : snapshot.entrySet()) {
            Location loc = entry.getKey();
            World world = loc.getWorld();
            if (world == null) {
                continue;
            }
            world.getBlockAt(loc).setBlockData(entry.getValue(), false);
        }
    }

    // ------------------------------------------------------------------
    // BedWars return events
    // ------------------------------------------------------------------

    @EventHandler
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        if (runtime.gameOf(player) == null) {
            Location waiting = spawn();
            if (waiting != null) {
                event.setRespawnLocation(waiting);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onMatchRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        if (player == null) {
            return;
        }
        Game game = runtime.gameOf(player);
        if (game == null) {
            return;
        }
        MatchSession session = runtime.activeSession(game);
        if (session == null || !session.gameStarted || !session.hasPlayer(player.getUniqueId())) {
            return;
        }
        RunningTeam team = game.getTeamOfPlayer(player);
        if (team != null && team.isTargetBlockExists()) {
            return;
        }
        scheduleFinalDeathItems(player, session, 0);
    }

    private void scheduleFinalDeathItems(Player player, MatchSession session, int attempt) {
        runtime.server().getScheduler().runTaskLater(runtime.main(), () -> {
            if (!player.isOnline()) {
                return;
            }
            Game game = runtime.gameOf(player);
            if (game == null) {
                return;
            }
            MatchSession currentSession = runtime.activeSession(game);
            if (currentSession != session || !currentSession.gameStarted) {
                return;
            }
            RunningTeam currentTeam = game.getTeamOfPlayer(player);
            if (currentTeam != null && currentTeam.isTargetBlockExists()) {
                return;
            }
            if (!game.isSpectator(player) && attempt < 40) {
                scheduleFinalDeathItems(player, session, attempt + 1);
                return;
            }
            giveFinalDeathItems(player);
        }, 2L);
    }

    public void scheduleWaitingReturn(Player player) {
        if (player == null) {
            return;
        }
        runtime.server().getScheduler().runTaskLater(runtime.main(), () -> {
            if (!player.isOnline()) {
                return;
            }
            if (isTransferringToLobby(player.getUniqueId())) {
                return;
            }
            if (runtime.gameOf(player) == null) {
                teleportToLobby(player);
            }
        }, 1L);
    }
}
