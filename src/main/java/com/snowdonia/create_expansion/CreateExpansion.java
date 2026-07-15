package com.snowdonia.create_expansion;

import com.snowdonia.create_expansion.block.Mod_Blocks;
import com.snowdonia.create_expansion.block.entity.Mod_BlockEntities;
import com.snowdonia.create_expansion.client.Mod_BlockEntityRenderers;
import com.snowdonia.create_expansion.client.Mod_RenderTypes;
import com.snowdonia.create_expansion.client.pipe.Mod_PipeModels;
import com.snowdonia.create_expansion.config.Mod_Config;
import com.snowdonia.create_expansion.event.Mod_BoilerHeaters;
import com.snowdonia.create_expansion.event.Mod_Capabilities;
import com.snowdonia.create_expansion.event.Mod_HeatNetworkEvents;
import com.snowdonia.create_expansion.event.Mod_StressValues;
import com.snowdonia.create_expansion.fuel.DieselFuels;
import com.snowdonia.create_expansion.item.Mod_Items;
import com.snowdonia.create_expansion.screen.Mod_MenuScreens;
import com.snowdonia.create_expansion.screen.Mod_Menus;
import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;

@Mod(CreateExpansion.MOD_ID)
public class CreateExpansion
{
    public static final String MOD_ID = "create_expansion";
    public static final Logger LOGGER = LogUtils.getLogger();

    public CreateExpansion(IEventBus eventBus, ModContainer modContainer)
    {
        Mod_CreativeTabs.register(eventBus);
        Mod_Blocks.register(eventBus);
        Mod_BlockEntities.register(eventBus);
        Mod_Items.register(eventBus);
        Mod_Capabilities.register(eventBus);
        Mod_Menus.register(eventBus);
        Mod_StressValues.register(eventBus);
        Mod_BoilerHeaters.register(eventBus);
        DieselFuels.register(eventBus);

        // Heat network lifecycle + ticking listen on the game bus, not the mod bus.
        NeoForge.EVENT_BUS.register(Mod_HeatNetworkEvents.class);

        // Server config: processing speeds and kinetic tuning.
        modContainer.registerConfig(ModConfig.Type.SERVER, Mod_Config.SPEC);

        // Client-only classes (screens, block entity renderers) are only registered on the client.
        if (FMLEnvironment.dist == Dist.CLIENT) {
            Mod_MenuScreens.register(eventBus);
            Mod_BlockEntityRenderers.register(eventBus);
            Mod_PipeModels.register(eventBus);
            Mod_RenderTypes.register(eventBus);
        }
    }
}
