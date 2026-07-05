package com.snowdonia.create_expansion.heat;

/**
 * A block entity that consumes heat from the network (a Heat Burner, ...). The network sums
 * {@link #consumptionRate()} across all consumers and, if total production covers it, powers them all
 * via {@link #setPowered(boolean)}; otherwise the whole network is unpowered.
 */
public interface HeatConsumer {

    /** HU this consumer needs per tick to run. */
    int consumptionRate();

    /** Told by the network each tick whether it has enough heat to run. */
    void setPowered(boolean powered);
}
