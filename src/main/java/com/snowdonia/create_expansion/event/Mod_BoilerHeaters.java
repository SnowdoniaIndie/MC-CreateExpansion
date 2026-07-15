package com.snowdonia.create_expansion.event;

import com.simibubi.create.api.boiler.BoilerHeater;
import com.snowdonia.create_expansion.block.Mod_Blocks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * Makes the Heat Burners count as boiler heat sources for Create's Steam Engine / Whistle.
 *
 * <p>A boiler finds its heat through {@link BoilerHeater#REGISTRY} (see {@code BoilerHeater.findHeat}),
 * not by reading the {@code blaze} heat-level property - so carrying that property is enough for a Basin
 * above, but a boiler ignores any block that isn't registered here. Create only registers its own Blaze
 * Burner and the {@code create:passive_boiler_heaters} tag, so our burners produced no steam until now.
 *
 * <p>Both tiers reuse Create's own {@link BoilerHeater#BLAZE_BURNER} handler, which reads the same
 * {@code blaze} heat level our burners drive: kindled gives active boiler heat, seething gives the
 * superheated level.
 */
public class Mod_BoilerHeaters {

    public static void register(IEventBus eventBus) {
        eventBus.addListener(Mod_BoilerHeaters::registerBoilerHeaters);
    }

    private static void registerBoilerHeaters(FMLCommonSetupEvent event) {
        // Mirror Create, which populates BoilerHeater.REGISTRY from within its own common-setup enqueueWork.
        event.enqueueWork(() -> {
            BoilerHeater.REGISTRY.register(Mod_Blocks.HEAT_BURNER.get(), BoilerHeater.BLAZE_BURNER);
            BoilerHeater.REGISTRY.register(Mod_Blocks.SUPERHEATED_HEAT_BURNER.get(), BoilerHeater.BLAZE_BURNER);
        });
    }
}
