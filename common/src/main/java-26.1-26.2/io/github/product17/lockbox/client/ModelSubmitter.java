package io.github.product17.lockbox.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.state.ChestRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Minecraft 26.1 and 26.2 take the block breaking overlay together with the model. */
final class ModelSubmitter {
    static void submit(SubmitNodeCollector collector, ModelPart model, PoseStack pose, RenderType type,
                       ChestRenderState state) {
        collector.submitModelPart(model, pose, type, state.lightCoords, OverlayTexture.NO_OVERLAY, null, -1,
                state.breakProgress);
    }

    private ModelSubmitter() {}
}
