package io.github.product17.lockbox.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.state.ChestRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Minecraft 26.3 and 26.4 take the block breaking overlay separately from the model. */
final class ModelSubmitter {
    static void submit(SubmitNodeCollector collector, ModelPart model, PoseStack pose, RenderType type,
                       ChestRenderState state) {
        collector.submitModelPart(model, pose, type, state.lightCoords, OverlayTexture.NO_OVERLAY, null);
        if (state.breakProgress != null) {
            collector.order(1).submitCrumblingOverlay(model, pose, type, state.lightCoords,
                    OverlayTexture.NO_OVERLAY, -1, state.breakProgress);
        }
    }

    private ModelSubmitter() {}
}
