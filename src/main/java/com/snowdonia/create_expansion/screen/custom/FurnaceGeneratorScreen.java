package com.snowdonia.create_expansion.screen.custom;

import com.snowdonia.create_expansion.CreateExpansion;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public class FurnaceGeneratorScreen extends AbstractContainerScreen<FurnaceGeneratorMenu> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateExpansion.MOD_ID, "textures/gui/furnace_generator.png");

    // Burn-progress flame above the fuel slot, exactly like the vanilla furnace: the lit-flame
    // graphic lives at (176, 0) in the texture (14x14) and burns down as the item is consumed.
    private static final int FLAME_X = 80;
    private static final int FLAME_Y = 36;
    private static final int FLAME_SIZE = 14;
    private static final int FLAME_U = 176;
    private static final int FLAME_V = 0;

    public FurnaceGeneratorScreen(FurnaceGeneratorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        int x = (this.width - this.imageWidth) / 2;
        int y = (this.height - this.imageHeight) / 2;
        guiGraphics.blit(TEXTURE, x, y, 0, 0, this.imageWidth, this.imageHeight);

        // Reveal the bottom portion of the lit-flame graphic, shrinking as the item burns down.
        int litHeight = this.menu.getScaledBurn(FLAME_SIZE);
        if (litHeight > 0) {
            guiGraphics.blit(TEXTURE,
                    x + FLAME_X, y + FLAME_Y + (FLAME_SIZE - litHeight),
                    FLAME_U, FLAME_V + (FLAME_SIZE - litHeight),
                    FLAME_SIZE, litHeight);
        }
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        this.renderTooltip(guiGraphics, mouseX, mouseY);
    }
}
