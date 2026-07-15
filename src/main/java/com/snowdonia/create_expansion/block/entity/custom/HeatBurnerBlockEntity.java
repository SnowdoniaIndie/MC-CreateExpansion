package com.snowdonia.create_expansion.block.entity.custom;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.simibubi.create.foundation.utility.CreateLang;
import com.snowdonia.create_expansion.block.custom.HeatBurner;
import com.snowdonia.create_expansion.block.entity.Mod_BlockEntities;
import com.snowdonia.create_expansion.heat.HeatConsumer;
import com.snowdonia.create_expansion.heat.HeatIcons;
import com.snowdonia.create_expansion.heat.HeatNetworkManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * The consumer end of the heating network. It draws a fixed {@link #consumptionRate()} HU/tick; the
 * network compares total production against total consumption and calls {@link #setPowered(boolean)}
 * each tick. While the network can cover its demand the burner warms up 1 degC/tick; once its
 * {@link #temperature} reaches the tier's activation point it goes <em>active</em> and sets its
 * {@code blaze} property to the tier's lit level (so a Basin above sees a lit Blaze Burner). Below that
 * it is <em>inactive</em> (warming up), and when the network can't cover demand it goes cold again
 * ("Not enough heat").
 */
public class HeatBurnerBlockEntity extends BlockEntity implements HeatConsumer, IHaveGoggleInformation {

    /** Current temperature in degC: rises while powered and cools at the same rate when the network drops it. */
    private int temperature = 0;
    /** Last temperature pushed to clients, so the goggle sync only fires on change. */
    private int lastSyncedTemperature = -1;
    /** How often (in ticks) the temperature readout is pushed to nearby clients for the goggle overlay. */
    private static final int SYNC_INTERVAL = 10;

    public HeatBurnerBlockEntity(BlockPos pos, BlockState blockState) {
        super(Mod_BlockEntities.HEAT_BURNER_BE.get(), pos, blockState);
    }

    @Override
    public int consumptionRate() {
        return getBlockState().getBlock() instanceof HeatBurner burner
                ? burner.costPerTick()
                : HeatBurner.STANDARD_COST_PER_TICK;
    }

    private int heatUpRate() {
        return getBlockState().getBlock() instanceof HeatBurner burner
                ? burner.heatUpRate()
                : HeatBurner.STANDARD_HEAT_UP_RATE;
    }

    private int maxTemperature() {
        return getBlockState().getBlock() instanceof HeatBurner burner
                ? burner.maxTemperature()
                : HeatBurner.STANDARD_MAX_TEMPERATURE;
    }

    /** The blaze level this burner should show at the given temperature (none / kindled / seething). */
    private HeatLevel heatLevelFor(int temperature) {
        return getBlockState().getBlock() instanceof HeatBurner burner
                ? burner.heatLevelFor(temperature)
                : HeatLevel.NONE;
    }

    // The network calls this each tick with its run/no-run verdict. While it can cover our demand the
    // burner warms up; once it reaches the kindled/seething temperatures it lights its blaze (heating a
    // Basin above). If the network can't cover us the burner cools back down at the same rate.
    @Override
    public void setPowered(boolean powered) {
        int rate = heatUpRate();
        int newTemperature = powered
                ? Math.min(temperature + rate, maxTemperature())
                : Math.max(temperature - rate, 0);
        if (newTemperature != temperature) {
            temperature = newTemperature;
            setChanged();
        }

        HeatLevel desiredBlaze = heatLevelFor(temperature);

        BlockState state = getBlockState();
        boolean poweredChanged = state.hasProperty(HeatBurner.POWERED)
                && state.getValue(HeatBurner.POWERED) != powered;
        boolean blazeChanged = state.getValue(BlazeBurnerBlock.HEAT_LEVEL) != desiredBlaze;
        if (poweredChanged || blazeChanged) {
            level.setBlock(worldPosition, state
                    .setValue(HeatBurner.POWERED, powered)
                    .setValue(BlazeBurnerBlock.HEAT_LEVEL, desiredBlaze), Block.UPDATE_ALL);
        }

        // Push the temperature reading to nearby clients for the goggle overlay, throttled and on change.
        if (!level.isClientSide && level.getGameTime() % SYNC_INTERVAL == 0 && temperature != lastSyncedTemperature) {
            lastSyncedTemperature = temperature;
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    // Join / leave the heat network as the block entity loads and is removed.
    @Override
    public void onLoad() {
        super.onLoad();
        markNetworkDirty();
    }

    @Override
    public void setRemoved() {
        markNetworkDirty();
        super.setRemoved();
    }

    private void markNetworkDirty() {
        HeatNetworkManager manager = HeatNetworkManager.get(level);
        if (manager != null) {
            manager.markDirty(worldPosition);
        }
    }

    // ----- Saving / loading -----

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Temperature", temperature);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        temperature = tag.getInt("Temperature");
    }

    // ----- Client sync (for the goggle overlay's temperature readout) -----

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    // ----- Goggle overlay -----

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        CreateLang.text(getBlockState().getBlock().getName().getString())
                .style(ChatFormatting.WHITE)
                .forGoggles(tooltip);

        // Same as the generator: when the network can't cover our demand, lead with "Not enough heat".
        boolean powered = getBlockState().hasProperty(HeatBurner.POWERED)
                && getBlockState().getValue(HeatBurner.POWERED);
        if (!powered) {
            CreateLang.text("Not enough heat")
                    .style(ChatFormatting.RED)
                    .forGoggles(tooltip, 1);
        }

        // State + temperature line, labelled and coloured to match: "Cool" (white) while warming up,
        // "Heated" (orange) once kindled, "Superheated" (bright blue) once seething.
        HeatLevel heatLevel = getBlockState().getValue(BlazeBurnerBlock.HEAT_LEVEL);
        String stateLabel = switch (heatLevel) {
            case SEETHING -> "Superheated";
            case NONE -> "Cool";
            default -> "Heated";
        };
        ChatFormatting stateColour = switch (heatLevel) {
            case SEETHING -> ChatFormatting.AQUA;
            case NONE -> ChatFormatting.WHITE;
            default -> ChatFormatting.GOLD;
        };
        CreateLang.text(stateLabel + " : " + temperature + " / " + maxTemperature() + "°C")
                .style(stateColour)
                .forGoggles(tooltip, 1);

        CreateLang.text("Consuming " + consumptionRate() + " ")
                .style(ChatFormatting.GOLD)
                .add(HeatIcons.flame())
                .forGoggles(tooltip, 1);
        return true;
    }
}
