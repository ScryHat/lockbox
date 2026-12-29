package io.github.product17.lockbox.api;

import io.github.product17.lockbox.ChestLocks;
import io.github.product17.lockbox.Lockpick;
import io.github.product17.lockbox.PuzzleSessions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/** Optional, server-thread integration. The reward provider owns chest identity, storage and loot. */
public final class RewardLocks {
    private RewardLocks() {}

    public enum Tier { NOVICE, APPRENTICE, JOURNEYMAN, EXPERT, MASTER }

    /** Capture one chest generation and its configured percentages for the interacting player. */
    public interface Target {
        BlockPos pos();
        Tier tier();
        int basePercent();
        int flawlessPercent();
        /** True only when a final jam destroys this chest for everyone and leaves salvage. */
        default boolean breakOnFailure() { return false; }
        /** Recheck the original locked chest and access rules, independently of picking jams. */
        boolean valid(ServerPlayer player);
        boolean jammed(ServerPlayer player);
        void jam(ServerPlayer player, boolean shared, long untilGameTime);
        /** Claim exactly once. Return false if the target is no longer available. */
        boolean unlock(ServerPlayer player, boolean flawless);
        boolean canOpen(ServerPlayer player);
        void open(ServerPlayer player);
    }

    public static boolean isLockpick(ItemStack stack) {
        return stack.getItem() instanceof Lockpick;
    }

    /** Called by the provider on a genuine main-hand interaction, not from client-supplied chest data. */
    public static boolean begin(ServerPlayer player, Target target) {
        return PuzzleSessions.showReward(player, target);
    }

    /** Server-side test/adjudication entry point. Does not send a screen or accept client results. */
    public static Optional<ChestLocks.PickAttempt> attempt(ServerPlayer player, Target target) {
        return ChestLocks.beginReward(player, target);
    }
}
