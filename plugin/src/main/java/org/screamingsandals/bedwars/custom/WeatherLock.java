package org.screamingsandals.bedwars.custom;

import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.weather.ThunderChangeEvent;
import org.bukkit.event.weather.WeatherChangeEvent;
import org.bukkit.event.world.WorldLoadEvent;

/**
 * Keeps every loaded world in clear weather and blocks natural or command
 * driven weather changes.
 */
public class WeatherLock implements Listener {

    private final MatchRuntime runtime;

    public WeatherLock(MatchRuntime runtime) {
        this.runtime = runtime;
    }

    public void applyAll() {
        for (World world : Bukkit.getWorlds()) {
            apply(world);
        }
    }

    private void apply(World world) {
        if (world == null) {
            return;
        }
        try {
            world.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
            if (world.hasStorm()) {
                world.setStorm(false);
            }
            if (world.isThundering()) {
                world.setThundering(false);
            }
            world.setClearWeatherDuration(Integer.MAX_VALUE);
        } catch (Throwable throwable) {
            runtime.logger().warning("Could not lock clear weather in world '"
                    + world.getName() + "': " + throwable);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onWorldLoad(WorldLoadEvent event) {
        apply(event.getWorld());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onWeatherChange(WeatherChangeEvent event) {
        if (event.toWeatherState()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onThunderChange(ThunderChangeEvent event) {
        if (event.toThunderState()) {
            event.setCancelled(true);
        }
    }
}
