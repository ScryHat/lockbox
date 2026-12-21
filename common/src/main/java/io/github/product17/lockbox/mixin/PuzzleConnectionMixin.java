package io.github.product17.lockbox.mixin;

import io.github.product17.lockbox.PuzzleSessions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class PuzzleConnectionMixin {
    @Shadow public ServerPlayer player;

    @Inject(method = "onDisconnect", at = @At("HEAD"))
    private void lockbox$disconnect(CallbackInfo callback) {
        PuzzleSessions.cancel(player, false);
    }

    @Inject(method = "handleContainerClick", at = @At("HEAD"))
    private void lockbox$beforeTransfer(CallbackInfo callback) {
        if (player.level().getServer().isSameThread()) PuzzleSessions.cancel(player, true);
    }

    @Inject(method = "handlePlayerAction", at = @At("HEAD"))
    private void lockbox$swap(ServerboundPlayerActionPacket packet, CallbackInfo callback) {
        if (packet.getAction() == ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND
                && player.level().getServer().isSameThread()) PuzzleSessions.cancel(player, true);
    }

    @Inject(method = "handleSetCarriedItem", at = @At("HEAD"))
    private void lockbox$changeSlot(ServerboundSetCarriedItemPacket packet, CallbackInfo callback) {
        if (player.level().getServer().isSameThread() && player.getInventory().getSelectedSlot() != packet.getSlot())
            PuzzleSessions.cancel(player, true);
    }
}
