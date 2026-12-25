package org.screamingsandals.bedwars.custom;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Hypixel-style in-match chat: team chat by default, /ac for global chat and
 * /shout for match-wide broadcasts with a 10-second cooldown and level-up sound.
 */
public final class ChatService implements Listener, CommandExecutor {

    private static final long SHOUT_COOLDOWN_MS = 10_000L;

    private final MatchRuntime runtime;
    private final ShopService shopService;
    private final Map<UUID, Long> shoutCooldowns = new ConcurrentHashMap<>();

    public ChatService(MatchRuntime runtime, ShopService shopService) {
        this.runtime = runtime;
        this.shopService = shopService;
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onAsyncChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        String text = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();
        event.setCancelled(true);
        if (text.isEmpty()) {
            return;
        }
        UUID senderId = player.getUniqueId();
        Bukkit.getScheduler().runTask(runtime.main(), () -> {
            Player sender = Bukkit.getPlayer(senderId);
            if (sender == null || !sender.isOnline()) {
                return;
            }
            MatchSession current = runtime.queueManager().activeSessionOf(senderId);
            if (current == null) {
                sendLobbyChat(sender, senderId, text);
                return;
            }
            String currentTeam = current.teamKey(senderId);
            if (currentTeam == null) {
                return;
            }
            String format = Messages.fmt(Messages.TEAM_CHAT,
                    "%level%", levelPrefix(senderId),
                    "%team%", teamTag(current, currentTeam),
                    "%player%", sender.getName(),
                    "%message%", text);
            for (UUID id : current.roster) {
                if (!currentTeam.equals(current.teamKey(id))) {
                    continue;
                }
                Player teammate = Bukkit.getPlayer(id);
                if (teammate != null && teammate.isOnline()) {
                    teammate.sendMessage(format);
                }
            }
        });
    }

    private void sendLobbyChat(Player sender, UUID senderId, String text) {
        String format = Messages.fmt(Messages.LOBBY_CHAT,
                "%level%", levelPrefix(senderId),
                "%player%", sender.getName(),
                "%message%", text);
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (runtime.queueManager().activeSessionOf(online.getUniqueId()) == null) {
                online.sendMessage(format);
            }
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Messages.CHAT_PLAYER_ONLY);
            return true;
        }
        String name = command.getName().toLowerCase(java.util.Locale.ROOT);
        if (!name.equals("ac") && !name.equals("shout")) {
            return false;
        }
        MatchSession session = shopService.sessionOf(player);
        if (session == null || !session.gameStarted) {
            player.sendMessage(Messages.fmt(Messages.CHAT_START_ONLY, "%command%", name));
            return true;
        }
        String message = String.join(" ", args).trim();
        if (message.isEmpty()) {
            player.sendMessage(Messages.fmt(Messages.CHAT_USAGE, "%command%", name));
            return true;
        }
        if (name.equals("ac")) {
            handleAllChat(player, message);
        } else {
            handleShout(player, session, message);
        }
        return true;
    }

    private void handleAllChat(Player player, String message) {
        MatchSession session = shopService.sessionOf(player);
        if (session == null) {
            return;
        }
        String format = Messages.fmt(Messages.ALL_CHAT,
                "%level%", levelPrefix(player.getUniqueId()),
                "%player%", player.getName(),
                "%message%", message);
        for (UUID id : session.roster) {
            Player online = Bukkit.getPlayer(id);
            if (online != null && online.isOnline()) {
                online.sendMessage(format);
            }
        }
    }

    private void handleShout(Player player, MatchSession session, String message) {
        long now = System.currentTimeMillis();
        Long until = shoutCooldowns.get(player.getUniqueId());
        if (until != null && until > now) {
            long remaining = (until - now + 999L) / 1000L;
            player.sendMessage(Messages.fmt(Messages.SHOUT_COOLDOWN,
                    "%s%", String.valueOf(remaining)));
            return;
        }
        shoutCooldowns.put(player.getUniqueId(), now + SHOUT_COOLDOWN_MS);
        String teamKey = session.teamKey(player);
        String format = Messages.fmt(Messages.SHOUT_CHAT,
                "%level%", levelPrefix(player.getUniqueId()),
                "%team%", teamKey == null ? "" : teamTag(session, teamKey),
                "%player%", player.getName(),
                "%message%", message);
        for (UUID id : session.roster) {
            Player member = Bukkit.getPlayer(id);
            if (member == null || !member.isOnline()) {
                continue;
            }
            member.sendMessage(format);
            member.playSound(member.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
        }
    }

    private static String teamTag(MatchSession session, String teamKey) {
        String color = "Red".equals(teamKey) ? "§c" : "§9";
        return color + "[" + session.teamDisplay(teamKey) + "]§r";
    }

    private String levelPrefix(UUID playerId) {
        RatingStore store = runtime.ratingStore();
        if (store == null || playerId == null) {
            return "";
        }
        return store.get(playerId).getBedwarsLevelBadge() + " ";
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        shoutCooldowns.remove(event.getPlayer().getUniqueId());
    }
}
