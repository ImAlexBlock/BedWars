package org.screamingsandals.bedwars.custom;

import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.GameRule;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;
import org.screamingsandals.bedwars.Main;
import org.screamingsandals.bedwars.api.RunningTeam;
import org.screamingsandals.bedwars.api.game.ItemSpawner;
import org.screamingsandals.bedwars.game.Game;
import org.screamingsandals.bedwars.game.MatchHooks;
import org.screamingsandals.bedwars.game.Team;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Single composition root of the match subsystem that lives inside the BedWars
 * plugin. Owns every match service and dispatches the internal {@link MatchHooks}
 * calls coming from the game lifecycle.
 */
public class MatchRuntime implements MatchHooks {

    /** Worlds whose old plugin-built waiting platform at y=200 may still need cleanup. */
    static final String[] LEGACY_ARENA_WORLDS = {
            "bw_cryptic", "bw_frost", "bw_gardens", "bw_lions_temple", "bw_picnic", "bw_ruins"
    };

    private final Main main;
    private final Logger logger;

    private final PluginSettings settings;
    private final RatingStore ratingStore;
    private final QuickBuyStore quickBuyStore;

    private LobbyService lobbyService;
    private WeatherLock weatherLock;
    private HypixelHud hypixelHud;
    private ShopService shopService;
    private UpgradeService upgradeService;
    private ShopMenu shopMenu;
    private UpgradeMenu upgradeMenu;
    private ReconnectMenu reconnectMenu;
    private SpectatorListener spectatorListener;
    private GameplayListener gameplayListener;
    private GeneratorSplit generatorSplit;
    private ChatService chatService;
    private AfkMonitor afkMonitor;
    private MapRotation mapRotation;
    private QueueManager queueManager;

    private BukkitTask queueTask;
    private BukkitTask readinessTask;
    private BukkitTask upgradeTask;

    public MatchRuntime(Main main) {
        this.main = main;
        this.logger = main.getLogger();

        File configFile = prepareDataFile("match.yml", "config.yml");
        if (!configFile.isFile()) {
            try {
                main.saveResource("match.yml", false);
            } catch (RuntimeException ex) {
                logger.warning("Could not write default match.yml: " + ex.getMessage());
            }
        }
        YamlConfiguration config = loadConfiguration(configFile);
        this.settings = PluginSettings.load(config);

        File ratingsFile = prepareDataFile("match-players.yml", "players.yml");
        this.ratingStore = new RatingStore(ratingsFile, settings.initialRating, settings.killPoints,
                settings.finalKillPoints, settings.bedBreakPoints, settings.winPoints);

        File quickBuyFile = prepareDataFile("match-quickbuy.yml", "quickbuy.yml");
        this.quickBuyStore = new QuickBuyStore(quickBuyFile);
    }

    /**
     * Resolves a data file inside the BedWars data folder, copying the legacy
     * BedWarsMatch file on first run when it exists.
     */
    private File prepareDataFile(String targetName, String legacyName) {
        File folder = main.getDataFolder();
        File target = new File(folder, targetName);
        if (target.isFile()) {
            return target;
        }
        File parent = folder.getParentFile();
        if (parent != null) {
            File legacy = new File(new File(parent, "BedWarsMatch"), legacyName);
            if (legacy.isFile()) {
                try {
                    if (folder.exists() || folder.mkdirs()) {
                        Files.copy(legacy.toPath(), target.toPath());
                        logger.info("Migrated legacy BedWarsMatch/" + legacyName + " to BedWars/" + targetName + ".");
                        return target;
                    }
                } catch (IOException ex) {
                    logger.warning("Failed to migrate legacy BedWarsMatch/" + legacyName + " (" + ex.getMessage()
                            + "); keeping defaults.");
                }
            }
        }
        return target;
    }

    private YamlConfiguration loadConfiguration(File file) {
        YamlConfiguration config = new YamlConfiguration();
        if (!file.isFile()) {
            logger.warning("match.yml is missing; using built-in defaults.");
            return config;
        }
        try {
            config.load(file);
        } catch (Exception ex) {
            logger.warning("Failed to read match.yml (" + ex.getMessage() + "); using built-in defaults.");
            return new YamlConfiguration();
        }
        return config;
    }

