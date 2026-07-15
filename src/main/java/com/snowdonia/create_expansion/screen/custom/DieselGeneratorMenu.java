package com.snowdonia.create_expansion.screen.custom;

import com.snowdonia.create_expansion.block.Mod_Blocks;
import com.snowdonia.create_expansion.block.entity.custom.DieselGeneratorBlockEntity;
import com.snowdonia.create_expansion.screen.Mod_Menus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;

public class DieselGeneratorMenu extends AbstractContainerMenu {

    private final ContainerLevelAccess access;
    private final DieselGeneratorBlockEntity blockEntity;

    // Client-side constructor: the block position is read back out of the network buffer, and the tank
    // is read live from the (client-synced) block entity.
    public DieselGeneratorMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, getBlockEntity(playerInventory, extraData));
    }

    // Server-side constructor.
    public DieselGeneratorMenu(int containerId, Inventory playerInventory, DieselGeneratorBlockEntity blockEntity) {
        super(Mod_Menus.DIESEL_GENERATOR_MENU.get(), containerId);
        this.blockEntity = blockEntity;
        this.access = ContainerLevelAccess.create(blockEntity.getLevel(), blockEntity.getBlockPos());

        addPlayerInventory(playerInventory);
        addPlayerHotbar(playerInventory);
    }

    /** The fluid currently in the tank (empty if none) - read live from the block entity. */
    public FluidStack getFluidStack() {
        return blockEntity.getFluidTank().getFluid();
    }

    /** Millibuckets of fuel currently stored. */
    public int getFluidAmount() {
        return blockEntity.getFluidTank().getFluidAmount();
    }

    /** The tank's capacity in millibuckets. */
    public int getFluidCapacity() {
        return blockEntity.getFluidTank().getCapacity();
    }

    private static DieselGeneratorBlockEntity getBlockEntity(Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        BlockPos pos = extraData.readBlockPos();
        BlockEntity blockEntity = playerInventory.player.level().getBlockEntity(pos);
        if (blockEntity instanceof DieselGeneratorBlockEntity generator) {
            return generator;
        }
        throw new IllegalStateException("No Diesel Generator block entity at " + pos);
    }

    private void addPlayerInventory(Inventory playerInventory) {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
    }

    private void addPlayerHotbar(Inventory playerInventory) {
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
        }
    }

    // No machine slots to shift items into (the fuel is a fluid), so shift-click does nothing.
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(this.access, player, Mod_Blocks.DIESEL_GENERATOR.get());
    }
}
