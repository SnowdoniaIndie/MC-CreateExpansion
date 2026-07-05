package com.snowdonia.create_expansion.block.entity.custom;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.utility.CreateLang;
import com.snowdonia.create_expansion.block.entity.Mod_BlockEntities;
import com.snowdonia.create_expansion.heat.HeatNetworkManager;
import com.snowdonia.create_expansion.heat.HeatSource;
import com.snowdonia.create_expansion.screen.custom.FurnaceGeneratorMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Turns furnace fuel into a heat production rate. While it has fuel it produces {@link #OUTPUT_PER_TICK}
 * HU/tick for its network - and it burns fuel to do so <em>whether or not</em> the network uses that
 * heat, so an over-supplied network wastes fuel (that's what makes batteries worth building later).
 * Each fuel item lasts for HU worth of ticks scaled by its furnace burn time (one coal =
 * {@link #HEAT_PER_COAL}).
 */
public class FurnaceGeneratorBlockEntity extends BlockEntity implements MenuProvider, HeatSource, IHaveGoggleInformation {

    /** Vanilla furnace burn time of one piece of coal (ticks) - the anchor for scaling fuel value. */
    private static final int COAL_BURN_TICKS = 1600;
    /** HU one piece of coal is worth; other fuels scale by their furnace burn time relative to this. */
    private static final int HEAT_PER_COAL = 1600;
    /** HU the generator produces per tick while burning; also sets how fast fuel burns. */
    private static final int OUTPUT_PER_TICK = 8;
    /** How often (in ticks) the burn readout is pushed to nearby clients for the goggle/GUI. */
    private static final int SYNC_INTERVAL = 10;

    private final ItemStackHandler fuel = new ItemStackHandler(1) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return isFuel(stack);
        }
    };

    // HU still to be produced from the fuel item currently burning (0 = not burning), and that
    // item's full value (kept so the GUI's burn-progress flame knows the fraction remaining).
    private int burnHeatRemaining = 0;
    private int burnHeatTotal = 0;
    // Client-render bookkeeping: the last value we synced, so we only send on change.
    private int lastSyncedBurn = -1;

    // Syncs the current item's burn progress to the open GUI: index 0 = remaining, 1 = total.
    private final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> burnHeatRemaining;
                case 1 -> burnHeatTotal;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> burnHeatRemaining = value;
                case 1 -> burnHeatTotal = value;
            }
        }

        @Override
        public int getCount() {
            return 2;
        }
    };

    public FurnaceGeneratorBlockEntity(BlockPos pos, BlockState blockState) {
        super(Mod_BlockEntities.FURNACE_GENERATOR_BE.get(), pos, blockState);
    }

    // ----- Menu (right-click GUI) -----

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.create_expansion.furnace_generator");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new FurnaceGeneratorMenu(containerId, playerInventory, this, dataAccess);
    }

    /** Any item a furnace would accept as fuel. */
    public static boolean isFuel(ItemStack stack) {
        return fuelValue(stack) > 0;
    }

    /** HU an item is worth: its furnace burn time scaled so one coal is worth the configured amount. */
    private static int fuelValue(ItemStack stack) {
        int burnTime = stack.getBurnTime(RecipeType.SMELTING);
        if (burnTime <= 0) {
            return 0;
        }
        return (int) ((long) burnTime * HEAT_PER_COAL / COAL_BURN_TICKS);
    }

    /** Exposed to hoppers/pipes so fuel can be fed in automatically. */
    public ItemStackHandler getFuelHandler() {
        return fuel;
    }

    /**
     * HU produced per tick while burning. Also sets how fast fuel burns: an item worth V HU lasts
     * V / this ticks (at 8/tick a 1600 HU coal burns over 200 ticks).
     */
    private int outputPerTick() {
        return OUTPUT_PER_TICK;
    }

    /** HU this generator produces per tick right now: its output rate while it has fuel, else 0. */
    @Override
    public int productionRate() {
        boolean fuelled = burnHeatRemaining > 0 || fuelValue(fuel.getStackInSlot(0)) > 0;
        return fuelled ? OUTPUT_PER_TICK : 0;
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

    public static void serverTick(Level level, BlockPos pos, BlockState state, FurnaceGeneratorBlockEntity be) {
        boolean changed = false;

        // Always burn while fuelled - the heat is produced whether the network uses it or not. Load the
        // next item the moment the current one is spent (in the SAME tick) so production never gaps
        // between fuel items.
        if (be.burnHeatRemaining <= 0) {
            int value = fuelValue(be.fuel.getStackInSlot(0));
            if (value > 0) {
                be.fuel.extractItem(0, 1, false);
                be.burnHeatRemaining = value;
                be.burnHeatTotal = value;
                changed = true;
            }
        }

        if (be.burnHeatRemaining > 0) {
            // Spend this tick's worth of the burning item (a min() guard against the last partial tick).
            be.burnHeatRemaining -= Math.min(be.outputPerTick(), be.burnHeatRemaining);
            changed = true;
        }

        if (changed) {
            be.setChanged();
        }

        // Push the burn readout to clients (for the goggle overlay / GUI flame), throttled and on change.
        if (level.getGameTime() % SYNC_INTERVAL == 0 && be.burnHeatRemaining != be.lastSyncedBurn) {
            be.lastSyncedBurn = be.burnHeatRemaining;
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    // ----- Goggle overlay -----

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        CreateLang.text("Furnace Generator")
                .style(ChatFormatting.WHITE)
                .forGoggles(tooltip);
        boolean burning = productionRate() > 0;
        CreateLang.text(burning ? "Produces " + OUTPUT_PER_TICK + " HU/tick" : "No fuel")
                .style(burning ? ChatFormatting.GOLD : ChatFormatting.DARK_GRAY)
                .forGoggles(tooltip, 1);
        return true;
    }

    // ----- Client sync (for the goggle overlay) -----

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

    // ----- Saving / loading -----

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Fuel", fuel.serializeNBT(registries));
        tag.putInt("BurnHeat", burnHeatRemaining);
        tag.putInt("BurnTotal", burnHeatTotal);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Fuel")) {
            fuel.deserializeNBT(registries, tag.getCompound("Fuel"));
        }
        burnHeatRemaining = tag.getInt("BurnHeat");
        burnHeatTotal = tag.getInt("BurnTotal");
    }
}