    // ------------------------------------------------------------------
    // Lifecycle
    // ------------------------------------------------------------------

    public void enable() {
        if (settings.lobbyChannelInvalid) {
            logger.warning("Invalid lobby.channel; expected '"
                    + PluginSettings.DEFAULT_LOBBY_CHANNEL
                    + "' or lowercase namespace:key. Falling back to '"
                    + settings.lobbyChannel + "'.");
        } else if (!PluginSettings.DEFAULT_LOBBY_CHANNEL.equals(settings.lobbyChannel)) {
            logger.warning("lobby.channel '" + settings.lobbyChannel
                    + "' is a custom override; the standard proxy plugin channel is '"
                    + PluginSettings.DEFAULT_LOBBY_CHANNEL + "'.");
        }
        try {
            main.getServer().getMessenger().registerOutgoingPluginChannel(main, settings.lobbyChannel);
        } catch (RuntimeException ex) {
            logger.warning("lobby.channel '" + settings.lobbyChannel
                    + "' cannot be registered (" + ex.getMessage()
                    + "); falling back to '" + PluginSettings.DEFAULT_LOBBY_CHANNEL + "'.");
            settings.lobbyChannel = PluginSettings.DEFAULT_LOBBY_CHANNEL;
            settings.lobbyChannelInvalid = true;
            main.getServer().getMessenger().registerOutgoingPluginChannel(main, settings.lobbyChannel);
        }

        main.getServer().getPluginManager().registerEvents(new VanillaMessageListener(), main);

        lobbyService = new LobbyService(this, settings);
        main.getServer().getPluginManager().registerEvents(lobbyService, main);
        weatherLock = new WeatherLock(this);
        main.getServer().getPluginManager().registerEvents(weatherLock, main);

        queueManager = queueManager == null
                ? new QueueManager(this, ratingStore, settings)
                : queueManager;
        queueManager.setArenasReady(false);
        main.getServer().getPluginManager().registerEvents(queueManager, main);
        bindCommand("bwqueue", queueManager, queueManager);
        bindCommand("bwskip", queueManager, queueManager);
        bindCommand("bwstop", queueManager, queueManager);

        hypixelHud = new HypixelHud(this);
        main.getServer().getPluginManager().registerEvents(hypixelHud, main);
        hypixelHud.start();

        shopService = new ShopService(this, quickBuyStore);
        chatService = new ChatService(this, shopService);
        upgradeService = new UpgradeService(this, shopService);
        shopMenu = new ShopMenu(shopService);
        upgradeMenu = new UpgradeMenu(shopService, upgradeService);
        reconnectMenu = new ReconnectMenu(this);
        spectatorListener = new SpectatorListener(this);
        gameplayListener = new GameplayListener(this, shopService, shopMenu, upgradeMenu);
        generatorSplit = new GeneratorSplit(this, shopService);
        afkMonitor = new AfkMonitor(this);
        main.getServer().getPluginManager().registerEvents(shopMenu, main);
        main.getServer().getPluginManager().registerEvents(upgradeMenu, main);
        main.getServer().getPluginManager().registerEvents(reconnectMenu, main);
        main.getServer().getPluginManager().registerEvents(spectatorListener, main);
        main.getServer().getPluginManager().registerEvents(gameplayListener, main);
        main.getServer().getPluginManager().registerEvents(generatorSplit, main);
        main.getServer().getPluginManager().registerEvents(chatService, main);
        main.getServer().getPluginManager().registerEvents(afkMonitor, main);
        bindCommand("ac", chatService, null);
        bindCommand("shout", chatService, null);
        gameplayListener.start();
        afkMonitor.start();

        loadArenaWorlds();
        weatherLock.applyAll();

        queueTask = main.getServer().getScheduler().runTaskTimer(main, queueManager::tick, 20L, 20L);
        upgradeTask = main.getServer().getScheduler().runTaskTimer(main, upgradeService::tick, 20L, 20L);
        readinessTask = main.getServer().getScheduler().runTaskLater(main, this::checkArenasReady, 100L);
    }

