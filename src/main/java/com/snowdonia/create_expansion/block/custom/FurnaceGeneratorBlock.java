package com.snowdonia.create_expansion.block.custom;

import com.snowdonia.create_expansion.block.entity.Mod_BlockEntities;
import com.snowdonia.create_expansion.block.entity.custom.FurnaceGeneratorBlockEntity;
import com.snowdonia.create_expansion.heat.HeatSourceBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

public class FurnaceGeneratorBlock extends Block implements EntityBlock, HeatSourceBlock {

    public FurnaceGeneratorBlock(Properties properties) {
        super(properties);
    }

    // Right-click opens the fuel GUI (server decides; client just plays along).
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            if (level.getBlockEntity(pos) instanceof FurnaceGeneratorBlockEntity generator) {
                // Send the block position so the client menu can locate this block entity.
                serverPlayer.openMenu(generator, buf -> buf.writeBlockPos(pos));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    // ----- Block entity wiring -----

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FurnaceGeneratorBlockEntity(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) {
            return null;
        }
        return type == Mod_BlockEntities.FURNACE_GENERATOR_BE.get()
                ? (lvl, pos, st, be) -> FurnaceGeneratorBlockEntity.serverTick(lvl, pos, st, (FurnaceGeneratorBlockEntity) be)
                : null;
    }

    // Drop the fuel when broken.
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            if (level.getBlockEntity(pos) instanceof FurnaceGeneratorBlockEntity generator) {
                popResource(level, pos, generator.getFuelHandler().getStackInSlot(0));
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
