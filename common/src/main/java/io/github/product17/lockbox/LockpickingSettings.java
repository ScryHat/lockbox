package io.github.product17.lockbox;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;

public record LockpickingSettings(Map<Difficulty, Tier> tiers, Movement movement, Rewards rewards,
                                  Input input, Bonuses bonuses, JamPolicy jams, Durability durability,
                                  BreakBehavior lockedChestBreakBehavior) {
    public LockpickingSettings {
        tiers = Map.copyOf(tiers);
    }

    public enum Difficulty { NOVICE, APPRENTICE, JOURNEYMAN, EXPERT, MASTER }

    public enum JamScope { SELF, ALL }

    public enum BreakBehavior { PREVENT, DESTROY, DROP, PRESERVE }

    public record Durability(int perPin, int perMiss, int failurePerTier) {
        public int failure(Difficulty tier) {
            return failurePerTier * (tier.ordinal() + 1);
        }
    }

    public record JamPolicy(JamScope scope, OptionalDouble resetMinutes) {
        public JamPolicy {
            if (resetMinutes.isPresent() && (!(resetMinutes.getAsDouble() > 0)
                    || resetMinutes.getAsDouble() > Integer.MAX_VALUE)) {
                throw new IllegalArgumentException("jam_reset_time must be positive minutes up to "
                        + Integer.MAX_VALUE + " or \"disabled\"");
            }
        }

        public long deadline(long gameTime) {
            if (resetMinutes.isEmpty()) return Long.MAX_VALUE;
            long ticks = BigDecimal.valueOf(resetMinutes.getAsDouble()).multiply(BigDecimal.valueOf(1200))
                    .setScale(0, RoundingMode.CEILING).longValueExact();
            return Math.addExact(gameTime, ticks);
        }

        @Override public String toString() {
            return "jam_reset_time=" + (resetMinutes.isEmpty() ? "disabled" : resetMinutes.getAsDouble() + " min")
                    + " jam_scope=" + scope.name().toLowerCase(Locale.ROOT);
        }
    }

    public record Tier(int pins, double seconds, int greenMin, int greenMax, double speed,
                       int allowedMisses, int pinsLost) {}

    public record Movement(double centerMin, double centerMax, double traversalsPerSecond,
                           double speedMin, double speedMax, double startAtTopChance) {}

    public record Rewards(double perfectInset, double perfectSeconds, int streakPins, double streakSeconds) {}

    public record Input(int hitMs, int missMs, int unlockMs, int failureMs) {}

    public record Bonuses(double precision, double control, double chance, double time) {
        public static final Bonuses NONE = new Bonuses(0, 0, 0, 0);

        public Bonuses plus(Bonuses other) {
            return new Bonuses(precision + other.precision, control + other.control,
                    chance + other.chance, time + other.time);
        }
    }

    public record Round(Tier tier, Movement movement, Rewards rewards, Input input, Bonuses bonuses,
                        JamPolicy jams, Durability durability) {
        public double seconds() {
            return tier.seconds() + bonuses.time();
        }
    }

    public Round resolve(Difficulty difficulty, Bonuses equipment) {
        var total = bonuses.plus(equipment);
        var effective = new Bonuses(Math.clamp(total.precision(), 0, 100), Math.clamp(total.control(), 0, 80),
                Math.clamp(total.chance(), 0, 100), Math.clamp(total.time(), 0, 86400));
        var base = tiers.get(difficulty);
        var tier = new Tier(base.pins(), base.seconds(), base.greenMin(), base.greenMax(),
                base.speed() * (1 - effective.control() / 100), base.allowedMisses() + (int) effective.chance(),
                base.pinsLost());
        return new Round(tier, movement, rewards, input, effective, jams, durability);
    }
}
