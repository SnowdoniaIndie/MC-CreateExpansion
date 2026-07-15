package com.snowdonia.create_expansion.block.entity.custom;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.utility.CreateLang;
import com.snowdonia.create_expansion.block.custom.SolarPanelBlock;
import com.snowdonia.create_expansion.block.entity.Mod_BlockEntities;
import com.snowdonia.create_expansion.heat.HeatIcons;
import com.snowdonia.create_expansion.heat.HeatNetworkManager;
import com.snowdonia.create_expansion.heat.HeatPowerDisplay;
import com.snowdonia.create_expansion.heat.HeatSource;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * A very basic heat source: passively contributes {@link #GENERATION_PER_TICK} HU/tick to its
 * network's production, but only while it's in direct sunlight (daytime, clear sky above).
 */
public class SolarPanelBlockEntity extends BlockEntity implements HeatSource, HeatPowerDisplay, IHaveGoggleInformation {

    /** HU produced each tick while sunlit. */
    private static final int GENERATION_PER_TICK = 1;
    /** End of the daylight window in a 24000-tick day (dusk); before this the sun is up. */
    private static final long DAY_END = 12000L;

    public SolarPanelBlockEntity(BlockPos pos, BlockState blockState) {
        super(Mod_BlockEntities.SOLAR_PANEL_BE.get(), pos, blockState);
    }

    @Override
    public int productionRate() {
        return isSunlit() ? GENERATION_PER_TICK : 0;
    }

    /** True when the panel is in daylight: a dimension with sky, clear sky above, and daytime. */
    private boolean isSunlit() {
        Level lvl = getLevel();
        return lvl != null
                && lvl.dimensionType().hasSkyLight()
                && lvl.canSeeSky(worldPosition.above())
                && lvl.getDayTime() % 24000L < DAY_END;
    }

    // The network calls this each tick with its run/no-run verdict. POWERED is kept for the goggle
    // "not enough heat" readout; the panel's texture is driven by LIT (sunlit) alone - active while
    // generating, inactive otherwise. Day/night transitions are picked up here too, since it ticks each tick.
    @Override
    public void setNetworkPowered(boolean powered) {
        BlockState state = getBlockState();
        if (!state.hasProperty(SolarPanelBlock.POWERED) || !state.hasProperty(SolarPanelBlock.LIT)) {
            return;
        }
        boolean lit = isSunlit();
        if (state.getValue(SolarPanelBlock.POWERED) != powered || state.getValue(SolarPanelBlock.LIT) != lit) {
            level.setBlock(worldPosition,
                    state.setValue(SolarPanelBlock.POWERED, powered).setValue(SolarPanelBlock.LIT, lit),
                    Block.UPDATE_ALL);
        }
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

        boolean powered = getBlockState().hasProperty(SolarPanelBlock.POWERED)
                && getBlockState().getValue(SolarPanelBlock.POWERED);

        // First line only appears when disabled (the network can't cover its demand).
        if (!powered) {
            CreateLang.text("Not enough heat")
                    .style(ChatFormatting.RED)
                    .forGoggles(tooltip, 1);
        }

        // Second line is the panel's own production status.
        if (isSunlit()) {
            CreateLang.text("Producing " + GENERATION_PER_TICK + " ")
                    .style(ChatFormatting.GREEN)
                    .add(HeatIcons.flame())
                    .forGoggles(tooltip, 1);
        } else {
            CreateLang.text("Inactive")
                    .style(ChatFormatting.GRAY)
                    .forGoggles(tooltip, 1);
        }
        return true;
    }
}
