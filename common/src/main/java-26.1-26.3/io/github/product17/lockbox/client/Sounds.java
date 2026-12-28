package io.github.product17.lockbox.client;

import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

import java.util.Optional;

/** Minecraft 26.1 to 26.3 sound APIs that other lines spell differently. */
final class Sounds {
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

    private Sounds() {}
}
