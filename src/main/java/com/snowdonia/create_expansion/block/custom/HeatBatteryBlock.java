package com.snowdonia.create_expansion.block.custom;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.snowdonia.create_expansion.block.entity.custom.HeatBatteryBlockEntity;
import com.snowdonia.create_expansion.heat.HeatFaceConnectable;
import com.snowdonia.create_expansion.heat.HeatSourceBlock;
import com.snowdonia.create_expansion.heat.HeatStorageBlock;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

/**
 * A heat buffer (see {@link HeatBatteryBlockEntity}): stores surplus heat from its network and gives it
 * back, up to 16 HU/tick, when the network is short - but only enough to let the network run. Looks like
 * a low slab (mirrors the Solar Panel) with a flat connector on each horizontal side that touches a
 * heat-network block.
 *
 * <p>Implements {@link HeatSourceBlock} only so the existing connection checks treat it as a connectable
 * node; its block entity is a {@link com.snowdonia.create_expansion.heat.HeatStorage} (not a HeatSource),
 * and the network routes it to its battery list via the {@link HeatStorageBlock} marker.
 */
public class HeatBatteryBlock extends Block
        implements EntityBlock, HeatSourceBlock, HeatStorageBlock, HeatFaceConnectable, IWrenchable {

    /** Which way the battery's front (its charge indicator) points; horizontal only, wrench-rotatable. */
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;
    /** Whether the battery currently holds any stored heat; this alone selects the active vs inactive texture. */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    private static final Map<Direction, BooleanProperty> CONNECTION_BY_DIRECTION =
            Util.make(new EnumMap<>(Direction.class), map -> {
                map.put(Direction.NORTH, NORTH);
                map.put(Direction.EAST, EAST);
                map.put(Direction.SOUTH, SOUTH);
                map.put(Direction.WEST, WEST);
            });

    // Same low slab as the Solar Panel (base + cell + rim), 12px tall.
    private static final VoxelShape SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 12.0, 16.0);

    public HeatBatteryBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState()
                .setValue(FACING, Direction.NORTH)
                .setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false).setValue(WEST, false)
                .setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, NORTH, EAST, SOUTH, WEST, LIT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // Front faces the player who placed it (like the Diesel Generator).
        BlockState state = defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            state = state.setValue(CONNECTION_BY_DIRECTION.get(direction),
                    connectsTo(level.getBlockState(pos.relative(direction)), direction));
        }
        return state;
    }

    // ----- Rotation (Create wrench + world/structure rotation) -----

    // The Create wrench calls getRotatedBlockState; since the battery is horizontal-only, spin its front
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

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbourState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (direction.getAxis().isHorizontal()) {
            return state.setValue(CONNECTION_BY_DIRECTION.get(direction), connectsTo(neighbourState, direction));
        }
        return state;
    }

    // Nothing connects to the battery's top - not the network, not a pipe, not a connector.
    @Override
    public boolean connectsOnHeatFace(BlockState state, Direction face) {
        return face != Direction.UP;
    }

    /** A connector shows toward any heat-network block (a pipe, a source/battery, or a burner). */
    private static boolean connectsTo(BlockState neighbour, Direction toNeighbour) {
        Block block = neighbour.getBlock();
        if (!(block instanceof HeatPipeBlock || block instanceof HeatSourceBlock || block instanceof HeatBurner)) {
            return false;
        }
        // Respect a neighbour that refuses the face pointing back at us (e.g. a Diesel Generator's side).
        return !(block instanceof HeatFaceConnectable f) || f.connectsOnHeatFace(neighbour, toNeighbour.getOpposite());
    }

    // ----- Block entity wiring -----

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HeatBatteryBlockEntity(pos, state);
    }

    // No ticker: the heat network charges/discharges the battery directly each tick.
}
