package io.github.product17.lockbox.testing;

import io.github.product17.lockbox.ChestLocks.PickAttempt;
import io.github.product17.lockbox.Lockpick;
import io.github.product17.lockbox.LockpickingSettings.Difficulty;
import io.github.product17.lockbox.PuzzleSession;
import io.github.product17.lockbox.PuzzleState;
import io.github.product17.lockbox.api.RewardLocks;
import io.github.product17.lockbox.api.RewardLocks.Tier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import static io.github.product17.lockbox.PuzzleState.Button.*;
import static io.github.product17.lockbox.PuzzleState.Stage.*;

final class RewardTests implements RewardLocks.Target {
    private final BlockPos pos;
    private final Tier tier;
    private boolean unlocked, reject, clean;
    boolean destructive;
    int opens;
    private long jam;

    RewardTests(BlockPos pos, Tier tier) {
        this.pos = pos;
        this.tier = tier;
    }

    @Override public BlockPos pos() { return pos; }
    @Override public Tier tier() { return tier; }
    @Override public int basePercent() { return tier.ordinal() * 5; }
    @Override public int flawlessPercent() { return tier == Tier.MASTER ? 10 : 5 + tier.ordinal(); }
    @Override public boolean breakOnFailure() { return destructive; }
    @Override public boolean valid(ServerPlayer player) { return !unlocked; }
    @Override public boolean jammed(ServerPlayer player) { return jam > player.level().getGameTime(); }
    @Override public void jam(ServerPlayer player, boolean shared, long until) { jam = until; }
    @Override public boolean unlock(ServerPlayer player, boolean flawless) {
        if (reject || unlocked) return false;
        unlocked = true;
        clean = flawless;
        return true;
    }
    @Override public boolean canOpen(ServerPlayer player) { return unlocked; }
    @Override public void open(ServerPlayer player) { opens++; }

    static void run(GameTestHelper helper) {
        var pos = helper.absolutePos(new BlockPos(2, 2, 2));
        var player = TestHelpers.mockPlayer(helper, GameType.ADVENTURE);
        player.setPos(Vec3.atCenterOf(pos));
        var pick = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("lockbox:lockpick")));
        player.setItemInHand(InteractionHand.MAIN_HAND, pick);
        for (var tier : Tier.values()) {
            var target = new RewardTests(pos, tier);
            boolean warned = tier == Tier.EXPERT;
            target.destructive = warned;
            var attempt = RewardLocks.attempt(player, target).orElseThrow();
            target.destructive = !warned;
            var puzzle = new PuzzleSession(attempt, RandomSource.create(42), 0);
            var ready = puzzle.state();
            helper.assertTrue(attempt.breakOnFailure() == warned && ready.warnsBeforeStart() == warned,
                    "Expected warning policy captured at entry");
            helper.assertTrue(ready.showsLoot() && ready.lootPercent() == 0 && ready.flawless(), "Premature award");
            puzzle.input(new PuzzleState.Action(ready.id(), 0, START, 0), 0, 0);
            helper.assertTrue(puzzle.state().stage() == RUNNING && !puzzle.state().warnsBeforeStart(),
                    "One Start must begin play without a second confirmation");
            long now = 0;
            for (var pin : ready.pins()) {
                int age = 101;
                while (age < 3000 && pin.judge(age) != HIT) age++;
                helper.assertTrue(age < 3000, "No ordinary hit");
                now += age;
                var click = new PuzzleState.Action(ready.id(), puzzle.state().revision(), TAP, age);
                helper.assertTrue(puzzle.input(click, now, 0) && !puzzle.input(click, now, 0), "Replay");
            }
            helper.assertTrue(target.clean && target.unlocked && target.opens == 0 && puzzle.state().stage() == WON
                    && puzzle.state().lootPercent() == target.basePercent() + target.flawlessPercent(),
                    "Ordinary green hits should earn both bonuses: " + tier);
        }
        var miss = new RewardTests(pos, Tier.JOURNEYMAN);
        var attempt = RewardLocks.attempt(player, miss).orElseThrow();
        attempt.miss();
        helper.assertTrue(!attempt.flawless(), "Miss did not remove flawless");
        for (int i = 0; i < 5; i++) attempt.hit();
        helper.assertTrue(miss.unlocked && !miss.clean, "Miss incorrectly rewarded");
        var race = new RewardTests(pos, Tier.NOVICE);
        race.reject = true;
        attempt = RewardLocks.attempt(player, race).orElseThrow();
        attempt.hit();
        attempt.hit();
        helper.assertTrue(attempt.hit() == PickAttempt.Result.INVALID && !race.unlocked, "Rejected claim won");
        var jammed = new RewardTests(pos, Tier.MASTER);
        attempt = RewardLocks.attempt(player, jammed).orElseThrow();
        attempt.miss();
        helper.assertTrue(jammed.jammed(player) && RewardLocks.attempt(player, jammed).isEmpty(), "Jam not enforced");
        var key = ChestTests.key(Difficulty.MASTER);
        player.setItemInHand(InteractionHand.MAIN_HAND, key);
        helper.assertTrue(RewardLocks.begin(player, jammed) && !jammed.clean && jammed.opens == 1
                && key.getCount() == 1 && !RewardLocks.begin(player, jammed), "Key did not bypass jam exactly once");

        for (boolean timeout : new boolean[]{true, false}) {
            var enchanted = new ItemStack(pick.getItem());
            enchanted.enchant(helper.getLevel().registryAccess().getOrThrow(Lockpick.ONE_LAST_TURN), 1);
            player.setItemInHand(InteractionHand.MAIN_HAND, enchanted);
            var target = new RewardTests(pos, Tier.MASTER);
            attempt = RewardLocks.attempt(player, target).orElseThrow();
            if (timeout) attempt.timeout();
            else attempt.miss();
            helper.assertTrue(attempt.lastTurn() && attempt.misses() == 0 && !attempt.flawless(), "Retry reset flawless");
            for (int i = 0; i < 7; i++) attempt.hit();
            helper.assertTrue(target.unlocked && !target.clean && enchanted.isEmpty(), "Retry award or wear");
        }
    }
}
