package com.snowdonia.create_expansion.block.entity.custom;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.utility.CreateLang;
import com.snowdonia.create_expansion.block.custom.HeatBatteryBlock;
import com.snowdonia.create_expansion.block.entity.Mod_BlockEntities;
import com.snowdonia.create_expansion.heat.HeatIcons;
import com.snowdonia.create_expansion.heat.HeatNetworkManager;
import com.snowdonia.create_expansion.heat.HeatStorage;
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
 * A heat buffer. Each tick the network stores its surplus here (up to {@link #TRANSFER_RATE} HU) and,
 * when the network is short, draws from here to cover the exact shortfall (again up to the rate) - but
 * only when the batteries can fully cover it, so a network that still can't run keeps its charge.
 * {@code LIT} tracks whether any charge is held, which drives the active vs inactive texture.
 */
public class HeatBatteryBlockEntity extends BlockEntity implements HeatStorage, IHaveGoggleInformation {

    /** Total HU it can hold. */
    public static final int CAPACITY = 128_000;
    /** Max HU/tick it can charge or discharge. */
    public static final int TRANSFER_RATE = 16;
    /** How often (in ticks) the stored amount is pushed to nearby clients for the goggle overlay. */
    private static final int SYNC_INTERVAL = 10;

    private int stored = 0;
    private int lastSyncedStored = -1;
    /** What the network moved this tick: >0 charging (consuming), <0 discharging (producing), 0 idle.
     *  Transient - the network sets it every tick; it rides the update packet purely for the goggle. */
    private int transfer = 0;
    private int lastSyncedTransfer = Integer.MIN_VALUE;

    public HeatBatteryBlockEntity(BlockPos pos, BlockState blockState) {
        super(Mod_BlockEntities.HEAT_BATTERY_BE.get(), pos, blockState);
    }

    // ----- HeatStorage -----

    @Override
    public int stored() {
        return stored;
    }

    @Override
    public int availableDischarge() {
        return Math.min(TRANSFER_RATE, stored);
    }

    @Override
    public int charge(int amount) {
        int accepted = Math.min(Math.min(amount, TRANSFER_RATE), CAPACITY - stored);
        if (accepted <= 0) {
            return 0;
        }
        setStored(stored + accepted);
        return accepted;
    }

    @Override
    public int discharge(int amount) {
        int supplied = Math.min(Math.min(amount, TRANSFER_RATE), stored);
        if (supplied <= 0) {
            return 0;
        }
        setStored(stored - supplied);
        return supplied;
    }

    // The network calls this every tick, after any charge/discharge, so it doubles as this block entity's
    // only per-tick heartbeat: it's where a settled value gets flushed to clients.
    @Override
    public void setTransfer(int amount) {
        transfer = amount;
        syncToClients();
    }

    // Change the stored amount and keep LIT (has-charge) in step. Syncing is left to setTransfer, which
    // runs once per tick after this.
    private void setStored(int value) {
        boolean hadCharge = stored > 0;
        stored = value;
        setChanged();
        boolean hasCharge = stored > 0;
        if (hadCharge != hasCharge) {
            updateLit(hasCharge);
        }
    }

    private void syncToClients() {
        if (level == null || level.isClientSide
                || (stored == lastSyncedStored && transfer == lastSyncedTransfer)) {
            return;
        }
        // A settled battery (idle, or sat at full/empty) must be pushed immediately rather than waiting for
        // the interval: those are exactly the moments the values stop changing, so a throttled sync would
        // leave clients stuck on the last interval's value - e.g. reading just short of full forever.
        boolean settled = transfer == 0 || stored == 0 || stored == CAPACITY;
        if (settled || level.getGameTime() % SYNC_INTERVAL == 0) {
            lastSyncedStored = stored;
            lastSyncedTransfer = transfer;
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private void updateLit(boolean lit) {
        BlockState state = getBlockState();
        if (state.hasProperty(HeatBatteryBlock.LIT) && state.getValue(HeatBatteryBlock.LIT) != lit) {
            level.setBlock(worldPosition, state.setValue(HeatBatteryBlock.LIT, lit), Block.UPDATE_ALL);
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

    // ----- Goggle overlay -----

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        CreateLang.text("Heat Battery")
                .style(ChatFormatting.WHITE)
                .forGoggles(tooltip);

        CreateLang.text("Stored " + stored + " / " + CAPACITY + " ")
                .style(stored > 0 ? ChatFormatting.GREEN : ChatFormatting.GRAY)
                .add(HeatIcons.flame())
                .forGoggles(tooltip, 1);

        // Current activity, in battery terms: charging draws from the network, discharging feeds it. Colours
        // still match the rest of the network (gold = taking heat, green = giving heat, grey = idle).
        if (transfer > 0) {
            CreateLang.text("Charging " + transfer + " ")
                    .style(ChatFormatting.GOLD)
                    .add(HeatIcons.flame())
                    .forGoggles(tooltip, 1);
        } else if (transfer < 0) {
            CreateLang.text("Discharging " + (-transfer) + " ")
                    .style(ChatFormatting.GREEN)
                    .add(HeatIcons.flame())
                    .forGoggles(tooltip, 1);
        } else {
            CreateLang.text("Inactive")
                    .style(ChatFormatting.GRAY)
                    .forGoggles(tooltip, 1);
        }
        return true;
    }

    // ----- Client sync (the goggle reads the synced amount) -----

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveAdditional(tag, registries);
        // Client-only: the per-tick rate drives the goggle's activity line, but it's recomputed every tick
        // by the network, so it rides the update packet without being written to disk.
        tag.putInt("Transfer", transfer);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    // ----- Saving / loading -----

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Stored", stored);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        stored = tag.getInt("Stored");
        // Present on the update packet, absent on disk (-> 0); the network sets the real value next tick.
        transfer = tag.getInt("Transfer");
    }
}
