package org.screamingsandals.bedwars.custom;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.TabCompleteEvent;
import org.screamingsandals.bedwars.api.RunningTeam;
import org.screamingsandals.bedwars.api.Team;
import org.screamingsandals.bedwars.api.game.GameStatus;
import org.screamingsandals.bedwars.game.Game;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Matchmaking queue, countdowns, team assignment, arena rotation and all
 * Bukkit/BedWars event handling for the companion runtime.
 */
public class QueueManager implements Listener, CommandExecutor, TabCompleter {

    private enum StartOutcome {
        STARTED,
        WAIT,
        FAILED
    }

    private final MatchRuntime runtime;
    private final RatingStore ratingStore;
    private MapRotation rotation;
    private final PluginSettings settings;
    private final int maxPlayers;

    private static final class QueueGroup {
        final LinkedHashSet<UUID> players = new LinkedHashSet<>();
        String waitingMap;
        int countdown = -1;
        int countdownTotal;
        int pendingStartCount = -1;

        void clearTimers() {
            countdown = -1;
            countdownTotal = 0;
            pendingStartCount = -1;
        }
    }

    private final List<QueueGroup> queueGroups = new ArrayList<>();
    private final Set<UUID> waitingPlacementDone = new HashSet<>();
    private final Map<String, MatchSession> activeMatches = new ConcurrentHashMap<>();
    private boolean arenasReady;

    public QueueManager(MatchRuntime runtime, RatingStore ratingStore, PluginSettings settings) {
        this.runtime = runtime;
        this.ratingStore = ratingStore;
        this.settings = settings;
        this.maxPlayers = settings.maxPlayers;
    }

    public void setRotation(MapRotation rotation) {
        this.rotation = rotation;
    }

    public void setArenasReady(boolean ready) {
        this.arenasReady = ready;
    }

    public boolean isArenasReady() {
        return arenasReady;
    }

    public Collection<MatchSession> activeSessions() {
        return List.copyOf(activeMatches.values());
    }

    public MatchSession activeSession(Game game) {
        String key = gameKey(game);
        if (key == null) {
            return null;
        }
        return activeMatches.get(key);
    }

    public MatchSession activeSessionByWorld(World world) {
        if (world == null) {
            return null;
        }
        for (MatchSession session : activeMatches.values()) {
            if (world.equals(session.game.getGameWorld())) {
                return session;
            }
        }
        return null;
    }

    public MatchSession activeSessionOf(UUID playerId) {
        if (!Bukkit.isPrimaryThread()) {
            return activeSessionSnapshot(playerId);
        }
        if (playerId == null) {
            return null;
        }
        Player player = Bukkit.getPlayer(playerId);
        if (player == null) {
            return null;
        }
        Game game = runtime.gameOf(player);
        if (game == null) {
            return null;
        }
        MatchSession session = activeSession(game);
        if (session == null || !session.hasPlayer(playerId)) {
            return null;
        }
        return session;
    }

    /**
     * Thread-safe roster snapshot for async listeners; callers must revalidate
     * on the main thread before acting on the result.
     */
    public MatchSession activeSessionSnapshot(UUID playerId) {
        if (playerId == null) {
            return null;
        }
        for (MatchSession session : activeMatches.values()) {
            if (session != null && session.hasPlayer(playerId)) {
                return session;
            }
        }
        return null;
    }

    private static String gameKey(Game game) {
        if (game == null || game.getName() == null) {
            return null;
        }
        return game.getName().toLowerCase(Locale.ROOT);
    }

    public int queuedCount() {
        int total = 0;
        for (QueueGroup group : queueGroups) {
            total += group.players.size();
        }
        return total;
    }

    public int queuedCount(UUID playerId) {
        QueueGroup group = groupOf(playerId);
        return group == null ? 0 : group.players.size();
    }

    public int countdownSeconds() {
        QueueGroup group = primaryGroup();
        return group == null ? settings.countdownForPlayers(2) : countdownSeconds(group);
    }

    private int countdownSeconds(QueueGroup group) {
        return group.countdownTotal > 0
                ? group.countdownTotal
                : settings.countdownForPlayers(Math.max(2, group.players.size()));
    }

    public int countdownTotal() {
        return countdownSeconds();
    }

    public int countdownTotal(UUID playerId) {
        QueueGroup group = groupOf(playerId);
        return group == null ? 0 : countdownSeconds(group);
    }

    public int countdownRemaining() {
        QueueGroup group = primaryGroup();
        return group == null ? -1 : group.countdown;
    }

    public int countdownRemaining(UUID playerId) {
        QueueGroup group = groupOf(playerId);
        return group == null ? -1 : group.countdown;
    }

    public boolean isPendingStart() {
        QueueGroup group = primaryGroup();
        return group != null && group.pendingStartCount > 0;
    }

    public boolean isPendingStart(UUID playerId) {
        QueueGroup group = groupOf(playerId);
        return group != null && group.pendingStartCount > 0;
    }

    public boolean isQueued(UUID id) {
        return groupOf(id) != null;
    }

    public String waitingMapFor(UUID playerId) {
        QueueGroup group = groupOf(playerId);
        return group == null ? null : group.waitingMap;
    }

    private QueueGroup primaryGroup() {
        for (QueueGroup group : queueGroups) {
            if (!group.players.isEmpty()) {
                return group;
            }
        }
        return null;
    }

    private QueueGroup groupOf(UUID playerId) {
        if (playerId == null) {
            return null;
        }
        for (QueueGroup group : queueGroups) {
            if (group.players.contains(playerId)) {
                return group;
            }
        }
        return null;
    }

    private QueueGroup firstJoinableGroup() {
        for (QueueGroup group : queueGroups) {
            if (group.players.size() < maxPlayers) {
                return group;
            }
        }
        return null;
    }

    /** A one-player group is eligible for a solo test start only when that player is an admin. */
    private boolean isSoloAdminGroup(QueueGroup group) {
        if (group == null || group.players.size() != 1) {
            return false;
        }
        UUID id = group.players.iterator().next();
        Player player = Bukkit.getPlayer(id);
        return player != null && player.isOnline() && player.hasPermission("bwqueue.admin");
    }

    public boolean isSoloTest(Game game) {
        MatchSession session = activeSession(game);
        return session != null && session.soloTest;
    }

    // ------------------------------------------------------------------
    // Queue tick and countdown state machine
    // ------------------------------------------------------------------

    /** Called once per second by the plugin scheduler. */
    public void tick() {
        purgeUnavailableFromQueue();
        maintainWaitingPlayers();
        for (QueueGroup group : new ArrayList<>(queueGroups)) {
            if (group.players.isEmpty()) {
                queueGroups.remove(group);
                continue;
            }
            tickGroup(group);
        }
    }

