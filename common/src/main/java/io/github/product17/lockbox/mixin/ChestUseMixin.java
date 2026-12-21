package io.github.product17.lockbox.mixin;

import io.github.product17.lockbox.ChestLocks;
import io.github.product17.lockbox.LockpickingSettings.BreakBehavior;
import io.github.product17.lockbox.PreservedChests;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractChestBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

@Mixin(ChestBlock.class)
abstract class ChestUseMixin extends AbstractChestBlock<ChestBlockEntity> {
    protected ChestUseMixin(Properties properties, Supplier<BlockEntityType<? extends ChestBlockEntity>> type) {
        super(properties, type);
    }

    @Override
    protected void onExplosionHit(BlockState state, ServerLevel level, BlockPos pos, Explosion explosion,
                                  BiConsumer<ItemStack, BlockPos> drops) {
        if (!ChestLocks.protectedAt(level, pos)) super.onExplosionHit(state, level, pos, explosion, drops);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        // Explosions compute loot before removal; survival mining computes it afterwards.
        if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof ChestBlockEntity chest
                && ChestLocks.breakBehavior(chest) == BreakBehavior.PRESERVE) return List.of();
        return super.getDrops(state, params);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity owner, ItemStack stack) {
        super.setPlacedBy(level, pos, state, owner, stack);
        if (level instanceof ServerLevel server && (state.is(Blocks.CHEST) || state.is(Blocks.TRAPPED_CHEST))
                && server.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
            PreservedChests.restore(server, chest, stack);
        }
    }

    @Inject(method = "useWithoutItem", at = @At("HEAD"), cancellable = true)
    private void lockbox$use(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit,
                             CallbackInfoReturnable<InteractionResult> callback) {
        if (level instanceof ServerLevel server && !ChestLocks.interact(server, pos, player)) {
            callback.setReturnValue(InteractionResult.SUCCESS);
        }
    }
}
