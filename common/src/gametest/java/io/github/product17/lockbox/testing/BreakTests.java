package io.github.product17.lockbox.testing;

import io.github.product17.lockbox.ChestLock;
import io.github.product17.lockbox.ChestLocks;
import io.github.product17.lockbox.Lockbox;
import io.github.product17.lockbox.LockpickingSettings.BreakBehavior;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static io.github.product17.lockbox.LockpickingSettings.BreakBehavior.*;
import static io.github.product17.lockbox.testing.ChestTests.command;

final class BreakTests {
    private static final BlockPos POS = new BlockPos(2, 3, 3);
    private final GameTestHelper helper;
    private final ServerPlayer survival;
    private final ServerPlayer creative;

    private BreakTests(GameTestHelper helper) {
        this.helper = helper;
        survival = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        creative = (ServerPlayer) helper.makeMockServerPlayer(GameType.CREATIVE);
    }

    static void run(GameTestHelper helper) {
        var tests = new BreakTests(helper);
        try {
            for (var mode : BreakBehavior.values()) {
                tests.reload(mode);
                tests.single(mode, false);
                tests.single(mode, true);
                tests.creative(mode);
                tests.pendingLoot(mode);
            }
            tests.doubleChest();
        } finally {
            var server = helper.getLevel().getServer();
            Lockbox.reload(server, server.getResourceManager());
        }
    }

