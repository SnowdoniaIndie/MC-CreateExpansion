package com.snowdonia.create_expansion.heat;

/**
 * Marker for blocks that act as a heat-network source - i.e. their block entity is a
 * {@link HeatSource}. Lets the network classify sources without knowing each concrete block type.
 */
public interface HeatSourceBlock {
}
