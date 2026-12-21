package io.github.product17.lockbox.mixin;

import io.github.product17.lockbox.PuzzleSessions;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class PuzzlePlayerMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void lockbox$tick(CallbackInfo callback) {
        PuzzleSessions.tick((ServerPlayer) (Object) this);
    }

    @Inject(method = {"drop(Z)V", "die"}, at = @At("HEAD"))
    private void lockbox$settleBeforeDrop(CallbackInfo callback) {
        PuzzleSessions.cancel((ServerPlayer) (Object) this, true);
    }
}
