package com.snowdonia.create_expansion.screen.custom;

import com.snowdonia.create_expansion.block.Mod_Blocks;
import com.snowdonia.create_expansion.block.entity.custom.FurnaceGeneratorBlockEntity;
import com.snowdonia.create_expansion.screen.Mod_Menus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

public class FurnaceGeneratorMenu extends AbstractContainerMenu {

    private static final int FUEL_SLOT_COUNT = 1;

    private final ContainerLevelAccess access;
    private final ContainerData data;

    // Client-side constructor: the block position is read back out of the network buffer, and a
    // blank ContainerData is created (the server syncs the real fuel level into it).
    public FurnaceGeneratorMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, getBlockEntity(playerInventory, extraData), new SimpleContainerData(2));
    }

    // Server-side constructor.
    public FurnaceGeneratorMenu(int containerId, Inventory playerInventory, FurnaceGeneratorBlockEntity blockEntity, ContainerData data) {
        super(Mod_Menus.FURNACE_GENERATOR_MENU.get(), containerId);
        this.access = ContainerLevelAccess.create(blockEntity.getLevel(), blockEntity.getBlockPos());
        this.data = data;

        // The single fuel slot (its handler only accepts furnace fuel), placed where the vanilla
        // furnace draws its fuel slot.
        IItemHandler handler = blockEntity.getFuelHandler();
        this.addSlot(new SlotItemHandler(handler, 0, 80, 53));

        addPlayerInventory(playerInventory);
        addPlayerHotbar(playerInventory);

        // Sync the current item's burn progress (index 0 = remaining, 1 = total) to the open screen.
        addDataSlots(data);
    }

    // ContainerData syncs each value as a 16-bit short, so reinterpret it as unsigned (0..65535).
    private int unsigned(int index) {
        return data.get(index) & 0xFFFF;
    }

    /** How much of the current fuel item's burn is left, scaled to a pixel height, for the flame. */
    public int getScaledBurn(int pixels) {
        int total = unsigned(1);
        return total == 0 ? 0 : unsigned(0) * pixels / total;
    }

    private static FurnaceGeneratorBlockEntity getBlockEntity(Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        BlockPos pos = extraData.readBlockPos();
        BlockEntity blockEntity = playerInventory.player.level().getBlockEntity(pos);
        if (blockEntity instanceof FurnaceGeneratorBlockEntity generator) {
            return generator;
        }
        throw new IllegalStateException("No Furnace Generator block entity at " + pos);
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

    // Shift-click: move fuel between the slot and the player inventory. The fuel slot only accepts
    // fuel (enforced by the slot's mayPlace), so non-fuel items simply won't move into it.
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack quickMoved = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot.hasItem()) {
            ItemStack rawStack = slot.getItem();
            quickMoved = rawStack.copy();
            if (index < FUEL_SLOT_COUNT) {
                // Out of the fuel slot into the player's inventory.
                if (!this.moveItemStackTo(rawStack, FUEL_SLOT_COUNT, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                // Player inventory into the fuel slot.
                if (!this.moveItemStackTo(rawStack, 0, FUEL_SLOT_COUNT, false)) {
                    return ItemStack.EMPTY;
                }
            }

            if (rawStack.isEmpty()) {
                slot.set(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }
        return quickMoved;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(this.access, player, Mod_Blocks.FURNACE_GENERATOR.get());
    }
}
