package org.screamingsandals.bedwars.game;

import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.screamingsandals.bedwars.api.RunningTeam;
import org.screamingsandals.bedwars.api.game.ItemSpawner;

/**
 * Internal seams between the upstream game lifecycle and the custom match
 * runtime. Implemented by {@code org.screamingsandals.bedwars.custom.MatchRuntime}.
 */
public interface MatchHooks {
    boolean denyExternalJoin(Game game, Player player);

    boolean denyTeamSelection(Game game, Player player);

    /** True while an admin-started solo test match must not auto-end on a single team. */
    boolean isSoloTest(Game game);

    /** True when this arena is running a custom match whose deaths use the fake-death flow. */
    boolean useFakeDeath(Game game);

    void onGameStarted(Game game);

    void onGameEnding(Game game, @Nullable RunningTeam winner);

    void onPlayerKilled(Game game, Player victim, @Nullable Player killer, boolean finalKill);

    void onTargetBlockDestroyed(Game game, @Nullable Player broker, Team team);

    void onPlayerLeave(Game game, Player player);

    void onPlayerLastLeave(Game game, @Nullable Player player);

    void onPlayerRespawned(Game game, Player player);

    void onPostRebuild(Game game);

    @Nullable ItemStack transformResource(Game game, ItemSpawner spawner, ItemStack stack);

    void onResourceItemSpawned(Game game, Item item);
}
