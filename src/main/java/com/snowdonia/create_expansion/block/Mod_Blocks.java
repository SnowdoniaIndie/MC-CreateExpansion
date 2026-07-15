package com.snowdonia.create_expansion.block;

import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.snowdonia.create_expansion.CreateExpansion;
import com.snowdonia.create_expansion.block.custom.BedrockExtractorBlock;
import com.snowdonia.create_expansion.block.custom.DieselGeneratorBlock;
import com.snowdonia.create_expansion.block.custom.HeatBatteryBlock;
import com.snowdonia.create_expansion.block.custom.HeatBurner;
import com.snowdonia.create_expansion.block.custom.FurnaceGeneratorBlock;
import com.snowdonia.create_expansion.block.custom.HeatPipeBlock;
import com.snowdonia.create_expansion.block.custom.ReverseMotorBlock;
import com.snowdonia.create_expansion.block.custom.SolarPanelBlock;
import com.snowdonia.create_expansion.block.custom.WaterStrainerBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public class Mod_Blocks {

    public static final DeferredRegister.Blocks REGISTER_BLOCKS = DeferredRegister.createBlocks(CreateExpansion.MOD_ID);

    public static void register(IEventBus eventBus) {
        REGISTER_BLOCKS.register(eventBus);
    }

    public static final DeferredBlock<WaterStrainerBlock> WATER_STRAINER = REGISTER_BLOCKS.registerBlock(
            "water_strainer",
            WaterStrainerBlock::new,
            BlockBehaviour.Properties.of()
                    .strength(2.0f)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()
    );

    public static final DeferredBlock<BedrockExtractorBlock> BEDROCK_EXTRACTOR = REGISTER_BLOCKS.registerBlock(
            "bedrock_extractor",
            BedrockExtractorBlock::new,
            BlockBehaviour.Properties.of()
                    .strength(2.0f)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()
    );

    public static final DeferredBlock<ReverseMotorBlock> REVERSE_MOTOR = REGISTER_BLOCKS.registerBlock(
            "reverse_motor",
            ReverseMotorBlock::new,
            BlockBehaviour.Properties.of()
                    .strength(2.0f)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()
    );

    // The standard heat consumer; acts like a heated (kindled) Blaze Burner for machines on top of
    // it while fuelled (1 HU/tick). Glows only when lit.
    public static final DeferredBlock<HeatBurner> HEAT_BURNER = REGISTER_BLOCKS.registerBlock(
            "heat_burner",
            properties -> new HeatBurner(properties,
                    HeatBurner.STANDARD_COST_PER_TICK, HeatBurner.STANDARD_HEAT_UP_RATE,
                    HeatBurner.STANDARD_MAX_TEMPERATURE,
                    HeatBurner.STANDARD_KINDLED_TEMPERATURE, HeatBurner.STANDARD_SEETHING_TEMPERATURE),
            BlockBehaviour.Properties.of()
                    .strength(3.5f)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(state -> state.getValue(BlazeBurnerBlock.HEAT_LEVEL) == HeatLevel.NONE ? 0 : 13)
                    .noOcclusion() // the heater model isn't a full cube - don't cull neighbours
                    .requiresCorrectToolForDrops()
    );

    // The superheated tier: runs 8x hotter (8 HU/tick) and reads as superheated (seething) while
    // fuelled. Same heater model as the standard tier.
    public static final DeferredBlock<HeatBurner> SUPERHEATED_HEAT_BURNER = REGISTER_BLOCKS.registerBlock(
            "superheated_heat_burner",
            properties -> new HeatBurner(properties,
                    HeatBurner.SUPERHEATED_COST_PER_TICK, HeatBurner.SUPERHEATED_HEAT_UP_RATE,
                    HeatBurner.SUPERHEATED_MAX_TEMPERATURE,
                    HeatBurner.SUPERHEATED_KINDLED_TEMPERATURE, HeatBurner.SUPERHEATED_SEETHING_TEMPERATURE),
            BlockBehaviour.Properties.of()
                    .strength(3.5f)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(state -> state.getValue(BlazeBurnerBlock.HEAT_LEVEL) == HeatLevel.NONE ? 0 : 15)
                    .noOcclusion() // the heater model isn't a full cube - don't cull neighbours
                    .requiresCorrectToolForDrops()
    );

    // Burns coal/charcoal to generate heat units and feeds them to adjacent Heat Burners.
    public static final DeferredBlock<FurnaceGeneratorBlock> FURNACE_GENERATOR = REGISTER_BLOCKS.registerBlock(
            "furnace_generator",
            FurnaceGeneratorBlock::new,
            BlockBehaviour.Properties.of()
                    .strength(3.5f)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(state -> state.getValue(FurnaceGeneratorBlock.LIT) ? 13 : 0) // glows while burning
                    .noOcclusion() // not a full cube - don't cull neighbours (e.g. heat pipe end caps)
                    .requiresCorrectToolForDrops()
    );

    // Duplicate of the Furnace Generator, to be reworked to run on liquid fuel.
    public static final DeferredBlock<DieselGeneratorBlock> DIESEL_GENERATOR = REGISTER_BLOCKS.registerBlock(
            "diesel_generator",
            DieselGeneratorBlock::new,
            BlockBehaviour.Properties.of()
                    .strength(3.5f)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(state -> state.getValue(DieselGeneratorBlock.LIT) ? 13 : 0) // glows while burning
                    .noOcclusion() // not a full cube - don't cull neighbours (e.g. heat pipe end caps)
                    .requiresCorrectToolForDrops()
    );

    // Visual copy of Create's Fluid Pipe (connections + copied models/textures). No transport yet.
    public static final DeferredBlock<HeatPipeBlock> HEAT_PIPE = REGISTER_BLOCKS.registerBlock(
            "heat_pipe",
            HeatPipeBlock::new,
            BlockBehaviour.Properties.of()
                    .strength(2.0f)
                    .sound(SoundType.COPPER)
                    .noOcclusion()
                    .requiresCorrectToolForDrops()
    );

    // A basic passive heat source: a low slab that shows a connector on any side touching a Heat Pipe.
    public static final DeferredBlock<SolarPanelBlock> SOLAR_PANEL = REGISTER_BLOCKS.registerBlock(
            "solar_panel",
            SolarPanelBlock::new,
            BlockBehaviour.Properties.of()
                    .strength(2.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion() // not a full cube - don't cull neighbours
                    .requiresCorrectToolForDrops()
    );

    // A heat buffer: stores surplus heat and feeds it back (up to 16 HU/tick) when the network is short.
    // Same low-slab shape as the Solar Panel.
    public static final DeferredBlock<HeatBatteryBlock> HEAT_BATTERY = REGISTER_BLOCKS.registerBlock(
            "heat_battery",
            HeatBatteryBlock::new,
            BlockBehaviour.Properties.of()
                    .strength(2.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion() // not a full cube - don't cull neighbours
                    .requiresCorrectToolForDrops()
    );
}
