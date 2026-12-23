package org.screamingsandals.bedwars.custom;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.screamingsandals.bedwars.api.RunningTeam;
import org.screamingsandals.bedwars.api.Team;
import org.screamingsandals.bedwars.api.TeamColor;
import org.screamingsandals.bedwars.game.Game;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * State of a running match owned by QueueManager and shared with shop,
 * upgrade and lobby listeners.
 */
public class MatchSession {

    public final Game game;
    public final String mapName;
    public final List<UUID> roster;
    public final List<UUID> red;
    public final List<UUID> blue;
    public final boolean soloTest;
    public final Map<UUID, PlayerState> playerStates = new HashMap<>();
    public final Map<String, TeamState> teamStates = new HashMap<>();
    public boolean winAwarded;
    public boolean aborting;
    public long startedAtMillis;
    public boolean gameStarted;
    public int nextTimelineEvent;
    private final Location[] teamCenters = new Location[2];
    private final Location[] teamSpawns = new Location[2];

    public MatchSession(Game game, String mapName, List<UUID> roster, List<UUID> red, List<UUID> blue,
                        boolean soloTest) {
        this.game = game;
        this.mapName = mapName;
        this.roster = new ArrayList<>(roster);
        this.red = new ArrayList<>(red);
        this.blue = new ArrayList<>(blue);
        this.soloTest = soloTest;
        for (UUID id : this.roster) {
            playerStates.put(id, new PlayerState());
        }
        teamStates.put("Red", new TeamState("Red"));
        teamStates.put("Blue", new TeamState("Blue"));
    }

    public PlayerState playerState(UUID id) {
        return playerStates.computeIfAbsent(id, key -> new PlayerState());
    }

    public TeamState teamState(String teamKey) {
        if (teamKey == null) {
            return null;
        }
        return teamStates.computeIfAbsent(teamKey, TeamState::new);
    }

    public String teamKey(Player player) {
        return player == null ? null : teamKey(player.getUniqueId());
    }

    public String teamKey(UUID id) {
        if (id == null) {
            return null;
        }
        if (red.contains(id)) {
            return "Red";
        }
        if (blue.contains(id)) {
            return "Blue";
        }
        return null;
    }

    public String teamDisplay(String teamKey) {
        if ("Red".equalsIgnoreCase(teamKey)) {
            return "红队";
        }
        if ("Blue".equalsIgnoreCase(teamKey)) {
            return "蓝队";
        }
        return teamKey == null ? "" : teamKey;
    }

    public boolean isEnemy(Player a, Player b) {
        if (a == null || b == null) {
            return false;
        }
        String ka = teamKey(a);
        String kb = teamKey(b);
        return ka != null && kb != null && !ka.equals(kb);
    }

    public boolean isBigMode() {
        return Math.min(red.size(), blue.size()) >= 3;
    }

    /**
     * Resolves who should be credited for killing {@code victim}: the last
     * enemy attacker within the combat-tag window, falling back to Bukkit's
     * native killer when no tracked attack is valid.
     */
    public Player recentKiller(Player victim) {
        if (victim == null) {
            return null;
        }
        UUID victimId = victim.getUniqueId();
        UUID tracked = playerState(victimId).recentAttacker(System.currentTimeMillis());
        if (tracked != null) {
            Player attacker = Bukkit.getPlayer(tracked);
            if (attacker != null && attacker.isOnline()
                    && !attacker.getUniqueId().equals(victimId)
                    && hasPlayer(attacker.getUniqueId())
                    && isEnemy(attacker, victim)) {
                return attacker;
            }
        }
        Player fallback = victim.getKiller();
        if (fallback != null
                && !fallback.getUniqueId().equals(victimId)
                && hasPlayer(fallback.getUniqueId())
                && isEnemy(fallback, victim)) {
            return fallback;
        }
        return null;
    }

    public void markGameStarted() {
        this.startedAtMillis = System.currentTimeMillis();
        this.gameStarted = true;
    }

    public int elapsedSeconds() {
        if (!gameStarted) {
            return 0;
        }
        return (int) Math.max(0L, (System.currentTimeMillis() - startedAtMillis) / 1000L);
    }

