package com.snowdonia.create_expansion.fuel;

import com.snowdonia.create_expansion.CreateExpansion;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;

import java.util.Optional;

/**
 * The {@code create_expansion:diesel_fuel} datapack registry: the data-driven list of fluids the Diesel
 * Generator can burn (see {@link DieselFuel}). Other mods and packs extend it by adding JSON entries -
 * usually keyed on a {@code c:} fluid tag so a whole family of fluids is covered at once.
 */
public final class DieselFuels {

    public static final ResourceKey<Registry<DieselFuel>> REGISTRY_KEY =
            ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath(CreateExpansion.MOD_ID, "diesel_fuel"));

    private DieselFuels() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(DieselFuels::onNewRegistry);
    }

    private static void onNewRegistry(DataPackRegistryEvent.NewRegistry event) {
        // Synced to the client (third arg) so the goggle can read a running fuel's output.
        event.dataPackRegistry(REGISTRY_KEY, DieselFuel.CODEC, DieselFuel.CODEC);
    }

    /** The fuel entry that accepts the given fluid, if any. */
    public static Optional<DieselFuel> find(RegistryAccess registries, Fluid fluid) {
        Registry<DieselFuel> registry = registries.registryOrThrow(REGISTRY_KEY);
        for (DieselFuel fuel : registry) {
            for (Holder<Fluid> holder : fuel.fluids()) {
                if (holder.value() == fluid) {
                    return Optional.of(fuel);
                }
            }
        }
        return Optional.empty();
    }

    public static Optional<DieselFuel> find(RegistryAccess registries, FluidStack stack) {
        return stack.isEmpty() ? Optional.empty() : find(registries, stack.getFluid());
    }

    /** Whether the given fluid stack is a registered diesel fuel. */
    public static boolean isFuel(RegistryAccess registries, FluidStack stack) {
        return find(registries, stack).isPresent();
    }
}
