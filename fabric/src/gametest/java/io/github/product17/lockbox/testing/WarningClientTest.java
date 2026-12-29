package io.github.product17.lockbox.testing;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.product17.lockbox.PuzzleState.Stage;
import io.github.product17.lockbox.api.RewardLocks;
import io.github.product17.lockbox.client.LockScreen;
import io.github.product17.lockbox.client.Screens;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;

public final class WarningClientTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext context) {
        try (var world = context.worldBuilder().create()) {
            var server = world.getServer();
            var input = context.getInput();
            ClientHelpers.waitForDownload(world);
            server.runCommand("gamerule minecraft:send_command_feedback false");
            server.runCommand("fill -4 99 -4 4 99 5 minecraft:oak_planks");
            server.runCommand("fill -4 100 -2 4 105 -2 minecraft:stone_bricks");
            server.runCommand("tp @a 0.5 100 3.5 180 15");
            server.runCommand("item replace entity @a weapon.mainhand with lockbox:lockpick");
            ClientHelpers.waitForRender(world);
            for (boolean risk : new boolean[]{false, true}) {
                var target = new RewardTests(new BlockPos(0, 100, 0), RewardLocks.Tier.EXPERT);
                target.destructive = risk;
                server.runOnServer(mc -> {
                    if (!RewardLocks.begin(mc.getPlayerList().getPlayers().getFirst(), target))
                        throw new AssertionError("Reward lock failed to start");
                });
                context.waitForScreen(LockScreen.class);
                context.runOnClient(mc -> {
                    if (((LockScreen) Screens.current(mc)).state().warnsBeforeStart() != risk)
                        throw new AssertionError("Incorrect warning state");
                });
                input.setCursorPos(10, 10);
                context.waitTicks(3);
                PuzzleClientTest.smallCapture(context, risk ? "warning-skull" : "warning-ordinary");
                if (risk) {
                    input.setCursorPos(209, 314);
                    context.waitTicks(2);
                    PuzzleClientTest.smallCapture(context, "warning-skull-hover");
                    input.setCursorPos(320, 314);
                    context.waitTicks(2);
                    PuzzleClientTest.smallCapture(context, "warning-start-hover");
                }
                input.pressKey(InputConstants.KEY_SPACE);
                context.waitFor(mc -> Screens.current(mc) instanceof LockScreen screen
                        && screen.state().stage() == Stage.RUNNING && !screen.state().warnsBeforeStart());
                input.pressKey(InputConstants.KEY_ESCAPE);
                context.waitForScreen(null);
                ClientHelpers.waitForServer(context, world);
            }
        }
    }
}
