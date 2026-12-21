package io.github.product17.lockbox.mixin;

import io.github.product17.lockbox.ChestLock;
import io.github.product17.lockbox.ChestLocks;
import io.github.product17.lockbox.LockJams;
import io.github.product17.lockbox.LockpickingSettings.Difficulty;
import io.github.product17.lockbox.LockpickingSettings.BreakBehavior;
import io.github.product17.lockbox.PreservedChests;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChestBlockEntity.class)
abstract class ChestInventoryMixin extends RandomizableContainerBlockEntity implements ChestLock {
    @Unique private static final String LOCKBOX_APPEARANCE = "lockbox:appearance";
    @Unique private String lockbox$tier = "";
    @Unique private LockJams lockbox$jams;
    @Unique private boolean lockbox$dropping;
    @Unique private Difficulty lockbox$appearance;
    @Unique private boolean lockbox$sendClear;

    protected ChestInventoryMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override public String lockbox$tier() { return lockbox$tier; }
    @Override public Difficulty lockbox$appearance() { return lockbox$appearance; }
    @Override public LockJams lockbox$jams() { return lockbox$jams; }
    @Override public void lockbox$setTier(String tier) {
        lockbox$replace(tier, tier.isEmpty() ? null : new LockJams());
    }

    @Unique
    private void lockbox$replace(String tier, LockJams jams) {
        // Empty chunk tags are skipped. Send an explicit zero on the locked -> unlocked transition.
        lockbox$sendClear = tier.isEmpty() && (!lockbox$tier.isEmpty() || lockbox$sendClear);
        lockbox$tier = tier;
        lockbox$jams = jams;
    }

    @Override public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        var tag = super.getUpdateTag(registries);
        if (!lockbox$tier.isEmpty()) {
            for (var tier : Difficulty.values()) {
                if (tier.name().equalsIgnoreCase(lockbox$tier)) {
                    tag.putByte(LOCKBOX_APPEARANCE, (byte) (tier.ordinal() + 1));
                    break;
                }
            }
        }
        return tag;
    }

    @Override public Packet<ClientGamePacketListener> getUpdatePacket() {
        if (!lockbox$tier.isEmpty()) return ClientboundBlockEntityDataPacket.create(this);
        if (!lockbox$sendClear) return super.getUpdatePacket();
        lockbox$sendClear = false;
        return ClientboundBlockEntityDataPacket.create(this, (entity, registries) -> {
            var tag = new CompoundTag();
            tag.putByte(LOCKBOX_APPEARANCE, (byte) 0);
            return tag;
        });
    }

    @Inject(method = "loadAdditional", at = @At("HEAD"), cancellable = true)
    private void lockbox$readVisual(ValueInput input, CallbackInfo callback) {
        if (level == null || !level.isClientSide()) return;
        int rank = input.getByteOr(LOCKBOX_APPEARANCE, (byte) -1);
        if (rank >= 0) {
            var tiers = Difficulty.values();
            lockbox$appearance = rank > 0 && rank <= tiers.length ? tiers[rank - 1] : null;
            callback.cancel();
        }
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void lockbox$load(ValueInput input, CallbackInfo callback) {
        String tier = input.getStringOr("lockbox:tier", "");
        lockbox$replace(tier, tier.isEmpty() ? null : LockJams.load(input));
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void lockbox$save(ValueOutput output, CallbackInfo callback) {
        if (!lockbox$tier.isEmpty()) output.putString("lockbox:tier", lockbox$tier);
    }

    // Chunks use full metadata. Templates use saveWithId and should copy the tier, not player history.
    @Override
    public void saveWithFullMetadata(ValueOutput output) {
        super.saveWithFullMetadata(output);
        if (lockbox$jams != null) lockbox$jams.save(output, level == null ? 0 : level.getGameTime());
    }

    @Override
    public boolean lockbox$blocked() {
        return !lockbox$dropping && ChestLocks.locked((ChestBlockEntity) (Object) this);
    }

    // Loader slot wrappers can extract directly from getItem without consulting canTakeItem.
    // Vanilla save/load uses the backing list, not this transfer view.
    @Override public ItemStack getItem(int slot) { return lockbox$blocked() ? ItemStack.EMPTY : super.getItem(slot); }
    @Override public boolean isEmpty() { return lockbox$blocked() || super.isEmpty(); }
    @Override public boolean canOpen(Player player) { return !lockbox$blocked() && super.canOpen(player); }
    @Override public boolean stillValid(Player player) { return !lockbox$blocked() && super.stillValid(player); }
    @Override public boolean canPlaceItem(int slot, ItemStack stack) {
        return !lockbox$blocked() && super.canPlaceItem(slot, stack);
    }
    @Override public boolean canTakeItem(Container into, int slot, ItemStack stack) {
        return !lockbox$blocked() && super.canTakeItem(into, slot, stack);
    }
    @Override public ItemStack removeItem(int slot, int count) {
        return lockbox$blocked() ? ItemStack.EMPTY : super.removeItem(slot, count);
    }
    @Override public ItemStack removeItemNoUpdate(int slot) {
        return lockbox$blocked() ? ItemStack.EMPTY : super.removeItemNoUpdate(slot);
    }
    @Override public void setItem(int slot, ItemStack stack) {
        if (!lockbox$blocked()) super.setItem(slot, stack);
    }
    @Override public void clearContent() {
        if (!lockbox$blocked()) super.clearContent();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        var chest = (ChestBlockEntity) (Object) this;
        var behavior = ChestLocks.breakBehavior(chest);
        if (behavior != BreakBehavior.DROP && level instanceof ServerLevel server) {
            ChestLocks.beforeSplit(chest);
            if (behavior == BreakBehavior.PRESERVE) PreservedChests.drop(server, chest);
            return;
        }
        lockbox$dropping = true;
        try {
            super.preRemoveSideEffects(pos, state);
        } finally {
            lockbox$dropping = false;
        }
    }
}
