package com.snowdonia.create_expansion.heat;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

/**
 * Inline icon glyphs for the goggle overlay, drawn from the {@code create_expansion:icons} bitmap font
 * (see {@code assets/create_expansion/font/icons.json}). Each icon is a private-use codepoint rendered
 * in that font, so it can be appended into a normal text tooltip line.
 */
public final class HeatIcons {

    // U+E000 maps to the flame glyph (textures/font/flame.png) in the icons font.
    private static final String FLAME_CHAR = Character.toString(0xE000);
    private static final ResourceLocation ICON_FONT =
            ResourceLocation.fromNamespaceAndPath("create_expansion", "icons");

    /** The flame icon as a component. Pinned to white so it doesn't inherit the surrounding text colour
     * (the glyph texture is multiplied by the text colour, so white shows the PNG's true colours). */
    public static MutableComponent flame() {
        return Component.literal(FLAME_CHAR).withStyle(style -> style.withFont(ICON_FONT).withColor(0xFFFFFF));
    }

    private HeatIcons() {
    }
}
