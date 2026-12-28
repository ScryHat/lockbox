package io.github.product17.lockbox.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.state.ChestRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

import java.util.Optional;

/** Minecraft 26.2 client APIs that other lines spell differently. */
final class ClientCompat {
    static SoundInstance sound(SoundEvent sound, float pitch) {
        return SimpleSoundInstance.forUI(sound, pitch);
    }

    static SoundInstance chime(float pitch) {
        return SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME, pitch);
    }

    static Optional<SoundInstance> chainHit(float pitch) {
        return Optional.of(sound(SoundEvents.CHAIN_HIT, pitch));
    }

    static Optional<SoundInstance> chainBreak(float pitch) {
        return Optional.of(sound(SoundEvents.CHAIN_BREAK, pitch));
    }

    static void submitModel(SubmitNodeCollector collector, ModelPart model, PoseStack pose, RenderType type,
                            ChestRenderState state) {
        collector.submitModelPart(model, pose, type, state.lightCoords, OverlayTexture.NO_OVERLAY, null, -1,
                state.breakProgress);
    }

    private ClientCompat() {}
}