    private void bindCommand(String name, org.bukkit.command.CommandExecutor executor,
                             @Nullable org.bukkit.command.TabCompleter completer) {
        PluginCommand command = main.getCommand(name);
        if (command != null) {
            command.setExecutor(executor);
            if (completer != null) {
                command.setTabCompleter(completer);
            }
        } else {
            logger.severe("Command '" + name + "' is missing from plugin.yml.");
        }
    }

    public void shutdown() {
        if (lobbyService != null) {
            lobbyService.restoreAllWaitingPlatforms();
        }
        if (queueTask != null) {
            queueTask.cancel();
            queueTask = null;
        }
        if (upgradeTask != null) {
            upgradeTask.cancel();
            upgradeTask = null;
        }
        if (readinessTask != null) {
            readinessTask.cancel();
            readinessTask = null;
        }
        if (gameplayListener != null) {
            gameplayListener.shutdown();
            gameplayListener = null;
        }
        if (afkMonitor != null) {
            afkMonitor.shutdown();
            afkMonitor = null;
        }
        if (hypixelHud != null) {
            hypixelHud.shutdown();
            hypixelHud = null;
        }
        if (ratingStore != null) {
            ratingStore.save();
        }
        if (quickBuyStore != null) {
            quickBuyStore.save();
        }
        logger.info("BedWars match runtime disabled.");
    }

    // ------------------------------------------------------------------
    // Accessors
    // ------------------------------------------------------------------

    public Main main() {
        return main;
    }

    public Logger logger() {
        return logger;
    }

    public org.bukkit.Server server() {
        return main.getServer();
    }

    public File dataFolder() {
        return main.getDataFolder();
    }

    public PluginSettings settings() {
        return settings;
    }

    public RatingStore ratingStore() {
        return ratingStore;
    }

    public QuickBuyStore quickBuyStore() {
        return quickBuyStore;
    }

    public QueueManager queueManager() {
        return queueManager;
    }

    public LobbyService lobbyService() {
        return lobbyService;
    }

    public ReconnectMenu reconnectMenu() {
        return reconnectMenu;
    }

    public HypixelHud hypixelHud() {
        return hypixelHud;
    }

    public MapRotation mapRotation() {
        return mapRotation;
    }

    public UpgradeService upgradeService() {
        return upgradeService;
    }

    public GameplayListener gameplayListener() {
        return gameplayListener;
    }

    public GeneratorSplit generatorSplit() {
        return generatorSplit;
    }

    public Collection<MatchSession> activeSessions() {
        return queueManager == null ? List.of() : queueManager.activeSessions();
    }

    public MatchSession activeSession(Game game) {
        return queueManager == null ? null : queueManager.activeSession(game);
    }

    public MatchSession activeSessionByWorld(World world) {
        return queueManager == null ? null : queueManager.activeSessionByWorld(world);
    }

    public List<Game> loadedGames() {
        return Main.getLoadedGames();
    }

    public Game gameByName(String name) {
        if (name == null) {
            return null;
        }
        Game game = Main.getGame(name);
        if (game != null) {
            return game;
        }
        for (Game loaded : loadedGames()) {
            if (loaded != null && loaded.getName() != null && loaded.getName().equalsIgnoreCase(name)) {
                return loaded;
            }
        }
        return null;
    }

    public Game gameOf(Player player) {
        if (player == null || !Main.isPlayerInGame(player)) {
            return null;
        }
        return Main.getPlayerGameProfile(player).getGame();
    }

    public String nextArenaMap() {
        return mapRotation == null ? null : mapRotation.peek();
    }

    public void refreshMatchmaking() {
        if (hypixelHud != null) {
            hypixelHud.refreshAll();
        }
    }

    public void refreshLeaderboard() {
        if (hypixelHud != null) {
            hypixelHud.refreshAll();
        }
    }

    // ------------------------------------------------------------------
    // Arena worlds and readiness
    // ------------------------------------------------------------------

