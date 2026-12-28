package io.github.product17.lockbox.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.state.ChestRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

import java.util.Optional;

/** Minecraft 26.4 client APIs that other lines spell differently. */
final class ClientCompat {
    static SoundInstance sound(SoundEvent sound, float pitch) {
        return SimpleSoundInstance.forUI(Holder.direct(sound), pitch, 0.25f);
    }

    static SoundInstance chime(float pitch) {
        return SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME, pitch, 0.25f);
    }

    static Optional<SoundInstance> chainHit(float pitch) {
        return SoundEvents.CHAIN.hitSound().map(hit -> SimpleSoundInstance.forUI(hit, pitch, 0.25f));
    }

    static Optional<SoundInstance> chainBreak(float pitch) {
        return SoundEvents.CHAIN.breakSound().map(snap -> SimpleSoundInstance.forUI(snap, pitch, 0.25f));
    }

    static void submitModel(SubmitNodeCollector collector, ModelPart model, PoseStack pose, RenderType type,
                            ChestRenderState state) {
        collector.submitModelPart(model, pose, type, state.lightCoords, OverlayTexture.NO_OVERLAY, null);
        if (state.breakProgress != null) {
            collector.order(1).submitCrumblingOverlay(model, pose, type, state.lightCoords,
                    OverlayTexture.NO_OVERLAY, -1, state.breakProgress);
        }
    }

    private ClientCompat() {}
}
