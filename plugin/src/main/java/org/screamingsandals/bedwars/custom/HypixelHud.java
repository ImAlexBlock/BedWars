package org.screamingsandals.bedwars.custom;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.boss.BarColor;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.bukkit.scheduler.BukkitTask;
import org.screamingsandals.bedwars.api.RunningTeam;
import org.screamingsandals.bedwars.game.Game;
import org.screamingsandals.bedwars.api.game.GameStatus;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Hypixel-style right sidebar, boss bar and tab list header/footer. Rendered
 * by this plugin so the vanilla/ScreamingBedWars scoreboard and bossbar can
 * remain disabled.
 */
public class HypixelHud implements Listener {

    private static final String[] EVENT_NAMES = {
            "钻石生成点", "绿宝石生成点", "钻石生成点", "绿宝石生成点",
            "床已被摧毁", "突然死亡", "游戏结束"
    };
    private static final String[] EVENT_LEVELS = {"II", "II", "III", "III", "", "", ""};
    private static final int[] EVENT_SECONDS = {
            6 * 60, 12 * 60, 18 * 60, 24 * 60, 30 * 60, 40 * 60, 50 * 60
    };
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("MM/dd/yy");
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();
    private static final Object LOBBY_TAB_GROUP = new Object();

    private static final class HudBoard {
        final Scoreboard scoreboard;
        final Objective objective;
        final String[] entries = new String[15];
        int shown;
        String title;

        HudBoard() {
            this.scoreboard = Bukkit.getScoreboardManager().getNewScoreboard();
            this.objective = scoreboard.registerNewObjective("bw_hud", "dummy");
            this.objective.setDisplaySlot(DisplaySlot.SIDEBAR);
            for (int i = 0; i < entries.length; i++) {
                entries[i] = ChatColor.values()[i].toString() + ChatColor.RESET;
            }
        }
    }

    private final MatchRuntime runtime;
    private final Map<UUID, HudBoard> boards = new HashMap<>();
    private final Map<UUID, BossBar> bars = new HashMap<>();
    private BukkitTask task;

    public HypixelHud(MatchRuntime runtime) {
        this.runtime = runtime;
    }

    public void start() {
        if (task != null) {
            task.cancel();
        }
        task = Bukkit.getScheduler().runTaskTimer(runtime.main(), this::refreshAll, 20L, 20L);
    }