    private void loadArenaWorlds() {
        File arenasFolder = new File(main.getDataFolder(), "arenas");
        Set<String> worldNames = new LinkedHashSet<>();
        for (File file : listArenaFiles(arenasFolder)) {
            try {
                YamlConfiguration arenaConfig = YamlConfiguration.loadConfiguration(file);
                String worldName = arenaConfig.getString("world");
                if (worldName != null && !worldName.isBlank()) {
                    worldNames.add(worldName);
                }
            } catch (Throwable throwable) {
                logger.warning("Could not read arena file '" + file.getName() + "': " + throwable);
            }
        }
        File container = Bukkit.getWorldContainer();
        for (String worldName : worldNames) {
            World existing = Bukkit.getWorld(worldName);
            if (existing != null) {
                applyArenaWorldSettings(existing);
                continue;
            }
            if (!arenaWorldDataExists(container, worldName)) {
                logger.severe("Arena world '" + worldName + "' is missing legacy level.dat and migrated"
                        + " dimension data; skipping it (no replacement world generated).");
                continue;
            }
            World world = new WorldCreator(worldName)
                    .environment(World.Environment.NORMAL)
                    .generateStructures(false)
                    .createWorld();
            if (world == null) {
                logger.severe("Failed to load arena world '" + worldName + "'.");
            } else {
                applyArenaWorldSettings(world);
                logger.info("Loaded arena world '" + worldName + "'.");
            }
        }
        applyLoadedGameWorldSettings();
    }

    /** Arena definitions may live in subdirectories, mirroring upstream's recursive load. */
    private List<File> listArenaFiles(File folder) {
        List<File> result = new ArrayList<>();
        collectArenaFiles(folder, result);
        return result;
    }

    private void collectArenaFiles(File folder, List<File> result) {
        File[] entries = folder == null ? null : folder.listFiles();
        if (entries == null) {
            return;
        }
        for (File entry : entries) {
            if (entry.isDirectory()) {
                collectArenaFiles(entry, result);
            } else if (entry.isFile() && entry.getName().endsWith(".yml")) {
                result.add(entry);
            }
        }
    }

    private void applyLoadedGameWorldSettings() {
        Set<World> worlds = new LinkedHashSet<>();
        for (Game game : loadedGames()) {
            if (game != null && game.getGameWorld() != null) {
                worlds.add(game.getGameWorld());
            }
        }
        for (World world : worlds) {
            applyArenaWorldSettings(world);
        }
    }

    private void applyArenaWorldSettings(World world) {
        if (world == null) {
            return;
        }
        try {
            world.setDifficulty(Difficulty.NORMAL);
            world.setGameRule(GameRule.NATURAL_REGENERATION, false);
        } catch (Throwable throwable) {
            logger.warning("Could not apply arena world settings to '" + world.getName() + "': " + throwable);
        }
    }

    private boolean arenaWorldDataExists(File container, String worldName) {
        // Legacy CraftBukkit layout: <server>/<world>/level.dat (pre-migration input).
        File legacyLevel = new File(container, worldName + File.separator + "level.dat");
        if (legacyLevel.isFile()) {
            return true;
        }
        // Paper 26.1+ layout: migrated dimensions live under the main world's
        // dimensions/minecraft/<world> folder (region/data, no per-dimension level.dat).
        File dimensionDir = new File(container,
                "world" + File.separator + "dimensions" + File.separator + "minecraft" + File.separator + worldName);
        return new File(dimensionDir, "region").isDirectory() || new File(dimensionDir, "data").isDirectory();
    }

