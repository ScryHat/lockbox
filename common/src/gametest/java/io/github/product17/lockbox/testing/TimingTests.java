package io.github.product17.lockbox.testing;

import io.github.product17.lockbox.ChestLocks;
import io.github.product17.lockbox.Lockpick;
import io.github.product17.lockbox.LockpickingSettings;
import io.github.product17.lockbox.Lockbox;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;
import io.github.product17.lockbox.PuzzleSession;
import io.github.product17.lockbox.PuzzleState;
import io.github.product17.lockbox.PuzzleState.Action;
import io.github.product17.lockbox.PuzzleState.Button;
import io.github.product17.lockbox.PuzzleState.Stage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;

final class TimingTests {
    static final String TOP_PICK = "lockbox:lockpick[attribute_modifiers=["
            + "{type:'lockbox:precision',id:'lockbox:p',amount:12,operation:'add_value',slot:'mainhand'},"
            + "{type:'lockbox:control',id:'lockbox:c',amount:35,operation:'add_value',slot:'mainhand'},"
            + "{type:'lockbox:chance',id:'lockbox:m',amount:3,operation:'add_value',slot:'mainhand'},"
            + "{type:'lockbox:time',id:'lockbox:t',amount:10,operation:'add_value',slot:'mainhand'}"
            + "],enchantments={'lockbox:one_last_turn':1,'minecraft:unbreaking':3,'minecraft:mending':1}]";
    private static final BlockPos POS = new BlockPos(4, 2, 1);
    private final GameTestHelper helper;
    private final ChestBlockEntity chest;
    private final Player player;
    private final ItemStack pick;
    private PuzzleSession session;
    private long now;

