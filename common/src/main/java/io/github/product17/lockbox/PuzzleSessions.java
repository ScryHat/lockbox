package io.github.product17.lockbox;

import net.minecraft.core.Direction;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.IdentityHashMap;
import java.util.Map;

public final class PuzzleSessions {
    private record Entry(ChestBlockEntity chest, PuzzleSession puzzle) {}
    private static final Map<ServerPlayer, Entry> ACTIVE = new IdentityHashMap<>();

    public static long now() {
        return System.nanoTime() / 1_000_000;
    }

    static boolean owns(ServerPlayer player, ItemStack pick) {
        var entry = ACTIVE.get(player);
        return entry != null && entry.puzzle.owns(pick);
    }

    static void show(ServerPlayer player, ChestBlockEntity chest) {
        if (ACTIVE.containsKey(player) || player.containerMenu != player.inventoryMenu) return;
        ChestLocks.beginPicking(chest, player).ifPresent(attempt -> {
            var puzzle = new PuzzleSession(attempt, player.getRandom(), now());
            ACTIVE.put(player, new Entry(chest, puzzle));
            send(player, puzzle);
        });
    }

    public static void input(ServerPlayer player, PuzzleState.Action action) {
        var entry = ACTIVE.get(player);
        if (entry == null || !entry.puzzle.input(action, now(), player.connection.latency())) return;
        send(player, entry.puzzle);
        if (entry.puzzle.opening()) {
            var pos = entry.chest.getBlockPos();
            player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        }
    }

    public static void tick(ServerPlayer player) {
        var entry = ACTIVE.get(player);
        if (entry != null && entry.puzzle.tick(now(), player.connection.latency())) send(player, entry.puzzle);
    }

    public static void cancel(ServerPlayer player, boolean notify) {
        var entry = ACTIVE.remove(player);
        if (entry != null) {
            entry.puzzle.cancel();
            if (notify) send(player, entry.puzzle);
        }
    }

    public static void stopping(MinecraftServer server) {
        for (var player : server.getPlayerList().getPlayers()) cancel(player, false);
    }

    private static void send(ServerPlayer player, PuzzleSession puzzle) {
        if (puzzle.closed()) ACTIVE.remove(player);
        player.connection.send(new ClientboundCustomPayloadPacket(puzzle.state()));
    }
}
