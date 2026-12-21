package io.github.product17.lockbox.mixin;

import io.github.product17.lockbox.client.PadlockState;
import io.github.product17.lockbox.LockpickingSettings.Difficulty;
import net.minecraft.client.renderer.blockentity.state.ChestRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ChestRenderState.class)
abstract class ChestRenderStateMixin implements PadlockState {
    @Unique private Difficulty lockbox$padlock;

    @Override public Difficulty lockbox$padlock() { return lockbox$padlock; }
    @Override public void lockbox$setPadlock(Difficulty tier) { lockbox$padlock = tier; }
}
