package com.snowdonia.create_expansion.block.custom;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.snowdonia.create_expansion.block.entity.Mod_BlockEntities;
import com.snowdonia.create_expansion.block.entity.custom.FurnaceGeneratorBlockEntity;
import com.snowdonia.create_expansion.heat.HeatFaceConnectable;
import com.snowdonia.create_expansion.heat.HeatSourceBlock;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

public class FurnaceGeneratorBlock extends Block implements EntityBlock, HeatSourceBlock, HeatFaceConnectable, IWrenchable {

    /** Which way the generator's front (its furnace face) points; horizontal only, wrench-rotatable. */
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    // A flat connector shows on each side that touches a heat-network block, except the front (the
    // furnace face) which never connects.
    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;
    /** Whether this generator's heat network currently has enough heat to run (drives connector colour). */
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    /** Whether the generator is actively burning fuel; this alone selects the active vs inactive texture. */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    private static final Map<Direction, BooleanProperty> CONNECTION_BY_DIRECTION =
            Util.make(new EnumMap<>(Direction.class), map -> {
                map.put(Direction.NORTH, NORTH);
                map.put(Direction.EAST, EAST);
                map.put(Direction.SOUTH, SOUTH);
                map.put(Direction.WEST, WEST);
            });

    public FurnaceGeneratorBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState()
                .setValue(FACING, Direction.NORTH)
                .setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false).setValue(WEST, false)
                // Start "inactive" (powered, unlit) rather than "disabled"; the network corrects it next tick.
                .setValue(POWERED, true).setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, NORTH, EAST, SOUTH, WEST, POWERED, LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // Front faces the player who placed it (like a vanilla furnace).
        BlockState state = defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            state = state.setValue(CONNECTION_BY_DIRECTION.get(direction),
                    connectsOnHeatFace(state, direction) && connectsTo(level.getBlockState(pos.relative(direction)), direction));
        }
        return state;
    }

    // ----- Rotation (Create wrench + world/structure rotation) -----

    // The Create wrench calls getRotatedBlockState; since the panel is horizontal-only, spin its front
    // one step clockwise around Y on any wrench click (the clicked face's axis doesn't matter here).
    @Override
    public BlockState getRotatedBlockState(BlockState state, Direction targetedFace) {
        return state.setValue(FACING, state.getValue(FACING).getClockWise());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    // ----- Running animation (client-side flame + smoke, copied from the vanilla furnace) -----

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        // Flame + smoke track the active look, which is driven by LIT alone: the generator shows its active
        // texture whenever it's burning fuel, regardless of the network's "enough heat" (POWERED) verdict.
        if (!state.getValue(LIT)) {
            return;
        }
        double x = pos.getX() + 0.5;
        // Raised 6px from the vanilla emission height so the flames sit at the generator's furnace mouth.
        double y = pos.getY() + 6.0 / 16.0;
        double z = pos.getZ() + 0.5;
        if (random.nextDouble() < 0.1) {
            level.playLocalSound(x, y, z, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 1.0F, 1.0F, false);
        }

        Direction facing = state.getValue(FACING);
        Direction.Axis axis = facing.getAxis();
        double spread = random.nextDouble() * 0.6 - 0.3;
        double dx = axis == Direction.Axis.X ? facing.getStepX() * 0.52 : spread;
        double dy = random.nextDouble() * 6.0 / 16.0;
        double dz = axis == Direction.Axis.Z ? facing.getStepZ() * 0.52 : spread;
        level.addParticle(ParticleTypes.SMOKE, x + dx, y + dy, z + dz, 0.0, 0.0, 0.0);
        level.addParticle(ParticleTypes.FLAME, x + dx, y + dy, z + dz, 0.0, 0.0, 0.0);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbourState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (direction.getAxis().isHorizontal()) {
            return state.setValue(CONNECTION_BY_DIRECTION.get(direction),
                    connectsOnHeatFace(state, direction) && connectsTo(neighbourState, direction));
        }
        return state;
    }

    // The front (the furnace face) shows no heat connection; the back and sides connect normally.
    @Override
    public boolean connectsOnHeatFace(BlockState state, Direction face) {
        return face != state.getValue(FACING);
    }

    /** A connector shows toward any heat-network block (a pipe, a source, or a burner). */
    private static boolean connectsTo(BlockState neighbour, Direction toNeighbour) {
        Block block = neighbour.getBlock();
        if (!(block instanceof HeatPipeBlock || block instanceof HeatSourceBlock || block instanceof HeatBurner)) {
            return false;
        }
        // Respect a neighbour that refuses the face pointing back at us (e.g. a Diesel Generator's side).
        return !(block instanceof HeatFaceConnectable f) || f.connectsOnHeatFace(neighbour, toNeighbour.getOpposite());
    }

    // A wrench click should rotate/dismantle the block (handled by the wrench's own useOn), not open the
    // fuel GUI. Skipping the default block interaction here lets the wrench take over. (Sneak-wrenching
    // already bypasses block interaction, so only the non-sneaking case needs this.)
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (stack.is(Tags.Items.TOOLS_WRENCH)) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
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
