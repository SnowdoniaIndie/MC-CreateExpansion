package com.snowdonia.create_expansion.block.custom;

import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.snowdonia.create_expansion.block.entity.custom.HeatBurnerBlockEntity;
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
 * property (serialized name {@code "blaze"}); its block entity flips it between {@link HeatLevel#NONE}
 * and this tier's {@link #litLevel()} depending on whether it's fuelled. To a Basin above, a lit Heat
 * Burner looks exactly like a lit Blaze Burner.
 *
 * <p>It draws a fixed {@link #costPerTick()} HU/tick from the network. The network runs as a whole
 * only when total production covers total consumption; while it does, every burner is powered and
 * shows its lit level, otherwise they all go cold ("Not enough heat").
 *
 * <p>Two tiers share this class, differing in the heat level shown while lit and in how much heat they
 * draw: the standard Heat Burner (kindled, 1 HU/tick) and the Superheated Heat Burner (seething, 8x
 * that at 8 HU/tick).
 */
public class HeatBurner extends Block implements EntityBlock {

    /** HU the standard tier consumes per tick (matches a Blaze Burner on coal: 1600 HU = 1600 ticks). */
    public static final int STANDARD_COST_PER_TICK = 1;
    /** The superheated tier runs 8x hotter, so one Furnace Generator (8 HU/tick) sustains just one. */
    public static final int SUPERHEATED_COST_PER_TICK = 8;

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
    private final HeatLevel litLevel;

    public HeatBurner(Properties properties, int costPerTick, HeatLevel litLevel) {
        super(properties);
        this.costPerTick = costPerTick;
        this.litLevel = litLevel;
        registerDefaultState(defaultBlockState()
                .setValue(BlazeBurnerBlock.HEAT_LEVEL, HeatLevel.NONE)
                .setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false).setValue(WEST, false));
    }

    /** HU this tier draws from the network each tick while powered. */
    public int costPerTick() {
        return costPerTick;
    }

    /** The heat level this tier shows while powered (KINDLED for standard, SEETHING for superheated). */
    public HeatLevel litLevel() {
        return litLevel;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlazeBurnerBlock.HEAT_LEVEL, NORTH, EAST, SOUTH, WEST);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            state = state.setValue(CONNECTION_BY_DIRECTION.get(direction),
                    connectsTo(level.getBlockState(pos.relative(direction))));
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbourState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (direction.getAxis().isHorizontal()) {
            return state.setValue(CONNECTION_BY_DIRECTION.get(direction), connectsTo(neighbourState));
        }
        return state;
    }

    /** A connector shows toward any heat-network block (a pipe, a source, or another burner). */
    private static boolean connectsTo(BlockState neighbour) {
        Block block = neighbour.getBlock();
        return block instanceof HeatPipeBlock || block instanceof HeatSourceBlock || block instanceof HeatBurner;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HeatBurnerBlockEntity(pos, state);
    }

    // No ticker: the heat network drives the burner's powered state directly (HeatConsumer#setPowered).
}
