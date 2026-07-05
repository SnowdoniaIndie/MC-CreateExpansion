package com.snowdonia.create_expansion.block.entity.custom;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.utility.CreateLang;
import com.snowdonia.create_expansion.block.entity.Mod_BlockEntities;
import com.snowdonia.create_expansion.heat.HeatNetworkManager;
import com.snowdonia.create_expansion.heat.HeatSource;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * A very basic heat source: passively contributes {@link #GENERATION_PER_TICK} HU/tick to its
 * network's production. No fuel, no storage, no conditions - it just always produces.
 */
public class SolarPanelBlockEntity extends BlockEntity implements HeatSource, IHaveGoggleInformation {

    /** HU produced each tick. */
    private static final int GENERATION_PER_TICK = 1;

    public SolarPanelBlockEntity(BlockPos pos, BlockState blockState) {
        super(Mod_BlockEntities.SOLAR_PANEL_BE.get(), pos, blockState);
    }

    @Override
    public int productionRate() {
        return GENERATION_PER_TICK;
    }

    // Join / leave the heat network as the block entity loads and is removed.
    @Override
    public void onLoad() {
        super.onLoad();
        markNetworkDirty();
    }

    @Override
    public void setRemoved() {
        markNetworkDirty();
        super.setRemoved();
    }

    private void markNetworkDirty() {
        HeatNetworkManager manager = HeatNetworkManager.get(level);
        if (manager != null) {
            manager.markDirty(worldPosition);
        }
    }

    // ----- Goggle overlay -----

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        CreateLang.text("Solar Panel")
                .style(ChatFormatting.WHITE)
                .forGoggles(tooltip);
        CreateLang.text("Produces " + GENERATION_PER_TICK + " HU/tick")
                .style(ChatFormatting.GOLD)
                .forGoggles(tooltip, 1);
        return true;
    }
}
