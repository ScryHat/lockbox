package io.github.product17.lockbox;

import io.github.product17.lockbox.ChestLocks.PickAttempt;
import io.github.product17.lockbox.PuzzleState.Action;
import io.github.product17.lockbox.PuzzleState.Button;
import io.github.product17.lockbox.PuzzleState.Pin;
import io.github.product17.lockbox.PuzzleState.Stage;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.stream.IntStream;

/** Only the server owns the clock, pin sequence, rewards and settlement. Times are monotonic milliseconds. */
public final class PuzzleSession {
    private final PickAttempt attempt;
    private final long id;
    private final List<Pin> pins;
    private Stage stage = Stage.READY;
    private int revision, best, streak;
    private long sent, phaseStart, deadline, maximum, bonus, streakBonus;
    private int delay;
    private boolean opening;

    public PuzzleSession(PickAttempt attempt, RandomSource random, long now) {
        this.attempt = attempt;
        id = random.nextLong();
        sent = now;
        maximum = Math.round(attempt.round().seconds() * 1000);
        pins = IntStream.range(0, attempt.round().tier().pins()).mapToObj(i -> Pin.generate(attempt.round(), random)).toList();
    }

    public PuzzleState state() {
        var round = attempt.round();
        int allowed = round.tier().allowedMisses();
        return new PuzzleState(id, revision, stage, attempt.difficulty(), pins, attempt.pins(),
                Math.max(0, allowed - attempt.misses()), allowed, streak, round.rewards().streakPins(),
                stage == Stage.READY ? maximum : Math.max(0, deadline - sent), maximum,
                stage == Stage.READY ? 0 : sent - phaseStart, delay, bonus, streakBonus, attempt.lastTurn());
    }

    boolean closed() { return stage == Stage.CLOSED; }
    boolean owns(ItemStack pick) { return attempt.owns(pick); }
    boolean won() { return stage == Stage.WON; }
    public boolean opening() { return opening; }

    public void cancel() {
        if (playing()) attempt.forfeit();
        stage = Stage.CLOSED;
        revision++;
    }

    private boolean playing() {
        return stage == Stage.RUNNING || stage == Stage.HIT || stage == Stage.PERFECT || stage == Stage.MISS
                || stage == Stage.LAST_TURN;
    }

    private boolean valid() {
        return won() ? attempt.canOpen() : (!playing() && stage != Stage.READY) || attempt.stillPlaying();
    }

    public boolean tick(long now, int latency) {
        if (!valid() || (!playing() && now - sent >= 60000)) {
            cancel();
        } else if (playing() && now >= deadline + allowance(latency)) {
            timeout(now);
        } else return false;
        return true;
    }

    // A rendered frame is behind receipt by the round trip plus scheduling/frame time.
    // Never let a claimed frame rewind arbitrarily or carry credit across pin revisions.
    private static long allowance(int latency) {
        return Math.clamp(latency, 0, 225) + 75L;
    }

    /** Returns true only if a new authoritative state needs sending. */
    public boolean input(Action action, long now, int latency) {
        if (action.id() != id || closed()) return false;
        if (action.button() == Button.CANCEL) {
            cancel();
            return true;
        }
        if (action.revision() != revision || action.elapsed() < 0) return false;
        if (tick(now, latency)) return true;
        if (stage == Stage.READY && action.button() == Button.START) {
            stage = Stage.RUNNING;
            phaseStart = sent = now;
            deadline = now + maximum;
            revision++;
            return true;
        }
        if (action.button() == Button.OPEN && won() && now - sent >= delay) {
            opening = true;
            cancel();
            return true;
        }
        if (!playing() || action.button() != Button.TAP) return false;
        long elapsed = Math.clamp(action.elapsed(), Math.max(0, now - sent - allowance(latency)), now - sent);
        if (elapsed < delay) return false;
        long tap = sent + elapsed;
        if (tap >= deadline) {
            timeout(now);
            return true;
        }
        var round = attempt.round();
        int before = attempt.pins();
        stage = pins.get(before).judge(tap - phaseStart);
        bonus = streakBonus = 0;
        if (stage == Stage.MISS) {
            streak = 0;
            var result = attempt.miss();
            if (result == PickAttempt.Result.LAST_TURN) {
                restart(now);
                return true;
            }
            if (result == PickAttempt.Result.JAMMED) stage = Stage.JAMMED;
            delay = stage == Stage.JAMMED ? round.input().failureMs() : round.input().missMs();
        } else {
            var result = attempt.hit();
            if (attempt.pins() > best) {
                best = attempt.pins();
                if (stage == Stage.PERFECT) bonus = Math.round(round.rewards().perfectSeconds() * 1000);
                if (++streak == round.rewards().streakPins()) {
                    streak = 0;
                    streakBonus = Math.round(round.rewards().streakSeconds() * 1000);
                    bonus += streakBonus;
                }
                deadline += bonus;
                maximum = Math.max(maximum, deadline - tap);
            }
            if (result == PickAttempt.Result.SUCCESS) stage = Stage.WON;
            delay = won() ? round.input().unlockMs() : round.input().hitMs();
        }
        if (attempt.pins() != before) phaseStart = now;
        sent = now;
        revision++;
        return true;
    }

    private void timeout(long now) {
        if (attempt.timeout() == PickAttempt.Result.LAST_TURN) {
            restart(now);
            return;
        }
        stage = Stage.TIMEOUT;
        sent = now;
        bonus = streakBonus = 0;
        delay = attempt.round().input().failureMs();
        revision++;
    }

    private void restart(long now) {
        // Keep the original pins and best progress: a setback must not make old rewards available again.
        stage = Stage.LAST_TURN;
        streak = 0;
        bonus = streakBonus = 0;
        delay = 0;
        phaseStart = sent = now;
        maximum = Math.round(attempt.round().seconds() * 1000);
        deadline = now + maximum;
        revision++;
    }
}
