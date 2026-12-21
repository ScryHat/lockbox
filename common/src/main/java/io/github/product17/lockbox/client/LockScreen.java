package io.github.product17.lockbox.client;

import io.github.product17.lockbox.PuzzleSessions;
import io.github.product17.lockbox.PuzzleState;
import io.github.product17.lockbox.PuzzleState.Action;
import io.github.product17.lockbox.PuzzleState.Button;
import io.github.product17.lockbox.PuzzleState.Stage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.function.Consumer;

public final class LockScreen extends Screen {
    private final Consumer<Action> send;
    private PuzzleState state;
    private long received, frame, popupStart, popupBonus;
    private int previousPin;
    private boolean waiting, closed, spaceDown;
    private float scale, left, top;

    private LockScreen(PuzzleState state, Consumer<Action> send) {
        super(Component.translatable("screen.lockbox.picking"));
        this.send = send;
        this.state = state;
        received = PuzzleSessions.now();
    }

    public static void receive(PuzzleState update, Consumer<Action> send) {
        var client = Minecraft.getInstance();
        var gui = client.gui;
        if (update.stage() == Stage.READY) {
            if (gui.screen() == null && client.player != null) gui.setScreen(new LockScreen(update, send));
            else send.accept(new Action(update.id(), update.revision(), Button.CANCEL, 0));
            return;
        }
        if (!(gui.screen() instanceof LockScreen screen) || screen.state.id() != update.id()
                || screen.state.revision() >= update.revision()) return;
        if (update.stage() == Stage.CLOSED) {
            screen.closed = true;
            gui.setScreen(null);
            return;
        }
        screen.previousPin = screen.state.index();
        screen.state = update;
        screen.received = PuzzleSessions.now();
        screen.frame = 0;
        screen.waiting = false;
        if (update.streakBonus() > 0) {
            screen.popupStart = screen.received;
            screen.popupBonus = update.streakBonus();
        }
        var sound = client.getSoundManager();
        switch (update.stage()) {
            case LAST_TURN -> {
                screen.popupBonus = 0;
                sound.play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME, 1.5f, 0.25f));
                sound.play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME));
            }
            case HIT, PERFECT, WON -> {
                sound.play(SimpleSoundInstance.forUI(Holder.direct(SoundEvents.TRIPWIRE_CLICK_ON), 1.45f, 0.25f));
                if (update.stage() == Stage.WON) sound.play(SimpleSoundInstance.forUI(Holder.direct(SoundEvents.IRON_TRAPDOOR_OPEN), 0.75f, 0.25f));
            }
            case MISS -> SoundEvents.CHAIN.hitSound().ifPresent(hit -> sound.play(SimpleSoundInstance.forUI(hit, 0.65f, 0.25f)));
            case JAMMED -> SoundEvents.CHAIN.breakSound().ifPresent(snap -> sound.play(SimpleSoundInstance.forUI(snap, 1.3f, 0.25f)));
            case TIMEOUT -> sound.play(SimpleSoundInstance.forUI(Holder.direct(SoundEvents.CHEST_LOCKED), 0.8f, 0.25f));
            default -> {}
        }
    }

    @Override protected void init() {
        scale = Math.min(width / 326f, height / 294f);
        left = (width - 300 * scale) / 2;
        top = (height - 260 * scale) / 2;
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean isInGameUi() { return true; }

    @Override public void removed() {
        if (!closed && minecraft.getConnection() != null) {
            closed = true;
            send.accept(new Action(state.id(), state.revision(), Button.CANCEL, 0));
        }
    }

    private void press() {
        if (waiting || frame < state.delay() || closed) return;
        if (state.stage() == Stage.JAMMED || state.stage() == Stage.TIMEOUT) {
            onClose();
            return;
        }
        Button action = switch (state.stage()) {
            case READY -> Button.START;
            case WON -> Button.OPEN;
            default -> Button.TAP;
        };
        waiting = true;
        send.accept(new Action(state.id(), state.revision(), action, frame));
    }

    @Override public boolean keyPressed(KeyEvent key) {
        if (key.key() != InputConstants.KEY_SPACE) return super.keyPressed(key);
        if (!spaceDown) press();
        spaceDown = true;
        return true;
    }

    @Override public boolean keyReleased(KeyEvent key) {
        if (key.key() != InputConstants.KEY_SPACE) return super.keyReleased(key);
        spaceDown = false;
        return true;
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (!event.isLeftMouse()) return false;
        double x = (event.x() - left) / scale, y = (event.y() - top) / scale;
        if ((x >= 73 && x < 227 && y >= 224 && y < 256)
                || (state.stage() != Stage.WON && x >= 6 && x < 294 && y >= 10 && y < 219)) press();
        return true;
    }

    public PuzzleState state() { return state; }
    public long frameAge() { return frame; }

    @Override public void extractRenderState(GuiGraphicsExtractor g) {
        long now = PuzzleSessions.now();
        if (!waiting) frame = now - received;
        float x = (g.mouseX() - left) / scale, y = (g.mouseY() - top) / scale;
        g.pose().pushMatrix();
        g.pose().translate(left, top).scale(scale);
        new LockArt(g, font, state, frame).draw(previousPin, waiting,
                x >= 87 && x <= 213 && y >= 226 && y <= 253, now - popupStart, popupBonus);
        g.pose().popMatrix();
    }
}
