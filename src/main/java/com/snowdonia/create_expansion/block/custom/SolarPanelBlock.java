package com.snowdonia.create_expansion.block.custom;

import com.snowdonia.create_expansion.block.entity.custom.SolarPanelBlockEntity;
import com.snowdonia.create_expansion.heat.HeatFaceConnectable;
import com.snowdonia.create_expansion.heat.HeatSourceBlock;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

/**
 * A basic passive heat source (see {@link SolarPanelBlockEntity}). The block is a low slab; each of
 * its four horizontal sides shows a flat connector in the model when a heat-network block (pipe,
 * source, or burner) sits against it, tracked by the four boolean connection properties.
 */
public class SolarPanelBlock extends Block implements EntityBlock, HeatSourceBlock, HeatFaceConnectable {

    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;
    /** Whether this panel's heat network currently has enough heat to run (drives connector colour). */
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    /** Whether the panel is currently in sunlight (daytime); this alone selects the active vs inactive texture. */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    private static final Map<Direction, BooleanProperty> CONNECTION_BY_DIRECTION =
            Util.make(new EnumMap<>(Direction.class), map -> {
                map.put(Direction.NORTH, NORTH);
                map.put(Direction.EAST, EAST);
                map.put(Direction.SOUTH, SOUTH);
                map.put(Direction.WEST, WEST);
            });

    // The panel model stands 12px tall (base slab + solar cell + rim).
    private static final VoxelShape SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 12.0, 16.0);

    public SolarPanelBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState()
                .setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false).setValue(WEST, false)
                // Start "inactive" (powered, unlit) rather than "disabled"; the network corrects it next tick.
                .setValue(POWERED, true).setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST, POWERED, LIT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            state = state.setValue(CONNECTION_BY_DIRECTION.get(direction),
                    connectsTo(level.getBlockState(pos.relative(direction)), direction));
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbourState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (direction.getAxis().isHorizontal()) {
            return state.setValue(CONNECTION_BY_DIRECTION.get(direction), connectsTo(neighbourState, direction));
        }
        return state;
    }

    // Nothing connects to the panel's top - not the network, not a pipe, not a connector.
    @Override
    public boolean connectsOnHeatFace(BlockState state, Direction face) {
        return face != Direction.UP;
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

    // ----- Block entity wiring -----

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SolarPanelBlockEntity(pos, state);
    }

    // No ticker: the panel produces a constant rate the network reads directly (HeatSource#productionRate).
}
