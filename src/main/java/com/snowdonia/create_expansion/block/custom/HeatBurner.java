package com.snowdonia.create_expansion.block.custom;

import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.snowdonia.create_expansion.block.entity.custom.HeatBurnerBlockEntity;
import com.snowdonia.create_expansion.heat.HeatFaceConnectable;
import com.snowdonia.create_expansion.heat.HeatSourceBlock;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import java.util.EnumMap;
import java.util.Map;

/**
 * The consumer end of the heating network. Carries Create's {@link BlazeBurnerBlock#HEAT_LEVEL}
 * property (serialized name {@code "blaze"}); its block entity warms up while the network can cover its
 * demand and drives the blaze level from the current temperature via {@link #heatLevelFor(int)}. To a
 * Basin above, a lit Heat Burner looks exactly like a lit Blaze Burner.
 *
 * <p>It draws a fixed {@link #costPerTick()} HU/tick from the network. The network runs as a whole
 * only when total production covers total consumption; while it does, every burner warms up and
 * eventually lights, otherwise they all go cold ("Not enough heat").
 *
 * <p>Two tiers share this class: the standard Heat Burner (1 HU/tick, warms 4 degC/tick to 1000, kindled
 * from 600) and the Superheated Heat Burner (4 HU/tick, warms 16 degC/tick to 4000, kindled from 600 like
 * the standard tier and seething at 3000).
 */
public class HeatBurner extends Block implements EntityBlock {

    /** HU the standard tier consumes per tick (matches a Blaze Burner on coal: 1600 HU = 1600 ticks). */
    public static final int STANDARD_COST_PER_TICK = 1;
    /** The superheated tier runs 4x hotter, so one Furnace Generator (8 HU/tick) sustains two. */
    public static final int SUPERHEATED_COST_PER_TICK = 4;

    /** Standard tier: warms 4 degC/tick up to 1000, heated (kindled) from 600, never superheats. */
    public static final int STANDARD_HEAT_UP_RATE = 4;
    public static final int STANDARD_MAX_TEMPERATURE = 1000;
    public static final int STANDARD_KINDLED_TEMPERATURE = 600;
    public static final int STANDARD_SEETHING_TEMPERATURE = Integer.MAX_VALUE;
    /** Superheated tier: warms 16 degC/tick up to 4000, heated (kindled) from 600 (same as standard), superheated (seething) at 3000. */
    public static final int SUPERHEATED_HEAT_UP_RATE = 16;
    public static final int SUPERHEATED_MAX_TEMPERATURE = 4000;
    public static final int SUPERHEATED_KINDLED_TEMPERATURE = 600;
    public static final int SUPERHEATED_SEETHING_TEMPERATURE = 3000;

    /** True while the burner's network can cover its demand (warming up or active, as opposed to cold). */
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    // A flat connector shows in the model on each horizontal side that touches a heat-network block.
    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;

    private static final Map<Direction, BooleanProperty> CONNECTION_BY_DIRECTION =
            Util.make(new EnumMap<>(Direction.class), map -> {
                map.put(Direction.NORTH, NORTH);
                map.put(Direction.EAST, EAST);
                map.put(Direction.SOUTH, SOUTH);
                map.put(Direction.WEST, WEST);
            });

    private final int costPerTick;
    private final int heatUpRate;
    private final int maxTemperature;
    private final int kindledTemperature;
    private final int seethingTemperature;

    public HeatBurner(Properties properties, int costPerTick, int heatUpRate, int maxTemperature,
                      int kindledTemperature, int seethingTemperature) {
        super(properties);
        this.costPerTick = costPerTick;
        this.heatUpRate = heatUpRate;
        this.maxTemperature = maxTemperature;
        this.kindledTemperature = kindledTemperature;
        this.seethingTemperature = seethingTemperature;
        registerDefaultState(defaultBlockState()
                .setValue(BlazeBurnerBlock.HEAT_LEVEL, HeatLevel.NONE)
                // Start "inactive" (powered, unlit) rather than "disabled"; the network corrects it next tick.
                .setValue(POWERED, true)
                .setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false).setValue(WEST, false));
    }

    /** HU this tier draws from the network each tick while powered. */
    public int costPerTick() {
        return costPerTick;
    }

    /** Degrees C this tier warms up per tick while powered (the superheated tier climbs 8x faster). */
    public int heatUpRate() {
        return heatUpRate;
    }

    /** Peak temperature (degC) this tier warms up to. */
    public int maxTemperature() {
        return maxTemperature;
    }

    /**
     * The blaze level to show at the given temperature: {@link HeatLevel#NONE} while still warming up,
     * {@link HeatLevel#KINDLED} once "heated", and {@link HeatLevel#SEETHING} once "superheated".
     */
    public HeatLevel heatLevelFor(int temperature) {
        if (temperature >= seethingTemperature) {
            return HeatLevel.SEETHING;
        }
        if (temperature >= kindledTemperature) {
            return HeatLevel.KINDLED;
        }
        return HeatLevel.NONE;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlazeBurnerBlock.HEAT_LEVEL, POWERED, NORTH, EAST, SOUTH, WEST);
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

    /** A connector shows toward any heat-network block (a pipe, a source, or another burner). */
    private static boolean connectsTo(BlockState neighbour, Direction toNeighbour) {
        Block block = neighbour.getBlock();
        if (!(block instanceof HeatPipeBlock || block instanceof HeatSourceBlock || block instanceof HeatBurner)) {
            return false;
        }
        // Respect a neighbour that refuses the face pointing back at us (e.g. a Diesel Generator's side).
        return !(block instanceof HeatFaceConnectable f) || f.connectsOnHeatFace(neighbour, toNeighbour.getOpposite());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HeatBurnerBlockEntity(pos, state);
    }

    // No ticker: the heat network drives the burner's powered state directly (HeatConsumer#setPowered).
}
