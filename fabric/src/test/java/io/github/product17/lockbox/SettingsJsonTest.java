package io.github.product17.lockbox;

import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static io.github.product17.lockbox.LockpickingSettings.*;
import static org.junit.jupiter.api.Assertions.*;

class SettingsJsonTest {
    @Test
    void honorsPackOrderAndKeepsLastGoodSnapshot(@TempDir Path root) throws IOException {
        var base = pack(root, "base", defaults());
        var override = pack(root, "override", defaults().replace("\"seconds\": 9,", "\"seconds\": 9.25,"));
        var broken = pack(root, "broken", "{\"tiers\":");
        try (var valid = new MultiPackResourceManager(PackType.SERVER_DATA, List.of(base, override));
             var invalid = new MultiPackResourceManager(PackType.SERVER_DATA, List.of(base, override, broken))) {
            var loaded = Lockbox.load(valid, null);
            assertEquals("override", loaded.source());
            assertEquals(9.25, loaded.settings().tiers().get(Difficulty.APPRENTICE).seconds());
            var rejected = Lockbox.load(invalid, loaded);
            assertTrue(rejected.error().contains("broken"));
            assertSame(loaded.settings(), rejected.settings());
            var startup = Lockbox.load(invalid, null);
            assertEquals(9, startup.settings().tiers().get(Difficulty.APPRENTICE).seconds());
            assertTrue(Lockbox.load(valid, startup).error().isEmpty());
        }
    }

    private PathPackResources pack(Path root, String name, String json) throws IOException {
        Path folder = root.resolve(name);
        var file = folder.resolve("data/lockbox/lockpicking/defaults.json");
        Files.createDirectories(file.getParent());
        Files.writeString(file, json);
        return new PathPackResources(new PackLocationInfo(name, Component.literal(name),
                PackSource.WORLD, Optional.empty()), folder);
    }

    private String defaults() throws IOException {
        try (var stream = getClass().getResourceAsStream("/data/lockbox/lockpicking/defaults.json")) {
            assertNotNull(stream);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void breakBehaviorDefaultsAndInvalidReload(@TempDir Path root) throws IOException {
        String json = defaults();
        String legacy = json.replace("  \"locked_chest_break_behavior\": \"prevent\",\n", "");
        assertNotEquals(json, legacy);
        assertEquals(BreakBehavior.PREVENT, SettingsJson.read(new StringReader(legacy)).lockedChestBreakBehavior());
        for (String value : List.of("false", "\"unknown\"", "\"PREVENT\"", "42", "null"))
            reject(json.replace("\"prevent\"", value), "locked_chest_break_behavior");
        var good = pack(root, "preserve", json.replace("\"prevent\"", "\"preserve\""));
        var bad = pack(root, "invalid", json.replace("\"prevent\"", "\"preserv\""));
        try (var valid = new MultiPackResourceManager(PackType.SERVER_DATA, List.of(good));
             var invalid = new MultiPackResourceManager(PackType.SERVER_DATA, List.of(bad))) {
            var previous = Lockbox.load(valid, null);
            assertEquals(BreakBehavior.PRESERVE, previous.settings().lockedChestBreakBehavior());
            assertSame(previous.settings(), Lockbox.load(invalid, previous).settings());
            assertEquals(BreakBehavior.PREVENT, Lockbox.load(invalid, null).settings().lockedChestBreakBehavior());
        }
    }

    @Test
    void jamPoliciesAndCostsSurviveOverridesAndOldPacks() throws IOException {
        String json = defaults();
        var original = SettingsJson.read(new StringReader(json));
        assertEquals(24037L, original.jams().deadline(37));
        assertEquals(JamScope.SELF, original.jams().scope());
        String legacy = json.replaceAll("(?m)^  \"(?:jam_reset_time|jam_scope|durability)\": .*,$", "");
        assertEquals(original, SettingsJson.read(new StringReader(legacy)));
        String changed = json.replace("\"jam_reset_time\": 20", "\"jam_reset_time\": \"disabled\"")
                .replace("\"self\"", "\"all\"").replace("\"per_pin\": 1", "\"per_pin\": 4")
                .replace("\"per_miss\": 5", "\"per_miss\": 0").replace("\"failure_per_tier\": 5", "\"failure_per_tier\": 7");
        var round = SettingsJson.read(new StringReader(changed)).resolve(Difficulty.MASTER, Bonuses.NONE);
        assertEquals(JamScope.ALL, round.jams().scope());
        assertEquals(Long.MAX_VALUE, round.jams().deadline(24000));
        assertEquals(new Durability(4, 0, 7), round.durability());
        var shortTime = SettingsJson.read(new StringReader(json.replace("\"jam_reset_time\": 20", "\"jam_reset_time\": 0.0001")));
        assertEquals(1, shortTime.jams().deadline(0));
        reject(json.replace("\"jam_reset_time\": 20", "\"jam_reset_time\": \"20\""), "jam_reset_time");
        reject(json.replace("\"jam_reset_time\": 20", "\"jam_reset_time\": 0"), "jam_reset_time");
        reject(json.replace("\"self\"", "\"everyone\""), "jam_scope");
        reject(json.replace("\"per_miss\": 5", "\"per_miss\": -1"), "durability.per_miss");
        reject(json.replace("\"per_pin\": 1,", ""), "durability.per_pin");
    }

    @Test
    void combinesBonusesWithoutChangingExistingRounds() throws IOException {
        String json = defaults().replace("\"time\": 0", "\"time\": 1.25")
                .replace("\"control\": 0", "\"control\": 3");
        var settings = SettingsJson.read(new StringReader(json));
        var original = settings.resolve(Difficulty.APPRENTICE, Bonuses.NONE);
        var equipped = settings.resolve(Difficulty.APPRENTICE, new Bonuses(1, 2, 3, 0.5));
        assertEquals(new Bonuses(1, 5, 3, 1.75), equipped.bonuses());
        assertEquals(10.75, equipped.seconds());
        assertEquals(10.25, original.seconds());
        assertThrows(UnsupportedOperationException.class, () -> settings.tiers().clear());
    }

    @Test
    void rejectsInvalidOrAmbiguousFilesWithFieldNames() throws IOException {
        String json = defaults();
        reject(json.replace("\"pins\": 3", "\"pins\": 2.5"), "tiers.novice.pins");
        reject(json.replace("\"speed\": 1.55", "\"speed\": \"1.55\""), "tiers.novice.speed");
        reject(json.replace("\"green_min\": 30", "\"green_min\": 41"), "tiers.novice.green_max");
        reject(json.replace("\"allowed_misses\": -1", "\"allowed_misses\": -2"), "tiers.master.allowed_misses");
        reject(json.replace("\"center_min\": 0.24", "\"center_min\": 0.1"), "tiers.novice.green_max");
        reject(json.replace("\"chance\": 0", "\"chance\": 0, \"chance\": 1"), "bonuses.chance");
        reject(json.replace("\"chance\": 0", "\"chance\": 0, \"extra\": 1"), "bonuses.extra");
        reject(json.replace("\"chance\": 0,", ""), "bonuses.chance");
        assertThrows(IOException.class, () -> SettingsJson.read(new StringReader(json + " {}")));
    }

    private void reject(String json, String path) {
        var error = assertThrows(IllegalArgumentException.class, () -> SettingsJson.read(new StringReader(json)));
        assertTrue(error.getMessage().contains(path), error.getMessage());
    }
}
