package com.snowdonia.create_expansion.heat;

import com.snowdonia.create_expansion.CreateExpansion;
import com.snowdonia.create_expansion.block.custom.HeatBurner;
import com.snowdonia.create_expansion.block.custom.HeatPipeBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * One connected group of heat blocks: any number of Heat Pipes wiring some Furnace Generators
 * (sources) to some Heat Burners (sinks). Purely transient - it is rebuilt from the world by
 * {@link #build} whenever the topology changes, and holds only {@link BlockPos}es (never live
 * block entities, so a removed/unloaded block can't leak).
 *
 * <p>Per tick the network is a simple power balance: it sums production across its sources and
 * consumption across its consumers. If production covers consumption the whole network runs and every
 * consumer is powered; otherwise the whole network is off ("Not enough heat"). See {@link #tick}.
 */
public class HeatNetwork {

    // Every pipe/generator/burner position in this network (used for the manager's index).
    private final Set<BlockPos> members = new HashSet<>();
    // Subsets of members that actually produce / consume / buffer heat.
    private final List<BlockPos> sources = new ArrayList<>();
    private final List<BlockPos> sinks = new ArrayList<>();
    private final List<BlockPos> batteries = new ArrayList<>();

    // Last tick's balance, kept for callers that want to inspect the network (goggles, later batteries).
    private int production = 0;
    private int consumption = 0;
    private boolean running = false;

    public Set<BlockPos> members() {
        return members;
    }

    public int production() {
        return production;
    }

    public int consumption() {
        return consumption;
    }

    public boolean running() {
        return running;
    }

    /** True for the block types that can belong to a heat network. (A battery is also a HeatSourceBlock,
     *  so it is already covered, but the marker is listed for clarity.) */
    public static boolean isHeatMember(BlockGetter level, BlockPos pos) {
        Block block = level.getBlockState(pos).getBlock();
        return block instanceof HeatPipeBlock
                || block instanceof HeatSourceBlock
                || block instanceof HeatStorageBlock
                || block instanceof HeatBurner;
    }

    /**
     * Flood-fills outward from {@code seed} over connected heat blocks, collecting the network's
     * members plus its source/sink positions. Runs only on the edit path (place/remove/load),
     * never per tick. Stops at {@code maxSize} members as a safety bound.
     */
    public static HeatNetwork build(ServerLevel level, BlockPos seed, int maxSize) {
        HeatNetwork network = new HeatNetwork();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        BlockPos start = seed.immutable();
        network.members.add(start);
        queue.add(start);

        boolean boundHit = false;
        while (!queue.isEmpty()) {
            BlockPos pos = queue.poll();
            BlockState state = level.getBlockState(pos);
            Block block = state.getBlock();
            boolean isPipe = block instanceof HeatPipeBlock;

            // Check the battery marker first: a battery is also a HeatSourceBlock (for connection), but it
            // buffers rather than produces, so it must go to the battery list, not the source list.
            if (block instanceof HeatStorageBlock) {
                network.batteries.add(pos);
            } else if (block instanceof HeatSourceBlock) {
                network.sources.add(pos);
            } else if (block instanceof HeatBurner) {
                network.sinks.add(pos);
            }

            for (Direction direction : Direction.values()) {
                BlockPos neighbour = pos.relative(direction);
                if (network.members.contains(neighbour) || !level.isLoaded(neighbour)) {
                    continue;
                }
                if (!connects(level, pos, state, isPipe, direction)) {
                    continue;
                }
                if (network.members.size() >= maxSize) {
                    boundHit = true;
                    continue;
                }
                BlockPos immutable = neighbour.immutable();
                network.members.add(immutable);
                queue.add(immutable);
            }
        }

        if (boundHit) {
            CreateExpansion.LOGGER.warn("Heat network at {} hit the size bound ({}); it will only be partially connected.",
                    start, maxSize);
        }
        return network;
    }

    /**
     * Whether the block at {@code pos} is connected to its neighbour in {@code direction} for the
     * purposes of heat flow. Pipes use their own connection booleans; a pipe and a neighbour pipe
     * must both point at each other (so a capped dead end doesn't bleed through); a node
     * (generator/burner) connects to a pipe that points back at it, or to a directly-adjacent node.
     */
    private static boolean connects(BlockGetter level, BlockPos pos, BlockState state, boolean isPipe, Direction direction) {
        BlockState neighbour = level.getBlockState(pos.relative(direction));
        Block neighbourBlock = neighbour.getBlock();

        // Per-face vetoes: either side can refuse a connection on a given face (e.g. the solar top).
        if (state.getBlock() instanceof HeatFaceConnectable f && !f.connectsOnHeatFace(state, direction)) {
            return false;
        }
        if (neighbourBlock instanceof HeatFaceConnectable nf && !nf.connectsOnHeatFace(neighbour, direction.getOpposite())) {
            return false;
        }

        boolean neighbourIsPipe = neighbourBlock instanceof HeatPipeBlock;
        boolean neighbourIsNode = neighbourBlock instanceof HeatSourceBlock
                || neighbourBlock instanceof HeatStorageBlock
                || neighbourBlock instanceof HeatBurner;

        if (isPipe) {
            if (!isOpen(state, direction)) {
                return false;
            }
            return neighbourIsPipe ? isOpen(neighbour, direction.getOpposite()) : neighbourIsNode;
        }
        // pos is a node
        if (neighbourIsPipe) {
            return isOpen(neighbour, direction.getOpposite());
        }
        return neighbourIsNode;
    }

    private static boolean isOpen(BlockState state, Direction direction) {
        BooleanProperty property = PipeBlock.PROPERTY_BY_DIRECTION.get(direction);
        return state.hasProperty(property) && state.getValue(property);
    }

    /**
     * Runs the power balance once. Sums production across the sources and consumption across the
     * consumers; if production covers consumption the whole network runs and every consumer is powered,
     * otherwise all consumers are switched off. Cheap: touches only the cached source/sink positions.
     */
    public void tick(ServerLevel level) {
        // Total production on tap this tick.
        int prod = 0;
        for (BlockPos pos : sources) {
            if (level.getBlockEntity(pos) instanceof HeatSource source) {
                prod += source.productionRate();
            }
        }

        // Total demand, plus the consumers to switch on/off.
        int cons = 0;
        List<HeatConsumer> consumers = new ArrayList<>();
        for (BlockPos pos : sinks) {
            if (level.getBlockEntity(pos) instanceof HeatConsumer consumer) {
                consumers.add(consumer);
                cons += consumer.consumptionRate();
            }
        }

        // Live batteries in this network.
        List<HeatStorage> storages = new ArrayList<>();
        for (BlockPos pos : batteries) {
            if (level.getBlockEntity(pos) instanceof HeatStorage storage) {
                storages.add(storage);
            }
        }

        // Every battery is told its transfer exactly once per tick - including 0 - so it can report whether
        // it is consuming, producing, or idle.
        boolean run;
        if (prod >= cons) {
            // Surplus (or exactly balanced): the network runs; store any leftover across the batteries.
            run = true;
            int surplus = prod - cons;
            for (HeatStorage storage : storages) {
                int taken = surplus > 0 ? storage.charge(surplus) : 0;
                surplus -= taken;
                storage.setTransfer(taken);
            }
        } else {
            // Shortfall: the batteries make up the difference, but only if together they can fully cover it.
            // Otherwise the network can't run anyway, so they stay idle and keep their charge.
            int deficit = cons - prod;
            int available = 0;
            for (HeatStorage storage : storages) {
                available += storage.availableDischarge();
            }
            run = available >= deficit;
            int remaining = deficit;
            for (HeatStorage storage : storages) {
                int given = run && remaining > 0 ? storage.discharge(remaining) : 0;
                remaining -= given;
                storage.setTransfer(-given);
            }
        }

        production = prod;
        consumption = cons;
        running = run && !consumers.isEmpty();

        for (HeatConsumer consumer : consumers) {
            consumer.setPowered(run);
        }
        // Sources may also reflect the verdict visually (e.g. a Solar Panel's connector indicators).
        for (BlockPos pos : sources) {
            if (level.getBlockEntity(pos) instanceof HeatPowerDisplay display) {
                display.setNetworkPowered(run);
            }
        }
    }
}
