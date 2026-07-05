package com.snowdonia.create_expansion.block.entity.custom;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.simibubi.create.foundation.utility.CreateLang;
import com.snowdonia.create_expansion.block.custom.HeatBurner;
import com.snowdonia.create_expansion.block.entity.Mod_BlockEntities;
import com.snowdonia.create_expansion.heat.HeatConsumer;
import com.snowdonia.create_expansion.heat.HeatNetworkManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * The consumer end of the heating network. It draws a fixed {@link #consumptionRate()} HU/tick and is
 * simply powered or not: the network compares total production against total consumption and calls
 * {@link #setPowered(boolean)} each tick. While powered it sets its {@code blaze} property to the
 * tier's lit level (so a Basin above sees a lit Blaze Burner); when the network can't cover demand it
 * drops to {@link HeatLevel#NONE} ("Not enough heat").
 */
public class HeatBurnerBlockEntity extends BlockEntity implements HeatConsumer, IHaveGoggleInformation {

    public HeatBurnerBlockEntity(BlockPos pos, BlockState blockState) {
        super(Mod_BlockEntities.HEAT_BURNER_BE.get(), pos, blockState);
    }

    @Override
    public int consumptionRate() {
        return getBlockState().getBlock() instanceof HeatBurner burner
                ? burner.costPerTick()
                : HeatBurner.STANDARD_COST_PER_TICK;
    }

    /** The heat level to show while powered (KINDLED for the standard tier, SEETHING for superheated). */
    private HeatLevel litLevel() {
        return getBlockState().getBlock() instanceof HeatBurner burner
                ? burner.litLevel()
                : HeatLevel.KINDLED;
    }

    @Override
    public void setPowered(boolean powered) {
        BlockState state = getBlockState();
        HeatLevel desired = powered ? litLevel() : HeatLevel.NONE;
        if (state.getValue(BlazeBurnerBlock.HEAT_LEVEL) != desired) {
            level.setBlock(worldPosition, state.setValue(BlazeBurnerBlock.HEAT_LEVEL, desired), Block.UPDATE_ALL);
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
        CreateLang.text(getBlockState().getBlock().getName().getString())
                .style(ChatFormatting.WHITE)
                .forGoggles(tooltip);
        CreateLang.text("Draws " + consumptionRate() + " HU/tick")
                .style(ChatFormatting.GOLD)
                .forGoggles(tooltip, 1);

        // Powered state comes straight off the (client-synced) blaze property: NONE means the network
        // couldn't cover demand.
        HeatLevel level = getBlockState().getValue(BlazeBurnerBlock.HEAT_LEVEL);
        boolean powered = level != HeatLevel.NONE;
        boolean superheated = level == HeatLevel.SEETHING;
        if (powered) {
            CreateLang.text(superheated ? "Superheated" : "Heated")
                    .style(superheated ? ChatFormatting.AQUA : ChatFormatting.RED)
                    .forGoggles(tooltip, 1);
        } else {
            CreateLang.text("Not enough heat")
                    .style(ChatFormatting.DARK_GRAY)
                    .forGoggles(tooltip, 1);
        }
        return true;
    }
}
