package io.github.product17.lockbox;

import io.github.product17.lockbox.LockpickingSettings.Difficulty;
import io.github.product17.lockbox.LockpickingSettings.Round;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;

import java.util.List;

public record PuzzleState(long id, int revision, Stage stage, Difficulty difficulty, List<Pin> pins,
                          int index, int missesLeft, int allowed, int streak, int goal, long remaining,
                          long maximum, long phaseAge, int delay, long bonus, long streakBonus,
                          boolean lastTurn, int basePercent, int flawlessPercent, boolean flawless,
                          boolean breakOnFailure) implements CustomPacketPayload {
    public enum Stage { READY, RUNNING, HIT, PERFECT, MISS, WON, JAMMED, TIMEOUT, CLOSED, LAST_TURN }
    public enum Button { START, TAP, OPEN, CANCEL }

    public record Action(long id, int revision, Button button, long elapsed) implements CustomPacketPayload {
        public static final Type<Action> TYPE = new Type<>(Identifier.parse("lockbox:input"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Action> CODEC = StreamCodec.of((b, a) -> {
            b.writeLong(a.id);
            b.writeVarInt(a.revision);
            b.writeEnum(a.button);
            b.writeLong(a.elapsed);
        }, b -> new Action(b.readLong(), b.readVarInt(), b.readEnum(Button.class), b.readLong()));

        @Override public Type<Action> type() { return TYPE; }
    }

    public record Pin(int top, int bottom, int inset, double rate, boolean reversed) {
        private static final StreamCodec<FriendlyByteBuf, Pin> CODEC = StreamCodec.ofMember(Pin::write, buf ->
                new Pin(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readDouble(), buf.readBoolean()));
        private static final StreamCodec<FriendlyByteBuf, List<Pin>> LIST = CODEC.apply(ByteBufCodecs.list(100));

        static Pin generate(Round round, RandomSource random) {
            var movement = round.movement();
            var tier = round.tier();
            double center = random.nextDouble() * (movement.centerMax() - movement.centerMin()) + movement.centerMin();
            double width = Math.min(100, random.nextIntBetweenInclusive(tier.greenMin(), tier.greenMax())
                    + round.bonuses().precision());
            int height = Math.max(1, (int) Math.round(76 * width / 100));
            int top = Math.clamp(Math.round(61 + 76 * center - height / 2.0), 61, 137 - height);
            double multiplier = movement.speedMin() + random.nextDouble() * (movement.speedMax() - movement.speedMin());
            return new Pin(top, top + height, (int) (height * round.rewards().perfectInset()),
                    movement.traversalsPerSecond() * tier.speed() * multiplier, random.nextDouble() >= movement.startAtTopChance());
        }

        public double phase(long age) {
            return (age * rate / 1000.0 + (reversed ? 1 : 0)) % 2;
        }

        public int bar(long age) {
            return (int) Math.round(61 + 76 * (1 - Math.abs(1 - phase(age))));
        }

        public Stage judge(long age) {
            int y = bar(age);
            if (y < top || y >= bottom) return Stage.MISS;
            return y >= top + inset && y < bottom - inset ? Stage.PERFECT : Stage.HIT;
        }

        private void write(FriendlyByteBuf b) {
            b.writeVarInt(top);
            b.writeVarInt(bottom);
            b.writeVarInt(inset);
            b.writeDouble(rate);
            b.writeBoolean(reversed);
        }
    }

    public boolean playing() {
        return stage == Stage.RUNNING || stage == Stage.HIT || stage == Stage.PERFECT || stage == Stage.MISS
                || stage == Stage.LAST_TURN;
    }

    public boolean showsLoot() {
        return (basePercent > 0 || flawlessPercent > 0) && (playing() || stage == Stage.READY || stage == Stage.WON);
    }

    public boolean warnsBeforeStart() {
        return breakOnFailure && stage == Stage.READY;
    }

    public int lootPercent() {
        return stage == Stage.WON ? basePercent + (flawless ? flawlessPercent : 0) : 0;
    }

    public static final Type<PuzzleState> TYPE = new Type<>(Identifier.parse("lockbox:puzzle_v3"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PuzzleState> CODEC = StreamCodec.ofMember(
            PuzzleState::write, b -> read(b, false));

    // The channel itself carries the warning bit. Existing v3 clients keep their original wire format.
    public record Risky(PuzzleState state) implements CustomPacketPayload {
        public static final Type<Risky> TYPE = new Type<>(Identifier.parse("lockbox:puzzle_risky_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Risky> CODEC = StreamCodec.of(
                (b, packet) -> packet.state.write(b), b -> new Risky(read(b, true)));

        @Override public Type<Risky> type() { return TYPE; }
    }

    private void write(RegistryFriendlyByteBuf b) {
        b.writeLong(id);
        b.writeVarInt(revision);
        b.writeEnum(stage);
        b.writeEnum(difficulty);
        Pin.LIST.encode(b, pins);
        b.writeVarInt(index);
        b.writeVarInt(missesLeft);
        b.writeVarInt(allowed);
        b.writeVarInt(streak);
        b.writeVarInt(goal);
        b.writeLong(remaining);
        b.writeLong(maximum);
        b.writeLong(phaseAge);
        b.writeVarInt(delay);
        b.writeLong(bonus);
        b.writeLong(streakBonus);
        b.writeBoolean(lastTurn);
        b.writeVarInt(basePercent);
        b.writeVarInt(flawlessPercent);
        b.writeBoolean(flawless);
    }

    private static PuzzleState read(RegistryFriendlyByteBuf b, boolean breakOnFailure) {
        long id = b.readLong();
        int revision = b.readVarInt();
        Stage stage = b.readEnum(Stage.class);
        Difficulty tier = b.readEnum(Difficulty.class);
        List<Pin> pins = Pin.LIST.decode(b);
        return new PuzzleState(id, revision, stage, tier, List.copyOf(pins), b.readVarInt(), b.readVarInt(),
                b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readLong(), b.readLong(), b.readLong(),
                b.readVarInt(), b.readLong(), b.readLong(), b.readBoolean(),
                b.readVarInt(), b.readVarInt(), b.readBoolean(), breakOnFailure);
    }

    @Override public Type<PuzzleState> type() { return TYPE; }
}
