package io.github.product17.lockbox;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.logging.LogUtils;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.ResourceProvider;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.WeakHashMap;

import static io.github.product17.lockbox.LockpickingSettings.*;

public final class Lockbox {
    private static final Logger LOG = LogUtils.getLogger();
    private static final Identifier FILE = Identifier.fromNamespaceAndPath("lockbox", "lockpicking/defaults.json");
    private static final WeakHashMap<MinecraftServer, Snapshot> ACTIVE = new WeakHashMap<>();

    record Snapshot(LockpickingSettings settings, String source, String error) {}

    private static Snapshot bundled() {
        try (var stream = Lockbox.class.getResourceAsStream("/data/lockbox/lockpicking/defaults.json")) {
            if (stream == null) throw new IllegalStateException("Missing bundled " + FILE);
            return new Snapshot(SettingsJson.read(new InputStreamReader(stream, StandardCharsets.UTF_8)), "bundled", "");
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read bundled " + FILE, e);
        }
    }

    /** Capture a round on the server thread; existing rounds keep their immutable settings across reloads. */
    public static LockpickingSettings settings(MinecraftServer server) {
        return active(server).settings();
    }

    private static Snapshot active(MinecraftServer server) {
        return ACTIVE.computeIfAbsent(server, ignored -> bundled());
    }

    static void reload(MinecraftServer server) {
        reload(server, server.getResourceManager());
    }

    public static void reload(MinecraftServer server, ResourceProvider resources) {
        ACTIVE.put(server, load(resources, ACTIVE.get(server)));
    }

    static Snapshot load(ResourceProvider resources, Snapshot previous) {
        String source = "resource manager";
        try {
            var resource = resources.getResource(FILE)
                    .orElseThrow(() -> new IOException("Missing resource"));
            source = resource.sourcePackId();
            LockpickingSettings settings;
            try (var reader = resource.openAsReader()) {
                settings = SettingsJson.read(reader);
            }
            LOG.info("Loaded {} from {}", FILE, source);
            return new Snapshot(settings, source, "");
        } catch (IOException | IllegalArgumentException e) {
            if (previous == null) previous = bundled();
            String error = "Rejected " + FILE + " from " + source + ": " + e.getMessage();
            LOG.error("{}; retaining {}", error, previous.source());
            return new Snapshot(previous.settings(), previous.source(), error);
        }
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("lockbox").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(ChestLocks.commands())
                .then(Commands.literal("settings").executes(context -> {
                    var source = context.getSource();
                    var active = active(source.getServer());
                    var settings = active.settings();
                    if (!active.error().isEmpty()) source.sendFailure(Component.literal(active.error()));
                    source.sendSuccess(() -> Component.literal("Active " + FILE + " from " + active.source()), false);
                    for (var difficulty : Difficulty.values()) {
                        var round = settings.resolve(difficulty, Bonuses.NONE);
                        source.sendSuccess(() -> Component.literal(difficulty + ": " + round.tier()
                                + " startingSeconds=" + round.seconds()), false);
                    }
                    source.sendSuccess(() -> Component.literal(settings.movement() + "\n" + settings.rewards()
                            + "\n" + settings.input() + "\n" + settings.bonuses() + "\n" + settings.jams()
                            + "\n" + settings.durability() + "\nlocked_chest_break_behavior="
                            + settings.lockedChestBreakBehavior().name().toLowerCase(Locale.ROOT)), false);
                    return active.error().isEmpty() ? 1 : 0;
                })));
    }
}
