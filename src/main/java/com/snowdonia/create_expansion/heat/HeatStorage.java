package com.snowdonia.create_expansion.heat;

/**
 * A block entity that buffers heat for its network: it stores surplus production and gives it back
 * when the network is short. The network charges/discharges it each tick once the source/consumer
 * balance is known. All amounts are HU for that tick and are internally capped by the battery's
 * transfer rate and its remaining capacity / stored charge.
 */
public interface HeatStorage {

    /** Currently stored HU (for display). */
    int stored();

    /** Max HU it could supply this tick right now - {@code min(transfer rate, stored)}. The network sums
     *  this across a network's batteries to decide whether they can cover a shortfall. */
    int availableDischarge();

    /** Store up to {@code amount} HU of surplus; returns the HU actually stored. */
    int charge(int amount);

    /** Draw up to {@code amount} HU to help cover a deficit; returns the HU actually supplied. */
    int discharge(int amount);

    /**
     * Told each tick what the network moved through this battery: {@code > 0} charged (consuming from the
     * network), {@code < 0} discharged (producing for it), {@code 0} idle.
     *
     * <p>Called <em>every</em> tick, including when nothing moved - a battery has no ticker of its own, so
     * this is the only way it can tell "idle" apart from "not being ticked at all", and it is what lets it
     * report its current activity and flush a settled value to clients.
     */
    void setTransfer(int amount);
}