    private void checkArenasReady() {
        applyLoadedGameWorldSettings();
        if (lobbyService != null) {
            lobbyService.initialize();
        }
        List<String> names = new ArrayList<>();
        for (Game game : loadedGames()) {
            if (game == null || game.getName() == null) {
                continue;
            }
            if (MatchSession.findTeam(game, "Red") == null || MatchSession.findTeam(game, "Blue") == null) {
                logger.warning("Arena '" + game.getName() + "' is missing Red/Blue teams; excluded from matchmaking.");
                continue;
            }
            if (game.getTeams().size() != 2) {
                logger.warning("Arena '" + game.getName() + "' has " + game.getTeams().size()
                        + " teams; matchmaking requires exactly Red and Blue.");
                continue;
            }
            if (game.getMinPlayers() > 2 || game.getMaxPlayers() < 2) {
                logger.warning("Arena '" + game.getName() + "' cannot host a 2-player match (min "
                        + game.getMinPlayers() + ", max " + game.getMaxPlayers()
                        + "); excluded from matchmaking.");
                continue;
            }
            names.add(game.getName());
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        if (names.isEmpty()) {
            queueManager.setArenasReady(false);
            logger.severe("No usable BedWars arenas loaded; matchmaking disabled.");
            return;
        }
        mapRotation = new MapRotation(names);
        queueManager.setRotation(mapRotation);
        queueManager.setArenasReady(true);
        logger.info("BedWars match arenas ready: " + names.size());
    }

    // ------------------------------------------------------------------
    // MatchHooks implementation
    // ------------------------------------------------------------------

    @Override
    public boolean denyExternalJoin(Game game, Player player) {
        if (player != null) {
            player.sendMessage(Messages.JOIN_DENIED);
        }
        return true;
    }

    @Override
    public boolean denyTeamSelection(Game game, Player player) {
        if (player != null) {
            player.sendMessage(Messages.TEAM_DENIED);
        }
        return true;
    }

    @Override
    public boolean isSoloTest(Game game) {
        return queueManager != null && queueManager.isSoloTest(game);
    }

    @Override
    public boolean useFakeDeath(Game game) {
        return game != null
                && game.getStatus() == org.screamingsandals.bedwars.api.game.GameStatus.RUNNING
                && activeSession(game) != null;
    }

    @Override
    public void onGameStarted(Game game) {
        if (queueManager == null) {
            return;
        }
        MatchSession session = queueManager.activeSession(game);
        if (session == null) {
            return;
        }
        if (lobbyService != null) {
            lobbyService.removeWaitingPlatform(session);
        }
        if (gameplayListener != null) {
            gameplayListener.handleGameStarted(session);
        }
        refreshMatchmaking();
    }

    @Override
    public void onGameEnding(Game game, @Nullable RunningTeam winner) {
        if (queueManager != null) {
            queueManager.handleGameEnding(game, winner);
        }
    }

    @Override
    public void onPlayerKilled(Game game, Player victim, @Nullable Player killer, boolean finalKill) {
        if (queueManager != null) {
            queueManager.recordKill(game, victim);
        }
        if (gameplayListener != null) {
            gameplayListener.handleKilled(game, victim, finalKill);
        }
    }

    @Override
    public void onTargetBlockDestroyed(Game game, @Nullable Player broker, Team team) {
        if (queueManager != null) {
            queueManager.recordBedBreak(game, broker);
            queueManager.handleBedDestroyed(game, team);
        }
    }

    @Override
    public void onPlayerLeave(Game game, Player player) {
        if (queueManager != null) {
            queueManager.handlePlayerLeave(game, player);
        }
        if (lobbyService != null) {
            lobbyService.scheduleWaitingReturn(player);
        }
        main.getServer().getScheduler().runTaskLater(main, this::refreshMatchmaking, 2L);
    }

    @Override
    public void onPlayerLastLeave(Game game, @Nullable Player player) {
        if (queueManager != null) {
            queueManager.handlePlayerLastLeave(game);
        }
        if (gameplayListener != null) {
            gameplayListener.cleanupGame(game);
        }
        if (lobbyService != null && player != null) {
            lobbyService.scheduleWaitingReturn(player);
        }
    }

    @Override
    public void onPlayerRespawned(Game game, Player player) {
        if (gameplayListener != null) {
            gameplayListener.handleRespawned(game, player);
        }
    }

    @Override
    public void onPostRebuild(Game game) {
        if (queueManager != null) {
            queueManager.handlePostRebuild(game);
        }
        if (gameplayListener != null) {
            gameplayListener.cleanupGame(game);
        }
    }

    @Override
    @Nullable
    public ItemStack transformResource(Game game, ItemSpawner spawner, ItemStack stack) {
        if (queueManager == null) {
            return stack;
        }
        MatchSession session = queueManager.activeSession(game);
        if (session == null) {
            return stack;
        }
        ItemStack forged = upgradeService.applyForge(session, spawner, stack);
        if (forged == null) {
            return null;
        }
        return generatorSplit.prepareResource(session, spawner, forged);
    }

    @Override
    public void onResourceItemSpawned(Game game, Item item) {
        if (generatorSplit != null) {
            generatorSplit.applyDropMarker(item);
        }
    }
}