    private TimingTests(GameTestHelper helper, String tier) {
        this.helper = helper;
        helper.setBlock(POS, Blocks.CHEST);
        chest = (ChestBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(POS));
        ChestTests.command(helper, POS, "lock " + tier);
        player = helper.makeMockPlayer(GameType.ADVENTURE);
        player.setPos(Vec3.atCenterOf(chest.getBlockPos()));
        pick = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("lockbox:lockpick")));
        player.setItemInHand(InteractionHand.MAIN_HAND, pick);
        session = create(player);
    }

    private PuzzleSession create(Player owner) {
        return new PuzzleSession(ChestLocks.beginPicking(chest, owner).orElseThrow(), RandomSource.create(178), now);
    }

    private static Action action(PuzzleState state, Button button, long elapsed) {
        return new Action(state.id(), state.revision(), button, elapsed);
    }

    private void start() {
        var start = action(session.state(), Button.START, 0);
        helper.assertTrue(session.input(start, now, 0) && !session.input(start, now, 0), "Duplicate Start");
    }

    private PuzzleState tap(Stage desired) {
        var before = session.state();
        var pin = before.pins().get(before.index());
        int elapsed = before.delay() + 1;
        while (elapsed < 3000 && pin.judge(before.phaseAge() + elapsed) != desired) elapsed++;
        helper.assertTrue(elapsed < 3000, "Unreachable timing band");
        var tap = action(before, Button.TAP, elapsed);
        now += elapsed + 55;
        helper.assertTrue(session.input(tap, now, 10) && !session.input(tap, now, 10), "Duplicate pin advanced");
        return session.state();
    }

    static void run(GameTestHelper helper) {
        new TimingTests(helper, "journeyman").bonusesAndOpen();
        new TimingTests(helper, "master").fastWindow();
        new TimingTests(helper, "novice").cancellation();
        new TimingTests(helper, "novice").race();
        new TimingTests(helper, "master").equipment();
        new TimingTests(helper, "expert").finalTurn();
        new TimingTests(helper, "novice").retryWin();
    }

    private ItemStack parse(String item) {
        try {
            return new ItemParser(helper.getLevel().registryAccess()).parse(new StringReader(item)).createItemStack(1);
        } catch (CommandSyntaxException e) {
            throw new AssertionError(e);
        }
    }

    private ItemStack enchanted() {
        var tool = parse(TOP_PICK);
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        session = create(player);
        return tool;
    }

    private void equipment() {
        var plain = session.state();
        var tool = enchanted();
        var enchantment = helper.getLevel().registryAccess().getOrThrow(Lockpick.ONE_LAST_TURN);
        helper.assertTrue(enchantment.is(EnchantmentTags.TREASURE) && !enchantment.is(EnchantmentTags.IN_ENCHANTING_TABLE)
                && !enchantment.is(EnchantmentTags.ON_RANDOM_LOOT) && enchantment.value().getMaxLevel() == 1
                && enchantment.value().isSupportedItem(tool) && !enchantment.value().isSupportedItem(new ItemStack(Items.STICK))
                && tool.getEnchantments().getLevel(enchantment) == 1, "Treasure restrictions");
        var enhanced = session.state();
        helper.assertTrue(enhanced.allowed() == 2 && enhanced.maximum() == 16000, "Equipped time or chances missing");
        for (int i = 0; i < plain.pins().size(); i++) {
            var a = plain.pins().get(i);
            var b = enhanced.pins().get(i);
            helper.assertTrue(b.bottom() - b.top() > a.bottom() - a.top() && Math.abs(b.rate() - .65 * a.rate()) < 1e-8,
                    "Equipped precision/control missing");
        }
        player.setItemSlot(EquipmentSlot.HEAD, parse("leather_helmet[attribute_modifiers=["
                + "{type:'lockbox:chance',id:'lockbox:hat',amount:2.7,operation:'add_value',slot:'head'},"
                + "{type:'lockbox:time',id:'lockbox:wrong',amount:30,operation:'add_value',slot:'feet'}]]"));
        var base = Lockbox.settings(helper.getLevel().getServer());
        for (int chance = 0; chance <= 2; chance++) {
            var gear = new LockpickingSettings.Bonuses(0, 0, chance, 0);
            var master = base.resolve(plain.difficulty(), gear);
            helper.assertTrue(master.tier().allowedMisses() == (chance == 2 ? 1 : 0), "Master Chance threshold");
        }
        var settings = new LockpickingSettings(base.tiers(), base.movement(), base.rewards(), base.input(),
                new LockpickingSettings.Bonuses(0, 0, .5, 1.25), base.jams(), base.durability(), base.lockedChestBreakBehavior());
        var round = ChestLocks.beginPicking(chest, player, settings).orElseThrow().round();
        helper.assertTrue(round.tier().allowedMisses() == 5 && round.seconds() == 17.25
                && session.state().allowed() == 2, "Gear slots, baseline addition or attempt snapshot");
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        helper.assertTrue(round.tier().allowedMisses() == 5 && create(player).state().allowed() == 2, "Gear change");
        start();
        session.cancel();
        helper.assertTrue(!tool.isEmpty() && !session.state().lastTurn(), "Deliberate exit activated enchantment");
    }

    private void finalTurn() {
        var tool = enchanted();
        tool.set(DataComponents.UNBREAKABLE, net.minecraft.util.Unit.INSTANCE);
        start();
        for (int i = 0; i < 3; i++) tap(Stage.MISS);
        tap(Stage.PERFECT);
        tap(Stage.PERFECT);
        var retry = tap(Stage.MISS);
        helper.assertTrue(retry.lastTurn() && retry.stage() == Stage.LAST_TURN && retry.index() == 2
                && retry.missesLeft() == 3 && retry.remaining() == 17000 && retry.maximum() == 17000
                && retry.streak() == 0 && !tool.isEmpty() && ChestLocks.canPick(chest, player), "First jam not rescued");
        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        var saved = ItemStack.CODEC.encodeStart(ops, tool).getOrThrow();
        var restored = ItemStack.CODEC.parse(ops, saved).getOrThrow();
        var owner = TestHelpers.mockPlayer(helper, GameType.ADVENTURE);
        owner.setPos(player.position());
        owner.setItemInHand(InteractionHand.MAIN_HAND, restored);
        helper.assertTrue(ChestLocks.beginPicking(chest, owner).isEmpty(), "Saved commitment reused");
        restored.inventoryTick(helper.getLevel(), owner, EquipmentSlot.MAINHAND);
        helper.assertTrue(restored.isEmpty(), "Orphaned committed pick survived inventory cleanup");
        tap(Stage.MISS);
        helper.assertTrue(tap(Stage.PERFECT).bonus() == 0 && tap(Stage.PERFECT).bonus() == 0,
                "Farmed replayed pins after retry");
        for (int i = 0; i < 3; i++) tap(Stage.MISS);
        helper.assertTrue(session.state().stage() == Stage.JAMMED && tool.isEmpty() && !ChestLocks.canPick(chest, player),
                "Second jam did not break unbreakable pick or save jam");
        ChestTests.command(helper, POS, "lock expert");
        var swapped = enchanted();
        start();
        now += 23000;
        session.tick(now, 0);
        player.getInventory().setItem(8, swapped);
        var replacement = parse(TOP_PICK);
        player.setItemInHand(InteractionHand.MAIN_HAND, replacement);
        session.tick(now + 1, 0);
        helper.assertTrue(swapped.isEmpty() && replacement.getCount() == 1 && replacement.getDamageValue() == 0,
                "Swapped final-turn pick escaped or replacement consumed");
        var cancelled = enchanted();
        start();
        now += 23000;
        session.tick(now, 0);
        session.cancel();
        helper.assertTrue(cancelled.isEmpty(), "Leaving final turn saved pick");
        var expired = enchanted();
        start();
        now += 23000;
        session.tick(now, 0);
        now += 23000;
        session.tick(now, 0);
        helper.assertTrue(session.state().stage() == Stage.TIMEOUT && expired.isEmpty()
                && ChestLocks.canPick(chest, player), "Second timeout did not break pick or created jam");
    }

    private void retryWin() {
        var tool = enchanted();
        start();
        tap(Stage.PERFECT);
        now += 32000;
        session.tick(now, 0);
        var retry = session.state();
        helper.assertTrue(retry.stage() == Stage.LAST_TURN && retry.index() == 1 && retry.remaining() == 20000,
                "Timeout did not restore original timer and pins");
        tap(Stage.HIT);
        var win = tap(Stage.HIT);
        helper.assertTrue(win.stage() == Stage.WON && tool.isEmpty() && !ChestLocks.locked(chest), "Win kept pick");
        session.input(action(win, Button.OPEN, 600), now + 600, 0);
        helper.assertTrue(session.opening(), "Broken pick blocked Open");
    }

    private void bonusesAndOpen() {
        start();
        helper.assertTrue(tap(Stage.PERFECT).bonus() == 1000, "Perfect did not award one second");
        tap(Stage.HIT);
        var miss = tap(Stage.MISS);
        helper.assertTrue(miss.index() == 1 && miss.missesLeft() == 0, "Setback");
        var replay = tap(Stage.PERFECT);
        helper.assertTrue(replay.bonus() == 0, "Farmed a regained pin");
        tap(Stage.PERFECT);
        tap(Stage.HIT);
        helper.assertTrue(pick.getDamageValue() == 0, "Premature wear");
        var win = tap(Stage.PERFECT);
        helper.assertTrue(win.stage() == Stage.WON && win.bonus() == 1000 && win.streakBonus() == 0
                && pick.getDamageValue() == 11 && !ChestLocks.locked(chest), "Final pin did not settle");
        helper.assertTrue(!session.input(action(win, Button.OPEN, 0), now, 0), "Ignored Open delay");
        helper.setBlock(POS, Blocks.AIR);
        helper.setBlock(POS, Blocks.CHEST);
        session.input(action(win, Button.OPEN, 700), now + 700, 0);
        helper.assertTrue(!session.opening() && pick.getDamageValue() == 11, "Opened a replacement or charged twice");
    }

    private void fastWindow() {
        start();
        var before = session.state();
        helper.assertTrue(!session.input(new Action(before.id() + 1, before.revision(), Button.TAP, 10), 10, 0),
                "Wrong session accepted");
        helper.assertTrue(tap(Stage.PERFECT).stage() == Stage.PERFECT, "Missed sub-tick Master center after network delay");
        var after = session.state();
        helper.assertTrue(!session.input(action(after, Button.TAP, Long.MAX_VALUE), now + 1, 0), "Skipped cooldown");
        helper.assertTrue(session.tick(now + after.remaining() + 76, 0) && session.state().stage() == Stage.TIMEOUT
                && pick.getDamageValue() == 26 && ChestLocks.canPick(chest, player), "Timeout settlement");
    }

    private void cancellation() {
        session.cancel();
        helper.assertTrue(pick.getDamageValue() == 0, "Charged before Start");
        session = create(player);
        start();
        tap(Stage.MISS);
        session.cancel();
        session.cancel();
        helper.assertTrue(pick.getDamageValue() == 10 && ChestLocks.locked(chest), "Cancelled round wear");
        session = create(player);
        start();
        player.getInventory().setItem(8, pick);
        player.setItemInHand(InteractionHand.MAIN_HAND, pick.copy());
        helper.assertTrue(session.tick(now, 0) && pick.getDamageValue() == 15
                && player.getMainHandItem().getDamageValue() == 10, "Pick swap charged the wrong stack");
        session = create(player);
        start();
        player.setPos(player.position().add(20, 0, 0));
        helper.assertTrue(session.tick(now, 0) && player.getMainHandItem().getDamageValue() == 15,
                "Distance did not end the attempt");
    }

    private void race() {
        var other = helper.makeMockPlayer(GameType.SURVIVAL);
        other.setPos(player.position());
        other.setItemInHand(InteractionHand.MAIN_HAND, pick.copy());
        var competing = create(other);
        competing.input(action(competing.state(), Button.START, 0), now, 0);
        start();
        tap(Stage.HIT);
        tap(Stage.HIT);
        var win = tap(Stage.HIT);
        helper.assertTrue(competing.tick(now, 0) && competing.state().stage() == Stage.CLOSED
                && other.getMainHandItem().getDamageValue() == 5, "Other player kept a live attempt");
        session.input(action(win, Button.OPEN, 501), now + 501, 0);
        helper.assertTrue(session.opening() && pick.getDamageValue() == 3, "Valid Open rejected");
    }
}
