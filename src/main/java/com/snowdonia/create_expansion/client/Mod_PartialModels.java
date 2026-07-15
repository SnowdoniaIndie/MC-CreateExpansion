package com.snowdonia.create_expansion.client;

import com.snowdonia.create_expansion.CreateExpansion;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.resources.ResourceLocation;

/**
 * Client-only "partial models": extra block models that are baked on their own, deliberately not
 * referenced by any blockstate, so renderer code can draw them with arbitrary per-frame transforms.
 * This is how Create does its gauge needles (see {@code AllPartialModels}).
 *
 * <p>{@link PartialModel#of} registers the model for baking as a side effect of the field being
 * initialised, so {@link #init()} must be called early (during mod construction) - before the first
 * resource reload bakes models. Merely touching the class is enough.
 */
public class Mod_PartialModels {

    /** The Heat Battery's charge needle - a flat plane authored on the east face, like Create's dials. */
    public static final PartialModel HEAT_BATTERY_INDICATOR = PartialModel.of(
            ResourceLocation.fromNamespaceAndPath(CreateExpansion.MOD_ID, "block/heat_battery/indicator"));

    /** Forces this class (and therefore the registrations above) to initialise. */
    public static void init() {
    }
}
