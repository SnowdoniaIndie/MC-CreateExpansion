package com.snowdonia.create_expansion.block.entity;

import com.snowdonia.create_expansion.CreateExpansion;
import com.snowdonia.create_expansion.block.Mod_Blocks;
import com.snowdonia.create_expansion.block.entity.custom.BedrockExtractorBlockEntity;
import com.snowdonia.create_expansion.block.entity.custom.HeatBurnerBlockEntity;
import com.snowdonia.create_expansion.block.entity.custom.FurnaceGeneratorBlockEntity;
import com.snowdonia.create_expansion.block.entity.custom.DieselGeneratorBlockEntity;
import com.snowdonia.create_expansion.block.entity.custom.HeatBatteryBlockEntity;
import com.snowdonia.create_expansion.block.entity.custom.ReverseMotorBlockEntity;
import com.snowdonia.create_expansion.block.entity.custom.SolarPanelBlockEntity;
import com.snowdonia.create_expansion.block.entity.custom.WaterStrainerBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class Mod_BlockEntities {

    public static final DeferredRegister<BlockEntityType<?>> REGISTER_BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, CreateExpansion.MOD_ID);

    public static void register(IEventBus eventBus) {
        REGISTER_BLOCK_ENTITIES.register(eventBus);
    }

    public static final Supplier<BlockEntityType<WaterStrainerBlockEntity>> WATER_STRAINER_BE =
            REGISTER_BLOCK_ENTITIES.register("water_strainer",
                    () -> BlockEntityType.Builder.of(
                            WaterStrainerBlockEntity::new,
                            Mod_Blocks.WATER_STRAINER.get()
                    ).build(null));

    public static final Supplier<BlockEntityType<BedrockExtractorBlockEntity>> BEDROCK_EXTRACTOR_BE =
            REGISTER_BLOCK_ENTITIES.register("bedrock_extractor",
                    () -> BlockEntityType.Builder.of(
                            BedrockExtractorBlockEntity::new,
                            Mod_Blocks.BEDROCK_EXTRACTOR.get()
                    ).build(null));

    public static final Supplier<BlockEntityType<ReverseMotorBlockEntity>> REVERSE_MOTOR_BE =
            REGISTER_BLOCK_ENTITIES.register("reverse_motor",
                    () -> BlockEntityType.Builder.of(
                            ReverseMotorBlockEntity::new,
                            Mod_Blocks.REVERSE_MOTOR.get()
                    ).build(null));

    public static final Supplier<BlockEntityType<HeatBurnerBlockEntity>> HEAT_BURNER_BE =
            REGISTER_BLOCK_ENTITIES.register("heat_burner",
                    () -> BlockEntityType.Builder.of(
                            HeatBurnerBlockEntity::new,
                            Mod_Blocks.HEAT_BURNER.get(),
                            Mod_Blocks.SUPERHEATED_HEAT_BURNER.get()
                    ).build(null));

    public static final Supplier<BlockEntityType<FurnaceGeneratorBlockEntity>> FURNACE_GENERATOR_BE =
            REGISTER_BLOCK_ENTITIES.register("furnace_generator",
                    () -> BlockEntityType.Builder.of(
                            FurnaceGeneratorBlockEntity::new,
                            Mod_Blocks.FURNACE_GENERATOR.get()
                    ).build(null));

    public static final Supplier<BlockEntityType<DieselGeneratorBlockEntity>> DIESEL_GENERATOR_BE =
            REGISTER_BLOCK_ENTITIES.register("diesel_generator",
                    () -> BlockEntityType.Builder.of(
                            DieselGeneratorBlockEntity::new,
                            Mod_Blocks.DIESEL_GENERATOR.get()
                    ).build(null));

    public static final Supplier<BlockEntityType<SolarPanelBlockEntity>> SOLAR_PANEL_BE =
            REGISTER_BLOCK_ENTITIES.register("solar_panel",
                    () -> BlockEntityType.Builder.of(
                            SolarPanelBlockEntity::new,
                            Mod_Blocks.SOLAR_PANEL.get()
                    ).build(null));

    public static final Supplier<BlockEntityType<HeatBatteryBlockEntity>> HEAT_BATTERY_BE =
            REGISTER_BLOCK_ENTITIES.register("heat_battery",
                    () -> BlockEntityType.Builder.of(
                            HeatBatteryBlockEntity::new,
                            Mod_Blocks.HEAT_BATTERY.get()
                    ).build(null));
}
