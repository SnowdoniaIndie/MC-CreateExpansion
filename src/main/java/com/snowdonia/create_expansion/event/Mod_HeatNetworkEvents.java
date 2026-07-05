package com.snowdonia.create_expansion.event;

import com.snowdonia.create_expansion.heat.HeatNetworkManager;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Game-bus glue for the heat network: gives each server level a {@link HeatNetworkManager} for its
 * lifetime and ticks it. Registered on {@code NeoForge.EVENT_BUS} from the mod constructor.
 *
 * <p>Ticking happens on {@link LevelTickEvent.Pre} - before block entities tick - so an empty
 * burner is refilled the same tick, before it would drain and relight, avoiding a visible flicker.
 */
public class Mod_HeatNetworkEvents {

    @SubscribeEvent
    public static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level) {
            HeatNetworkManager.onLevelLoad(level);
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            HeatNetworkManager.onLevelUnload(level);
        }
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Pre event) {
        if (event.getLevel() instanceof ServerLevel level) {
            HeatNetworkManager manager = HeatNetworkManager.get(level);
            if (manager != null) {
                manager.tick();
            }
        }
    }
}
