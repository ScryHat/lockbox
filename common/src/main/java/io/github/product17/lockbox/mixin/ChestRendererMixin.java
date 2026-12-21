package io.github.product17.lockbox.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.product17.lockbox.ChestLocks;
import io.github.product17.lockbox.client.PadlockModel;
import io.github.product17.lockbox.client.PadlockState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.ChestRenderer;
import net.minecraft.client.renderer.blockentity.state.ChestRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChestRenderer.class)
abstract class ChestRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/client/renderer/blockentity/state/ChestRenderState;FLnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V", at = @At("TAIL"))
    private void lockbox$extract(BlockEntity entity, ChestRenderState state, float partial, Vec3 camera,
                                 ModelFeatureRenderer.CrumblingOverlay overlay, CallbackInfo callback) {
        ((PadlockState) state).lockbox$setPadlock(state.type != ChestType.LEFT && entity.hasLevel()
                && entity instanceof ChestBlockEntity chest ? ChestLocks.appearance(chest) : null);
    }

    @Inject(method = "submit(Lnet/minecraft/client/renderer/blockentity/state/ChestRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V", at = @At("TAIL"))
    private void lockbox$submit(ChestRenderState state, PoseStack pose, SubmitNodeCollector collector,
                                CameraRenderState camera, CallbackInfo callback) {
        var tier = ((PadlockState) state).lockbox$padlock();
        if (tier != null) PadlockModel.submit(tier, state, pose, collector);
    }
}
