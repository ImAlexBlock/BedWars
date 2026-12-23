package org.screamingsandals.bedwars.custom;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.scheduler.BukkitTask;
import org.screamingsandals.bedwars.game.Game;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Anti-AFK for running matches: players idle for a minute are warned, then
 * removed from the match after five more seconds without activity.
 */
public class AfkMonitor implements Listener {

    private final MatchRuntime runtime;
    private final Map<UUID, AfkTracker> trackers = new HashMap<>();
    private BukkitTask tickTask;

    public AfkMonitor(MatchRuntime runtime) {
        this.runtime = runtime;
    }

    public void start() {
        tickTask = Bukkit.getScheduler().runTaskTimer(runtime.main(), this::tick, 20L, 10L);
    }

    public void shutdown() {
        if (tickTask != null) {
            tickTask.cancel();
            tickTask = null;
        }
        trackers.clear();
    }

    private void tick() {
        long now = System.currentTimeMillis();
        Set<UUID> active = new HashSet<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            MatchSession session = activeSession(player);
            if (session == null) {
                continue;
            }
            UUID id = player.getUniqueId();
            active.add(id);
            AfkTracker tracker = trackers.computeIfAbsent(id, key -> new AfkTracker(now));
            boolean exempt = !hasOtherAliveTeammate(player, session);
            AfkTracker.Action action = tracker.poll(now, exempt);
            if (action == AfkTracker.Action.WARN) {
                player.sendMessage(Messages.AFK_WARNING);
                playWarningTone(player);
            } else if (action == AfkTracker.Action.KICK) {
                trackers.remove(id);
                kickFromGame(player, session);
            } else if (!exempt && tracker.isWarningActive()) {
                playWarningTone(player);
            }
        }
        trackers.keySet().removeIf(id -> !active.contains(id));
    }

    private static void playWarningTone(Player player) {
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.9f);
    }

    /**
     * Returns true when another online teammate is still part of the game's
     * team roster. Respawn-cooldown players keep their team membership, so
     * they count as alive; eliminated players and leavers do not.
     */
    private boolean hasOtherAliveTeammate(Player player, MatchSession session) {
        String teamKey = session.teamKey(player.getUniqueId());
        List<UUID> team;
        if ("Red".equals(teamKey)) {
            team = session.red;
        } else if ("Blue".equals(teamKey)) {
            team = session.blue;
        } else {
            return false;
        }
        for (UUID id : team) {
            if (id.equals(player.getUniqueId())) {
                continue;
            }
            Player teammate = Bukkit.getPlayer(id);
            if (teammate == null || !teammate.isOnline()) {
                continue;
            }
            if (runtime.gameOf(teammate) != session.game) {
                continue;
            }
            try {
                if (session.game.getTeamOfPlayer(teammate) != null) {
                    return true;
                }
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    private MatchSession activeSession(Player player) {
        try {
            Game game = runtime.gameOf(player);
            if (game == null) {
                return null;
            }
            MatchSession session = runtime.activeSession(game);
            if (session == null || !session.gameStarted
                    || !session.hasPlayer(player.getUniqueId())
                    || ShopService.isMatchEnding(session)) {
                return null;
            }
            return session;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private void kickFromGame(Player player, MatchSession session) {
        player.sendMessage(Messages.AFK_KICKED);
        try {
            if (session.game.getConnectedPlayers().contains(player)) {
                session.game.leaveFromGame(player);
            }
        } catch (RuntimeException ex) {
            runtime.logger().warning("Failed to remove AFK player " + player.getName()
                    + " from arena '" + session.mapName + "': " + ex.getMessage());
        }
    }

    private void markActive(Player player) {
        if (player == null) {
            return;
        }
        AfkTracker tracker = trackers.get(player.getUniqueId());
        if (tracker != null) {
            tracker.activity(System.currentTimeMillis());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null) {
            return;
        }
        if (from.getX() != to.getX() || from.getY() != to.getY() || from.getZ() != to.getZ()) {
            markActive(event.getPlayer());
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        markActive(event.getPlayer());
    }

    @EventHandler
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        markActive(event.getPlayer());
    }

    @EventHandler
    public void onInteractAtEntity(PlayerInteractAtEntityEvent event) {
        markActive(event.getPlayer());
    }

    @EventHandler
    public void onBlockDamage(BlockDamageEvent event) {
        markActive(event.getPlayer());
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        markActive(event.getPlayer());
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        markActive(event.getPlayer());
    }

    @EventHandler
    public void onAttack(EntityDamageByEntityEvent event) {
        markActive(attackerOf(event.getDamager()));
    }

    @EventHandler
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        markActive(attackerOf(event.getEntity()));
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