    private void tickGroup(QueueGroup group) {
        boolean soloPending = group.pendingStartCount > 0 && isSoloAdminGroup(group);
        if (group.players.size() < 2 && !soloPending) {
            boolean hadTimer = group.countdown >= 0 || group.pendingStartCount >= 0;
            group.clearTimers();
            if (hadTimer) {
                broadcastGroup(group, Messages.COUNTDOWN_CANCELLED);
            }
            return;
        }

        if (group.pendingStartCount > 0) {
            int pendingN = Math.min(maxPlayers, group.players.size());
            if (pendingN < group.pendingStartCount) {
                group.clearTimers();
                broadcastGroup(group, Messages.COUNTDOWN_CANCELLED);
                return;
            }
            if (pendingN > group.pendingStartCount) {
                group.pendingStartCount = pendingN;
            }
            StartOutcome outcome = tryStartMatch(group, group.pendingStartCount);
            if (outcome == StartOutcome.STARTED) {
                group.clearTimers();
            } else if (outcome == StartOutcome.WAIT) {
                // Keep pendingStartCount and retry next tick without consuming the map.
            } else {
                group.clearTimers();
            }
            return;
        }

        if (group.countdown < 0) {
            int target = settings.countdownForPlayers(group.players.size());
            group.countdown = target;
            group.countdownTotal = target;
            broadcastGroup(group, Messages.fmt(
                    Messages.COUNTDOWN_START,
                    "%n%", String.valueOf(group.players.size()),
                    "%s%", String.valueOf(target)));
            if (target > 0 && PluginSettings.shouldAnnounceCountdown(target)) {
                sendCountdownTitle(group, target);
            }
            return;
        }

        // More players joining shortens the remaining wait to the new tier.
        int target = settings.countdownForPlayers(group.players.size());
        if (target < group.countdownTotal) {
            group.countdownTotal = target;
            if (group.countdown > target) {
                group.countdown = target;
            }
        }
        if (group.countdown > 0) {
            group.countdown--;
            if (group.countdown > 0) {
                if (PluginSettings.shouldAnnounceCountdown(group.countdown)) {
                    sendCountdownTitle(group, group.countdown);
                }
                return;
            }
        }

        // countdown == 0: evaluate this group.
        int n = Math.min(maxPlayers, group.players.size());
        if (n < 2) {
            group.clearTimers();
            return;
        }

        StartOutcome outcome = tryStartMatch(group, n);
        if (outcome == StartOutcome.STARTED) {
            group.clearTimers();
        } else if (outcome == StartOutcome.WAIT) {
            group.pendingStartCount = n;
            group.countdown = -1;
            group.countdownTotal = 0;
        } else {
            group.clearTimers();
        }
    }

    private void maintainWaitingPlayers() {
        LobbyService lobby = runtime.lobbyService();
        if (lobby == null || queueGroups.isEmpty()) {
            return;
        }
        for (QueueGroup group : new ArrayList<>(queueGroups)) {
            if (group.players.isEmpty()) {
                queueGroups.remove(group);
                continue;
            }
            ensureWaitingMap(group);
            for (UUID id : group.players) {
                Player player = Bukkit.getPlayer(id);
                if (player == null || !player.isOnline()) {
                    continue;
                }
                if (runtime.gameOf(player) != null) {
                    continue;
                }
                lobby.giveLobbyItem(player);
                if (group.waitingMap != null && !lobby.isAtWaitingPlatform(player, group.waitingMap)) {
                    boolean firstPlacement = waitingPlacementDone.add(player.getUniqueId());
                    lobby.teleportToWaiting(player, group.waitingMap, firstPlacement);
                    lobby.giveLobbyItem(player);
                }
            }
        }
    }

    private void ensureWaitingMap(QueueGroup group) {
        LobbyService lobby = runtime.lobbyService();
        if (lobby == null) {
            return;
        }
        if (group.waitingMap != null && isArenaAvailableForGroup(group.waitingMap, group)) {
            return;
        }
        group.waitingMap = allocateWaitingMap(group);
    }

    private String allocateWaitingMap(QueueGroup group) {
        LobbyService lobby = runtime.lobbyService();
        if (lobby == null) {
            return null;
        }
        Set<String> reserved = new HashSet<>();
        for (QueueGroup other : queueGroups) {
            if (other != group && other.waitingMap != null) {
                reserved.add(other.waitingMap);
            }
        }
        return lobby.nextWaitingMap(reserved);
    }

    private boolean isArenaAvailableForGroup(String mapName, QueueGroup group) {
        if (mapName == null) {
            return false;
        }
        for (QueueGroup other : queueGroups) {
            if (other != group && mapName.equals(other.waitingMap)
                    && other.players.size() >= 2) {
                return false;
            }
        }
        try {
            Game game = runtime.gameByName(mapName);
            return game != null
                    && game.getStatus() == GameStatus.WAITING
                    && runtime.activeSession(game) == null;
        } catch (Throwable throwable) {
            return false;
        }
    }

    private boolean arenaSupports(Game game, int n, TeamBalancer.Assignment assignment, boolean allowSolo) {
        if (game == null || assignment == null) {
            return false;
        }
        try {
            if (n < 1 || (!allowSolo && n < 2) || (!allowSolo && n < game.getMinPlayers())
                    || n > game.getMaxPlayers()) {
                return false;
            }
            Team red = MatchSession.findTeam(game, "Red");
            Team blue = MatchSession.findTeam(game, "Blue");
            if (red == null || blue == null) {
                return false;
            }
            return assignment.getRed().size() <= red.getMaxPlayers()
                    && assignment.getBlue().size() <= blue.getMaxPlayers();
        } catch (Throwable throwable) {
            return false;
        }
    }

    /**
     * A group below the two-player minimum cannot start a match, so a ready
     * group may reclaim its waiting arena. Move displaced players to another
     * free waiting arena, or send them back to the lobby if none exists.
     */
    private void releaseWeakArenaClaims(String mapName, QueueGroup claimant) {
        if (mapName == null) {
            return;
        }
        LobbyService lobby = runtime.lobbyService();
        for (QueueGroup other : new ArrayList<>(queueGroups)) {
            if (other == claimant || !mapName.equals(other.waitingMap)
                    || other.players.size() >= 2) {
                continue;
            }
            other.waitingMap = null;
            ensureWaitingMap(other);
            if (other.waitingMap != null) {
                relocateGroup(other);
            } else if (lobby != null) {
                for (UUID id : new ArrayList<>(other.players)) {
                    Player player = Bukkit.getPlayer(id);
                    if (player != null && player.isOnline()) {
                        lobby.transferToLobby(player);
                    }
                }
            }
        }
    }

