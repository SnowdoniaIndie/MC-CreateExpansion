package com.snowdonia.create_expansion.client;

import com.snowdonia.create_expansion.block.Mod_Blocks;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Client-only assignment of block render layers, done in code rather than via the model's
 * {@code "render_type"} field - because Blockbench drops that field whenever it re-saves a model,
 * which kept breaking the Solar Panel's transparent top. Setting it here survives every re-save.
 */
public class Mod_RenderTypes {

    public static void register(IEventBus eventBus) {
        eventBus.addListener(Mod_RenderTypes::onClientSetup);
    }

    private static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ItemBlockRenderTypes.setRenderLayer(Mod_Blocks.SOLAR_PANEL.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(Mod_Blocks.FURNACE_GENERATOR.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(Mod_Blocks.DIESEL_GENERATOR.get(), RenderType.cutout());
        });
    }
}
