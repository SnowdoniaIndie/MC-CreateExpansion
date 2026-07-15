package com.snowdonia.create_expansion.block.entity.custom;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.utility.CreateLang;
import com.snowdonia.create_expansion.block.custom.DieselGeneratorBlock;
import com.snowdonia.create_expansion.block.entity.Mod_BlockEntities;
import com.snowdonia.create_expansion.fuel.DieselFuel;
import com.snowdonia.create_expansion.fuel.DieselFuels;
import com.snowdonia.create_expansion.heat.HeatIcons;
import com.snowdonia.create_expansion.heat.HeatNetworkManager;
import com.snowdonia.create_expansion.heat.HeatPowerDisplay;
import com.snowdonia.create_expansion.heat.HeatSource;
import com.snowdonia.create_expansion.screen.custom.DieselGeneratorMenu;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * A liquid-fuelled heat source. It stores up to {@link #TANK_CAPACITY} mb of fuel in an internal tank
 * and, while it holds any, burns it at the fuel's rate to produce heat for its network. Which fluids
 * count as fuel - and how fast they burn / how much heat they give - is data-driven via the
 * {@code create_expansion:diesel_fuel} registry (see {@link DieselFuels}), so it accepts any fluid tag a
 * pack or other mod registers. Fuel goes in via a lava bucket (right-click) or a fluid pipe.
 */
public class DieselGeneratorBlockEntity extends BlockEntity implements MenuProvider, HeatSource, HeatPowerDisplay, IHaveGoggleInformation {

    /** Internal tank capacity in mb. */
    public static final int TANK_CAPACITY = 4000;
    /** How often (in ticks) the tank level is pushed to nearby clients for the goggle / GUI gauge. */
    private static final int SYNC_INTERVAL = 10;

    private int lastSyncedAmount = -1;

    // Fractional millibuckets "owed" but not yet drained, so a burn_rate below 1 mb/tick works: each tick
    // adds burn_rate here and only whole millibuckets are actually pulled from the tank. Saved so a slow
    // burn doesn't get a free partial mb every time the block reloads.
    private double burnBuffer = 0.0;

    // Accepts any fluid registered as a diesel fuel (usually via a c: tag); a bucket or pipe fills it.
    private final FluidTank tank = new FluidTank(TANK_CAPACITY,
            fluidStack -> level != null && DieselFuels.isFuel(level.registryAccess(), fluidStack)) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };

    public DieselGeneratorBlockEntity(BlockPos pos, BlockState blockState) {
        super(Mod_BlockEntities.DIESEL_GENERATOR_BE.get(), pos, blockState);
    }

    // ----- Menu (right-click GUI) -----

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.create_expansion.diesel_generator");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new DieselGeneratorMenu(containerId, playerInventory, this);
    }

    /** The internal fuel tank, exposed to fluid pipes and the menu. */
    public FluidTank getFluidTank() {
        return tank;
    }

    /** The fuel entry for whatever's currently in the tank, if it holds a registered fuel. */
    private Optional<DieselFuel> currentFuel() {
        return level == null ? Optional.empty() : DieselFuels.find(level.registryAccess(), tank.getFluid());
    }

    /** HU produced per tick right now: the current fuel's output while the tank holds any, else 0. */
    @Override
    public int productionRate() {
        return tank.isEmpty() ? 0 : currentFuel().map(DieselFuel::heat).orElse(0);
    }

    // The network calls this each tick with its run/no-run verdict; it drives the connector colour.
    @Override
    public void setNetworkPowered(boolean powered) {
        BlockState state = getBlockState();
        if (state.hasProperty(DieselGeneratorBlock.POWERED) && state.getValue(DieselGeneratorBlock.POWERED) != powered) {
            level.setBlock(worldPosition, state.setValue(DieselGeneratorBlock.POWERED, powered), Block.UPDATE_ALL);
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

    // Burns fuel while the tank holds any (heat is produced whether the network uses it or not), keeps the
    // LIT property in step for the texture + flame, and throttles the tank readout out to nearby clients.
    public static void serverTick(Level level, BlockPos pos, BlockState state, DieselGeneratorBlockEntity be) {
        boolean burning = false;
        if (!be.tank.isEmpty()) {
            Optional<DieselFuel> fuel = DieselFuels.find(level.registryAccess(), be.tank.getFluid());
            if (fuel.isPresent()) {
                // Accumulate this tick's (possibly fractional) burn, then drain only whole millibuckets.
                be.burnBuffer += fuel.get().burnRate();
                int toDrain = (int) be.burnBuffer;
                if (toDrain > 0) {
                    be.tank.drain(toDrain, IFluidHandler.FluidAction.EXECUTE);
                    be.burnBuffer -= toDrain;
                }
                burning = true;
            } else {
                be.burnBuffer = 0.0; // holding a non-fuel: nothing to carry over.
            }
        } else {
            be.burnBuffer = 0.0; // empty tank: reset so a refill starts clean.
        }

        if (state.hasProperty(DieselGeneratorBlock.LIT) && state.getValue(DieselGeneratorBlock.LIT) != burning) {
            level.setBlock(pos, state.setValue(DieselGeneratorBlock.LIT, burning), Block.UPDATE_ALL);
        }

        int amount = be.tank.getFluidAmount();
        if (level.getGameTime() % SYNC_INTERVAL == 0 && amount != be.lastSyncedAmount) {
            be.lastSyncedAmount = amount;
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    // ----- Goggle overlay -----

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        CreateLang.text("Diesel Generator")
                .style(ChatFormatting.WHITE)
                .forGoggles(tooltip);

        boolean powered = getBlockState().hasProperty(DieselGeneratorBlock.POWERED)
                && getBlockState().getValue(DieselGeneratorBlock.POWERED);
        // First line only appears when disabled (the network can't cover its demand).
        if (!powered) {
            CreateLang.text("Not enough heat")
                    .style(ChatFormatting.RED)
                    .forGoggles(tooltip, 1);
        }

        // Second line is the generator's own production status (the current fuel's output).
        int output = productionRate();
        if (output > 0) {
            CreateLang.text("Producing " + output + " ")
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

    // ----- Client sync (the goggle + GUI read the synced tank) -----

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
        tag.put("Tank", tank.writeToNBT(registries, new CompoundTag()));
        tag.putDouble("BurnBuffer", burnBuffer);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Tank")) {
            tank.readFromNBT(registries, tag.getCompound("Tank"));
        }
        burnBuffer = tag.getDouble("BurnBuffer");
    }
}