    /** Schedules a queue check after an active match is released. */
    private void scheduleQueueCheck(long delayTicks) {
        runtime.server().getScheduler().runTaskLater(runtime.main(), this::queueCheckAfterRelease, delayTicks);
    }

    private void queueCheckAfterRelease() {
        purgeUnavailableFromQueue();
        maintainWaitingPlayers();
    }

    private void sendCountdownTitle(QueueGroup group, int seconds) {
        for (UUID id : group.players) {
            Player player = Bukkit.getPlayer(id);
            if (player != null && player.isOnline()) {
                player.sendTitle("§e游戏即将开始", "§f" + seconds + " 秒", 0, 25, 5);
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1.0f, 1.0f);
            }
        }
    }

    private void broadcastGroup(QueueGroup group, String message) {
        for (UUID id : group.players) {
            Player player = Bukkit.getPlayer(id);
            if (player != null && player.isOnline()) {
                player.sendMessage(message);
            }
        }
    }

    private void purgeUnavailableFromQueue() {
        purgeUnavailableFromQueue(true);
    }

    private void purgeUnavailableFromQueue(boolean rebalance) {
        boolean changed = false;
        Iterator<QueueGroup> groupIterator = queueGroups.iterator();
        while (groupIterator.hasNext()) {
            QueueGroup group = groupIterator.next();
            boolean groupChanged = false;
            Iterator<UUID> it = group.players.iterator();
            while (it.hasNext()) {
                UUID id = it.next();
                Player player = Bukkit.getPlayer(id);
                if (player == null || !player.isOnline()) {
                    it.remove();
                    waitingPlacementDone.remove(id);
                    groupChanged = true;
                    continue;
                }
                if (runtime.gameOf(player) != null) {
                    it.remove();
                    waitingPlacementDone.remove(id);
                    groupChanged = true;
                }
            }
            if (group.players.isEmpty()) {
                groupIterator.remove();
                changed = true;
            } else if (groupChanged) {
                reconcileGroupAfterChange(group);
                changed = true;
            }
        }
        if (changed && rebalance) {
            rebalanceQueueGroups();
        }
    }

    private QueueGroup enqueuePlayer(Player player) {
        UUID id = player.getUniqueId();
        QueueGroup existing = groupOf(id);
        if (existing != null) {
            return existing;
        }
        QueueGroup group = firstJoinableGroup();
        if (group == null) {
            group = new QueueGroup();
            queueGroups.add(group);
        }
        group.players.add(id);
        ensureWaitingMap(group);
        return group;
    }

    private boolean removeFromQueue(UUID id) {
        QueueGroup group = groupOf(id);
        if (group == null) {
            return false;
        }
        group.players.remove(id);
        waitingPlacementDone.remove(id);
        if (group.players.isEmpty()) {
            queueGroups.remove(group);
        } else {
            reconcileGroupAfterChange(group);
        }
        rebalanceQueueGroups();
        return true;
    }

    /**
     * Keeps FIFO groups packed to maxPlayers when earlier groups shrink, and
     * explicitly reconciles timers and waiting arenas for changed groups.
     */
    private void rebalanceQueueGroups() {
        boolean changed = false;
        Iterator<QueueGroup> groupIterator = queueGroups.iterator();
        while (groupIterator.hasNext()) {
            QueueGroup group = groupIterator.next();
            if (group.players.isEmpty()) {
                groupIterator.remove();
                changed = true;
            }
        }
        for (int i = 0; i < queueGroups.size(); i++) {
            QueueGroup earlier = queueGroups.get(i);
            int capacity = maxPlayers - earlier.players.size();
            if (capacity <= 0) {
                continue;
            }
            for (int j = i + 1; j < queueGroups.size() && capacity > 0; ) {
                QueueGroup later = queueGroups.get(j);
                Iterator<UUID> it = later.players.iterator();
                while (it.hasNext() && capacity > 0) {
                    earlier.players.add(it.next());
                    it.remove();
                    capacity--;
                    changed = true;
                }
                if (later.players.isEmpty()) {
                    queueGroups.remove(j);
                    changed = true;
                } else {
                    j++;
                }
            }
        }
        if (!changed) {
            return;
        }
        for (QueueGroup group : queueGroups) {
            reconcileGroupAfterChange(group);
            ensureWaitingMap(group);
        }
        relocateRemainingQueued();
    }

    private void reconcileGroupAfterChange(QueueGroup group) {
        if (group == null || group.players.isEmpty()) {
            return;
        }
        boolean soloPending = group.pendingStartCount > 0 && isSoloAdminGroup(group);
        if (group.players.size() < 2 && !soloPending) {
            boolean hadTimer = group.countdown >= 0 || group.pendingStartCount >= 0;
            group.clearTimers();
            if (hadTimer) {
                broadcastGroup(group, Messages.COUNTDOWN_CANCELLED);
            }
            return;
        }
        if (group.pendingStartCount > 0 && group.players.size() < group.pendingStartCount) {
            group.clearTimers();
            broadcastGroup(group, Messages.COUNTDOWN_CANCELLED);
            return;
        }
        if (group.countdown >= 0) {
            int target = settings.countdownForPlayers(group.players.size());
            if (target < group.countdownTotal) {
                group.countdownTotal = target;
                if (group.countdown > target) {
                    group.countdown = target;
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Match start and rollback
    // ------------------------------------------------------------------

    private StartOutcome tryStartMatch(QueueGroup group, int n) {
        if (!arenasReady) {
            return StartOutcome.WAIT;
        }
        purgeUnavailableFromQueue(false);
        boolean solo = n == 1 && isSoloAdminGroup(group);
        if (group == null || group.players.size() < n || (n < 2 && !solo)) {
            return StartOutcome.FAILED;
        }

        List<UUID> selected = new ArrayList<>();
        Iterator<UUID> it = group.players.iterator();
        while (it.hasNext() && selected.size() < n) {
            selected.add(it.next());
        }

        List<Player> players = new ArrayList<>();
        for (UUID id : selected) {
            Player player = Bukkit.getPlayer(id);
            if (player == null || !player.isOnline()) {
                logOnly(Messages.MATCH_START_FAILED_OFFLINE);
                return StartOutcome.FAILED;
            }
            players.add(player);
        }

        if (rotation == null) {
            return StartOutcome.WAIT;
        }
        for (Player player : players) {
            if (runtime.gameOf(player) != null) {
                logOnly(Messages.fmt(Messages.MATCH_START_FAILED_IN_GAME, "%player%", player.getName()));
                return StartOutcome.FAILED;
            }
        }

        List<TeamBalancer.Entry> entries = new ArrayList<>();
        for (int i = 0; i < selected.size(); i++) {
            UUID id = selected.get(i);
            entries.add(new TeamBalancer.Entry(id, ratingStore.get(id).getRating(), i));
        }
        TeamBalancer.Assignment assignment = TeamBalancer.balance(entries);

        Game game = null;
        String mapName = null;
        String preferred = group.waitingMap;
        if (preferred != null) {
            Game candidateGame = runtime.gameByName(preferred);
            if (candidateGame == null) {
                runtime.logger().severe("Arena '" + preferred
                        + "' is not loaded by BedWars; skipping it in the rotation.");
                rotation.consume(preferred);
                group.waitingMap = null;
            } else {
                GameStatus status = candidateGame.getStatus();
                if (status == GameStatus.DISABLED) {
                    runtime.logger().severe("Arena '" + preferred + "' is disabled; skipping it.");
                    rotation.consume(preferred);
                    group.waitingMap = null;
                } else if (status == GameStatus.WAITING
                        && runtime.activeSession(candidateGame) == null
                        && isArenaAvailableForGroup(preferred, group)
                        && arenaSupports(candidateGame, n, assignment, solo)) {
                    game = candidateGame;
                    mapName = preferred;
                    releaseWeakArenaClaims(preferred, group);
                } else {
                    group.waitingMap = null;
                }
            }
        }
        if (game == null) {
            Set<String> reservedAll = new HashSet<>();
            Set<String> reservedStrong = new HashSet<>();
            for (QueueGroup other : queueGroups) {
                if (other != group && other.waitingMap != null) {
                    reservedAll.add(other.waitingMap);
                    if (other.players.size() >= 2) {
                        reservedStrong.add(other.waitingMap);
                    }
                }
            }
            List<String> candidates = new ArrayList<>();
            for (String candidateMap : rotation.order()) {
                Game candidateGame = runtime.gameByName(candidateMap);
                if (candidateGame == null) {
                    runtime.logger().severe("Arena '" + candidateMap
                            + "' is not loaded by BedWars; skipping it in the rotation.");
                    rotation.consume(candidateMap);
                    continue;
                }
                GameStatus status = candidateGame.getStatus();
                if (status == GameStatus.DISABLED) {
                    runtime.logger().severe("Arena '" + candidateMap + "' is disabled; skipping it.");
                    rotation.consume(candidateMap);
                    continue;
                }
                if (status == GameStatus.WAITING && runtime.activeSession(candidateGame) == null
                        && arenaSupports(candidateGame, n, assignment, solo)) {
                    candidates.add(candidateMap);
                }
                // RUNNING / GAME_END_CELEBRATING / REBUILDING: skip without consuming the map.
            }
            String chosen = null;
            for (String candidateMap : candidates) {
                if (!reservedAll.contains(candidateMap)) {
                    chosen = candidateMap;
                    break;
                }
            }
            if (chosen == null) {
                for (String candidateMap : candidates) {
                    if (!reservedStrong.contains(candidateMap)) {
                        chosen = candidateMap;
                        break;
                    }
                }
            }
            if (chosen != null) {
                game = runtime.gameByName(chosen);
                mapName = chosen;
                group.waitingMap = chosen;
                releaseWeakArenaClaims(chosen, group);
            }
        }
        if (game == null) {
            runtime.logger().severe("No waiting BedWars arena is available; match start deferred.");
            return StartOutcome.WAIT;
        }

        Team redTeam = MatchSession.findTeam(game, "Red");
        Team blueTeam = MatchSession.findTeam(game, "Blue");
        if (redTeam == null || blueTeam == null) {
            runtime.logger().severe("Arena '" + mapName + "' is missing Red or Blue team definitions.");
            rotation.consume(mapName);
            if (mapName.equals(group.waitingMap)) {
                group.waitingMap = null;
            }
            logOnly(Messages.fmt(Messages.MATCH_START_FAILED_CONFIG, "%map%", mapName));
            return StartOutcome.FAILED;
        }

        String gameKey = gameKey(game);
        for (UUID id : selected) {
            group.players.remove(id);
            waitingPlacementDone.remove(id);
        }

        boolean joinFailed = false;
        try {
            for (Player player : players) {
                UUID id = player.getUniqueId();
                Team target = assignment.getRed().contains(id) ? redTeam : blueTeam;
                if (!game.joinToGameForMatch(player, target)) {
                    joinFailed = true;
                    break;
                }
            }
            List<Player> connected = game.getConnectedPlayers();
            if (!joinFailed) {
                for (Player player : players) {
                    if (player == null || !connected.contains(player)) {
                        joinFailed = true;
                        break;
                    }
                }
            }
            if (!joinFailed) {
                for (Player player : players) {
                    UUID id = player.getUniqueId();
                    Team target = assignment.getRed().contains(id) ? redTeam : blueTeam;
                    RunningTeam actual = game.getTeamOfPlayer(player);
                    if (actual == null || !actual.getName().equals(target.getName())) {
                        joinFailed = true;
                        break;
                    }
                }
            }
        } catch (RuntimeException ex) {
            runtime.logger().severe("Failed to join players to arena '" + mapName + "': " + ex);
            ex.printStackTrace();
            joinFailed = true;
        }

        if (joinFailed) {
            for (Player player : players) {
                try {
                    if (player != null && game.getConnectedPlayers().contains(player)) {
                        game.leaveFromGame(player);
                    }
                } catch (RuntimeException ex) {
                    runtime.logger().warning("Rollback leave failed for " + player.getName() + ": " + ex.getMessage());
                }
            }
            requeueGroupFront(group, selected);
            for (Player player : players) {
                returnToLobby(player);
            }
            logOnly(Messages.fmt(Messages.MATCH_START_FAILED_RETURN_QUEUE, "%map%", mapName));
            runtime.refreshMatchmaking();
            return StartOutcome.FAILED;
        }

        LobbyService lobby = runtime.lobbyService();
        if (lobby != null) {
            for (Player player : players) {
                lobby.stripLobbyItem(player);
            }
        }

        rotation.consume(mapName);

        MatchSession match = new MatchSession(
                game, mapName, selected, assignment.getRed(), assignment.getBlue(), solo);
        activeMatches.put(gameKey, match);
        group.clearTimers();
        group.waitingMap = null;
        if (group.players.isEmpty()) {
            queueGroups.remove(group);
        }
        announceMatchStart(match);
        relocateRemainingQueued();
        return StartOutcome.STARTED;
    }

    private void relocateRemainingQueued() {
        for (QueueGroup group : new ArrayList<>(queueGroups)) {
            if (group.players.isEmpty()) {
                queueGroups.remove(group);
                continue;
            }
            ensureWaitingMap(group);
            relocateGroup(group);
        }
    }

    private void relocateGroup(QueueGroup group) {
        if (group == null || group.waitingMap == null) {
            return;
        }
        LobbyService lobby = runtime.lobbyService();
        if (lobby == null) {
            return;
        }
        for (UUID id : group.players) {
            Player queued = Bukkit.getPlayer(id);
            if (queued == null || !queued.isOnline()) {
                continue;
            }
            if (runtime.gameOf(queued) != null) {
                continue;
            }
            if (!lobby.isAtWaitingPlatform(queued, group.waitingMap)) {
                lobby.teleportToWaiting(queued, group.waitingMap, false);
            }
        }
    }

    private void requeueGroupFront(QueueGroup group, List<UUID> selected) {
        LinkedHashSet<UUID> rebuilt = new LinkedHashSet<>();
        for (UUID id : selected) {
            Player player = Bukkit.getPlayer(id);
            if (player != null && player.isOnline()) {
                rebuilt.add(id);
            }
        }
        rebuilt.addAll(group.players);
        group.players.clear();
        group.players.addAll(rebuilt);
        if (!queueGroups.contains(group)) {
            queueGroups.add(0, group);
        }
    }

    private void announceMatchStart(MatchSession match) {
        String mode = match.soloTest ? "单人测试" : match.red.size() + "v" + match.blue.size();
        String redLine = rosterLine(match.red);
        String blueLine = rosterLine(match.blue);
        broadcast(Messages.fmt(
                Messages.MATCH_START_ANNOUNCE,
                "%map%", match.mapName,
                "%mode%", mode,
                "%red%", redLine,
                "%blue%", blueLine));
    }

    private String rosterLine(List<UUID> ids) {
        List<String> parts = new ArrayList<>();
        for (UUID id : ids) {
            Player player = Bukkit.getPlayer(id);
            String name = player != null ? player.getName() : displayName(id);
            parts.add(name);
        }
        return String.join(", ", parts);
    }

    private String displayName(UUID id) {
        String name = ratingStore.get(id).getName();
        return (name == null || name.isBlank()) ? id.toString() : name;
    }

    private void broadcast(String message) {
        runtime.logger().info(Messages.stripColor(message));
        for (Player online : Bukkit.getOnlinePlayers()) {
            online.sendMessage(message);
        }
    }

    private void logOnly(String message) {
        runtime.logger().info(Messages.stripColor(message));
    }

    // ------------------------------------------------------------------
    // Commands
    // ------------------------------------------------------------------

    @EventHandler
    public void onPlayerCommandPreprocess(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (!player.hasPermission("bwqueue.admin")) {
            return;
        }
        if (CommandCompletions.isBwStartCommand(event.getMessage())) {
            event.setCancelled(true);
            handleSkipCommand(player);
        }
    }

    @EventHandler
    public void onServerTabComplete(TabCompleteEvent event) {
        if (!(event.getSender() instanceof Player player)
                || !player.hasPermission("bwqueue.admin")) {
            return;
        }
        List<String> current = event.getCompletions();
        List<String> updated = CommandCompletions.addBwStartCompletion(
                true, event.getBuffer(), current);
        if (updated != current) {
            event.setCompletions(updated);
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("bwskip")
                || command.getName().equalsIgnoreCase("bwstop")) {
            return List.of();
        }
        if (!command.getName().equalsIgnoreCase("bwqueue")) {
            return List.of();
        }
        boolean player = sender instanceof Player;
        boolean admin = sender.hasPermission("bwqueue.admin");
        if (args.length == 0) {
            return CommandCompletions.queueSubcommands(player, admin, "");
        }
        if (args.length == 1) {
            return CommandCompletions.queueSubcommands(player, admin, args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("stats")) {
            List<String> names = new ArrayList<>();
            for (Player online : Bukkit.getOnlinePlayers()) {
                names.add(online.getName());
            }
            return CommandCompletions.playerNames(names, args[1]);
        }
        return List.of();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("bwstop")) {
            handleStopCommand(sender);
            return true;
        }
        if (command.getName().equalsIgnoreCase("bwskip")) {
            handleSkipCommand(sender);
            return true;
        }
        if (!command.getName().equalsIgnoreCase("bwqueue")) {
            return false;
        }
        if (args.length == 0) {
            if (sender instanceof Player player) {
                toggleQueue(player);
            } else {
                sender.sendMessage(Messages.COMMAND_USAGE);
            }
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "leave" -> handleLeaveCommand(sender);
            case "stats" -> handleStatsCommand(sender, args);
            case "top" -> handleTopCommand(sender);
            case "force" -> handleForceCommand(sender);
            default -> sender.sendMessage(Messages.COMMAND_USAGE);
        }
        return true;
    }

    public void toggleQueue(Player player) {
        UUID id = player.getUniqueId();
        ratingStore.setName(id, player.getName());
        if (groupOf(id) != null) {
            removeFromQueue(id);
            player.sendMessage(Messages.LEAVE_QUEUE);
            if (runtime.gameOf(player) == null) {
                returnToLobby(player);
            }
            runtime.refreshMatchmaking();
            return;
        }
        if (runtime.gameOf(player) != null) {
            player.sendMessage(Messages.CANNOT_JOIN_IN_GAME);
            return;
        }
        QueueGroup group = enqueuePlayer(player);
        player.sendMessage(Messages.fmt(Messages.JOIN_QUEUE, "%n%", String.valueOf(group.players.size())));
        returnToLobby(player);
        runtime.refreshMatchmaking();
    }

    private void handleLeaveCommand(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Messages.ONLY_PLAYERS_LEAVE);
            return;
        }
        if (removeFromQueue(player.getUniqueId())) {
            player.sendMessage(Messages.LEAVE_QUEUE);
            if (runtime.gameOf(player) == null) {
                returnToLobby(player);
            }
            runtime.refreshMatchmaking();
        } else {
            player.sendMessage(Messages.NOT_IN_QUEUE);
        }
    }

    private void handleStatsCommand(CommandSender sender, String[] args) {
        RatingStore.PlayerData data;
        if (args.length >= 2) {
            String targetName = args[1];
            Player online = Bukkit.getPlayerExact(targetName);
            if (online != null) {
                ratingStore.setName(online.getUniqueId(), online.getName());
                data = ratingStore.get(online.getUniqueId());
            } else {
                data = ratingStore.findByName(targetName);
            }
            if (data == null) {
                sender.sendMessage(Messages.fmt(Messages.STATS_NOT_FOUND, "%player%", targetName));
                return;
            }
        } else {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(Messages.STATS_CONSOLE_USAGE);
                return;
            }
            ratingStore.setName(player.getUniqueId(), player.getName());
            data = ratingStore.get(player.getUniqueId());
        }
        String name = data.getName() == null || data.getName().isBlank() ? Messages.TOP_UNKNOWN_NAME : data.getName();
        sender.sendMessage(Messages.fmt(
                Messages.STATS_LINE,
                "%name%", name,
                "%rating%", String.valueOf(data.getRating()),
                "%level%", data.getBedwarsLevelBadge(),
                "%wins%", String.valueOf(data.getWins()),
                "%kills%", String.valueOf(data.getKills()),
                "%final_kills%", String.valueOf(data.getFinalKills()),
                "%bed_breaks%", String.valueOf(data.getBedBreaks())));
    }

    private void handleTopCommand(CommandSender sender) {
        List<RatingStore.PlayerData> top = ratingStore.top(10);
        if (top.isEmpty()) {
            sender.sendMessage(Messages.TOP_EMPTY);
            return;
        }
        sender.sendMessage(Messages.fmt(Messages.TOP_HEADER, "%count%", String.valueOf(top.size())));
        int rank = 1;
        for (RatingStore.PlayerData data : top) {
            String name = data.getName() == null || data.getName().isBlank()
                    ? data.getUuid().toString() : data.getName();
            sender.sendMessage(Messages.fmt(
                    Messages.TOP_LINE,
                    "%rank%", String.valueOf(rank),
                    "%name%", name,
                    "%rating%", String.valueOf(data.getRating()),
                    "%level%", data.getBedwarsLevelBadge(),
                    "%wins%", String.valueOf(data.getWins()),
                    "%kills%", String.valueOf(data.getKills()),
                    "%final_kills%", String.valueOf(data.getFinalKills()),
                    "%bed_breaks%", String.valueOf(data.getBedBreaks())));
            rank++;
        }
    }

    private void handleForceCommand(CommandSender sender) {
        handleAdminStart(sender, Messages.FORCE_NO_PERMISSION, Messages.FORCE_STARTED);
    }

    private void handleStopCommand(CommandSender sender) {
        if (!sender.hasPermission("bwqueue.admin")) {
            sender.sendMessage(Messages.STOP_NO_PERMISSION);
            return;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Messages.STOP_ONLY_PLAYERS);
            return;
        }
        Game game = runtime.gameOf(player);
        MatchSession active = game == null ? null : activeSession(game);
        if (active == null || !active.roster.contains(player.getUniqueId())) {
            player.sendMessage(Messages.STOP_NOT_IN_MATCH);
            return;
        }
        logOnly(Messages.MATCH_STOPPED);
        for (UUID id : new ArrayList<>(active.roster)) {
            Player target = Bukkit.getPlayer(id);
            if (target != null && target.isOnline()) {
                target.sendMessage(Messages.MATCH_STOPPED);
            }
        }
        for (UUID id : new ArrayList<>(active.roster)) {
            Player target = Bukkit.getPlayer(id);
            if (target == null || !target.isOnline()) {
                continue;
            }
            try {
                if (active.game.getConnectedPlayers().contains(target)) {
                    active.game.leaveFromGame(target);
                }
            } catch (RuntimeException ex) {
                runtime.logger().warning("Failed to stop match for " + target.getName() + ": " + ex.getMessage());
            }
        }
        if (runtime.activeSession(active.game) == active) {
            finishMatch(active);
        }
    }

    private void handleSkipCommand(CommandSender sender) {
        handleAdminStart(sender, Messages.SKIP_NO_PERMISSION, Messages.SKIP_STARTED);
    }

    private void handleAdminStart(CommandSender sender, String noPermissionMessage, String startedMessage) {
        if (!sender.hasPermission("bwqueue.admin")) {
            sender.sendMessage(noPermissionMessage);
            return;
        }
        purgeUnavailableFromQueue();
        QueueGroup target = null;
        for (QueueGroup group : queueGroups) {
            if (group.players.size() >= 2) {
                target = group;
                break;
            }
        }
        if (target == null) {
            for (QueueGroup group : queueGroups) {
                if (isSoloAdminGroup(group)) {
                    target = group;
                    break;
                }
            }
        }
        if (target == null) {
            sender.sendMessage(Messages.NOT_ENOUGH_PLAYERS);
            return;
        }
        int n = Math.min(maxPlayers, target.players.size());
        target.clearTimers();
        StartOutcome outcome = tryStartMatch(target, n);
        if (outcome == StartOutcome.STARTED) {
            sender.sendMessage(startedMessage);
        } else if (outcome == StartOutcome.WAIT) {
            target.pendingStartCount = n;
            sender.sendMessage(Messages.FORCE_DEFERRED);
        } else {
            target.clearTimers();
            sender.sendMessage(Messages.FORCE_FAILED);
        }
    }

    // ------------------------------------------------------------------
    // Match lifecycle hooks driven by the game internals
    // ------------------------------------------------------------------

    public void handleGameEnding(Game game, RunningTeam winner) {
        MatchSession active = activeSession(game);
        if (active == null) {
            return;
        }
        if (active.winAwarded) {
            return;
        }
        active.winAwarded = true;

        if (winner != null) {
            for (Player player : winner.getConnectedPlayers()) {
                ratingStore.addWin(player.getUniqueId());
            }
            broadcast(Messages.fmt(
                    Messages.MATCH_END_WINNER,
                    "%winner%", active.teamDisplay(winner.getName()),
                    "%map%", active.mapName));
        } else {
            broadcast(Messages.fmt(Messages.MATCH_END_NO_WINNER, "%map%", active.mapName));
        }
        ratingStore.save();
        runtime.refreshLeaderboard();
    }

    public void recordKill(Game game, Player victim) {
        MatchSession active = activeSession(game);
        if (active == null || victim == null) {
            return;
        }
        Player killer = active.recentKiller(victim);
        if (killer == null || killer.getUniqueId().equals(victim.getUniqueId())) {
            return;
        }
        RunningTeam killerTeam = game.getTeamOfPlayer(killer);
        RunningTeam victimTeam = game.getTeamOfPlayer(victim);
        if (killerTeam != null && victimTeam != null
                && killerTeam.getName().equals(victimTeam.getName())) {
            return;
        }
        boolean finalKill = victimTeam == null || !victimTeam.isTargetBlockExists();
        ratingStore.addKill(killer.getUniqueId(), finalKill);
        PlayerState killerState = active.playerState(killer.getUniqueId());
        if (finalKill) {
            killerState.finalKills++;
        } else {
            killerState.kills++;
        }
    }

    public void recordBedBreak(Game game, Player player) {
        MatchSession active = activeSession(game);
        if (active == null || player == null) {
            return;
        }
        ratingStore.addBedBreak(player.getUniqueId());
        active.playerState(player.getUniqueId()).bedBreaks++;
    }

    public void handlePostRebuild(Game game) {
        MatchSession active = activeSession(game);
        if (active == null) {
            return;
        }
        finishMatch(active);
    }

    public void handlePlayerLeave(Game game, Player player) {
        if (player != null) {
            ratingStore.setName(player.getUniqueId(), player.getName());
            ratingStore.save();
        }

        MatchSession active = activeSession(game);
        if (active != null && player != null && active.hasPlayer(player.getUniqueId())) {
            if (game.getStatus() == GameStatus.WAITING && !active.aborting) {
                abortMatch(active, player);
            } else if (game.getStatus() == GameStatus.RUNNING && active.gameStarted) {
                PlayerState state = active.playerState(player.getUniqueId());
                state.respawnAt = 0L;
                state.lastRespawnSecond = -1;
                state.respawnProtectedUntil = 0L;
                state.invisibilityArmorHidden = false;
                state.clearAttack();
            }
        }
    }

    public void handleBedDestroyed(Game game, org.screamingsandals.bedwars.game.Team brokenTeam) {
        MatchSession active = activeSession(game);
        if (active == null || !active.gameStarted || ShopService.isMatchEnding(active) || brokenTeam == null) {
            return;
        }
        String brokenKey = MatchSession.teamKeyOf(brokenTeam);
        if (brokenKey == null) {
            return;
        }
        LobbyService lobby = runtime.lobbyService();
        ReconnectMenu menu = runtime.reconnectMenu();
        for (UUID id : active.roster) {
            if (!brokenKey.equals(active.teamKey(id))) {
                continue;
            }
            Player player = Bukkit.getPlayer(id);
            if (player == null || !player.isOnline() || runtime.gameOf(player) != game) {
                continue;
            }
            if (!game.isSpectator(player) || game.getTeamOfPlayer(player) != null) {
                continue;
            }
            if (active.playerState(id).respawnAt > 0L) {
                continue;
            }
            if (menu != null && menu.isViewing(player, active)) {
                player.closeInventory();
            }
            if (lobby != null) {
                lobby.giveFinalDeathItems(player);
            }
            player.sendMessage(Messages.RECONNECT_BED_LOST);
        }
    }

    public void handlePlayerLastLeave(Game game) {
        MatchSession active = activeSession(game);
        if (active != null) {
            finishMatch(active);
        }
    }

    private void finishMatch(MatchSession active) {
        if (active == null) {
            return;
        }
        String key = gameKey(active.game);
        if (key == null || !activeMatches.remove(key, active)) {
            return;
        }
        LobbyService lobby = runtime.lobbyService();
        if (lobby != null) {
            lobby.restoreWaitingPlatform(active.game);
        }
        ratingStore.save();
        runtime.refreshLeaderboard();
        for (UUID id : active.roster) {
            if (active.playerState(id).reconnectOptedOut) {
                continue;
            }
            Player player = Bukkit.getPlayer(id);
            if (player != null && player.isOnline()) {
                schedulePlayerToWaiting(player, 1L, 0);
            }
        }
        scheduleQueueCheck(20L);
        runtime.refreshMatchmaking();
    }

    private void schedulePlayerToWaiting(Player player, long delay, int attempt) {
        if (player == null) {
            return;
        }
        runtime.server().getScheduler().runTaskLater(runtime.main(), () -> {
            if (!player.isOnline()) {
                return;
            }
            if (runtime.gameOf(player) != null) {
                if (attempt < 40) {
                    schedulePlayerToWaiting(player, 5L, attempt + 1);
                }
                return;
            }
            ratingStore.setName(player.getUniqueId(), player.getName());
            QueueGroup group = enqueuePlayer(player);
            LobbyService lobby = runtime.lobbyService();
            if (lobby != null) {
                if (group.waitingMap != null) {
                    waitingPlacementDone.add(player.getUniqueId());
                    lobby.teleportToWaiting(player, group.waitingMap);
                } else {
                    lobby.giveLobbyItem(player);
                }
            }
            player.sendMessage(Messages.fmt(Messages.JOIN_QUEUE,
                    "%n%", String.valueOf(group.players.size())));
            runtime.refreshMatchmaking();
        }, Math.max(1L, delay));
    }

    private void abortMatch(MatchSession active, Player leaver) {
        if (active.aborting) {
            return;
        }
        active.aborting = true;
        activeMatches.remove(gameKey(active.game), active);
        LobbyService lobby = runtime.lobbyService();
        if (lobby != null) {
            lobby.restoreWaitingPlatform(active.game);
        }

        List<Player> remaining = new ArrayList<>();
        for (UUID id : active.roster) {
            if (leaver != null && id.equals(leaver.getUniqueId())) {
                continue;
            }
            Player player = Bukkit.getPlayer(id);
            if (player != null && player.isOnline()) {
                remaining.add(player);
            }
        }

        for (Player player : remaining) {
            try {
                if (active.game.getConnectedPlayers().contains(player)) {
                    active.game.leaveFromGame(player);
                }
            } catch (RuntimeException ex) {
                runtime.logger().warning("Failed to remove " + player.getName()
                        + " while aborting match: " + ex.getMessage());
            }
        }

        if (!remaining.isEmpty()) {
            LinkedHashSet<UUID> rebuilt = new LinkedHashSet<>();
            for (Player player : remaining) {
                rebuilt.add(player.getUniqueId());
            }
            for (QueueGroup group : queueGroups) {
                group.players.removeAll(rebuilt);
            }
            QueueGroup requeued = new QueueGroup();
            requeued.players.addAll(rebuilt);
            queueGroups.removeIf(group -> group.players.isEmpty());
            queueGroups.add(0, requeued);
            rebalanceQueueGroups();
            ensureWaitingMap(requeued);
            for (Player player : remaining) {
                returnToLobby(player);
            }
        }

        if (leaver != null) {
            logOnly(Messages.fmt(
                    Messages.MATCH_ABORTED,
                    "%map%", active.mapName,
                    "%player%", leaver.getName()));
        } else {
            logOnly(Messages.fmt(Messages.MATCH_ABORTED_NO_LEAVER, "%map%", active.mapName));
        }
        active.aborting = false;
        runtime.refreshMatchmaking();
    }

    // ------------------------------------------------------------------
    // Bukkit player events
    // ------------------------------------------------------------------

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        runtime.server().getScheduler().runTaskLater(runtime.main(), () -> {
            if (!player.isOnline()) {
                return;
            }
            if (runtime.gameOf(player) != null) {
                return;
            }
            ratingStore.setName(player.getUniqueId(), player.getName());
            MatchSession reconnectSession = findReconnectSession(player.getUniqueId());
            if (reconnectSession != null && handleReconnectJoin(player, reconnectSession)) {
                return;
            }
            QueueGroup group = enqueuePlayer(player);
            LobbyService lobby = runtime.lobbyService();
            if (lobby != null) {
                if (group.waitingMap != null) {
                    waitingPlacementDone.add(player.getUniqueId());
                    lobby.teleportToWaiting(player, group.waitingMap);
                } else {
                    lobby.giveLobbyItem(player);
                }
            }
            player.sendMessage(Messages.fmt(
                    Messages.JOIN_QUEUE,
                    "%n%", String.valueOf(group.players.size())));
            runtime.refreshMatchmaking();
        }, 2L);
    }

    public MatchSession findReconnectSession(UUID playerId) {
        if (playerId == null) {
            return null;
        }
        for (MatchSession session : activeMatches.values()) {
            if (session == null || !session.gameStarted || ShopService.isMatchEnding(session)) {
                continue;
            }
            if (session.game.getStatus() != GameStatus.RUNNING) {
                continue;
            }
            if (!session.hasPlayer(playerId)) {
                continue;
            }
            if (session.playerState(playerId).reconnectOptedOut) {
                continue;
            }
            return session;
        }
        return null;
    }

    public boolean canRejoinMatch(MatchSession session, UUID playerId) {
        if (session == null || playerId == null || !session.gameStarted || ShopService.isMatchEnding(session)) {
            return false;
        }
        if (activeSession(session.game) != session || session.game.getStatus() != GameStatus.RUNNING) {
            return false;
        }
        if (!session.hasPlayer(playerId) || session.playerState(playerId).reconnectOptedOut) {
            return false;
        }
        String teamKey = session.teamKey(playerId);
        RunningTeam team = session.runningTeam(teamKey);
        return team != null && team.isTargetBlockExists();
    }

    private boolean handleReconnectJoin(Player player, MatchSession session) {
        UUID id = player.getUniqueId();
        waitingPlacementDone.remove(id);
        for (QueueGroup group : queueGroups) {
            group.players.remove(id);
        }
        queueGroups.removeIf(group -> group.players.isEmpty());

        if (!session.game.joinAsSpectatorForMatch(player)) {
            return false;
        }
        runtime.server().getScheduler().runTaskLater(runtime.main(), () -> {
            if (!player.isOnline()) {
                return;
            }
            if (runtime.gameOf(player) != session.game || !session.game.isSpectator(player)) {
                return;
            }
            if (activeSession(session.game) != session || ShopService.isMatchEnding(session)) {
                return;
            }
            LobbyService lobby = runtime.lobbyService();
            if (canRejoinMatch(session, id)) {
                if (lobby != null) {
                    lobby.giveReconnectSpectatorItems(player);
                }
                ReconnectMenu menu = runtime.reconnectMenu();
                if (menu != null) {
                    menu.open(player, session);
                }
            } else {
                if (lobby != null) {
                    lobby.giveFinalDeathItems(player);
                }
                player.sendMessage(Messages.RECONNECT_NO_BED_SPECTATING);
            }
        }, 5L);
        runtime.refreshMatchmaking();
        return true;
    }

    public void rejoinMatch(Player player, MatchSession session) {
        if (player == null || !player.isOnline() || session == null) {
            return;
        }
        UUID id = player.getUniqueId();
        if (activeSession(session.game) != session
                || !session.gameStarted
                || ShopService.isMatchEnding(session)
                || session.game.getStatus() != GameStatus.RUNNING) {
            player.sendMessage(Messages.RECONNECT_MATCH_ENDED);
            return;
        }
        if (runtime.gameOf(player) != session.game || !session.game.isSpectator(player)) {
            return;
        }
        PlayerState state = session.playerState(id);
        if (state.respawnAt > 0L || session.game.getTeamOfPlayer(player) != null) {
            return;
        }
        LobbyService lobby = runtime.lobbyService();
        if (!canRejoinMatch(session, id)) {
            player.sendMessage(Messages.RECONNECT_BED_LOST);
            if (lobby != null) {
                lobby.giveFinalDeathItems(player);
            }
            return;
        }
        Team team = MatchSession.findTeam(session.game, session.teamKey(id));
        if (team == null || !session.game.rejoinTeamAsSpectatorForMatch(player, team)) {
            player.sendMessage(Messages.RECONNECT_BED_LOST);
            if (lobby != null) {
                lobby.giveFinalDeathItems(player);
            }
            return;
        }
        state.reconnectOptedOut = false;
        if (lobby != null) {
            lobby.stripLobbyItem(player);
        }
        GameplayListener gameplay = runtime.gameplayListener();
        if (gameplay != null) {
            gameplay.startReconnectRespawn(player, session);
        }
        runtime.refreshMatchmaking();
    }

    public void rematchFromReconnect(Player player, MatchSession session) {
        if (player == null || !player.isOnline()) {
            return;
        }
        if (session != null && session.hasPlayer(player.getUniqueId())) {
            session.playerState(player.getUniqueId()).reconnectOptedOut = true;
        }
        playAgain(player);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        waitingPlacementDone.remove(player.getUniqueId());
        ratingStore.setName(player.getUniqueId(), player.getName());
        ratingStore.save();
    }

    public void playAgain(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        Game game = runtime.gameOf(player);
        if (game != null) {
            MatchSession session = activeSession(game);
            if (session != null && session.hasPlayer(player.getUniqueId())) {
                session.playerState(player.getUniqueId()).reconnectOptedOut = true;
            }
            try {
                game.leaveFromGame(player);
            } catch (RuntimeException ex) {
                runtime.logger().warning("Failed to remove " + player.getName()
                        + " while playing again: " + ex.getMessage());
            }
        }
        schedulePlayerToWaiting(player, 1L, 0);
        runtime.refreshMatchmaking();
    }

    private void returnToLobby(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        LobbyService lobby = runtime.lobbyService();
        if (lobby == null) {
            return;
        }
        QueueGroup group = groupOf(player.getUniqueId());
        String mapName = group != null ? group.waitingMap : lobby.nextWaitingMap();
        if (mapName != null) {
            waitingPlacementDone.add(player.getUniqueId());
            lobby.teleportToWaiting(player, mapName);
        } else {
            lobby.giveLobbyItem(player);
        }
    }
}
