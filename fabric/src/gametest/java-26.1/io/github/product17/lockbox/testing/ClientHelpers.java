package io.github.product17.lockbox.testing;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.Vec3;

import java.util.function.Predicate;

/** Client test APIs that Fabric API had in Minecraft 26.1. */
final class ClientHelpers {
    static void waitForDownload(TestSingleplayerContext world) {
        world.getClientLevel().waitForChunksDownload();
    }

    static void waitForRender(TestSingleplayerContext world) {
        world.getClientLevel().waitForChunksRender();
    }

    static void waitForServer(ClientGameTestContext context, TestSingleplayerContext world) {
        context.waitTicks(5);
    }

    static void waitFor(ClientGameTestContext context, TestServerContext server, Predicate<MinecraftServer> condition) {
        for (int i = 0; i < ClientGameTestContext.DEFAULT_TIMEOUT; i++) {
            if (server.computeOnServer(condition::test)) return;
            context.waitTick();
        }
        throw new AssertionError("Timed out waiting for the server");
    }

    static void lookAt(ClientGameTestContext context, BlockPos pos) {
        context.runOnClient(client -> client.player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(pos)));
    }

    static void lookAt(ClientGameTestContext context, float yaw, float pitch) {
        context.runOnClient(client -> {
            client.player.setYRot(yaw);
            client.player.setXRot(pitch);
        });
    }

    private ClientHelpers() {}
}
