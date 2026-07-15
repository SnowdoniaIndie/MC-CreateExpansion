package com.snowdonia.create_expansion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.snowdonia.create_expansion.block.custom.HeatBatteryBlock;
import com.snowdonia.create_expansion.block.entity.custom.HeatBatteryBlockEntity;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Draws the Heat Battery's charge needle on its front face, the same way Create draws the Steam Tank's
 * boiler gauge: the needle is a separate partial model (not in the blockstate) that this renderer
 * transforms every frame from the synced charge.
 *
 * <p>The sweep mirrors Create's boiler dial ({@code rotateXDegrees(-145 * progress + 90)}) but over a
 * full {@link #SWEEP_DEGREES}: empty points one way, full the other, passing straight up at half.
 *
 * <p>Note this deliberately does <em>not</em> bail out on {@code VisualizationManager} the way Create's
 * GaugeRenderer does - that early return is only correct because Create also registers a Flywheel visual
 * to take over. We register no visual for the battery, so this renderer must always run.
 */
public class HeatBatteryRenderer implements BlockEntityRenderer<HeatBatteryBlockEntity> {

    /** Total arc the needle sweeps between empty and full. Create's steam tank uses 145; flip the sign
     *  of the {@code -SWEEP_DEGREES * fill} term below to mirror which end is "empty". */
    private static final float SWEEP_DEGREES = 180f;
    /** Angle at empty (fill = 0); the needle ends at START - SWEEP when full. */
    private static final float START_DEGREES = 90f;
    /** Needle pivot: just inside the needle's base in the model, centred in depth. Keep this in step with
     *  the needle's base y in {@code block/heat_battery/indicator.json} or it will swing off-centre. */
    private static final float PIVOT_Y = 6.5f / 16f;
    private static final float PIVOT_Z = 8f / 16f;

    public HeatBatteryRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(HeatBatteryBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
                       int light, int overlay) {
        BlockState state = be.getBlockState();
        if (!state.hasProperty(HeatBatteryBlock.FACING)) {
            return;
        }

        // Charge is inherently gradual (16 HU/tick into 128000), so it needs no easing/interpolation.
        float fill = Mth.clamp(be.stored() / (float) HeatBatteryBlockEntity.CAPACITY, 0.0F, 1.0F);
        Direction facing = state.getValue(HeatBatteryBlock.FACING);

        CachedBuffers.partial(Mod_PartialModels.HEAT_BATTERY_INDICATOR, state)
                // Bring the east-authored needle round onto the block's front face (Create's formula).
                .rotateCentered((float) ((-facing.toYRot() - 90) / 180 * Math.PI), Direction.UP)
                // Move the pivot to the origin, sweep, then move it back.
                .translate(0, PIVOT_Y, PIVOT_Z)
                .rotateXDegrees(-SWEEP_DEGREES * fill + START_DEGREES)
                .translate(0, -PIVOT_Y, -PIVOT_Z)
                .light(light)
                .renderInto(ms, buffer.getBuffer(RenderType.cutout()));
    }
}
