package com.snowdonia.create_expansion.client.pipe;

import com.snowdonia.create_expansion.block.custom.HeatPipeBlock;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Wraps the baked pipe core model and appends per-face attachment quads at render time,
 * the same way Create's PipeAttachmentModel does:
 * <ul>
 *   <li>a face connected to another pipe gets a {@code connection} arm;</li>
 *   <li>a face connected to a machine, or dead-ending, gets a {@code rim} (rim_connector + rim);</li>
 *   <li>a junction with more than two connections around an axis (a T or cross) also gets the
 *       {@code casing} cube in the middle.</li>
 * </ul>
 * The choices are computed from the actual neighbours in {@link #getModelData} and emitted in
 * {@link #getQuads}.
 */
public class HeatPipeAttachmentModel extends BakedModelWrapper<BakedModel> {

    private enum Attachment { NONE, CONNECTION, RIM }

    private record PipeRenderData(Attachment[] attachments, boolean encased) {
    }

    private static final ModelProperty<PipeRenderData> DATA = new ModelProperty<>();

    private final Map<Direction, BakedModel> connection;
    private final Map<Direction, BakedModel> rim;
    private final Map<Direction, BakedModel> rimConnector;
    private final BakedModel casing;

    public HeatPipeAttachmentModel(BakedModel original,
                                   Map<Direction, BakedModel> connection,
                                   Map<Direction, BakedModel> rim,
                                   Map<Direction, BakedModel> rimConnector,
                                   BakedModel casing) {
        super(original);
        this.connection = connection;
        this.rim = rim;
        this.rimConnector = rimConnector;
        this.casing = casing;
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData modelData) {
        Attachment[] attachments = new Attachment[6];
        for (Direction direction : Direction.values()) {
            attachments[direction.get3DDataValue()] = computeAttachment(level, pos, state, direction);
        }
        return modelData.derive().with(DATA, new PipeRenderData(attachments, shouldDrawCasing(state))).build();
    }

    private static boolean isOpen(BlockState state, Direction direction) {
        BooleanProperty property = PipeBlock.PROPERTY_BY_DIRECTION.get(direction);
        return state.hasProperty(property) && state.getValue(property);
    }

    private static Attachment computeAttachment(BlockAndTintGetter level, BlockPos pos, BlockState state, Direction direction) {
        if (!isOpen(state, direction)) {
            return Attachment.NONE; // side is closed in the pipe shape
        }
        // Open side: another pipe -> flush connection; anything else (machine / dead end) -> rim.
        BlockState neighbour = level.getBlockState(pos.relative(direction));
        return neighbour.getBlock() instanceof HeatPipeBlock ? Attachment.CONNECTION : Attachment.RIM;
    }

    // True when any axis has more than two open sides perpendicular to it (a T / cross junction),
    // which is where Create draws the central casing cube.
    private static boolean shouldDrawCasing(BlockState state) {
        for (Direction.Axis axis : Direction.Axis.values()) {
            int perpendicularConnections = 0;
            for (Direction direction : Direction.values()) {
                if (direction.getAxis() != axis && isOpen(state, direction)) {
                    perpendicularConnections++;
                }
            }
            if (perpendicularConnections > 2) {
                return true;
            }
        }
        return false;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand,
                                    ModelData data, @Nullable RenderType renderType) {
        List<BakedQuad> quads = new ArrayList<>(super.getQuads(state, side, rand, data, renderType));
        PipeRenderData pipeData = data.get(DATA);
        if (pipeData == null) {
            return quads; // no world context (e.g. item) -> core only
        }
        for (Direction direction : Direction.values()) {
            switch (pipeData.attachments()[direction.get3DDataValue()]) {
                case CONNECTION -> append(quads, connection.get(direction), state, side, rand, data, renderType);
                case RIM -> {
                    append(quads, rimConnector.get(direction), state, side, rand, data, renderType);
                    append(quads, rim.get(direction), state, side, rand, data, renderType);
                }
                default -> { /* NONE: nothing */ }
            }
        }
        if (pipeData.encased()) {
            append(quads, casing, state, side, rand, data, renderType);
        }
        return quads;
    }

    private static void append(List<BakedQuad> out, @Nullable BakedModel model, @Nullable BlockState state,
                               @Nullable Direction side, RandomSource rand, ModelData data, @Nullable RenderType renderType) {
        if (model != null) {
            out.addAll(model.getQuads(state, side, rand, data, renderType));
        }
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        // Core and every attachment/casing model use cutout_mipped, so report that for the whole pipe.
        return ChunkRenderTypeSet.of(RenderType.cutoutMipped());
    }
}
