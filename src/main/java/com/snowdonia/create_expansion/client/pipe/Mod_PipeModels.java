package com.snowdonia.create_expansion.client.pipe;

import com.snowdonia.create_expansion.CreateExpansion;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ModelEvent;

import java.util.EnumMap;
import java.util.Map;

/**
 * Client-only wiring for the Heat Pipe's custom model:
 * <ul>
 *   <li>side-loads the {@code connection}/{@code rim}/{@code rim_connector} attachment models so
 *       they get baked, then</li>
 *   <li>wraps every baked Heat Pipe model with {@link HeatPipeAttachmentModel}, handing it the
 *       baked attachment models to draw.</li>
 * </ul>
 */
public class Mod_PipeModels {

    private static final String[] TYPES = {"connection", "rim", "rim_connector"};
    private static final ResourceLocation HEAT_PIPE = ResourceLocation.fromNamespaceAndPath(CreateExpansion.MOD_ID, "heat_pipe");
    private static final ModelResourceLocation CASING = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(CreateExpansion.MOD_ID, "block/heat_pipe/casing"));

    public static void register(IEventBus eventBus) {
        eventBus.addListener(Mod_PipeModels::onRegisterAdditional);
        eventBus.addListener(Mod_PipeModels::onModifyBakingResult);
    }

    private static ModelResourceLocation attachment(String type, Direction direction) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(
                CreateExpansion.MOD_ID, "block/heat_pipe/" + type + "/" + direction.getSerializedName()));
    }

    private static void onRegisterAdditional(ModelEvent.RegisterAdditional event) {
        for (String type : TYPES) {
            for (Direction direction : Direction.values()) {
                event.register(attachment(type, direction));
            }
        }
        event.register(CASING);
    }

    private static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        Map<ModelResourceLocation, BakedModel> models = event.getModels();

        Map<Direction, BakedModel> connection = new EnumMap<>(Direction.class);
        Map<Direction, BakedModel> rim = new EnumMap<>(Direction.class);
        Map<Direction, BakedModel> rimConnector = new EnumMap<>(Direction.class);
        for (Direction direction : Direction.values()) {
            connection.put(direction, models.get(attachment("connection", direction)));
            rim.put(direction, models.get(attachment("rim", direction)));
            rimConnector.put(direction, models.get(attachment("rim_connector", direction)));
        }

        BakedModel casing = models.get(CASING);

        // Wrap every baked variant of the heat pipe block (and its item) with the attachment model.
        for (Map.Entry<ModelResourceLocation, BakedModel> entry : models.entrySet()) {
            if (entry.getKey().id().equals(HEAT_PIPE)) {
                entry.setValue(new HeatPipeAttachmentModel(entry.getValue(), connection, rim, rimConnector, casing));
            }
        }
    }
}