    public void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            try {
                player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
                player.setPlayerListHeaderFooter("", "");
                player.setPlayerListOrder(0);
                resetTeamName(player);
            } catch (Throwable ignored) {
            }
        }
        for (BossBar bar : bars.values()) {
            bar.removeAll();
        }
        bars.clear();
        boards.clear();
    }

    public void refreshAll() {
        for (Player online : Bukkit.getOnlinePlayers()) {
            MatchSession session = null;
            Game game = runtime.gameOf(online);
            if (game != null) {
                session = runtime.activeSession(game);
            }
            applyTeamName(online, session);
        }
        applyPlayerListOrder();
        for (Player player : Bukkit.getOnlinePlayers()) {
            update(player);
        }
        applyPlayerListIsolation();
    }

    /**
     * Keeps the player list (tab) scoped to the viewer's current game. Players
     * without a game share the global lobby/queue tab view.
     */
    private void applyPlayerListIsolation() {
        List<Player> online = new ArrayList<>(Bukkit.getOnlinePlayers());
        Map<UUID, Object> groups = new HashMap<>();
        for (Player player : online) {
            groups.put(player.getUniqueId(), tabListGroup(player));
        }
        for (Player viewer : online) {
            if (viewer == null || !viewer.isOnline()) {
                continue;
            }
            Object viewerGroup = groups.get(viewer.getUniqueId());
            for (Player target : online) {
                if (target == null || target.equals(viewer) || !target.isOnline()) {
                    continue;
                }
                boolean sameGroup = viewerGroup == groups.get(target.getUniqueId());
                try {
                    if (sameGroup) {
                        if (!viewer.isListed(target)) {
                            viewer.listPlayer(target);
                        }
                    } else if (viewer.isListed(target)) {
                        viewer.unlistPlayer(target);
                    }
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private Object tabListGroup(Player player) {
        Game game = runtime.gameOf(player);
        return game == null ? LOBBY_TAB_GROUP : game;
    }

    private void applyPlayerListOrder() {
        // Minecraft tab list sorts by this value descending: red highest, then blue, then lobby.
        int otherOrder = 0;
        int blueOrder = 10_000;
        int redOrder = 20_000;
        for (Player online : Bukkit.getOnlinePlayers()) {
            MatchSession session = null;
            Game game = runtime.gameOf(online);
            if (game != null) {
                session = runtime.activeSession(game);
            }
            String teamKey = session != null && session.hasPlayer(online.getUniqueId())
                    ? session.teamKey(online) : null;
            try {
                if ("Red".equals(teamKey)) {
                    online.setPlayerListOrder(redOrder++);
                } else if ("Blue".equals(teamKey)) {
                    online.setPlayerListOrder(blueOrder++);
                } else {
                    online.setPlayerListOrder(otherOrder++);
                }
            } catch (Throwable ignored) {
            }
        }
    }

    private void applyTeamName(Player online, MatchSession session) {
        String teamKey = session != null && session.hasPlayer(online.getUniqueId())
                ? session.teamKey(online) : null;
        if (teamKey == null) {
            resetTeamName(online);
            return;
        }
        String color = "Red".equals(teamKey) ? "§c" : "§9";
        String tag = "Red".equals(teamKey) ? "红 " : "蓝 ";
        Component display = LEGACY.deserialize(color + tag + online.getName() + "§r");
        try {
            online.playerListName(display);
            online.displayName(display);
        } catch (Throwable ignored) {
        }
    }

    private void resetTeamName(Player player) {
        if (player == null) {
            return;
        }
        try {
            Component name = Component.text(player.getName());
            player.displayName(name);
            player.playerListName(name);
        } catch (Throwable ignored) {
        }
    }

    private void applyViewerPlayerTeams(Player viewer, MatchSession session) {
        HudBoard hud = boards.get(viewer.getUniqueId());
        if (hud == null) {
            return;
        }
        if (session == null) {
            for (Team team : new ArrayList<>(hud.scoreboard.getTeams())) {
                if (team.getName().startsWith("bw_t_")) {
                    team.unregister();
                }
            }
            return;
        }
        for (UUID id : session.roster) {
            Player target = Bukkit.getPlayer(id);
            if (target == null) {
                continue;
            }
            String teamKey = session.teamKey(target);
            if (teamKey == null) {
                continue;
            }
            String teamName = "bw_t_" + id.toString().substring(0, 8);
            Team team = hud.scoreboard.getTeam(teamName);
            if (team == null) {
                team = hud.scoreboard.registerNewTeam(teamName);
            }
            boolean red = "Red".equals(teamKey);
            team.setPrefix(red ? "§c红 " : "§9蓝 ");
            team.setSuffix("§r");
            team.setColor(red ? ChatColor.RED : ChatColor.BLUE);
            if (!team.hasEntry(target.getName())) {
                team.addEntry(target.getName());
            }
        }
    }

    public void clearPlayer(Player player) {
        if (player == null) {
            return;
        }
        HudBoard board = boards.remove(player.getUniqueId());
        if (board != null) {
            try {
                player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
                player.setPlayerListHeaderFooter("", "");
            } catch (Throwable ignored) {
            }
        }
        BossBar bar = bars.remove(player.getUniqueId());
        if (bar != null) {
            bar.removeAll();
        }
        resetTeamName(player);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Bukkit.getScheduler().runTask(runtime.main(), this::refreshAll);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        clearPlayer(event.getPlayer());
    }

    private void update(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        MatchSession session = null;
        Game game = runtime.gameOf(player);
        if (game != null) {
            session = runtime.activeSession(game);
        }
        if (session != null && session.hasPlayer(player.getUniqueId())) {
            if (session.game.getStatus() == GameStatus.WAITING) {
                updateMatchWaiting(player, session);
            } else {
                updateMatchPlaying(player, session);
            }
        } else {
            updateQueueWaiting(player);
        }
        applyTabList(player, session);
        applyViewerPlayerTeams(player, session);
    }

    private void updateQueueWaiting(Player player) {
        QueueManager queue = runtime.queueManager();
        PluginSettings settings = runtime.settings();
        UUID playerId = player.getUniqueId();
        int queued = queue == null ? 0 : queue.queuedCount(playerId);
        String mapName = queue == null ? null : queue.waitingMapFor(playerId);
        if (mapName == null && queued <= 0) {
            mapName = runtime.nextArenaMap();
        }
        String mapDisplay = mapName == null ? "§7等待空闲地图" : "§a" + mapName;
        String date = LocalDate.now().format(DATE_FORMAT);
        int remaining = queue == null ? 0 : Math.max(0, queue.countdownRemaining(playerId));
        boolean pendingStart = queue != null && queue.isPendingStart(playerId);
        String status;
        String bossTitle;
        BarColor bossColor = BarColor.YELLOW;
        double progress = 0.0;
        if (remaining > 0) {
            status = "§e" + remaining + " 秒后开始";
            bossTitle = "§e游戏即将开始 §7- §f" + remaining + " 秒 §7(§b" + queued
                    + "§7/§b" + settings.maxPlayers + "§7)";
            int total = Math.max(1, queue.countdownTotal(playerId));
            progress = Math.max(0.0, Math.min(1.0, remaining / (double) total));
        } else if (pendingStart) {
            status = "§7等待空余竞技场...";
            bossTitle = "§7等待空余竞技场... §f" + queued + "§7/§f" + settings.maxPlayers;
        } else {
            status = "§7等待玩家加入...";
            bossTitle = "§e等待玩家加入... §f" + queued + "§7/§f" + settings.maxPlayers;
        }
        RatingStore.PlayerData data = runtime.ratingStore() == null ? null
                : runtime.ratingStore().get(player.getUniqueId());
        int rating = data == null ? settings.initialRating : data.getRating();
        int rank = runtime.ratingStore() == null ? 0 : runtime.ratingStore().rankOf(player.getUniqueId());

        List<String> lines = new ArrayList<>();
        lines.add("§7" + date + " §8大厅");
        lines.add("§r");
        lines.add("§f地图: " + mapDisplay);
        lines.add("§f玩家: §a" + queued + "§7/§a" + settings.maxPlayers);
        lines.add("§f状态: " + status);
        lines.add("§r");
        lines.add("§f排位分: §b" + rating + " §7(#" + rank + ")");
        lines.add("§r");
        lines.add(runtime.settings().scoreboardServer);
        applyBoard(player, "§e§l起床战争", lines);
        applyBossBar(player, bossTitle, bossColor, progress);
    }

    private void updateMatchWaiting(Player player, MatchSession session) {
        int connected = session.game.getConnectedPlayers() == null ? 0
                : session.game.getConnectedPlayers().size();
        int countdown = Math.max(0, session.game.getLobbyCountdown());
        String date = LocalDate.now().format(DATE_FORMAT);
        List<String> lines = new ArrayList<>();
        lines.add("§7" + date);
        lines.add("§r");
        lines.add("§f地图: §a" + session.mapName);
        lines.add("§f玩家: §a" + connected + "§7/§a" + Math.max(2, session.roster.size()));
        lines.add("§f模式: §a" + (session.soloTest ? "单人测试"
                : session.red.size() + "v" + session.blue.size()));
        lines.add("§r");
        lines.add("§f开始倒计时: §a" + countdown + " 秒");
        lines.add("§r");
        lines.add(runtime.settings().scoreboardServer);
        applyBoard(player, "§e§l起床战争", lines);
        double progress = Math.max(0.0, Math.min(1.0, countdown / 5.0));
        applyBossBar(player, "§e游戏即将开始 §7- §f" + countdown + " 秒", BarColor.YELLOW, progress);
    }

    private void updateMatchPlaying(Player player, MatchSession session) {
        String date = LocalDate.now().format(DATE_FORMAT);
        int elapsed = session.elapsedSeconds();
        int eventIndex = nextEventIndex(elapsed);
        String eventLine;
        String bossTitle;
        BarColor bossColor;
        double progress;
        if (eventIndex >= 0) {
            int remaining = Math.max(0, EVENT_SECONDS[eventIndex] - elapsed);
            int previous = eventIndex == 0 ? 0 : EVENT_SECONDS[eventIndex - 1];
            int window = Math.max(1, EVENT_SECONDS[eventIndex] - previous);
            progress = Math.max(0.0, Math.min(1.0, remaining / (double) window));
            eventLine = formatEventLine(eventIndex, remaining);
            bossTitle = formatEventLine(eventIndex, remaining);
            bossColor = switch (eventIndex) {
                case 0, 2 -> BarColor.BLUE;
                case 1, 3 -> BarColor.GREEN;
                case 4, 6 -> BarColor.RED;
                default -> BarColor.PURPLE;
            };
        } else {
            eventLine = "§f游戏结束";
            bossTitle = "§f游戏结束";
            bossColor = BarColor.RED;
            progress = 0.0;
        }

        PlayerState state = session.playerState(player.getUniqueId());
        List<String> lines = new ArrayList<>();
        lines.add("§7" + date);
        lines.add("§r");
        lines.add(eventLine);
        lines.add("§r");
        lines.add(teamLine(session, "Red", player));
        lines.add(teamLine(session, "Blue", player));
        lines.add("§r");
        lines.add("§f击杀: §a" + state.kills);
        lines.add("§f最终击杀: §a" + state.finalKills);
        lines.add("§f破坏床数: §a" + state.bedBreaks);
        lines.add("§r");
        lines.add(runtime.settings().scoreboardServer);
        applyBoard(player, "§e§l起床战争", lines);
        applyBossBar(player, bossTitle, bossColor, progress);
    }

    private String formatEventLine(int eventIndex, int remaining) {
        String time = clock(remaining);
        if (eventIndex >= 0 && eventIndex < 4) {
            return "§7" + EVENT_NAMES[eventIndex] + "§f" + EVENT_LEVELS[eventIndex]
                    + "§7级 §7- §a" + time;
        }
        return "§f" + EVENT_NAMES[eventIndex] + " §7还有 §a" + time;
    }

    private String teamLine(MatchSession session, String teamKey, Player viewer) {
        RunningTeam team = session.runningTeam(teamKey);
        boolean alive = team != null && team.isAlive();
        boolean bed = team != null && team.isTargetBlockExists();
        String status;
        if (!bed) {
            int remaining = team == null ? 0 : team.countConnectedPlayers();
            status = "§7" + remaining;
        } else {
            status = alive ? "§a✔" : "§c✘";
        }
        String color = "Red".equals(teamKey) ? "§c" : "§9";
        String line = color + session.teamDisplay(teamKey) + "§f: " + status;
        if (teamKey.equals(session.teamKey(viewer))) {
            line += " §7(你)";
        }
        return line;
    }

    private void applyTabList(Player player, MatchSession session) {
        if (!runtime.settings().tabListEnabled) {
            return;
        }
        String header = "§b你正在 §e§lplay.alexblock.org §b游玩\n";
        String footer;
        if (session != null) {
            PlayerState state = session.playerState(player.getUniqueId());
            footer = "\n§b击杀: §e" + state.kills
                    + " §b最终击杀: §e" + state.finalKills
                    + " §b破坏床数: §e" + state.bedBreaks;
        } else {
            footer = "\n§7等待对局开始...";
        }
        try {
            player.setPlayerListHeaderFooter(header, footer);
        } catch (Throwable ignored) {
        }
    }

    private int nextEventIndex(int elapsed) {
        for (int i = 0; i < EVENT_SECONDS.length; i++) {
            if (elapsed < EVENT_SECONDS[i]) {
                return i;
            }
        }
        return -1;
    }

    private String clock(int totalSeconds) {
        int seconds = Math.max(0, totalSeconds);
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }

    private void applyBoard(Player player, String title, List<String> lines) {
        HudBoard hud = boards.get(player.getUniqueId());
        if (hud == null) {
            hud = new HudBoard();
            boards.put(player.getUniqueId(), hud);
        }
        if (!title.equals(hud.title)) {
            hud.objective.setDisplayName(title);
            hud.title = title;
        }
        int count = Math.min(lines.size(), hud.entries.length);
        for (int i = 0; i < count; i++) {
            String teamName = "bw_l" + i;
            Team team = hud.scoreboard.getTeam(teamName);
            if (team == null) {
                team = hud.scoreboard.registerNewTeam(teamName);
                team.addEntry(hud.entries[i]);
            }
            String line = lines.get(i) == null ? "" : lines.get(i);
            team.setPrefix(line);
            team.setSuffix("");
            hud.objective.getScore(hud.entries[i]).setScore(count - i);
        }
        for (int i = count; i < hud.shown; i++) {
            hud.scoreboard.resetScores(hud.entries[i]);
        }
        hud.shown = count;
        if (player.getScoreboard() != hud.scoreboard) {
            player.setScoreboard(hud.scoreboard);
        }
    }

    private void applyBossBar(Player player, String title, BarColor color, double progress) {
        BossBar bar = bars.get(player.getUniqueId());
        if (bar == null) {
            bar = Bukkit.createBossBar(title, color, BarStyle.SOLID);
            bars.put(player.getUniqueId(), bar);
        }
        bar.setTitle(title);
        bar.setColor(color);
        bar.setProgress(Math.max(0.0, Math.min(1.0, progress)));
        if (!bar.getPlayers().contains(player)) {
            bar.addPlayer(player);
        }
    }
}