    /**
     * Team bed location (Red/Blue), resolved once from the arena definition.
     */
    public Location teamCenter(String teamKey) {
        int index = "Red".equalsIgnoreCase(teamKey) ? 0 : "Blue".equalsIgnoreCase(teamKey) ? 1 : -1;
        if (index < 0) {
            return null;
        }
        if (teamCenters[index] == null) {
            Team team = findTeam(game, teamKey);
            if (team != null) {
                Location target = team.getTargetBlock();
                if (target != null) {
                    teamCenters[index] = target.clone();
                } else {
                    teamCenters[index] = team.getTeamSpawn() == null ? null : team.getTeamSpawn().clone();
                }
            }
        }
        return teamCenters[index] == null ? null : teamCenters[index].clone();
    }

    public Location teamSpawn(String teamKey) {
        int index = "Red".equalsIgnoreCase(teamKey) ? 0 : "Blue".equalsIgnoreCase(teamKey) ? 1 : -1;
        if (index < 0) {
            return null;
        }
        if (teamSpawns[index] == null) {
            Team team = findTeam(game, teamKey);
            Location spawn = team == null ? null : team.getTeamSpawn();
            if (spawn != null) {
                teamSpawns[index] = spawn.clone();
            }
        }
        return teamSpawns[index] == null ? null : teamSpawns[index].clone();
    }

    public boolean hasPlayer(UUID id) {
        return roster.contains(id);
    }

    public RunningTeam runningTeam(String teamKey) {
        List<RunningTeam> teams = game.getRunningTeams();
        if (teams != null) {
            for (RunningTeam running : teams) {
                if (running != null && teamKey != null && teamKey.equals(teamKeyOf(running))) {
                    return running;
                }
            }
        }
        Team team = findTeam(game, teamKey);
        return team instanceof RunningTeam running ? running : null;
    }

    /**
     * Resolves the arena team by internal key ("Red"/"Blue"), Chinese display
     * name or team color. ScreamingBedWars stores actualName in Team.getName()
     * while spawners and stores reference that actualName, so lookups by color
     * must not rely on getTeamFromName alone.
     */
    public static Team findTeam(Game game, String teamKey) {
        if (game == null || teamKey == null) {
            return null;
        }
        String key = teamKeyFromName(teamKey);
        if (key == null) {
            key = teamKey;
        }
        Team direct = game.getTeamFromName(key);
        if (direct != null) {
            return direct;
        }
        TeamColor wanted = teamColor(key);
        List<Team> teams = game.getAvailableTeams();
        if (teams != null) {
            if (wanted != null) {
                for (Team team : teams) {
                    if (team != null && team.getColor() == wanted) {
                        return team;
                    }
                }
            }
            for (Team team : teams) {
                if (team == null) {
                    continue;
                }
                String name = team.getName();
                if (name == null) {
                    continue;
                }
                if (name.equalsIgnoreCase(key) || key.equals(teamKeyFromName(name))) {
                    return team;
                }
            }
        }
        return null;
    }

    public static TeamColor teamColor(String teamKey) {
        String key = teamKeyFromName(teamKey);
        if ("Red".equals(key)) {
            return TeamColor.RED;
        }
        if ("Blue".equals(key)) {
            return TeamColor.BLUE;
        }
        return null;
    }

    public static String teamKeyFromName(String name) {
        if (name == null) {
            return null;
        }
        String trimmed = name.trim();
        if (trimmed.equalsIgnoreCase("Red") || trimmed.equals("红队") || trimmed.equals("红")) {
            return "Red";
        }
        if (trimmed.equalsIgnoreCase("Blue") || trimmed.equals("蓝队") || trimmed.equals("蓝")) {
            return "Blue";
        }
        return null;
    }

    public static String teamKeyOf(Team team) {
        if (team == null) {
            return null;
        }
        try {
            TeamColor color = team.getColor();
            if (color == TeamColor.RED) {
                return "Red";
            }
            if (color == TeamColor.BLUE) {
                return "Blue";
            }
        } catch (Throwable ignored) {
        }
        return teamKeyFromName(team.getName());
    }
}
