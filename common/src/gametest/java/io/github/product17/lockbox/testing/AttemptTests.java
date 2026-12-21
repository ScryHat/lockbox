package io.github.product17.lockbox.testing;

import io.github.product17.lockbox.ChestLocks;
import io.github.product17.lockbox.Lockbox;
import io.github.product17.lockbox.LockpickingSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;

import static io.github.product17.lockbox.ChestLocks.PickAttempt.Result.*;
import static io.github.product17.lockbox.LockpickingSettings.*;
import static io.github.product17.lockbox.testing.ChestTests.command;

final class AttemptTests {
    private static final BlockPos POS = new BlockPos(3, 2, 3);

    private static ItemStack equip(Player player) {
        var pick = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("lockbox:lockpick")));
        player.setItemInHand(InteractionHand.MAIN_HAND, pick);
        return pick;
    }

    private static LockpickingSettings policy(GameTestHelper helper, JamScope scope, OptionalDouble minutes) {
        var base = Lockbox.settings(helper.getLevel().getServer());
        return new LockpickingSettings(base.tiers(), base.movement(), base.rewards(), base.input(), base.bonuses(),
                new JamPolicy(scope, minutes), base.durability(), base.lockedChestBreakBehavior());
    }

    static void run(GameTestHelper helper) {
        var level = helper.getLevel();
        helper.setBlock(POS, Blocks.CHEST);
        var chest = (ChestBlockEntity) level.getBlockEntity(helper.absolutePos(POS));
        var first = helper.makeMockPlayer(GameType.ADVENTURE);
        var second = helper.makeMockPlayer(GameType.SURVIVAL);
        first.setPos(Vec3.atCenterOf(chest.getBlockPos()));
        second.setPos(first.position());
        equip(first);
        helper.assertTrue(ChestLocks.beginPicking(chest, first).isEmpty(), "Unmarked chest accepted an attempt");
        wear(helper, chest, first);
        permanent(helper, chest, first, second);
        timed(helper, first, second);
    }

    private static void wear(GameTestHelper helper, ChestBlockEntity chest, Player player) {
        int penalty = 0;
        for (var tier : Difficulty.values()) {
            command(helper, POS, "lock " + tier.name().toLowerCase(Locale.ROOT));
            ItemStack pick = equip(player);
            var attempt = ChestLocks.beginPicking(chest, player).orElseThrow();
            attempt.hit();
            attempt.miss();
            helper.assertTrue(pick.getDamageValue() == 0 && ChestLocks.canPick(chest, player), "Early wear or jam");
            helper.assertTrue(attempt.timeout() == TIMEOUT && ChestLocks.canPick(chest, player), "Timeout jammed lock");
            penalty += 5;
            attempt.timeout();
            attempt.miss();
            helper.assertTrue(pick.getDamageValue() == 6 + penalty, "Incorrect timeout wear for " + tier);
        }

        command(helper, POS, "lock journeyman");
        var pick = equip(player);
        var attempt = ChestLocks.beginPicking(chest, player).orElseThrow();
        attempt.hit();
        attempt.hit();
        attempt.miss();
        for (int i = 0; i < 3; i++) helper.assertTrue(attempt.hit() == ACTIVE, "Setback ignored");
        helper.assertTrue(pick.getDamageValue() == 0, "Wear before final pin");
        player.getInventory().setItem(8, pick);
        player.setItemInHand(InteractionHand.MAIN_HAND, ChestTests.key(Difficulty.MASTER));
        helper.assertTrue(attempt.hit() == SUCCESS && !ChestLocks.locked(chest), "Final pin did not unlock");
        attempt.hit();
        attempt.timeout();
        helper.assertTrue(pick.getDamageValue() == 11 && player.getMainHandItem().getCount() == 2,
                "Replayed pin, swapped pick or duplicate settlement miscounted");
        command(helper, POS, "lock novice");
        helper.assertTrue(ChestLocks.beginPicking(chest, player).isEmpty(), "Started picking with key");
        var fragile = equip(player);
        fragile.setDamageValue(fragile.getMaxDamage() - 3);
        var breaking = ChestLocks.beginPicking(chest, player).orElseThrow();
        breaking.hit();
        breaking.hit();
        helper.assertTrue(!fragile.isEmpty() && breaking.hit() == SUCCESS && fragile.isEmpty(), "Final pick break");
        command(helper, POS, "lock apprentice");
        var base = Lockbox.settings(helper.getLevel().getServer());
        var custom = new LockpickingSettings(base.tiers(), base.movement(), base.rewards(), base.input(),
                base.bonuses(), base.jams(), new Durability(3, 4, 7), base.lockedChestBreakBehavior());
        var tool = equip(player);
        var overridden = ChestLocks.beginPicking(chest, player, custom).orElseThrow();
        overridden.hit();
        overridden.miss();
        overridden.timeout();
        helper.assertTrue(tool.getDamageValue() == 21, "Did not settle snapshotted custom costs");
        var creative = helper.makeMockPlayer(GameType.CREATIVE);
        creative.getAbilities().instabuild = true;
        creative.setPos(player.position());
        var free = equip(creative);
        ChestLocks.beginPicking(chest, creative).orElseThrow().timeout();
        helper.assertTrue(free.getDamageValue() == 0, "Creative pick damaged");
    }

    private static void permanent(GameTestHelper helper, ChestBlockEntity chest, Player first, Player second) {
        command(helper, POS, "lock master");
        var pick = equip(first);
        var all = policy(helper, JamScope.ALL, OptionalDouble.empty());
        var stale = ChestLocks.beginPicking(chest, first, all).orElseThrow();
        command(helper, POS, "lock master");
        helper.assertTrue(stale.miss() == INVALID, "Stale attempt affected a fresh lock");
        var attempt = ChestLocks.beginPicking(chest, first, all).orElseThrow();
        attempt.hit();
        attempt.miss();
        helper.assertTrue(pick.getDamageValue() == 0 && attempt.miss() == JAMMED, "Final miss did not jam");
        attempt.timeout();
        helper.assertTrue(pick.getDamageValue() == 36, "Jam must charge 1 + 5 + 5 + 25 exactly once");
        helper.assertTrue(!ChestLocks.canPick(chest, second) && !ChestLocks.canPick(chest, first), "Shared jam");
        command(helper, POS, "inspect");
        var level = helper.getLevel();
        var pos = chest.getBlockPos();
        var template = new StructureTemplate();
        template.fillFromWorld(level, pos, new Vec3i(1, 1, 1), false, List.of());
        var copy = pos.south();
        template.placeInWorld(level, copy, copy, new StructurePlaceSettings(), level.getRandom(), 3);
        helper.assertTrue(ChestLocks.canPick((ChestBlockEntity) level.getBlockEntity(copy), first), "Copied jam");
        var loaded = reload(helper, chest);
        helper.assertTrue(!ChestLocks.canPick(loaded, second), "Shared jam lost after load");
        first.setItemInHand(InteractionHand.MAIN_HAND, ChestTests.key(Difficulty.NOVICE));
        helper.useBlock(POS, first);
        helper.assertTrue(!ChestLocks.canPick(loaded, first) && first.getMainHandItem().getCount() == 2, "Weak key");
        first.setItemInHand(InteractionHand.MAIN_HAND, ChestTests.key(Difficulty.MASTER));
        helper.useBlock(POS, first);
        helper.assertTrue(!ChestLocks.locked(loaded) && first.getMainHandItem().getCount() == 1, "Key recovery");
        command(helper, POS, "lock master");
        helper.assertTrue(ChestLocks.canPick(loaded, first), "New lock inherited jam");
        equip(first);
        var self = ChestLocks.beginPicking(loaded, first, policy(helper, JamScope.SELF, OptionalDouble.empty())).orElseThrow();
        self.miss();
        self.miss();
        helper.assertTrue(!ChestLocks.canPick(loaded, first) && ChestLocks.canPick(loaded, second), "Personal jam");
        command(helper, POS, "unlock");
        helper.assertTrue(!ChestLocks.locked(loaded), "Mapper recovery");
    }

    private static ChestBlockEntity reload(GameTestHelper helper, ChestBlockEntity chest) {
        var level = helper.getLevel();
        var pos = chest.getBlockPos();
        var data = level.getChunkAt(pos).getBlockEntityNbtForSaving(pos, level.registryAccess());
        var restored = (ChestBlockEntity) BlockEntity.loadStatic(pos, chest.getBlockState(), data, level.registryAccess());
        level.setBlockEntity(restored);
        return restored;
    }

    private static void timed(GameTestHelper helper, Player first, Player second) {
        var level = helper.getLevel();
        var relative = new BlockPos(1, 2, 1);
        var pos = helper.absolutePos(relative);
        first.setPos(Vec3.atCenterOf(pos));
        second.setPos(first.position());
        var left = (ChestBlockEntity) level.getBlockEntity(pos);
        var right = (ChestBlockEntity) level.getBlockEntity(pos.east());
        left.setItem(0, new ItemStack(Items.DIAMOND, 9));
        command(helper, relative, "lock master");
        equip(first);
        var timed = ChestLocks.beginPicking(left, first, policy(helper, JamScope.SELF, OptionalDouble.of(0.005))).orElseThrow();
        timed.miss();
        timed.miss();
        helper.assertTrue(!ChestLocks.canPick(right, first) && ChestLocks.canPick(right, second), "Double chest scope");
        equip(second);
        var other = ChestLocks.beginPicking(right, second, policy(helper, JamScope.SELF, OptionalDouble.empty())).orElseThrow();
        other.miss();
        other.miss();
        var a = reload(helper, left);
        var b = reload(helper, right);
        helper.setTime(48000);
        long start = level.getGameTime();
        helper.runAfterDelay(5, () -> helper.assertTrue(level.getGameTime() == start + 5
                && !ChestLocks.canPick(a, first) && !ChestLocks.canPick(b, first), "Expired before six gameplay ticks"));
        helper.runAfterDelay(6, () -> {
            helper.assertTrue(level.getGameTime() == start + 6 && ChestLocks.canPick(a, first) && ChestLocks.canPick(b, first),
                    "Did not reset at six gameplay ticks");
            helper.assertTrue(!ChestLocks.canPick(a, second) && !ChestLocks.canPick(b, second), "Independent disabled timer");
            helper.assertTrue(ChestLocks.locked(a) && !a.canOpen(first), "Expiry unlocked chest");
            command(helper, relative.east(), "unlock");
            helper.assertTrue(!ChestLocks.locked(a) && !ChestLocks.locked(b) && a.getItem(0).getCount() == 9,
                    "Unlock lost contents or failed to clear both halves");
            helper.succeed();
        });
    }
}
