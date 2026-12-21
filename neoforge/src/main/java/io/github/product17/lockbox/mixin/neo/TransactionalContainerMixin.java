package io.github.product17.lockbox.mixin.neo;

import io.github.product17.lockbox.ChestLock;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BaseContainerBlockEntity.class)
abstract class TransactionalContainerMixin {
    // NeoForge also exposes a direct transaction setter that skips the vanilla setItem overload.
    @Inject(method = "setItem(ILnet/minecraft/world/item/ItemStack;Z)V", at = @At("HEAD"), cancellable = true)
    private void lockbox$setItem(int slot, ItemStack stack, boolean inTransaction, CallbackInfo callback) {
        if ((Object) this instanceof ChestLock chest && chest.lockbox$blocked()) callback.cancel();
    }
}
