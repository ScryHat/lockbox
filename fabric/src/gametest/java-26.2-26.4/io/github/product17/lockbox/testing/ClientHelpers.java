package io.github.product17.lockbox.testing;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;

import java.util.function.Predicate;

/** Client test APIs that Fabric API changed after Minecraft 26.1. */
final class ClientHelpers {
    static void waitForDownload(TestSingleplayerContext world) {
        world.getConnection().waitForChunksDownload();
    }

    static void waitForRender(TestSingleplayerContext world) {
        world.getConnection().waitForChunksRender();
    }

    static void waitForServer(ClientGameTestContext context, TestSingleplayerContext world) {
        world.getConnection().waitForServerboundPackets();
    }

    static void waitFor(ClientGameTestContext context, TestServerContext server, Predicate<MinecraftServer> condition) {
        server.waitFor(condition);
    }

    static void lookAt(ClientGameTestContext context, BlockPos pos) {
        context.getInput().lookAt(pos);
    }

    static void lookAt(ClientGameTestContext context, float yaw, float pitch) {
        context.getInput().lookAt(yaw, pitch);
    }

    private ClientHelpers() {}
}
