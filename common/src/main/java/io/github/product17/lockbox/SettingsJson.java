package io.github.product17.lockbox;

import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

import java.io.IOException;
import java.io.Reader;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;

import static io.github.product17.lockbox.LockpickingSettings.*;

final class SettingsJson {
    private final Map<String, Double> numbers = new HashMap<>();
    private JamScope jamScope = JamScope.SELF;
    private OptionalDouble resetMinutes = OptionalDouble.of(20);
    private BreakBehavior breakBehavior = BreakBehavior.PREVENT;

    static LockpickingSettings read(Reader reader) throws IOException {
        var json = new JsonReader(reader);
        json.setStrictness(Strictness.STRICT);
        var fields = new SettingsJson();
        fields.readObject(json, "", 0);
        if (json.peek() != JsonToken.END_DOCUMENT) throw new IllegalArgumentException("Trailing JSON");
        return fields.settings();
    }

    // Reject duplicate keys before flattening. Older packs may omit jam, durability and break settings.
    private void readObject(JsonReader json, String prefix, int depth) throws IOException {
        if (json.peek() != JsonToken.BEGIN_OBJECT || depth > 2)
            throw new IllegalArgumentException("Expected settings object at " + json.getPath());
        json.beginObject();
        var keys = new HashSet<String>();
        while (json.hasNext()) {
            String name = json.nextName();
            String path = prefix + name;
            if (!name.matches("[a-z_]+") || !keys.add(name))
                throw new IllegalArgumentException("Invalid or duplicate key: " + path);
            if (path.equals("locked_chest_break_behavior")) {
                breakBehavior = switch (json.peek() == JsonToken.STRING ? json.nextString() : "") {
                    case "prevent" -> BreakBehavior.PREVENT;
                    case "destroy" -> BreakBehavior.DESTROY;
                    case "drop" -> BreakBehavior.DROP;
                    case "preserve" -> BreakBehavior.PRESERVE;
                    default -> throw new IllegalArgumentException(path + " must be prevent, destroy, drop or preserve");
                };
                continue;
            }
            if (path.equals("jam_reset_time")) {
                if (json.peek() == JsonToken.NUMBER) resetMinutes = OptionalDouble.of(json.nextDouble());
                else if (json.peek() == JsonToken.STRING && json.nextString().equals("disabled"))
                    resetMinutes = OptionalDouble.empty();
                else throw new IllegalArgumentException("jam_reset_time must be positive minutes or \"disabled\"");
                continue;
            }
            if (path.equals("jam_scope")) {
                jamScope = switch (json.peek() == JsonToken.STRING ? json.nextString() : "") {
                    case "self" -> JamScope.SELF;
                    case "all" -> JamScope.ALL;
                    default -> throw new IllegalArgumentException("jam_scope must be \"self\" or \"all\"");
                };
                continue;
            }
            switch (json.peek()) {
                case BEGIN_OBJECT -> readObject(json, path + ".", depth + 1);
                case NUMBER -> numbers.put(path, json.nextDouble());
                default -> throw new IllegalArgumentException("Expected number or object at " + path);
            }
        }
        if (keys.isEmpty()) throw new IllegalArgumentException("Empty object at " + json.getPath());
        json.endObject();
    }

    private double number(String key, double min, double max) {
        Double value = numbers.remove(key);
        if (value == null) throw new IllegalArgumentException("Missing " + key);
        if (!Double.isFinite(value) || value < min || value > max)
            throw new IllegalArgumentException(key + " must be in [" + min + ", " + max + "], got " + value);
        return value;
    }

    private int integer(String key, int min, int max) {
        double value = number(key, min, max);
        if (value != Math.rint(value)) throw new IllegalArgumentException(key + " must be an integer");
        return (int) value;
    }

    private LockpickingSettings settings() {
        double center = number("movement.center_min", 0, 1);
        double speed = number("movement.speed_min", 0.001, 100);
        var movement = new Movement(center, number("movement.center_max", center, 1),
                number("movement.traversals_per_second", 0.001, 100), speed,
                number("movement.speed_max", speed, 100), number("movement.start_at_top_chance", 0, 1));
        var tiers = new EnumMap<Difficulty, Tier>(Difficulty.class);
        for (Difficulty difficulty : Difficulty.values()) {
            String path = "tiers." + difficulty.name().toLowerCase(Locale.ROOT) + ".";
            int pins = integer(path + "pins", 1, 100);
            int min = integer(path + "green_min", 1, 100);
            int max = integer(path + "green_max", min, 100);
            if (center < max / 200.0 || movement.centerMax() > 1 - max / 200.0)
                throw new IllegalArgumentException(path + "green_max extends beyond the movement center limits");
            tiers.put(difficulty, new Tier(pins, number(path + "seconds", 0.001, 86400), min, max,
                    number(path + "speed", 0.001, 100), integer(path + "allowed_misses", -1, 10000),
                    integer(path + "pins_lost", 0, pins)));
        }
        var rewards = new Rewards(number("rewards.perfect_inset", 0, Math.nextDown(0.5)),
                number("rewards.perfect_seconds", 0, 86400));
        // Validate retired fields so existing full datapack overrides still load.
        if (numbers.containsKey("rewards.streak_pins")) integer("rewards.streak_pins", 1, 100);
        if (numbers.containsKey("rewards.streak_seconds")) number("rewards.streak_seconds", 0, 86400);
        var input = new Input(integer("input.hit_ms", 0, 60000), integer("input.miss_ms", 0, 60000),
                integer("input.unlock_ms", 0, 60000), integer("input.failure_ms", 0, 60000));
        var bonuses = new Bonuses(number("bonuses.precision", 0, 100), number("bonuses.control", 0, 100),
                number("bonuses.chance", 0, 100), number("bonuses.time", 0, 86400));
        var durability = numbers.keySet().stream().anyMatch(key -> key.startsWith("durability."))
                ? new Durability(integer("durability.per_pin", 0, 1000), integer("durability.per_miss", 0, 1000),
                        integer("durability.failure_per_tier", 0, 1000))
                : new Durability(1, 5, 5);
        if (!numbers.isEmpty()) throw new IllegalArgumentException("Unknown field: " + numbers.keySet().iterator().next());
        return new LockpickingSettings(tiers, movement, rewards, input, bonuses, new JamPolicy(jamScope, resetMinutes),
                durability, breakBehavior);
    }
}
