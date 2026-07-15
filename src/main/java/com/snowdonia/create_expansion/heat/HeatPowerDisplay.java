package com.snowdonia.create_expansion.heat;

/**
 * A network member that wants to reflect whether its network is powered (has enough heat to run),
 * e.g. a Solar Panel colouring its connectors green/red. The network calls {@link #setNetworkPowered}
 * each tick with the same verdict it uses to power consumers.
 */
public interface HeatPowerDisplay {

    /** Told each tick whether this member's network currently has enough heat to run. */
    void setNetworkPowered(boolean powered);
}
