package io.github.product17.lockbox;

import io.github.product17.lockbox.api.RewardLocks;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Predicate;

public final class PuzzleSessions {
    private record Entry(ChestLocks.PickAttempt attempt, PuzzleSession puzzle) {}
    private static final Map<ServerPlayer, Entry> ACTIVE = new IdentityHashMap<>();
    private static Predicate<ServerPlayer> supportsWarning = player -> false;

    static void registerWarningChannel(Predicate<ServerPlayer> supported) {
        supportsWarning = supported;
    }

    public static long now() {
        return System.nanoTime() / 1_000_000;
    }

    static boolean owns(ServerPlayer player, ItemStack pick) {
        var entry = ACTIVE.get(player);
        return entry != null && entry.puzzle.owns(pick);
    }

    static void show(ServerPlayer player, ChestBlockEntity chest) {
        if (ACTIVE.containsKey(player) || player.containerMenu != player.inventoryMenu) return;
        ChestLocks.beginPicking(chest, player).ifPresent(attempt -> start(player, attempt));
    }

    public static boolean showReward(ServerPlayer player, RewardLocks.Target target) {
        if (ACTIVE.containsKey(player)) return true;
        return ChestLocks.useReward(player, target);
    }

    static void start(ServerPlayer player, ChestLocks.PickAttempt attempt) {
        if (attempt.breakOnFailure() && !supportsWarning.test(player)) {
            player.sendOverlayMessage(Component.literal("Update Lockbox to pick a chest that breaks on a final jam."));
            return;
        }
        var puzzle = new PuzzleSession(attempt, player.getRandom(), now());
        ACTIVE.put(player, new Entry(attempt, puzzle));
        send(player, puzzle);
    }

    public static void input(ServerPlayer player, PuzzleState.Action action) {
        var entry = ACTIVE.get(player);
        if (entry == null || !entry.puzzle.input(action, now(), player.connection.latency())) return;
        send(player, entry.puzzle);
        if (entry.puzzle.opening()) entry.attempt.open(player);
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
        var state = puzzle.state();
        player.connection.send(new ClientboundCustomPayloadPacket(state.breakOnFailure() ? new PuzzleState.Risky(state) : state));
    }
}
