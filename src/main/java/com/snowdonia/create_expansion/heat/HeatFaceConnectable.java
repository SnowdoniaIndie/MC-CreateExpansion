package com.snowdonia.create_expansion.heat;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A heat-network block that refuses connection on certain faces (e.g. a Solar Panel accepts nothing on
 * its top; a Diesel Generator only on its front/back). Both the network's flood-fill and the Heat
 * Pipe's visual connection respect this. The block state is supplied so the veto can depend on facing.
 */
public interface HeatFaceConnectable {

    /** Whether this block, in the given state, accepts a heat-network connection on the given face. */
    boolean connectsOnHeatFace(BlockState state, Direction face);
}
