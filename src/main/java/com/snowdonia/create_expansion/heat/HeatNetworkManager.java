package com.snowdonia.create_expansion.heat;

import com.snowdonia.create_expansion.config.Mod_Config;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Owns the heat networks for a single server level. There is one manager per level, kept in a
 * static registry keyed by dimension and created/dropped on level load/unload (so nothing leaks
 * across worlds).
 *
 * <p>Networks are cached and only rebuilt when the topology changes: {@link #markDirty} tears
 * down the affected network(s) and queues their positions, and the next {@link #tick} re-runs a
 * BFS for anything still unresolved before distributing heat. The per-tick hot path therefore
 * never scans the world - it just walks the cached networks.
 */
public class HeatNetworkManager {

    private static final Map<ResourceKey<Level>, HeatNetworkManager> MANAGERS = new HashMap<>();

    private final ServerLevel level;
    // Index from any member position to its network, so "what network is this?" is O(1). This is the
    // single source of truth for which networks are live: the set to tick is derived from it each tick,
    // so a network object whose positions were reassigned to a newer one is simply never ticked again.
    private final Map<BlockPos, HeatNetwork> networkByPos = new HashMap<>();
    // Positions whose network membership must be resolved before the next tick.
    private final Set<BlockPos> dirty = new HashSet<>();

    private HeatNetworkManager(ServerLevel level) {
        this.level = level;
    }

    // ----- Lifecycle (called from Mod_HeatNetworkEvents) -----

    public static void onLevelLoad(ServerLevel level) {
        MANAGERS.put(level.dimension(), new HeatNetworkManager(level));
    }

    public static void onLevelUnload(ServerLevel level) {
        MANAGERS.remove(level.dimension());
    }

    /** The manager for this level, or {@code null} if it isn't a loaded server level. */
    public static HeatNetworkManager get(Level level) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        return MANAGERS.get(serverLevel.dimension());
    }

    // ----- Invalidation -----

    /**
     * Flags that the topology at {@code pos} changed (a pipe/generator/burner was placed or
     * removed). Any network touching {@code pos} or its six neighbours is torn down and all its
     * members re-queued, so merges (a new block bridging two networks) and splits (a removed
     * block severing one) both fall out of the rebuild for free.
     */
    public void markDirty(BlockPos pos) {
        invalidate(pos);
        for (Direction direction : Direction.values()) {
            invalidate(pos.relative(direction));
        }
    }

    private void invalidate(BlockPos pos) {
        BlockPos immutable = pos.immutable();
        HeatNetwork existing = networkByPos.get(immutable);
        if (existing != null) {
            for (BlockPos member : existing.members()) {
                networkByPos.remove(member);
                dirty.add(member);
            }
        }
        dirty.add(immutable);
    }

    // ----- Ticking -----

    public void tick() {
        if (!dirty.isEmpty()) {
            rebuildDirty();
        }
        // Derive the live set from the index (deduplicated) rather than a separately-maintained set, so an
        // orphaned network - one whose positions were overwritten by a newer network - can never be ticked
        // and therefore can't double-drive a shared consumer.
        for (HeatNetwork network : new HashSet<>(networkByPos.values())) {
            network.tick(level);
        }
    }

    private void rebuildDirty() {
        // Snapshot and clear first: build()/markDirty mutate `dirty` and `networkByPos`.
        List<BlockPos> todo = new ArrayList<>(dirty);
        dirty.clear();

        int maxSize = Mod_Config.HEAT_NETWORK_MAX_SIZE.get();
        for (BlockPos pos : todo) {
            // Skip positions already folded into a network built earlier this pass, and any
            // position that is no longer a heat block (e.g. the block that was just removed).
            if (networkByPos.containsKey(pos) || !level.isLoaded(pos) || !HeatNetwork.isHeatMember(level, pos)) {
                continue;
            }
            HeatNetwork network = HeatNetwork.build(level, pos, maxSize);
            for (BlockPos member : network.members()) {
                networkByPos.put(member, network);
            }
        }
    }
}
