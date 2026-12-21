package io.github.product17.lockbox.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.product17.lockbox.LockpickingSettings.Difficulty;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.ChestRenderer;
import net.minecraft.client.renderer.blockentity.state.ChestRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.level.block.state.properties.ChestType;

import java.util.Locale;
import java.util.Map;

public final class PadlockModel {
    private static final Map<Difficulty, Identifier> TEXTURES = Util.makeEnumMap(Difficulty.class, tier ->
            Identifier.parse("lockbox:textures/entity/padlock_" + tier.name().toLowerCase(Locale.ROOT) + ".png"));
    private static final Map<Difficulty, ModelPart> MODELS = Util.makeEnumMap(Difficulty.class, PadlockModel::bake);

    private static ModelPart bake(Difficulty tier) {
        var mesh = new MeshDefinition();
        var body = CubeListBuilder.create().texOffs(0, 0);
        switch (tier) {
            case NOVICE -> body.addBox(-4, -7, 0, 8, 7, 4);
            case APPRENTICE -> body.addBox(-5, -7, 0, 10, 6, 4)
                    .texOffs(0, 18).addBox(-4, -1, 0, 8, 1, 4)
                    .texOffs(0, 24).addBox(-4, -8, 0, 8, 1, 4);
            case JOURNEYMAN -> body.addBox(-5, -8, 0, 10, 8, 4);
            case EXPERT -> body.addBox(-5, -6, 0, 10, 6, 4)
                    .texOffs(0, 18).addBox(-4, -8, 0, 8, 2, 4)
                    .texOffs(0, 24).addBox(-3, -9, 0, 6, 1, 4);
            case MASTER -> body.addBox(-5, -7, 0, 10, 6, 4)
                    .texOffs(0, 18).addBox(-6, -1, 0, 12, 1, 4)
                    .texOffs(0, 24).addBox(-6, -9, 0, 12, 2, 4);
        }
        mesh.getRoot().addOrReplaceChild("padlock", body
                .texOffs(0, 12).addBox(-4, 0, 1, 2, 4, 2)
                .texOffs(0, 12).addBox(2, 0, 1, 2, 4, 2)
                .texOffs(8, 12).addBox(-3, 4, 1, 6, 2, 2), PartPose.ZERO);
        return LayerDefinition.create(mesh, 32, 32).bakeRoot();
    }

    public static void position(PoseStack pose, Direction facing, ChestType type) {
        pose.mulPose(ChestRenderer.modelTransformation(facing));
        // In vanilla's south-facing model the right half's latch ends at the +X seam.
        pose.translate(type == ChestType.SINGLE ? .5f : 1, 8.5f / 16, 15.25f / 16);
        pose.scale(.5f, .5f, .5f);
    }

    public static void submit(Difficulty tier, ChestRenderState state, PoseStack pose, SubmitNodeCollector collector) {
        pose.pushPose();
        position(pose, state.facing, state.type);
        var model = MODELS.get(tier);
        var renderType = RenderTypes.entitySolid(TEXTURES.get(tier));
        collector.submitModelPart(model, pose, renderType, state.lightCoords, OverlayTexture.NO_OVERLAY, null);
        if (state.breakProgress != null) {
            collector.order(1).submitCrumblingOverlay(model, pose, renderType, state.lightCoords,
                    OverlayTexture.NO_OVERLAY, -1, state.breakProgress);
        }
        pose.popPose();
    }
}
