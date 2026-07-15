package com.snowdonia.create_expansion.screen.custom;

import com.snowdonia.create_expansion.CreateExpansion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

public class DieselGeneratorScreen extends AbstractContainerScreen<DieselGeneratorMenu> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateExpansion.MOD_ID, "textures/gui/diesel_generator.png");

    // The tank gauge drawn in the GUI texture (used for the hover tooltip).
    private static final int GAUGE_X = 79;
    private static final int GAUGE_Y = 16;
    private static final int GAUGE_WIDTH = 18;
    private static final int GAUGE_HEIGHT = 54;
    // The fluid fill sits 1px inside the gauge on every side.
    private static final int FLUID_X = GAUGE_X + 1;
    private static final int FLUID_Y = GAUGE_Y + 1;
    private static final int FLUID_WIDTH = GAUGE_WIDTH - 2;
    private static final int FLUID_HEIGHT = GAUGE_HEIGHT - 2;

    public DieselGeneratorScreen(DieselGeneratorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        guiGraphics.blit(TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight);
        renderFluid(guiGraphics);
    }

    // Draws the tank contents as the fluid's own (animated) sprite, tiled and filling from the bottom.
    private void renderFluid(GuiGraphics guiGraphics) {
        FluidStack fluid = this.menu.getFluidStack();
        int capacity = this.menu.getFluidCapacity();
        if (fluid.isEmpty() || capacity <= 0) {
            return;
        }
        int fillHeight = this.menu.getFluidAmount() * FLUID_HEIGHT / capacity;
        if (fillHeight <= 0) {
            return;
        }

        int left = this.leftPos + FLUID_X;
        int bottom = this.topPos + FLUID_Y + FLUID_HEIGHT;
        int fillTop = bottom - fillHeight;

        IClientFluidTypeExtensions props = IClientFluidTypeExtensions.of(fluid.getFluid());
        TextureAtlasSprite sprite = Minecraft.getInstance()
                .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(props.getStillTexture(fluid));
        int tint = props.getTintColor(fluid);
        float r = ((tint >> 16) & 0xFF) / 255f;
        float g = ((tint >> 8) & 0xFF) / 255f;
        float b = (tint & 0xFF) / 255f;

        // Clip to the filled area, then tile the 16x16 sprite from the bottom up so the top clips cleanly.
        guiGraphics.enableScissor(left, fillTop, left + FLUID_WIDTH, bottom);
        for (int ty = bottom - 16; ty > fillTop - 16; ty -= 16) {
            for (int tx = left; tx < left + FLUID_WIDTH; tx += 16) {
                guiGraphics.blit(tx, ty, 0, 16, 16, sprite, r, g, b, 1.0f);
            }
        }
        guiGraphics.disableScissor();
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        this.renderTooltip(guiGraphics, mouseX, mouseY);

        // Hovering the tank shows the exact amount.
        if (this.isHovering(GAUGE_X, GAUGE_Y, GAUGE_WIDTH, GAUGE_HEIGHT, mouseX, mouseY)) {
            guiGraphics.renderTooltip(this.font,
                    Component.literal(this.menu.getFluidAmount() + " / " + this.menu.getFluidCapacity() + " mb"),
                    mouseX, mouseY);
        }
    }
}
