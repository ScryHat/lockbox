package io.github.product17.lockbox.client;

import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

import java.util.Optional;

/** Minecraft 26.4 sound APIs that other lines spell differently. */
final class Sounds {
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

    private Sounds() {}
}
