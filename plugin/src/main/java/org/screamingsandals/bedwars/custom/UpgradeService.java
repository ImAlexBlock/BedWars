package org.screamingsandals.bedwars.custom;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.screamingsandals.bedwars.api.game.ItemSpawner;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Team upgrades, traps, forge multipliers and per-second team effects.
 */
public class UpgradeService {

    private static final String[] TEAM_KEYS = {"Red", "Blue"};

    private final MatchRuntime runtime;
    private final ShopService shopService;

    public UpgradeService(MatchRuntime runtime, ShopService shopService) {
        this.runtime = runtime;
        this.shopService = shopService;
    }

    public MatchSession sessionOf(Player player) {
        return shopService.sessionOf(player);
    }

    // ------------------------------------------------------------------
    // Purchases
    // ------------------------------------------------------------------

    public boolean purchaseUpgrade(Player player, UpgradeCatalog.Upgrade upgrade) {
        MatchSession session = shopService.sessionOf(player);
        if (session == null) {
            player.sendMessage(Messages.UPGRADE_NOT_IN_MATCH);
            return false;
        }
        if (ShopService.isMatchEnding(session)) {
            player.sendMessage(Messages.SHOP_CLOSED);
            return false;
        }
        String teamKey = session.teamKey(player);
        if (teamKey == null) {
            player.sendMessage(Messages.SHOP_NOT_IN_TEAM);
            return false;
        }
        TeamState team = session.teamState(teamKey);
        int current = currentLevel(team, upgrade);
        int max = upgrade.maxLevel();
        if (current >= max) {
            player.sendMessage(Messages.UPGRADE_MAXED);
            return false;
        }
        int next = current + 1;
        int cost = upgrade.cost(next, session.isBigMode());
        if (ShopService.countMaterial(player, Material.DIAMOND) < cost) {
            player.sendMessage(Messages.fmt(Messages.UPGRADE_INSUFFICIENT, "%n%", String.valueOf(cost)));
            return false;
        }
        ShopService.takeCurrency(player, ShopCatalog.Currency.DIAMOND, cost);
        setLevel(team, upgrade, next);
        String purchaseName = upgrade.purchaseName(next);
        broadcastTeam(session, teamKey, Messages.fmt(
                Messages.UPGRADE_BOUGHT,
                "%player%", player.getName(),
                "%name%", purchaseName));
        applyTeamUpgrades(session, teamKey, team);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f);
        return true;
    }

    public boolean purchaseTrap(Player player, UpgradeCatalog.Trap trap) {
        MatchSession session = shopService.sessionOf(player);
        if (session == null) {
            player.sendMessage(Messages.UPGRADE_NOT_IN_MATCH);
            return false;
        }
        if (ShopService.isMatchEnding(session)) {
            player.sendMessage(Messages.SHOP_CLOSED);
            return false;
        }
        String teamKey = session.teamKey(player);
        if (teamKey == null) {
            player.sendMessage(Messages.SHOP_NOT_IN_TEAM);
            return false;
        }
        TeamState team = session.teamState(teamKey);
        if (team.traps.size() >= UpgradeCatalog.MAX_TRAPS) {
            player.sendMessage(Messages.TRAP_QUEUE_FULL);
            return false;
        }
        int cost = UpgradeCatalog.trapCost(team.traps.size());
        if (ShopService.countMaterial(player, Material.DIAMOND) < cost) {
            player.sendMessage(Messages.fmt(Messages.UPGRADE_INSUFFICIENT, "%n%", String.valueOf(cost)));
            return false;
        }
        ShopService.takeCurrency(player, ShopCatalog.Currency.DIAMOND, cost);
        team.traps.addLast(trap.id);
        broadcastTeam(session, teamKey, Messages.fmt(
                Messages.TRAP_BOUGHT,
                "%player%", player.getName(),
                "%name%", trap.displayName));
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f);
        return true;
    }

    private int currentLevel(TeamState team, UpgradeCatalog.Upgrade upgrade) {
        return switch (upgrade) {
            case SHARPNESS -> team.sharpness;
            case PROTECTION -> team.protection;
            case HASTE -> team.haste;
            case FORGE -> team.forge;
            case HEAL_POOL -> team.healPool;
            case DRAGON_BUFF -> team.dragonBuff;
        };
    }

    private void setLevel(TeamState team, UpgradeCatalog.Upgrade upgrade, int level) {
        switch (upgrade) {
            case SHARPNESS -> team.sharpness = level;
            case PROTECTION -> team.protection = level;
            case HASTE -> team.haste = level;
            case FORGE -> team.forge = level;
            case HEAL_POOL -> team.healPool = level;
            case DRAGON_BUFF -> team.dragonBuff = level;
        }
    }

    private void applyTeamUpgrades(MatchSession session, String teamKey, TeamState team) {
        Location center = session.teamCenter(teamKey);
        for (UUID id : session.roster) {
            Player member = Bukkit.getPlayer(id);
            if (member == null || !member.isOnline() || !teamKey.equals(session.teamKey(member))) {
                continue;
            }
            shopService.applyTeamGear(member, session);
            if (team.haste > 0) {
                applyEffect(member, PotionEffectType.HASTE, 40, team.haste - 1);
            }
            if (team.healPool > 0 && center != null && inBase(member, center)) {
                applyEffect(member, PotionEffectType.REGENERATION, 40, 0);
            }
        }
    }

    private void broadcastTeam(MatchSession session, String teamKey, String message) {
        for (UUID id : session.roster) {
            Player member = Bukkit.getPlayer(id);
            if (member != null && member.isOnline() && teamKey.equals(session.teamKey(member))) {
                member.sendMessage(message);
            }
        }
    }

    private void applyEffect(Player player, PotionEffectType type, int durationTicks, int amplifier) {
        player.addPotionEffect(new PotionEffect(type, durationTicks, amplifier, true, false, true));
    }

    public void applyGeneratorSpeed(MatchSession session, Material material, int tier) {
        if (session == null || material == null) {
            return;
        }
        for (org.screamingsandals.bedwars.api.game.ItemSpawner spawner : session.game.getItemSpawners()) {
            if (spawner == null || spawner.getItemSpawnerType() == null
                    || spawner.getItemSpawnerType().getMaterial() != material) {
                continue;
            }
            int base = Math.max(1, spawner.getItemSpawnerType().getInterval());
            int cycle = BedwarsTimeline.adjustedGeneratorInterval(base, material == Material.DIAMOND, tier);
            if (spawner instanceof org.screamingsandals.bedwars.game.ItemSpawner concrete) {
                concrete.currentCycle = cycle;
            }
        }
    }

    // ------------------------------------------------------------------
    // Per-second tick: haste, heal pool, traps, emerald forge
    // ------------------------------------------------------------------

    public void tick() {
        long now = System.currentTimeMillis();
        for (MatchSession session : runtime.activeSessions()) {
            tickSession(session, now);
        }
    }

    private void tickSession(MatchSession session, long now) {
        for (String teamKey : TEAM_KEYS) {
            TeamState team = session.teamState(teamKey);
            if (team == null) {
                continue;
            }
            Location center = session.teamCenter(teamKey);
            List<Player> teamPlayers = new ArrayList<>();
            List<Player> enemies = new ArrayList<>();
            for (UUID id : session.roster) {
                Player player = Bukkit.getPlayer(id);
                if (player == null || !player.isOnline() || player.isDead()
                        || runtime.gameOf(player) != session.game
                        || session.game.isSpectator(player)
                        || session.game.getTeamOfPlayer(player) == null) {
                    continue;
                }
                String playerTeam = session.teamKey(player);
                if (playerTeam == null) {
                    continue;
                }
                if (teamKey.equals(playerTeam)) {
                    teamPlayers.add(player);
                } else {
                    enemies.add(player);
                }
            }

            for (Player member : teamPlayers) {
                if (team.haste > 0) {
                    applyEffect(member, PotionEffectType.HASTE, 40, team.haste - 1);
                }
                if (team.healPool > 0 && center != null && inBase(member, center)) {
                    applyEffect(member, PotionEffectType.REGENERATION, 40, 0);
                }
            }

            if (center != null) {
                Set<UUID> currentIntruders = new HashSet<>();
                for (Player enemy : enemies) {
                    if (!inBase(enemy, center)) {
                        continue;
                    }
                    currentIntruders.add(enemy.getUniqueId());
                    if (!team.intruders.contains(enemy.getUniqueId())) {
                        tryTriggerTrap(session, team, teamKey, enemy, center, now);
                    }
                }
                team.intruders.retainAll(currentIntruders);
                team.intruders.addAll(currentIntruders);
            }

            if (team.forge >= 3) {
                team.emeraldTimer += 20;
                int interval = session.isBigMode() ? 35 * 20 : 52 * 20;
                if (team.emeraldTimer >= interval) {
                    Location dropLocation = forgeDropLocation(session, teamKey);
                    if (dropLocation != null && countNearbyEmeralds(dropLocation) < 4) {
                        World world = dropLocation.getWorld();
                        if (world != null) {
                            world.dropItem(dropLocation, new ItemStack(Material.EMERALD));
                        }
                        team.emeraldTimer = 0;
                    } else {
                        team.emeraldTimer = interval;
                    }
                }
            } else {
                team.emeraldTimer = 0;
            }
        }
    }

    private boolean inBase(Player player, Location center) {
        if (player.getWorld() == null || center.getWorld() == null
                || !player.getWorld().equals(center.getWorld())) {
            return false;
        }
        Location location = player.getLocation();
        double dx = location.getX() - center.getX();
        double dz = location.getZ() - center.getZ();
        double dy = Math.abs(location.getY() - center.getY());
        return dx * dx + dz * dz <= 12.0 * 12.0 && dy <= 10.0;
    }

    private void tryTriggerTrap(MatchSession session, TeamState team, String teamKey,
                                Player intruder, Location center, long now) {
        if (team.traps.isEmpty()) {
            return;
        }
        if (now - team.lastTrapTick < 5000L) {
            return;
        }
        PlayerState intruderState = session.playerState(intruder.getUniqueId());
        if (intruderState.isTrapImmune(now)) {
            return;
        }
        String trapId = team.traps.peekFirst();
        UpgradeCatalog.Trap trap = UpgradeCatalog.trapById(trapId);
        if (trap == null) {
            team.traps.pollFirst();
            return;
        }
        team.traps.pollFirst();
        team.lastTrapTick = now;

        String message;
        switch (trap) {
            case TRAP -> {
                intruder.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 8 * 20, 0));
                intruder.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 8 * 20, 0));
                message = Messages.fmt(Messages.TRAP_TRIGGERED_TRAP, "%player%", intruder.getName());
            }
            case COUNTER -> {
                for (UUID id : session.roster) {
                    Player member = Bukkit.getPlayer(id);
                    if (member == null || !member.isOnline() || !teamKey.equals(session.teamKey(member))) {
                        continue;
                    }
                    if (inBase(member, center)) {
                        applyEffect(member, PotionEffectType.SPEED, 15 * 20, 0);
                        applyEffect(member, PotionEffectType.JUMP_BOOST, 15 * 20, 1);
                    }
                }
                message = Messages.TRAP_TRIGGERED_COUNTER;
            }
            case ALARM -> {
                intruder.removePotionEffect(PotionEffectType.INVISIBILITY);
                if (intruderState.invisibilityArmorHidden) {
                    intruderState.invisibilityArmorHidden = false;
                    shopService.applyArmor(intruder, session);
                }
                message = Messages.fmt(
                        Messages.TRAP_TRIGGERED_ALARM,
                        "%player%", intruder.getName(),
                        "%team%", session.teamDisplay(session.teamKey(intruder)));
            }
            case FATIGUE -> {
                intruder.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE, 10 * 20, 0));
                message = Messages.fmt(Messages.TRAP_TRIGGERED_FATIGUE, "%player%", intruder.getName());
            }
            default -> message = Messages.TRAP_TITLE;
        }

        for (UUID id : session.roster) {
            Player member = Bukkit.getPlayer(id);
            if (member == null || !member.isOnline() || !teamKey.equals(session.teamKey(member))) {
                continue;
            }
            member.sendMessage(message);
            member.sendTitle(Messages.TRAP_TITLE, "", 10, 40, 10);
        }
    }

    private Location forgeDropLocation(MatchSession session, String teamKey) {
        for (ItemSpawner spawner : session.game.getItemSpawners()) {
            if (spawner == null || spawner.getLocation() == null || spawner.getTeam() == null) {
                continue;
            }
            if (teamKey.equals(MatchSession.teamKeyOf(spawner.getTeam()))) {
                return spawner.getLocation().clone();
            }
        }
        return null;
    }

    private int countNearbyEmeralds(Location location) {
        World world = location.getWorld();
        if (world == null) {
            return 0;
        }
        int count = 0;
        for (org.bukkit.entity.Entity entity : world.getNearbyEntities(location, 4.0, 4.0, 4.0)) {
            if (entity instanceof org.bukkit.entity.Item item
                    && item.getItemStack().getType() == Material.EMERALD) {
                count++;
            }
        }
        return count;
    }

    // ------------------------------------------------------------------
    // Forge resource multiplier
    // ------------------------------------------------------------------

    public ItemStack applyForge(MatchSession session, ItemSpawner spawner, ItemStack resource) {
        if (session == null || resource == null) {
            return resource;
        }
        Material type = resource.getType();
        if (type != Material.IRON_INGOT && type != Material.GOLD_INGOT) {
            return resource;
        }
        if (resource.getAmount() <= 0) {
            return null;
        }
        if (spawner == null || spawner.getTeam() == null) {
            return resource;
        }
        String teamKey = MatchSession.teamKeyOf(spawner.getTeam());
        if (teamKey == null) {
            return resource;
        }
        TeamState team = session.teamState(teamKey);
        if (team.forge <= 0) {
            return resource;
        }
        int numerator = switch (team.forge) {
            case 1 -> 3;
            case 2 -> 4;
            case 3 -> 4;
            default -> 6;
        };
        String key = type.name();
        int remainder = team.forgeRemainder.getOrDefault(key, 0);
        int total = remainder + resource.getAmount() * numerator;
        int amount = total / 2;
        team.forgeRemainder.put(key, total % 2);
        if (amount <= 0) {
            return null;
        }
        ItemStack updated = resource.clone();
        updated.setAmount(amount);
        return updated;
    }
}
