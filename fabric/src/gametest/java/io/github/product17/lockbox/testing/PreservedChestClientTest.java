package io.github.product17.lockbox.testing;

import io.github.product17.lockbox.Lockbox;
import io.github.product17.lockbox.LockpickingSettings.BreakBehavior;
import io.github.product17.lockbox.LockpickingSettings.Difficulty;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import com.mojang.blaze3d.platform.InputConstants;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public final class PreservedChestClientTest implements FabricClientGameTest {
    private static final BlockPos POS = new BlockPos(0, 100, 0);

    @Override public void runTest(ClientGameTestContext context) {
        TestWorldSave save;
        try (var world = context.worldBuilder().create()) {
            save = world.getWorldSave();
            var server = world.getServer();
            ClientHelpers.waitForDownload(world);
            server.runCommand("fill -5 99 -5 5 99 5 minecraft:bedrock");
            server.runCommand("tp @a 0.5 100 3.5 180 15");
            server.runCommand("gamemode survival @a");
            server.runCommand("setblock 0 100 0 minecraft:chest");
            server.runCommand("item replace block 0 100 0 container.8 with minecraft:emerald 13");
            server.runCommand("lockbox chest 0 100 0 lock expert");
            PadlockClientTest.waitForLock(context, POS, Difficulty.EXPERT);
            server.runOnServer(mc -> {
                var player = mc.getPlayerList().getPlayers().getFirst();
                if (player.gameMode.destroyBlock(POS)) throw new AssertionError("Default allowed player break");
                mc.overworld().explode(null, .5, 100.5, .5, 1.5f, Level.ExplosionInteraction.BLOCK);
                if (!(mc.overworld().getBlockEntity(POS) instanceof ChestBlockEntity))
                    throw new AssertionError("Default allowed explosion");
            });
            var pack = save.getSaveDirectory().resolve("datapacks/lockbox-test");
            String file = "data/lockbox/lockpicking/defaults.json";
            try (var input = getClass().getResourceAsStream("/" + file)) {
                Files.createDirectories(pack.resolve(file).getParent());
                Files.writeString(pack.resolve("pack.mcmeta"),
                        "{\"pack\":{\"description\":\"Lockbox test\",\"min_format\":[101,1],\"max_format\":[129,0]}}");
                Files.writeString(pack.resolve(file), new String(input.readAllBytes(), StandardCharsets.UTF_8)
                        .replace("\"prevent\"", "\"preserve\""));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            server.runCommand("reload");
            ClientHelpers.waitFor(context, server, mc -> Lockbox.settings(mc).lockedChestBreakBehavior() == BreakBehavior.PRESERVE);
            server.runCommand("lockbox settings");
            server.runOnServer(mc -> mc.overworld().explode(null, .5, 100.5, .5, 1.5f, Level.ExplosionInteraction.BLOCK));
            server.runCommand("tp @a 0.5 100 0.5");
            context.waitFor(mc -> mc.player.getMainHandItem().is(Items.CHEST));
            server.runCommand("tp @a 0.5 100 3.5 180 15");
            context.waitTicks(4);
        }
        try (var reopened = save.open()) {
            var server = reopened.getServer();
            ClientHelpers.waitForRender(reopened);
            context.waitFor(mc -> mc.player.getMainHandItem().is(Items.CHEST));
            ClientHelpers.lookAt(context, 180, 28.4f);
            context.waitFor(mc -> mc.hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(POS.below()));
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            PadlockClientTest.waitForLock(context, POS, Difficulty.EXPERT);
            context.waitFor(mc -> mc.player.getMainHandItem().isEmpty());
            server.runCommand("lockbox chest 0 100 0 unlock");
            server.runOnServer(mc -> {
                var chest = (ChestBlockEntity) mc.overworld().getBlockEntity(POS);
                if (!chest.getItem(8).is(Items.EMERALD) || chest.getItem(8).getCount() != 13)
                    throw new AssertionError("Sealed inventory changed across world reload");
            });
        }
    }
}
