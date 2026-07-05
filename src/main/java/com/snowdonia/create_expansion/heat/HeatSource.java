package com.snowdonia.create_expansion.heat;

/**
 * A block entity that produces heat for the network (a Furnace Generator, a Solar Panel, ...). The
 * network sums {@link #productionRate()} across all sources each tick and compares it to the total
 * consumption to decide whether the whole network can run.
 */
public interface HeatSource {

    /** HU this source produces per tick right now (0 if it currently can't, e.g. a generator out of fuel). */
    int productionRate();
}
