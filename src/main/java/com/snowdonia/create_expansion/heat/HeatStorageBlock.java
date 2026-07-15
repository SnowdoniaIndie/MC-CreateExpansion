package com.snowdonia.create_expansion.heat;

/**
 * Marker for blocks whose block entity is a {@link HeatStorage} (the Heat Battery). Lets the network
 * classify batteries without knowing the concrete block type.
 *
 * <p>Battery blocks also implement {@link HeatSourceBlock} so the existing connection checks (pipes,
 * burners, generators, panels) treat them as connectable nodes for free; the network checks this
 * marker <em>first</em> when classifying, so a battery is routed to its battery list, never counted
 * as a producer.
 */
public interface HeatStorageBlock {
}
