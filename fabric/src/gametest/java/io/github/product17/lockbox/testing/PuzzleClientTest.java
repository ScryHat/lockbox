package io.github.product17.lockbox.testing;

import io.github.product17.lockbox.Lockpick;
import io.github.product17.lockbox.LockpickingSettings.Difficulty;
import io.github.product17.lockbox.PuzzleState.Stage;
import io.github.product17.lockbox.client.LockScreen;
import io.github.product17.lockbox.client.Screens;
import io.github.product17.lockbox.api.RewardLocks;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Items;
import com.mojang.blaze3d.platform.InputConstants;

public final class PuzzleClientTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext context) {
        TestWorldSave save;
        try (var world = context.worldBuilder().create()) {
            save = world.getWorldSave();
            var server = world.getServer();
            var input = context.getInput();
            ClientHelpers.waitForDownload(world);
            server.runCommand("gamerule minecraft:send_command_feedback false");
            server.runCommand("fill -5 99 -4 5 99 6 minecraft:oak_planks");
            server.runCommand("fill -5 100 -4 5 105 -4 minecraft:stone_bricks");
            server.runCommand("tp @a 0.5 100 3.5 180 15");
            server.runCommand("gamemode adventure @a");
            server.runCommand("setblock 0 100 0 minecraft:chest[facing=south]");
            server.runCommand("item replace block 0 100 0 container.13 with minecraft:diamond 7");
            server.runCommand("item replace entity @a weapon.mainhand with lockbox:lockpick");
            server.runCommand("lockbox chest 0 100 0 lock novice");
            context.waitFor(client -> client.player.getMainHandItem().getItem() instanceof Lockpick);
            ClientHelpers.waitForRender(world);
            ClientHelpers.lookAt(context, new BlockPos(0, 100, 0));
            context.waitTicks(4);
            input.pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitForScreen(LockScreen.class);
            context.waitTicks(3);
            PadlockClientTest.waitForLock(context, new BlockPos(0, 100, 0), Difficulty.NOVICE);
            if (context.computeOnClient(client -> ((LockScreen) Screens.current(client)).state().showsLoot()))
                throw new AssertionError("Vanilla chest advertised a loot bonus");
            context.takeScreenshot("lockbox-start");
            context.runOnClient(client -> {
                var screen = (LockScreen) Screens.current(client);
                screen.mouseClicked(new MouseButtonEvent(screen.width / 2.0, screen.height / 2.0,
                        new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
            });
            context.waitFor(client -> Screens.current(client) instanceof LockScreen screen && screen.state().playing());
            for (int i = 0; i < 3; i++) {
                tap(context, true);
                if (i == 0) context.takeScreenshot("lockbox-progress");
            }
            waitStage(context, Stage.WON);
            PadlockClientTest.waitForLock(context, new BlockPos(0, 100, 0), null);
            context.takeScreenshot("lockbox-win");
            context.waitFor(client -> Screens.current(client) instanceof LockScreen screen && screen.frameAge() >= 520, 1000);
            input.pressKey(InputConstants.KEY_SPACE);
            context.waitForScreen(ContainerScreen.class);
            context.waitFor(client -> client.player.containerMenu.getSlot(13).getItem().is(Items.DIAMOND)
                    && client.player.containerMenu.getSlot(13).getItem().getCount() == 7
                    && client.player.getMainHandItem().getDamageValue() == 3);
            context.takeScreenshot("lockbox-inventory");
            input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitForScreen(null);
            ClientHelpers.waitForServer(context, world);
            server.runCommand("lockbox chest 0 100 0 lock master");
            ClientHelpers.lookAt(context, new BlockPos(0, 100, 0));
            context.waitTicks(6);
            input.pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitForScreen(LockScreen.class);
            input.pressKey(InputConstants.KEY_SPACE);
            waitStage(context, Stage.RUNNING);
            tap(context, false);
            waitStage(context, Stage.JAMMED);
            PadlockClientTest.waitForLock(context, new BlockPos(0, 100, 0), Difficulty.MASTER);
            context.waitFor(client -> client.player.getMainHandItem().getDamageValue() == 33);
            context.takeScreenshot("lockbox-jammed");
            input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitForScreen(null);
            ClientHelpers.waitForServer(context, world);
            server.runCommand("lockbox chest 0 100 0 lock journeyman");
            ClientHelpers.lookAt(context, new BlockPos(0, 100, 0));
            context.waitTicks(6);
            input.pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitForScreen(LockScreen.class);
            input.pressKey(InputConstants.KEY_SPACE);
            waitStage(context, Stage.RUNNING);
            tap(context, true);
            tap(context, true);
            context.waitFor(client -> Screens.current(client) instanceof LockScreen screen && screen.frameAge() >= 150, 1000);
            context.takeScreenshot("lockbox-journeyman");
            input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitForScreen(null);
            context.waitFor(client -> client.player.getMainHandItem().getDamageValue() == 50);
            for (boolean clean : new boolean[]{true, false}) {
                var reward = new RewardTests(new BlockPos(1, 100, 1), RewardLocks.Tier.EXPERT);
                server.runCommand("item replace entity @a weapon.mainhand with " + TimingTests.TOP_PICK);
                server.runOnServer(mc -> {
                    if (!RewardLocks.begin(mc.getPlayerList().getPlayers().getFirst(), reward))
                        throw new AssertionError("Reward lock failed to start");
                });
                context.waitForScreen(LockScreen.class);
                context.waitFor(mc -> Screens.current(mc) instanceof LockScreen screen && screen.state().showsLoot()
                        && screen.state().basePercent() == 15 && screen.state().flawlessPercent() == 8);
                if (clean) smallCapture(context, "reward-ready");
                input.pressKey(InputConstants.KEY_SPACE);
                waitStage(context, Stage.RUNNING);
                if (!clean) {
                    tap(context, false);
                    waitStage(context, Stage.MISS);
                    smallCapture(context, "reward-missed");
                }
                for (int i = 0; i < 6; i++) tap(context, true);
                waitStage(context, Stage.WON);
                int earned = context.computeOnClient(client -> ((LockScreen) Screens.current(client)).state().lootPercent());
                if (earned != (clean ? 23 : 15)) throw new AssertionError("Unexpected reward: " + earned);
                smallCapture(context, "reward-" + earned);
                context.waitFor(client -> Screens.current(client) instanceof LockScreen screen && screen.frameAge() >= 520, 1000);
                input.pressKey(InputConstants.KEY_SPACE);
                context.waitForScreen(null);
                ClientHelpers.waitFor(context, server, mc -> reward.opens == 1);
            }
            server.runCommand("clear @a");
            server.runCommand("give @p " + TimingTests.TOP_PICK + " 1");
            context.waitFor(client -> client.player.getMainHandItem().getEnchantments().size() == 3);
            server.runCommand("lockbox chest 0 100 0 lock master");
            ClientHelpers.lookAt(context, new BlockPos(0, 100, 0));
            context.waitTicks(6);
            input.pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitForScreen(LockScreen.class);
            context.waitFor(client -> Screens.current(client) instanceof LockScreen screen
                    && screen.state().maximum() == 16000 && screen.state().allowed() == 2
                    && screen.state().pins().stream().allMatch(pin -> pin.bottom() - pin.top() >= 12 && pin.rate() < 3.3));
            context.takeScreenshot("lockbox-equipped");
            input.pressKey(InputConstants.KEY_SPACE);
            waitStage(context, Stage.RUNNING);
            tap(context, true);
            for (int i = 0; i < 3; i++) tap(context, false);
            waitStage(context, Stage.LAST_TURN);
            context.waitFor(client -> Screens.current(client) instanceof LockScreen screen && screen.state().index() == 1
                    && screen.state().remaining() == 16000 && screen.state().missesLeft() == 2
                    && !client.player.getMainHandItem().isEmpty());
            context.takeScreenshot("lockbox-last-turn");
            // Follow server-confirmed progress; the live Master clock can advance during a frame stall.
            for (int i = 0; i < 10 && context.computeOnClient(client ->
                    ((LockScreen) Screens.current(client)).state().playing()); i++) tap(context, true);
            waitStage(context, Stage.WON);
            PadlockClientTest.waitForLock(context, new BlockPos(0, 100, 0), null);
            context.waitFor(client -> client.player.getMainHandItem().isEmpty());
            context.takeScreenshot("lockbox-pick-broken");
            context.waitFor(client -> Screens.current(client) instanceof LockScreen screen && screen.frameAge() >= 520, 1000);
            input.pressKey(InputConstants.KEY_SPACE);
            context.waitForScreen(ContainerScreen.class);
            context.waitFor(client -> client.player.containerMenu.getSlot(13).getItem().getCount() == 7
                    && client.player.getMainHandItem().isEmpty());
            context.takeScreenshot("lockbox-last-turn-open");
            input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitForScreen(null);
            ClientHelpers.waitForServer(context, world);
            server.runCommand("execute as @p run function lockbox:give_master_pick");
            context.waitFor(client -> client.player.getMainHandItem().getEnchantments().size() == 3);
            server.runCommand("lockbox chest 0 100 0 lock master");
            ClientHelpers.lookAt(context, new BlockPos(0, 100, 0));
            context.waitTicks(6);
            input.pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitForScreen(LockScreen.class);
            input.pressKey(InputConstants.KEY_SPACE);
            waitStage(context, Stage.RUNNING);
            for (int i = 0; i < 3; i++) tap(context, false);
            waitStage(context, Stage.LAST_TURN);
            server.runCommand("save-all flush");
        }
        try (var reopened = save.open()) {
            ClientHelpers.waitForDownload(reopened);
            PadlockClientTest.waitForLock(context, new BlockPos(0, 100, 0), Difficulty.MASTER);
            context.waitTicks(6);
            context.runOnClient(client -> {
                if (client.player.getInventory().contains(stack -> stack.getItem() instanceof Lockpick))
                    throw new AssertionError("Committed pick survived disconnect and rejoin");
            });
        }
    }

    private static void smallCapture(ClientGameTestContext context, String name) {
        // Fabric resizes the screenshot target, not the active screen's layout.
        context.runOnClient(mc -> {
            int scale = mc.getWindow().getGuiScale();
            Screens.current(mc).resize(640 / scale, 360 / scale);
        });
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(640, 360));
        context.runOnClient(mc -> Screens.current(mc).resize(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()));
    }

    private static void waitStage(ClientGameTestContext context, Stage stage) {
        context.waitFor(client -> Screens.current(client) instanceof LockScreen screen && screen.state().stage() == stage);
    }

    private static void tap(ClientGameTestContext context, boolean hit) {
        int revision = context.computeOnClient(client -> ((LockScreen) Screens.current(client)).state().revision());
        context.waitFor(client -> {
            if (!(Screens.current(client) instanceof LockScreen screen) || !screen.state().playing()) return false;
            var state = screen.state();
            var pin = state.pins().get(state.index());
            int y = pin.bar(state.phaseAge() + screen.frameAge());
            int distance = Math.abs(y - (pin.top() + pin.bottom()) / 2);
            return screen.frameAge() >= state.delay() + 10 && (hit ? distance <= 4 : distance > 25);
        }, 2000);
        context.getInput().pressKey(InputConstants.KEY_SPACE);
        context.waitFor(client -> Screens.current(client) instanceof LockScreen screen && screen.state().revision() > revision);
    }
}
