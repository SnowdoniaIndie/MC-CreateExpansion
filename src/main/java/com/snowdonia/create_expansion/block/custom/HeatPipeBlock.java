package com.snowdonia.create_expansion.block.custom;

import com.mojang.serialization.MapCodec;
import com.snowdonia.create_expansion.heat.HeatFaceConnectable;
import com.snowdonia.create_expansion.heat.HeatNetworkManager;
import com.snowdonia.create_expansion.heat.HeatSourceBlock;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import java.util.EnumMap;
import java.util.Map;

/**
 * Visual copy of Create's Fluid Pipe: a {@link PipeBlock} with the six directional connection
 * properties, whose model set and textures were copied into this mod so they can be overridden.
 *
 * <p>The connection rule mirrors Create's {@code FluidPipeBlock}: a pipe connects to neighbours
 * it recognises, and an isolated or single-ended pipe is forced straight (adds the opposite side)
 * so it renders as a segment rather than a nub. For now it connects to other Heat Pipes and to
 * the network endpoints (Heat Burner, Furnace Generator); real heat transport comes later.
 */
public class HeatPipeBlock extends PipeBlock {

    public static final MapCodec<HeatPipeBlock> CODEC = simpleCodec(HeatPipeBlock::new);

    // "capped_<dir>" = this side is open in the pipe shape but has no real neighbour to connect
    // to (a forced-straight dead end), so a closing plate is drawn there.
    public static final BooleanProperty CAPPED_NORTH = BooleanProperty.create("capped_north");
    public static final BooleanProperty CAPPED_EAST = BooleanProperty.create("capped_east");
    public static final BooleanProperty CAPPED_SOUTH = BooleanProperty.create("capped_south");
    public static final BooleanProperty CAPPED_WEST = BooleanProperty.create("capped_west");
    public static final BooleanProperty CAPPED_UP = BooleanProperty.create("capped_up");
    public static final BooleanProperty CAPPED_DOWN = BooleanProperty.create("capped_down");
    public static final Map<Direction, BooleanProperty> CAPPED_BY_DIRECTION =
            Util.make(new EnumMap<>(Direction.class), map -> {
                map.put(Direction.NORTH, CAPPED_NORTH);
                map.put(Direction.EAST, CAPPED_EAST);
                map.put(Direction.SOUTH, CAPPED_SOUTH);
                map.put(Direction.WEST, CAPPED_WEST);
                map.put(Direction.UP, CAPPED_UP);
                map.put(Direction.DOWN, CAPPED_DOWN);
            });

    public HeatPipeBlock(Properties properties) {
        super(3.0F / 16.0F, properties); // 6px-wide core (5..11)
        BlockState state = defaultBlockState();
        for (Direction direction : Direction.values()) {
            state = state.setValue(PROPERTY_BY_DIRECTION.get(direction), false)
                    .setValue(CAPPED_BY_DIRECTION.get(direction), false);
        }
        registerDefaultState(state);
    }

    @Override
    protected MapCodec<? extends PipeBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST, UP, DOWN,
                CAPPED_NORTH, CAPPED_EAST, CAPPED_SOUTH, CAPPED_WEST, CAPPED_UP, CAPPED_DOWN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return updateConnections(defaultBlockState(), context.getNearestLookingDirection(),
                context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbourState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        BlockState updated = updateConnections(state, direction, level, pos);
        // A neighbour change can open or close a side here - bridging or severing networks - without any
        // onPlace/onRemove firing. If we don't flag that, the affected network is never invalidated and a
        // stale copy can linger and double-drive its consumers. So mark dirty whenever a real connection changes.
        if (level instanceof Level realLevel && connectionsChanged(state, updated)) {
            markNetworkDirty(realLevel, pos);
        }
        return updated;
    }

    private static boolean connectionsChanged(BlockState before, BlockState after) {
        for (Direction direction : Direction.values()) {
            BooleanProperty property = PROPERTY_BY_DIRECTION.get(direction);
            if (before.getValue(property) != after.getValue(property)) {
                return true;
            }
        }
        return false;
    }

    // Pipes hold no heat and don't tick; they only need to tell the network its shape changed.
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        markNetworkDirty(level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            markNetworkDirty(level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    private static void markNetworkDirty(Level level, BlockPos pos) {
        HeatNetworkManager manager = HeatNetworkManager.get(level);
        if (manager != null) {
            manager.markDirty(pos);
        }
    }

    private BlockState updateConnections(BlockState state, Direction preferred, BlockGetter world, BlockPos pos) {
        state = computeConnections(state, preferred, world, pos);
        // Any side that is open in the shape but has no real neighbour is a dead end: cap it.
        for (Direction direction : Direction.values()) {
            boolean open = state.getValue(PROPERTY_BY_DIRECTION.get(direction));
            boolean realNeighbour = canConnectTo(world.getBlockState(pos.relative(direction)), direction);
            state = state.setValue(CAPPED_BY_DIRECTION.get(direction), open && !realNeighbour);
        }
        return state;
    }

    private BlockState computeConnections(BlockState state, Direction preferred, BlockGetter world, BlockPos pos) {
        BlockState previous = state;
        int previousSides = 0;
        for (Direction d : Direction.values()) {
            if (previous.getValue(PROPERTY_BY_DIRECTION.get(d))) {
                previousSides++;
            }
        }

        // Always recompute every side from its actual neighbour, so junctions (T, L, cross)
        // connect on all real sides at once.
        int connections = 0;
        Direction onlyConnection = null;
        for (Direction d : Direction.values()) {
            boolean connect = canConnectTo(world.getBlockState(pos.relative(d)), d);
            state = state.setValue(PROPERTY_BY_DIRECTION.get(d), connect);
            if (connect) {
                connections++;
                onlyConnection = d;
            }
        }

        // Two or more real connections: use them as-is (straight / corner / T / cross).
        if (connections >= 2) {
            return state;
        }

        // Exactly one: open the opposite side too so it reads as a straight segment (dead end).
        if (connections == 1) {
            return state.setValue(PROPERTY_BY_DIRECTION.get(onlyConnection.getOpposite()), true);
        }

        // No real connections but it was already a straight pipe: keep that orientation
        // (prevents an isolated pipe flipping axis when an unrelated neighbour changes).
        if (previousSides == 2) {
            return previous;
        }

        // Fully isolated: default to a straight pipe along the preferred axis.
        return state.setValue(PROPERTY_BY_DIRECTION.get(preferred), true)
                .setValue(PROPERTY_BY_DIRECTION.get(preferred.getOpposite()), true);
    }

    private static boolean canConnectTo(BlockState neighbour, Direction fromPipe) {
        Block block = neighbour.getBlock();
        boolean heatBlock = block instanceof HeatPipeBlock
                || block instanceof HeatBurner
                || block instanceof HeatSourceBlock;
        if (!heatBlock) {
            return false;
        }
        // Respect a neighbour that refuses this face (e.g. the solar panel's top).
        return !(block instanceof HeatFaceConnectable f) || f.connectsOnHeatFace(neighbour, fromPipe.getOpposite());
    }
}
