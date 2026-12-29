package io.github.product17.lockbox;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.product17.lockbox.LockpickingSettings.Difficulty;
import io.github.product17.lockbox.LockpickingSettings.BreakBehavior;
import io.github.product17.lockbox.api.RewardLocks;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public final class ChestLocks {
    private static String tier(ChestBlockEntity chest) {
        return ((ChestLock) chest).lockbox$tier();
    }

    private static ChestBlockEntity partner(ChestBlockEntity chest) {
        var state = chest.getBlockState();
        var level = chest.getLevel();
        if (level == null || state.getValue(ChestBlock.TYPE) == ChestType.SINGLE) return null;
        var pos = ChestBlock.getConnectedBlockPos(chest.getBlockPos(), state);
        if (!level.hasChunkAt(pos) || !(level.getBlockEntity(pos) instanceof ChestBlockEntity other)) return null;
        var adjacent = other.getBlockState();
        return adjacent.is(state.getBlock()) && adjacent.getValue(ChestBlock.FACING) == state.getValue(ChestBlock.FACING)
                && adjacent.getValue(ChestBlock.TYPE) == state.getValue(ChestBlock.TYPE).getOpposite() ? other : null;
    }

    public static boolean locked(ChestBlockEntity chest) {
        if (!tier(chest).isEmpty()) return true;
        if (!chest.getBlockState().hasProperty(ChestBlock.TYPE)) return false;
        var other = partner(chest);
        return other != null && !tier(other).isEmpty();
    }

    public static BreakBehavior breakBehavior(ChestBlockEntity chest) {
        var state = chest.getBlockState();
        if ((!state.is(Blocks.CHEST) && !state.is(Blocks.TRAPPED_CHEST))
                || !(chest.getLevel() instanceof ServerLevel level) || !locked(chest)) return BreakBehavior.DROP;
        return Lockbox.settings(level.getServer()).lockedChestBreakBehavior();
    }

    public static boolean protectedAt(ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return (state.is(Blocks.CHEST) || state.is(Blocks.TRAPPED_CHEST))
                && level.getBlockEntity(pos) instanceof ChestBlockEntity chest && breakBehavior(chest) == BreakBehavior.PREVENT;
    }

    /** Preserve a one-sided marker when a placed chest has joined a locked neighbour. */
    public static void beforeSplit(ChestBlockEntity chest) {
        var other = partner(chest);
        if (other == null) return;
        if (tier(chest).isEmpty()) ((ChestLock) chest).lockbox$setTier(tier(other));
        else if (tier(other).isEmpty()) write(List.of(other), tier(chest));
    }

    public static Difficulty appearance(ChestBlockEntity chest) {
        var state = chest.getBlockState();
        if (!state.is(Blocks.CHEST) && !state.is(Blocks.TRAPPED_CHEST)) return null;
        var own = ((ChestLock) chest).lockbox$appearance();
        var other = partner(chest);
        var adjacent = other == null ? null : ((ChestLock) other).lockbox$appearance();
        return own == null || (adjacent != null && adjacent.compareTo(own) > 0) ? adjacent : own;
    }

    private static List<ChestBlockEntity> halves(ChestBlockEntity chest) {
        if (chest.getBlockState().getValue(ChestBlock.TYPE) == ChestType.SINGLE) return List.of(chest);
        var other = partner(chest);
        return other == null ? List.of() : List.of(chest, other);
    }

    private static void write(List<ChestBlockEntity> halves, String tier) {
        for (var chest : halves) ((ChestLock) chest).lockbox$setTier(tier);
        for (var chest : halves) {
            chest.setChanged();
            var state = chest.getBlockState();
            chest.getLevel().sendBlockUpdated(chest.getBlockPos(), state, state, Block.UPDATE_CLIENTS);
        }
    }

    private static List<ChestBlockEntity> accessible(ChestBlockEntity chest, Player player) {
        return accessible(chest, player, true);
    }

    private static List<ChestBlockEntity> accessible(ChestBlockEntity chest, Player player, boolean expectLock) {
        var pos = chest.getBlockPos();
        if (!(chest.getLevel() instanceof ServerLevel level) || chest.isRemoved()
                || player.isSpectator() || !player.isAlive() || player.level() != level
                || !player.isWithinBlockInteractionRange(pos, 0) || !level.mayInteract(player, pos)
                || !level.hasChunkAt(pos) || level.getBlockEntity(pos) != chest || locked(chest) != expectLock) return List.of();
        var halves = halves(chest);
        if (halves.isEmpty() || halves.stream().anyMatch(ChestBlockEntity::isLocked)
                || chest.getBlockState().getMenuProvider(level, pos) == null) return List.of();
        return halves;
    }

    private static Difficulty required(List<ChestBlockEntity> halves) {
        Difficulty required = Difficulty.NOVICE;
        for (var half : halves) {
            String name = tier(half);
            if (name.isEmpty()) continue;
            try {
                var difficulty = Difficulty.valueOf(name.toUpperCase(Locale.ROOT));
                if (difficulty.compareTo(required) > 0) required = difficulty;
            } catch (IllegalArgumentException invalid) {
                return null;
            }
        }
        return required;
    }

    private static LockJams jams(ChestBlockEntity chest) {
        return ((ChestLock) chest).lockbox$jams();
    }

    private static List<LockJams> histories(List<ChestBlockEntity> halves) {
        return halves.stream().map(ChestLocks::jams).filter(Objects::nonNull).toList();
    }

    public static boolean canPick(ChestBlockEntity chest, Player player) {
        var halves = accessible(chest, player);
        return !halves.isEmpty() && required(halves) != null && !blocked(histories(halves), player);
    }

    private static boolean blocked(List<LockJams> histories, Player player) {
        return histories.stream().anyMatch(j -> j.blocked(player.getUUID(), player.level().getGameTime()));
    }

    public static Optional<PickAttempt> beginPicking(ChestBlockEntity chest, Player player) {
        if (!(player.level() instanceof ServerLevel level)) return Optional.empty();
        return beginPicking(chest, player, Lockbox.settings(level.getServer()));
    }

    /** Server thread only. The caller supplies the server's immutable settings for this attempt. */
    public static Optional<PickAttempt> beginPicking(ChestBlockEntity chest, Player player, LockpickingSettings settings) {
        var halves = accessible(chest, player);
        if (halves.isEmpty() || !(player.getMainHandItem().getItem() instanceof Lockpick)
                || Lockpick.committed(player.getMainHandItem())) return Optional.empty();
        var tier = required(halves);
        var histories = histories(halves);
        if (tier == null || blocked(histories, player)) return Optional.empty();
        return Optional.of(new PickAttempt(player, new VanillaLock(halves, histories), tier, settings));
    }

    private interface Lock {
        boolean valid(Player player);
        boolean unlock(Player player, boolean flawless);
        void jam(Player player, boolean shared, long until);
        boolean canOpen(Player player);
        void open(ServerPlayer player);
    }

    private record VanillaLock(List<ChestBlockEntity> halves, List<LockJams> histories) implements Lock {
        @Override public boolean valid(Player player) {
            var current = accessible(halves.getFirst(), player);
            return current.equals(halves) && ChestLocks.histories(current).equals(histories) && !blocked(histories, player);
        }

        @Override public boolean unlock(Player player, boolean flawless) {
            write(halves, "");
            return true;
        }

        @Override public void jam(Player player, boolean shared, long until) {
            var scope = shared ? LockpickingSettings.JamScope.ALL : LockpickingSettings.JamScope.SELF;
            for (var history : histories) history.record(scope, player.getUUID(), player.level().getGameTime(), until);
            halves.forEach(ChestBlockEntity::setChanged);
        }

        @Override public boolean canOpen(Player player) {
            return accessible(halves.getFirst(), player, false).equals(halves);
        }

        @Override public void open(ServerPlayer player) {
            var pos = halves.getFirst().getBlockPos();
            player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        }
    }

    private record RewardLock(ServerPlayer owner, ServerLevel level, BlockPos pos, RewardLocks.Target target) implements Lock {
        private RewardLock(ServerPlayer player, RewardLocks.Target target) {
            this(player, player.level(), target.pos().immutable(), target);
        }

        boolean reachable() {
            return owner.level() == level && !owner.isSpectator() && owner.isAlive()
                    && owner.containerMenu == owner.inventoryMenu && owner.isWithinBlockInteractionRange(pos, 0)
                    && level.hasChunkAt(pos) && level.mayInteract(owner, pos) && pos.equals(target.pos());
        }

        @Override public boolean valid(Player player) {
            return reachable() && target.valid(owner) && !target.jammed(owner);
        }

        @Override public boolean unlock(Player player, boolean flawless) { return target.unlock(owner, flawless); }
        @Override public void jam(Player player, boolean shared, long until) { target.jam(owner, shared, until); }
        @Override public boolean canOpen(Player player) { return reachable() && target.canOpen(owner); }
        @Override public void open(ServerPlayer player) { target.open(owner); }
    }

    public static Optional<PickAttempt> beginReward(ServerPlayer player, RewardLocks.Target target) {
        var lock = new RewardLock(player, target);
        var stack = player.getMainHandItem();
        if (!RewardLocks.isLockpick(stack) || Lockpick.committed(stack) || !lock.valid(player)) return Optional.empty();
        return Optional.of(new PickAttempt(player, lock, Difficulty.valueOf(target.tier().name()),
                Lockbox.settings(player.level().getServer())));
    }

    static boolean useReward(ServerPlayer player, RewardLocks.Target target) {
        var lock = new RewardLock(player, target);
        if (!lock.reachable() || !target.valid(player)) return false;
        var held = player.getMainHandItem();
        var tier = Difficulty.valueOf(target.tier().name());
        if (held.getItem() instanceof SkeletonKey key && key.opens(tier)) {
            if (target.unlock(player, false)) {
                held.consume(1, player);
                if (lock.canOpen(player)) lock.open(player);
            }
        } else if (RewardLocks.isLockpick(held) && !target.jammed(player)) {
            beginReward(player, target).ifPresent(attempt -> PuzzleSessions.start(player, attempt));
        } else {
            player.sendOverlayMessage(Component.translatable(target.jammed(player) ? "lockbox.jammed" : "lockbox.requires",
                    Component.translatable("item.lockbox." + SkeletonKey.name(tier))));
        }
        return true;
    }

    /** Receives adjudicated events from server gameplay, never client-supplied counts or costs. */
    public static final class PickAttempt {
        public enum Result { ACTIVE, SUCCESS, JAMMED, TIMEOUT, INVALID, LAST_TURN }

        private final Player player;
        private final ItemStack pick;
        private final Lock lock;
        private final int basePercent;
        private final int flawlessPercent;
        private final boolean breakOnFailure;
        private final Difficulty difficulty;
        private final LockpickingSettings.Round round;
        private final boolean enchanted;
        private boolean lastTurn;
        private int pins;
        private int misses;
        private int wear;
        private Result result = Result.ACTIVE;

        private PickAttempt(Player player, Lock lock, Difficulty difficulty, LockpickingSettings settings) {
            this.player = player;
            this.pick = player.getMainHandItem();
            this.lock = lock;
            this.basePercent = lock instanceof RewardLock reward ? reward.target.basePercent() : 0;
            this.flawlessPercent = lock instanceof RewardLock reward ? reward.target.flawlessPercent() : 0;
            this.breakOnFailure = lock instanceof RewardLock reward && reward.target.breakOnFailure();
            if (basePercent < 0 || flawlessPercent < 0 || basePercent > Integer.MAX_VALUE - flawlessPercent)
                throw new IllegalArgumentException("Reward percentages must be nonnegative and fit in an integer");
            this.difficulty = difficulty;
            this.round = settings.resolve(difficulty, PickingAttribute.snapshot(player));
            this.enchanted = pick.getEnchantments().keySet().stream().anyMatch(holder -> holder.is(Lockpick.ONE_LAST_TURN));
        }

        public LockpickingSettings.Round round() { return round; }
        public Difficulty difficulty() { return difficulty; }
        public int pins() { return pins; }
        public int misses() { return misses; }
        public boolean lastTurn() { return lastTurn; }
        public boolean flawless() { return misses == 0 && !lastTurn; }
        public int basePercent() { return basePercent; }
        public int flawlessPercent() { return flawlessPercent; }
        public boolean breakOnFailure() { return breakOnFailure; }
        void open(ServerPlayer player) {
            if (player == this.player && canOpen()) lock.open(player);
        }
        boolean owns(ItemStack stack) { return lastTurn && result == Result.ACTIVE && pick == stack; }

        boolean stillPlaying() {
            return result == Result.ACTIVE && player.getMainHandItem() == pick && !pick.isEmpty()
                    && validLock() && player.containerMenu == player.inventoryMenu;
        }

        private boolean validLock() {
            return lock.valid(player);
        }

        boolean canOpen() {
            return result == Result.SUCCESS && player.containerMenu == player.inventoryMenu
                    && (player.getMainHandItem() == pick || (pick.isEmpty() && player.getMainHandItem().isEmpty()))
                    && lock.canOpen(player);
        }

        void forfeit() {
            if (result == Result.ACTIVE) finish(Result.TIMEOUT);
        }

        public Result hit() {
            if (!active()) return result;
            wear += round.durability().perPin();
            return ++pins == round.tier().pins() ? finish(Result.SUCCESS) : result;
        }

        public Result miss() {
            if (!active()) return result;
            wear += round.durability().perMiss();
            if (++misses > round.tier().allowedMisses()) return fail(Result.JAMMED);
            pins = Math.max(0, pins - round.tier().pinsLost());
            return result;
        }

        public Result timeout() {
            return active() ? fail(Result.TIMEOUT) : result;
        }

        private Result fail(Result failure) {
            if (!enchanted || lastTurn) return finish(failure);
            lastTurn = true;
            misses = 0;
            Lockpick.commit(pick);
            player.getInventory().setChanged();
            return Result.LAST_TURN;
        }

        private boolean active() {
            if (result != Result.ACTIVE) return false;
            if (!validLock()
                    || pick.isEmpty() || !player.getInventory().contains(stack -> stack == pick)) {
                if (lastTurn) forfeit();
                else result = Result.INVALID;
            }
            return result == Result.ACTIVE;
        }

        private Result finish(Result outcome) {
            result = outcome;
            if (outcome == Result.SUCCESS) {
                if (!lock.unlock(player, flawless())) result = Result.INVALID;
            } else {
                wear += round.durability().failure(difficulty);
                if (outcome == Result.JAMMED) {
                    long now = player.level().getGameTime();
                    long until = round.jams().deadline(now);
                    lock.jam(player, round.jams().scope() == LockpickingSettings.JamScope.ALL, until);
                }
            }
            if (lastTurn && !pick.isEmpty()) {
                var item = pick.copy();
                pick.shrink(1);
                broken(item);
                player.getInventory().setChanged();
            } else if (wear > 0 && !player.hasInfiniteMaterials()) {
                ItemBreaking.hurtAndBreak(pick, wear, (ServerLevel) player.level(), player instanceof ServerPlayer server ? server : null, this::broken);
                player.getInventory().setChanged();
            }
            return result;
        }

        private void broken(ItemStack item) {
            if (player.getMainHandItem() == pick) ItemBreaking.onBroken(player, item, EquipmentSlot.MAINHAND);
            else if (player.getOffhandItem() == pick) ItemBreaking.onBroken(player, item, EquipmentSlot.OFFHAND);
        }
    }

    /** True only when the normal vanilla interaction may continue. */
    public static boolean interact(ServerLevel level, BlockPos pos, Player player) {
        if (!(level.getBlockEntity(pos) instanceof ChestBlockEntity chest) || !locked(chest)) return true;
        var halves = accessible(chest, player);
        if (halves.isEmpty()) return false;
        var required = required(halves);
        if (required == null) {
            player.sendOverlayMessage(Component.translatable("lockbox.invalid"));
            return false;
        }
        var held = player.getMainHandItem();
        if (held.getItem() instanceof Lockpick && player instanceof ServerPlayer server && !blocked(histories(halves), player)) {
            PuzzleSessions.show(server, chest);
            return false;
        }
        if (!(held.getItem() instanceof SkeletonKey key) || !key.opens(required)) {
            boolean jammed = blocked(histories(halves), player);
            player.sendOverlayMessage(Component.translatable(jammed ? "lockbox.jammed" : "lockbox.requires",
                    Component.translatable("item.lockbox." + SkeletonKey.name(required))));
            return false;
        }
        write(halves, "");
        held.consume(1, player);
        return true;
    }

    static LiteralArgumentBuilder<CommandSourceStack> commands() {
        var lock = Commands.literal("lock");
        for (var difficulty : Difficulty.values()) {
            var tier = difficulty.name().toLowerCase(Locale.ROOT);
            lock.then(Commands.literal(tier).executes(context -> edit(context, tier)));
        }
        return Commands.literal("chest").then(Commands.argument("pos", BlockPosArgument.blockPos())
                .then(lock)
                .then(Commands.literal("inspect").executes(context -> edit(context, null)))
                .then(Commands.literal("unlock").executes(context -> edit(context, ""))));
    }

    private static int edit(CommandContext<CommandSourceStack> context, String next) throws CommandSyntaxException {
        var source = context.getSource();
        var pos = BlockPosArgument.getLoadedBlockPos(context, "pos");
        var level = source.getLevel();
        var state = level.getBlockState(pos);
        if ((!state.is(Blocks.CHEST) && !state.is(Blocks.TRAPPED_CHEST))
                || !(level.getBlockEntity(pos) instanceof ChestBlockEntity chest)) {
            source.sendFailure(Component.literal("Select a normal or trapped chest."));
            return 0;
        }
        var halves = halves(chest);
        if (halves.isEmpty()) {
            source.sendFailure(Component.literal("Both halves of the chest must be present and loaded."));
            return 0;
        }
        if (next != null) {
            if (!next.isEmpty() && halves.stream().anyMatch(half -> half.isLocked()
                    || ChestBlockEntity.getOpenCount(level, half.getBlockPos()) != 0)) {
                source.sendFailure(Component.literal("Cannot mark an open chest or one with a separate lock."));
                return 0;
            }
            write(halves, next);
        }
        for (var half : halves) {
            var history = jams(half);
            source.sendSuccess(() -> Component.literal(half.getBlockPos().toShortString() + " Lockbox: "
                    + (tier(half).isEmpty() ? "none" : tier(half)) + (half.isLocked() ? " (separate lock)" : "")
                    + (next == null && history != null ? " Jams: " + history.describe(level.getGameTime()) : "")), false);
        }
        return 1;
    }
}
