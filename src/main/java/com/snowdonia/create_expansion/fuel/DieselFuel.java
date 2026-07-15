package com.snowdonia.create_expansion.fuel;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.material.Fluid;

/**
 * One data-driven fuel entry for the Diesel Generator: a set of fluids (usually a fluid tag) that burn
 * at {@link #burnRate()} mb/tick to produce {@link #heat()} HU/tick. Entries live in the
 * {@code create_expansion:diesel_fuel} datapack registry (see {@link DieselFuels}), so packs and other
 * mods can add or override fuels just by dropping a JSON in {@code data/<ns>/create_expansion/diesel_fuel/}.
 *
 * <p>{@code burn_rate} may be fractional (e.g. {@code 0.05}); the generator accumulates the fractional
 * millibuckets and only drains a whole mb once at least one has built up, so rates below 1 mb/tick make
 * fuel last many times longer than the tank size in ticks.
 *
 * <p>Example ({@code data/create_expansion/diesel_fuel/diesel.json}):
 * <pre>{ "fluid": "#c:diesel", "burn_rate": 1, "heat": 4 }</pre>
 */
public record DieselFuel(HolderSet<Fluid> fluids, double burnRate, int heat) {

    public static final Codec<DieselFuel> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            // "fluid" accepts a single fluid id, a list, or a #tag - so a tag covers a whole family.
            RegistryCodecs.homogeneousList(Registries.FLUID).fieldOf("fluid").forGetter(DieselFuel::fluids),
            // Millibuckets consumed per tick; must be strictly positive. May be < 1 (fractional) for slow burns.
            Codec.doubleRange(Double.MIN_VALUE, Double.MAX_VALUE).fieldOf("burn_rate").forGetter(DieselFuel::burnRate),
            Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("heat", 1).forGetter(DieselFuel::heat)
    ).apply(instance, DieselFuel::new));
}
