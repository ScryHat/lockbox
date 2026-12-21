package io.github.product17.lockbox;

import com.mojang.serialization.Codec;
import io.github.product17.lockbox.LockpickingSettings.JamScope;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** One lock generation. Replacing the lock also invalidates pending attempts. */
public final class LockJams {
    private static final Codec<Map<UUID, Long>> PLAYERS = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG);
    private final Map<UUID, Long> players = new HashMap<>();
    private long sharedUntil;

    public static LockJams load(ValueInput input) {
        var jams = new LockJams();
        jams.sharedUntil = input.getLongOr("lockbox:shared_until", 0);
        input.read("lockbox:players_until", PLAYERS).ifPresent(jams.players::putAll);
        return jams;
    }

    public void save(ValueOutput output, long now) {
        prune(now);
        if (sharedUntil > now) output.putLong("lockbox:shared_until", sharedUntil);
        if (!players.isEmpty()) output.store("lockbox:players_until", PLAYERS, players);
    }

    private void prune(long now) {
        players.values().removeIf(end -> end <= now);
    }

    boolean blocked(UUID player, long now) {
        return sharedUntil > now || players.getOrDefault(player, 0L) > now;
    }

    void record(JamScope scope, UUID player, long now, long until) {
        prune(now);
        if (scope == JamScope.ALL) sharedUntil = until;
        else players.put(player, until);
    }

    String describe(long now) {
        prune(now);
        String shared = sharedUntil <= now ? "none" : remaining(sharedUntil, now);
        long permanent = players.values().stream().filter(end -> end == Long.MAX_VALUE).count();
        long next = players.values().stream().mapToLong(Long::longValue).min().orElse(Long.MAX_VALUE);
        return "all: " + shared + ", self: " + players.size() + " (no reset: " + permanent + ")"
                + (next == Long.MAX_VALUE ? "" : ", next: " + remaining(next, now));
    }

    private static String remaining(long until, long now) {
        return until == Long.MAX_VALUE ? "disabled" : (until - now) + " ticks remaining";
    }
}