    private void reload(BreakBehavior mode) {
        var server = helper.getLevel().getServer();
        var id = Identifier.parse("lockbox:lockpicking/defaults.json");
        var file = server.getResourceManager().getResource(id).orElseThrow();
        try (var stream = file.open()) {
            byte[] bytes = new String(stream.readAllBytes(), StandardCharsets.UTF_8)
                    .replace("\"prevent\"", "\"" + mode.name().toLowerCase(Locale.ROOT) + "\"")
                    .getBytes(StandardCharsets.UTF_8);
            Lockbox.reload(server, key -> key.equals(id)
                    ? Optional.of(new Resource(file.source(), () -> new ByteArrayInputStream(bytes))) : Optional.empty());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        helper.assertTrue(Lockbox.settings(server).lockedChestBreakBehavior() == mode, "Mode not loaded: " + mode);
    }

    private ChestBlockEntity chest(BlockPos pos) {
        return (ChestBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
    }

    private void create(Block block) {
        helper.setBlock(POS, block);
        chest(POS).setItem(4, new ItemStack(Items.DIAMOND, 7));
        helper.assertTrue(command(helper, POS, "lock expert") == 1, "Lock setup failed");
    }

    private List<ItemStack> collect() {
        var stacks = new ArrayList<ItemStack>();
        for (var entity : helper.getEntities(EntityTypes.ITEM)) {
            stacks.add(entity.getItem().copy());
            entity.discard();
        }
        return stacks;
    }

    private void clear(BlockPos pos) {
        helper.getLevel().setBlock(helper.absolutePos(pos), Blocks.AIR.defaultBlockState(),
                Block.UPDATE_ALL | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS);
    }

    private List<ItemStack> explode() {
        var level = helper.getLevel();
        var pos = helper.absolutePos(POS);
        var explosion = new ServerExplosion(level, null, null, null, Vec3.atCenterOf(pos), 1, false,
                Explosion.BlockInteraction.DESTROY);
        var drops = new ArrayList<ItemStack>();
        level.getBlockState(pos).onExplosionHit(level, pos, explosion, (stack, location) -> drops.add(stack));
        drops.addAll(collect());
        return drops;
    }

    private void single(BreakBehavior mode, boolean explosion) {
        var block = explosion ? Blocks.TRAPPED_CHEST : Blocks.CHEST;
        create(block);
        List<ItemStack> drops;
        if (explosion) drops = explode();
        else {
            boolean mined = survival.gameMode.destroyBlock(helper.absolutePos(POS));
            helper.assertTrue(mined == (mode != PREVENT), "Player break: " + mode);
            drops = collect();
        }
        String label = mode + " explosion=" + explosion + ": " + drops;
        if (mode == PREVENT) {
            helper.assertTrue(chest(POS) != null && ChestLocks.locked(chest(POS)) && drops.isEmpty(), label);
            command(helper, POS, "unlock");
            helper.assertTrue(survival.gameMode.destroyBlock(helper.absolutePos(POS)), "Unlocked chest protected");
            helper.assertTrue(collect().stream().anyMatch(s -> s.is(Items.DIAMOND) && s.getCount() == 7), "Unlocked contents");
            return;
        }
        helper.assertTrue(chest(POS) == null && drops.stream().filter(s -> s.is(block.asItem())).mapToInt(ItemStack::getCount).sum() == 1,
                "Missing/duplicate shell " + label);
        helper.assertTrue(drops.size() == (mode == DROP ? 2 : 1)
                && drops.stream().filter(s -> s.is(Items.DIAMOND)).mapToInt(ItemStack::getCount).sum() == (mode == DROP ? 7 : 0), label);
        if (mode == PRESERVE) {
            var copy = drops.getFirst().copy();
            place(drops.getFirst(), POS);
            helper.assertTrue(ChestLocks.locked(chest(POS)) && chest(POS).getItem(4).isEmpty(), "Exposed preserved slot");
            command(helper, POS, "unlock");
            helper.assertTrue(chest(POS).getItem(4).getCount() == 7, "Lost preserved contents");
            clear(POS);
            place(copy, POS);
            helper.assertTrue(chest(POS).isEmpty() && !ChestLocks.locked(chest(POS)), "Copied seal duplicated inventory");
            clear(POS);
        }
    }

    private void place(ItemStack item, BlockPos relative) {
        helper.assertTrue(ItemContainerContents.EMPTY.equals(item.get(DataComponents.CONTAINER)) && !item.has(DataComponents.CONTAINER_LOOT)
                && !item.has(DataComponents.BLOCK_ENTITY_DATA), "Sealed item leaked contents");
        var pos = helper.absolutePos(relative);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        var context = new BlockPlaceContext(helper.getLevel(), null, InteractionHand.MAIN_HAND, item, hit);
        helper.assertTrue(((BlockItem) item.getItem()).place(context).consumesAction() && item.isEmpty(), "Placement failed");
    }

    private void creative(BreakBehavior mode) {
        create(Blocks.CHEST);
        helper.assertTrue(creative.gameMode.destroyBlock(helper.absolutePos(POS)) && chest(POS) == null, "Creative " + mode);
        var drops = collect();
        switch (mode) {
            case PREVENT, DESTROY -> helper.assertTrue(drops.isEmpty(), "Creative leaked contents: " + drops);
            case DROP -> helper.assertTrue(drops.size() == 1 && drops.getFirst().is(Items.DIAMOND), "Creative drop");
            case PRESERVE -> {
                helper.assertTrue(drops.size() == 1 && drops.getFirst().is(Items.CHEST), "Creative preserve");
                place(drops.getFirst(), POS);
                helper.assertTrue(ChestLocks.locked(chest(POS)), "Creative lost lock");
                clear(POS);
            }
        }
    }

    private void doubleChest() {
        var level = helper.getLevel();
        var state = Blocks.TRAPPED_CHEST.defaultBlockState();
        level.setBlock(helper.absolutePos(POS), state.setValue(ChestBlock.TYPE, ChestType.LEFT), 2);
        level.setBlock(helper.absolutePos(POS.east()), state.setValue(ChestBlock.TYPE, ChestType.RIGHT), 2);
        chest(POS).setItem(0, new ItemStack(Items.DIAMOND, 2));
        chest(POS.east()).setItem(0, new ItemStack(Items.GOLD_INGOT, 3));
        command(helper, POS, "lock master");
        var left = explode();
        helper.assertTrue(left.size() == 1 && ChestLocks.locked(chest(POS.east())), "Split double exposed partner");
        survival.gameMode.destroyBlock(helper.absolutePos(POS.east()));
        var right = collect();
        helper.assertTrue(right.size() == 1, "Double dropped extra items");
        place(left.getFirst(), POS);
        place(right.getFirst(), POS.east());
        for (var pos : List.of(POS, POS.east())) {
            helper.assertTrue(((ChestLock) chest(pos)).lockbox$tier().equals("master"), "Lost tier on half");
        }
        command(helper, POS, "unlock");
        helper.assertTrue(chest(POS).getItem(0).getCount() == 2 && chest(POS.east()).getItem(0).getCount() == 3,
                "Double contents mixed");
        clear(POS);
        clear(POS.east());
    }

    private void pendingLoot(BreakBehavior mode) {
        helper.setBlock(POS, Blocks.CHEST);
        chest(POS).setLootTable(BuiltInLootTables.SIMPLE_DUNGEON);
        chest(POS).setLootTableSeed(179);
        command(helper, POS, "lock novice");
        var original = chest(POS);
        var drops = explode();
        switch (mode) {
            case PREVENT -> helper.assertTrue(chest(POS) == original && original.getLootTable() != null
                    && drops.isEmpty(), "Protected chest rolled loot");
            case DESTROY -> helper.assertTrue(original.getLootTable() != null && drops.size() == 1
                    && drops.getFirst().is(Items.CHEST), "Destroyed chest generated loot");
            case DROP -> helper.assertTrue(original.getLootTable() == null && drops.size() > 1,
                    "Vanilla loot did not roll and spill");
            case PRESERVE -> {
                helper.assertTrue(drops.size() == 1, "Unrolled inventory leaked");
                place(drops.getFirst(), POS);
                helper.assertTrue(chest(POS).getLootTable() == BuiltInLootTables.SIMPLE_DUNGEON
                        && chest(POS).getLootTableSeed() == 179 && ChestLocks.locked(chest(POS)), "Pending loot changed");
            }
        }
        clear(POS);
    }
}
