package io.github.product17.lockbox.testing;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.product17.lockbox.ChestLocks;
import io.github.product17.lockbox.SkeletonKey;
import io.github.product17.lockbox.LockpickingSettings.Difficulty;
import net.minecraft.advancements.predicates.ItemPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.LockCode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.IntConsumer;

public final class ChestTests {
    private static final BlockPos POS = new BlockPos(1, 2, 1);

    static ItemStack key(Difficulty tier) {
        var id = Identifier.fromNamespaceAndPath("lockbox", SkeletonKey.name(tier));
        return new ItemStack(BuiltInRegistries.ITEM.getValue(id), 2);
    }

    static int command(GameTestHelper helper, BlockPos relative, String action) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(relative);
        var server = level.getServer();
        try {
            return server.getCommands().getDispatcher().execute("lockbox chest " + pos.getX() + " " + pos.getY()
                    + " " + pos.getZ() + " " + action, server.createCommandSourceStack().withLevel(level));
        } catch (CommandSyntaxException error) {
            throw new AssertionError(error);
        }
    }

    public static void run(GameTestHelper helper, Function<BlockPos, IntConsumer> transfer) {
        BreakTests.run(helper);
        var level = helper.getLevel();
        var pos = helper.absolutePos(POS);
        helper.setBlock(POS, Blocks.CHEST);
        var chest = (ChestBlockEntity) level.getBlockEntity(pos);
        var player = helper.makeMockPlayer(GameType.ADVENTURE);
        player.setPos(Vec3.atCenterOf(pos).add(0, 0, 1));
        chest.setItem(0, new ItemStack(Items.DIAMOND, 12));
        helper.assertTrue(chest.getUpdateTag(level.registryAccess()).isEmpty() && chest.getUpdatePacket() == null,
                "Unmanaged chest sent Lockbox data");
        var cached = transfer.apply(pos);
        cached.accept(1);
        for (Difficulty lock : Difficulty.values()) {
            for (Difficulty key : Difficulty.values()) {
                var label = key + " on " + lock;
                helper.assertTrue(command(helper, POS, "lock " + lock.name().toLowerCase(Locale.ROOT)) == 1, label);
                helper.assertTrue(!chest.canOpen(player) && chest.createMenu(1, player.getInventory(), player) == null,
                        "Menu exposed: " + label);
                player.setItemInHand(InteractionHand.MAIN_HAND, key(key));
                helper.useBlock(POS, player);
                boolean success = key.ordinal() >= lock.ordinal();
                helper.assertTrue(chest.canOpen(player) == success, "Access: " + label);
                helper.assertTrue(player.getMainHandItem().getCount() == (success ? 1 : 2), "Consumption: " + label);
                command(helper, POS, "unlock");
                helper.useBlock(POS, player);
                helper.assertTrue(player.getMainHandItem().getCount() == (success ? 1 : 2), "Ordinary chest: " + label);
            }
        }
        command(helper, POS, "lock expert");
        var visual = chest.getUpdateTag(level.registryAccess());
        helper.assertTrue(visual.size() == 1 && visual.getByteOr("lockbox:appearance", (byte) -1) == 4
                && chest.getUpdatePacket() instanceof ClientboundBlockEntityDataPacket packet
                && packet.getTag().equals(visual), "Lock update must contain only the Expert appearance");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, key(Difficulty.MASTER));
        helper.useBlock(POS, player);
        helper.assertTrue(ChestLocks.locked(chest) && player.getOffhandItem().getCount() == 2, "Used offhand key");
        player.setItemInHand(InteractionHand.MAIN_HAND, key(Difficulty.MASTER));
        helper.setBlock(POS.above(), Blocks.STONE);
        helper.useBlock(POS, player);
        helper.assertTrue(ChestLocks.locked(chest) && player.getMainHandItem().getCount() == 2, "Used key under blocked lid");
        helper.setBlock(POS.above(), Blocks.AIR);
        cached.accept(0);
        transfer.apply(pos).accept(0);
        helper.assertTrue(chest.removeItem(0, 2).isEmpty() && chest.removeItemNoUpdate(0).isEmpty(), "Direct removal");
        chest.setItem(0, ItemStack.EMPTY);
        var restored = (ChestBlockEntity) BlockEntity.loadStatic(pos, chest.getBlockState(),
                chest.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
        helper.assertTrue(ChestLocks.locked(restored), "Serialized chest lost lock");
        var template = new StructureTemplate();
        template.fillFromWorld(level, pos, new Vec3i(1, 1, 1), false, List.of());
        var copy = helper.absolutePos(POS.south(3));
        template.placeInWorld(level, copy, copy, new StructurePlaceSettings(), level.getRandom(), 3);
        var placed = (ChestBlockEntity) level.getBlockEntity(copy);
        helper.assertTrue(ChestLocks.locked(placed), "Structure lost lock");
        command(helper, POS.south(3), "unlock");
        helper.assertTrue(placed.getItem(0).getCount() == 11, "Structure lost contents");
        var creative = helper.makeMockPlayer(GameType.CREATIVE);
        creative.getAbilities().instabuild = true;
        creative.setPos(player.position());
        creative.setItemInHand(InteractionHand.MAIN_HAND, key(Difficulty.EXPERT));
        helper.useBlock(POS, creative);
        helper.assertTrue(chest.getUpdateTag(level.registryAccess()).isEmpty()
                && chest.getUpdatePacket() instanceof ClientboundBlockEntityDataPacket clear
                && clear.getTag().size() == 1 && clear.getTag().getByteOr("lockbox:appearance", (byte) -1) == 0,
                "Key unlock failed to clear visible marker");
        helper.assertTrue(creative.getMainHandItem().getCount() == 2 && chest.getItem(0).getCount() == 11,
                "Creative consumed a key or contents changed");
        cached.accept(1);
        doubleChest(helper, transfer, player);
        vanillaLock(helper);
        TimingTests.run(helper);
        AttemptTests.run(helper);
    }

    private static void vanillaLock(GameTestHelper helper) {
        var relative = POS.south(2);
        var pos = helper.absolutePos(relative);
        helper.setBlock(relative, Blocks.TRAPPED_CHEST);
        var chest = (ChestBlockEntity) helper.getLevel().getBlockEntity(pos);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(Vec3.atCenterOf(pos));
        player.setItemInHand(InteractionHand.MAIN_HAND, key(Difficulty.NOVICE));
        command(helper, relative, "lock novice");
        helper.useBlock(relative, player);
        helper.assertTrue(chest.canOpen(player) && player.getMainHandItem().getCount() == 1, "Survival trapped chest");
        var stack = new ItemStack(Items.TRAPPED_CHEST);
        stack.set(DataComponents.LOCK, new LockCode(ItemPredicate.Builder.item()
                .of(BuiltInRegistries.ITEM, Items.STICK).build()));
        chest.applyComponentsFromItemStack(stack);
        helper.assertTrue(command(helper, relative, "lock novice") == 0, "Replaced vanilla lock");
        command(helper, relative, "unlock");
        player.setItemInHand(InteractionHand.MAIN_HAND, key(Difficulty.MASTER));
        helper.useBlock(relative, player);
        helper.assertTrue(!chest.canOpen(player) && player.getMainHandItem().getCount() == 2, "Bypassed vanilla lock");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        helper.assertTrue(chest.canOpen(player), "Original vanilla key no longer works");
    }

    private static void doubleChest(GameTestHelper helper, Function<BlockPos, IntConsumer> transfer, Player player) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(POS);
        var state = Blocks.CHEST.defaultBlockState();
        level.setBlock(pos, state.setValue(ChestBlock.TYPE, ChestType.LEFT), 2);
        level.setBlock(pos.east(), state.setValue(ChestBlock.TYPE, ChestType.RIGHT), 2);
        var left = (ChestBlockEntity) level.getBlockEntity(pos);
        var right = (ChestBlockEntity) level.getBlockEntity(pos.east());
        right.setItem(0, new ItemStack(Items.DIAMOND, 8));
        var cached = transfer.apply(pos.east());
        command(helper, POS, "lock master");
        helper.assertTrue(ChestLocks.locked(right) && !right.canOpen(player), "Partner unlocked");
        cached.accept(0);
        transfer.apply(pos).accept(0);
        helper.setBlock(POS.above(), Blocks.HOPPER);
        helper.setBlock(POS.east().below(), Blocks.HOPPER);
        var top = (HopperBlockEntity) level.getBlockEntity(pos.above());
        var bottom = (HopperBlockEntity) level.getBlockEntity(pos.east().below());
        top.setItem(0, new ItemStack(Items.EMERALD, 3));
        HopperBlockEntity.pushItemsTick(level, pos.above(), top.getBlockState(), top);
        helper.assertTrue(top.getItem(0).getCount() == 3 && !HopperBlockEntity.suckInItems(level, bottom)
                && bottom.isEmpty(), "Hopper moved items through lock");
        player.setItemInHand(InteractionHand.MAIN_HAND, key(Difficulty.MASTER));
        helper.useBlock(POS.east(), player);
        helper.assertTrue(left.canOpen(player) && right.canOpen(player) && player.getMainHandItem().getCount() == 1,
                "Opening from partner did not unlock both for one key");
        helper.assertTrue(left.getItem(0).getCount() == 10 && right.getItem(0).getCount() == 8, "Lost chest contents");
        cached.accept(1);
        HopperBlockEntity.pushItemsTick(level, pos.above(), top.getBlockState(), top);
        helper.assertTrue(top.getItem(0).getCount() == 2 && HopperBlockEntity.suckInItems(level, bottom)
                && !bottom.isEmpty(), "Hoppers did not resume after unlock");
    }
}
