package io.github.product17.lockbox.testing;

import io.github.product17.lockbox.ChestLock;
import io.github.product17.lockbox.ChestLocks;
import io.github.product17.lockbox.LockpickingSettings.Difficulty;
import io.github.product17.lockbox.SkeletonKey;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.product17.lockbox.client.PadlockModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import com.mojang.blaze3d.platform.InputConstants;
import org.joml.Vector3f;
import java.util.Locale;

public final class PadlockClientTest implements FabricClientGameTest {
    private static final BlockPos POS = new BlockPos(0, 100, 0);

    static void waitForLock(ClientGameTestContext context, BlockPos pos, Difficulty tier) {
        context.waitFor(client -> client.level.getBlockEntity(pos) instanceof ChestBlockEntity chest
                && ((ChestLock) chest).lockbox$appearance() == tier && ChestLocks.appearance(chest) == tier
                && ((ChestLock) chest).lockbox$tier().isEmpty() && ((ChestLock) chest).lockbox$jams() == null
                && chest.isEmpty());
    }

    @Override public void runTest(ClientGameTestContext context) {
        context.runOnClient(client -> {
            for (var facing : Direction.Plane.HORIZONTAL) {
                var single = new PoseStack();
                var pair = new PoseStack();
                PadlockModel.position(single, facing, ChestType.SINGLE);
                PadlockModel.position(pair, facing, ChestType.RIGHT);
                float offset = 7.25f / 16;
                var front = new Vector3f(.5f, 8.5f / 16, .5f).add(facing.getStepX() * offset, 0, facing.getStepZ() * offset);
                var partner = facing.getCounterClockWise();
                if (single.last().pose().transformPosition(new Vector3f()).distance(front) > .0001f
                        || pair.last().pose().transformPosition(new Vector3f()).distance(
                                front.add(partner.getStepX() * .5f, 0, partner.getStepZ() * .5f)) > .0001f) {
                    throw new AssertionError("Chest latch alignment for " + facing);
                }
            }
        });
        try (var world = context.worldBuilder().create()) {
            var server = world.getServer();
            var input = context.getInput();
            world.getConnection().waitForChunksDownload();
            server.runCommand("gamerule minecraft:send_command_feedback false");
            server.runCommand("fill -6 99 -5 6 99 6 minecraft:spruce_planks");
            server.runCommand("fill -6 100 -2 6 105 -2 minecraft:stone_bricks");
            server.runCommand("setblock -2 100 -1 minecraft:lantern");
            server.runCommand("setblock 3 100 -1 minecraft:lantern");
            server.runCommand("tp @a 1.2 100 2.6 162 27");
            server.runCommand("gamemode adventure @a");
            server.runCommand("setblock 0 100 0 minecraft:chest[facing=south]");
            server.runCommand("item replace block 0 100 0 container.0 with minecraft:diamond 5");
            world.getConnection().waitForChunksRender();
            input.lookAt(POS);
            input.pressKey(InputConstants.KEY_F1);
            context.waitTicks(12);
            server.runCommand("lockbox chest 0 100 0 lock expert");
            waitForLock(context, POS, Difficulty.EXPERT);
            context.waitTicks(4);
            context.takeScreenshot("padlock-single-locked");
            server.runCommand("lockbox chest 0 100 0 unlock");
            waitForLock(context, POS, null);
            context.waitTicks(4);
            context.takeScreenshot("padlock-single-unlocked");

            server.runCommand("setblock 0 100 0 minecraft:trapped_chest[facing=south,type=right]");
            server.runCommand("setblock 1 100 0 minecraft:trapped_chest[facing=south,type=left]");
            server.runCommand("setblock 0 100 0 minecraft:trapped_chest[facing=south,type=right]");
            server.runCommand("tp @a 1.5 100 3.1 169 23");
            context.waitFor(client -> client.level.getBlockState(POS).getValue(ChestBlock.TYPE) == ChestType.RIGHT);
            context.waitTicks(10);
            server.runCommand("lockbox chest 1 100 0 lock master");
            waitForLock(context, POS, Difficulty.MASTER);
            waitForLock(context, POS.east(), Difficulty.MASTER);
            context.waitTicks(4);
            context.takeScreenshot("padlock-double-locked");
            server.runCommand("lockbox chest 0 100 0 unlock");
            waitForLock(context, POS, null);
            waitForLock(context, POS.east(), null);
            context.waitTicks(4);
            context.takeScreenshot("padlock-double-unlocked");
            input.pressKey(InputConstants.KEY_F1);
            server.runCommand("lockbox chest 1 100 0 lock master");
            waitForLock(context, POS, Difficulty.MASTER);
            server.runCommand("item replace entity @a weapon.mainhand with lockbox:master_skeleton_key");
            context.waitFor(client -> client.player.getMainHandItem().getItem() instanceof SkeletonKey);
            input.lookAt(POS);
            context.waitTicks(5);
            input.pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitForScreen(ContainerScreen.class);
            waitForLock(context, POS, null);
            waitForLock(context, POS.east(), null);
            input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitForScreen(null);
            world.getConnection().waitForServerboundPackets();
            input.pressKey(InputConstants.KEY_F1);
            context.waitTicks(14);
            server.runCommand("fill 0 100 0 1 100 0 minecraft:air");
            server.runCommand("setblock 0 100 0 minecraft:chest[facing=south,type=right]");
            server.runCommand("setblock 1 100 0 minecraft:chest[facing=south,type=left]");
            server.runCommand("lockbox chest 0 100 0 lock novice");
            waitForLock(context, POS.east(), Difficulty.NOVICE);
            server.runCommand("lockbox chest 1 100 0 lock journeyman");
            waitForLock(context, POS, Difficulty.JOURNEYMAN);
            waitForLock(context, POS.east(), Difficulty.JOURNEYMAN);
            context.waitTicks(4);
            context.takeScreenshot("padlock-double-brass");
            server.runCommand("lockbox chest 0 100 0 unlock");
            waitForLock(context, POS.east(), null);

            server.runCommand("fill -2 100 0 2 100 0 minecraft:air");
            server.runCommand("fill -6 98 1 6 98 6 minecraft:spruce_planks");
            server.runCommand("fill -6 99 1 6 99 6 minecraft:air");
            server.runCommand("tp @a 0.5 99 3.25 180 4");
            for (var tier : Difficulty.values()) {
                int x = tier.ordinal() - 2;
                String block = tier.ordinal() % 2 == 0 ? "chest" : "trapped_chest";
                server.runCommand("setblock " + x + " 100 0 minecraft:" + block + "[facing=south]");
                server.runCommand("lockbox chest " + x + " 100 0 lock " + tier.name().toLowerCase(Locale.ROOT));
                waitForLock(context, POS.east(x), tier);
            }
            world.getConnection().waitForChunksRender();
            context.waitTicks(12);
            context.takeScreenshot(TestScreenshotOptions.of("padlock-tier-lineup").withSize(1920, 1080));
            for (var tier : Difficulty.values()) {
                double x = tier.ordinal() - 1.5;
                server.runCommand("tp @a " + x + " 99 1.63 180 10");
                context.waitTicks(8);
                context.takeScreenshot(TestScreenshotOptions.of("padlock-" + tier.name().toLowerCase(Locale.ROOT))
                        .withSize(960, 720));
            }
            server.runCommand("tp @a 0 99 5.5 180 2");
            server.runCommand("fill -5 100 0 4 100 0 minecraft:air");
            for (var tier : Difficulty.values()) {
                int x = tier.ordinal() * 2 - 5;
                String block = tier.ordinal() % 2 == 0 ? "chest" : "trapped_chest";
                server.runCommand("setblock " + x + " 100 0 minecraft:" + block + "[facing=south,type=right]");
                server.runCommand("setblock " + (x + 1) + " 100 0 minecraft:" + block + "[facing=south,type=left]");
                server.runCommand("lockbox chest " + x + " 100 0 lock " + tier.name().toLowerCase(Locale.ROOT));
                var right = POS.east(x);
                waitForLock(context, right, tier);
                waitForLock(context, right.east(), tier);
                context.waitFor(client -> client.level.getBlockState(right).getValue(ChestBlock.TYPE) == ChestType.RIGHT
                        && client.level.getBlockState(right.east()).getValue(ChestBlock.TYPE) == ChestType.LEFT);
            }
            world.getConnection().waitForChunksRender();
            context.waitTicks(12);
            context.takeScreenshot(TestScreenshotOptions.of("padlock-double-tier-lineup").withSize(3200, 1280));
            input.pressKey(InputConstants.KEY_F1);
        }
    }
}
