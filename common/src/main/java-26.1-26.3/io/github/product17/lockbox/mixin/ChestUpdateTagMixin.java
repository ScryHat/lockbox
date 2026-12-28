package io.github.product17.lockbox.mixin;

import io.github.product17.lockbox.ChestLock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

/** Separate from ChestInventoryMixin because the parameter type differs between Minecraft lines. */
@Mixin(ChestBlockEntity.class)
abstract class ChestUpdateTagMixin extends RandomizableContainerBlockEntity {
    protected ChestUpdateTagMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = super.getUpdateTag(registries);
        ChestLock.writeAppearance(((ChestLock) this).lockbox$tier(), tag);
        return tag;
    }
}
