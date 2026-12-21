package org.screamingsandals.bedwars.game;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.screamingsandals.bedwars.api.RunningTeam;
import org.screamingsandals.bedwars.api.game.GameStore;
import org.screamingsandals.bedwars.api.game.ItemSpawner;

/**
 * Internal seams between the upstream game lifecycle and the custom match
 * runtime. Implemented by {@code org.screamingsandals.bedwars.custom.MatchRuntime}.
 */
public interface MatchHooks {
    boolean denyExternalJoin(Game game, Player player);

    boolean denyTeamSelection(Game game, Player player);

    void onGameStarted(Game game);

    void onGameEnding(Game game, @Nullable RunningTeam winner);

    void onPlayerKilled(Game game, Player victim, @Nullable Player killer, boolean finalKill);

    void onTargetBlockDestroyed(Game game, @Nullable Player broker, Team team);

    void onPlayerLeave(Game game, Player player);

    void onPlayerLastLeave(Game game, @Nullable Player player);

    void onPlayerRespawned(Game game, Player player);

    @Nullable String formatDeathMessage(Game game, Player victim, @Nullable Player killer, String fallback);

    void onPostRebuild(Game game);

    boolean handleStoreOpen(Game game, Player player, GameStore store, @Nullable Entity npc);

    @Nullable ItemStack transformResource(Game game, ItemSpawner spawner, ItemStack stack);

    void onResourceItemSpawned(Game game, Item item);
}
