package io.github.product17.lockbox.client;

import io.github.product17.lockbox.PuzzleState;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.math.BigDecimal;

import static io.github.product17.lockbox.PuzzleState.Stage.*;

/** Logical pixels of the 300 by 260 lock. The pin assembly sits 20 pixels below the untimed design. */
record LockArt(GuiGraphicsExtractor g, Font font, PuzzleState s, long age) {
    private static final double PICK_CYCLES_PER_SECOND = 1.44;
    private static final int INK = 0xff100f17, GOLD = 0xffe5b864, PALE = 0xfffff1bd, JADE = 0xff77eb9d;
    private static final int RED = 0xffff9776, STEEL = 0xff36545a, LIGHT = 0xff749399, DARK = 0xff162c35;

    void draw(int previous, boolean pressed, boolean hover) {
        chest();
        if (s.showsLoot()) loot();
        g.pose().pushMatrix();
        g.pose().translate(0, 20);
        int visible = Math.min(7, s.pins().size());
        int first = Math.clamp(s.index() - 5, 0, s.pins().size() - visible);
        int spacing = Math.min(50, 240 / visible);
        int origin = 150 - (visible - 1) * spacing / 2;
        int active = origin + (s.index() - first) * spacing;
        boolean animate = s.playing() || s.stage() == READY;
        double pickAngle = phaseAge() * PICK_CYCLES_PER_SECOND * 2 * Math.PI / 1000;
        int lift = animate && age >= 130 ? (int) Math.round(1.5 + 1.5 * Math.sin(pickAngle)) : 0;
        for (int i = first; i < first + visible; i++) {
            int x = origin + (i - first) * spacing;
            g.pose().pushMatrix();
            g.pose().translate(x, 0).scale(spacing / 50f, 1);
            pin(i, i == previous && s.stage() == MISS && age < 650, i == s.index() ? lift : 0);
            g.pose().popMatrix();
        }
        if (animate) {
            double slide = 1 - Math.min(1, age / 130.0);
            double shake = s.stage() == MISS && age < 200 ? Math.sin(age * 0.1) * 4 * (1 - age / 200.0) : 0;
            pick((int) Math.round(active + (previous - s.index()) * spacing * slide * slide + shake), lift);
        }
        button(pressed, hover);
        status();
        if (!animate) {
            rect(16, 39, 268, 127, 0xa80c1924);
            boolean won = s.stage() == WON;
            bevel(70, 84, 160, 34, 0xff19363d, won ? GOLD : LIGHT, 0xff0b151a);
            text(won ? "CHEST UNLOCKED" : s.stage() == JAMMED ? "LOCK JAMMED" : "TIME EXPIRED",
                    150, 101, 145, 1.45f, won ? PALE : RED);
            if (won) for (int i = 0; i < 16; i++) {
                diamond(29 + i * 67 % 242, 47 + i * 39 % 112, (int) (2 + Math.sin(age / 250.0 + i)), i % 2 == 0 ? GOLD : PALE);
            }
        }
        g.pose().popMatrix();
    }

    private long phaseAge() { return s.stage() == READY ? 0 : s.phaseAge() + age; }

    private void loot() {
        if (s.stage() == WON) {
            text("+" + s.lootPercent() + "% LOOT EARNED", 150, -9, 244, 1.3f, GOLD);
        } else if (s.flawlessPercent() > 0) {
            text(s.flawless() ? "+" + s.flawlessPercent() + "% IF FLAWLESS" : "FLAWLESS LOST",
                    150, -7, 244, 1.15f, s.flawless() ? JADE : RED);
        }
    }

    private void chest() {
        boolean open = s.stage() == WON;
        int y = open ? 3 : 14;
        plank(y, 31);
        plank(45, 132);
        plank(177, 34);
        for (int x : new int[]{22, 260}) {
            brass(x, y, 18, 31);
            brass(x, 175, 18, 36);
            bolt(x + 9, y + 8);
            bolt(x + 9, 203);
        }
        for (int x : new int[]{63, 200}) bevel(x, 16, 37, 14, 0xff384650, 0xff75848a, 0xff222734);
        if (open) rect(40, 24, 220, 6, 0xffffd171);
        bevel(6, 28, 288, 168, 0xff233039, 0xff748088, 0xff151623);
        bevel(11, 33, 278, 158, 0xff7f5634, 0xffecc57a, 0xff462f29);
        bevel(15, 37, 270, 150, 0xff17232c, 0xff49382d, 0xffc59150);
        for (int row = 42; row < 185; row += 5) rect(17, row, 266, 1, 0xff1b2933);
        for (int x : new int[]{14, 285}) {
            bolt(x, 36);
            bolt(x, 187);
        }
        for (int x : new int[]{22, 269}) {
            brass(x, 78, 9, 88);
            bolt(x + 4, 85);
            bolt(x + 4, 158);
        }
        bevel(116, y - 4, 68, 24, STEEL, LIGHT, DARK);
        rect(123, y + 7, 54, 1, GOLD);
        diamond(150, y + 7, 9, 0xff182733);
        diamond(150, y + 7, 7, GOLD);
        diamond(150, y + 7, 5, 0xff593932);
        diamond(150, y + 7, 3, open ? JADE : 0xff6bbfc4);
        bolt(118, y + 7);
        bolt(181, y + 7);
        if (s.lastTurn() && s.playing()) {
            bevel(74, 8, 152, 26, GOLD, 0xffffe6a2, 0xff96642e);
            diamond(84, 20, 4, 0xff48321b);
            diamond(215, 20, 4, 0xff48321b);
            text("ONE LAST TURN", 150, 21, 116, 1.4f, 0xff382511);
        }
        long left = Math.max(0, s.remaining() - (s.playing() ? age : 0));
        int color = left <= 5000 ? RED : left <= 10000 ? GOLD : 0xff78deca;
        int width = Math.round(216f * left / s.maximum());
        bevel(19, 40, 262, 17, 0xff101c22, 0xff546366, 0xff0c131a);
        rect(23, 44, 216, 8, 0xff273a43);
        rect(23, 44, width, 8, color);
        rect(23, 44, width, 1, 0x66ffffff);
        rect(23, 50, width, 2, 0x38000000);
        long tenths = (left + 99) / 100;
        text(tenths / 10 + "." + tenths % 10 + "s", 259, 48, 36, 1, color);
    }

    private void pin(int i, boolean wrong, int lift) {
        var pin = s.pins().get(i);
        boolean active = i == s.index(), done = i < s.index();
        int accent = done ? JADE : wrong ? RED : active ? GOLD : 0xff64747c;
        if (active || wrong) rect(-22, 39, 44, 124, wrong ? 0xff5e3427 : 0xff554224);
        bevel(-19, 42, 38, 113, active ? 0xff41505a : 0xff28343e, accent, 0xff141b26);
        rect(-14, 52, 28, 95, INK);
        rect(-13, 53, 26, 93, 0xff101e25);
        int stop = done ? (pin.top() + pin.bottom() + 1) / 2 : 88 - lift;
        for (int y = 53; y < stop - 19; y += 4) for (int j = 0; j < 3; j++) {
            rect(-6 + j * 4, y + j, 5, 1, 0xff94a4a6);
            rect(-6 + j * 4, y + j + 1, 5, 1, 0xff38454d);
        }
        int metal = done ? 0xff65a785 : active ? 0xffb88344 : 0xff65717b;
        bevel(-7, stop - 19, 14, 22, metal, done ? 0xffacf6bc : active ? 0xffffde8d : 0xff92a2a4, 0xff2c2930);
        bevel(-5, stop + 3, 10, 140 - stop - lift, metal, active ? GOLD : 0xffa6b6b5, 0xff343640);
        rect(-2, stop - 16, 2, 14, active ? PALE : 0xffc2c9bf);
        for (int y = 61; y <= 137; y += 8) {
            rect(-16, y, 3, 1, 0xff8f9b99);
            rect(14, y, 3, 1, 0xff8f9b99);
        }
        if (done) {
            rect(-13, stop - 2, 26, 5, 0xff245e49);
            rect(-13, stop, 26, 1, JADE);
        } else if (active) {
            int h = pin.bottom() - pin.top();
            rect(-13, pin.top(), 26, h, 0xff25764b);
            rect(-13, pin.top(), 26, 1, JADE);
            rect(-13, pin.bottom() - 1, 26, 1, JADE);
            for (int y = pin.top() + 3; y < pin.bottom() - 2; y += 4) rect(-11, y, 22, 1, 0xff399761);
            rect(-13, pin.top() + pin.inset(), 26, h - pin.inset() * 2, 0xff65d890);
            int y = pin.bar(phaseAge());
            rect(-17, y - 2, 34, 5, INK);
            rect(-16, y - 1, 32, 3, 0xfffffbe3);
            rect(-15, y, 30, 1, 0xffffffff);
            for (int k = 0; k < 4; k++) {
                rect(-21 + k, y - 3 + k, 1, 7 - 2 * k, GOLD);
                rect(20 - k, y - 3 + k, 1, 7 - 2 * k, GOLD);
            }
        }
        bevel(-11, 46, 22, 7, metal, accent, 0xff33303a);
        diamond(0, 159, 4, INK);
        diamond(0, 159, 3, accent);
        if (done) {
            rect(-2, 159, 1, 1, INK);
            rect(-1, 160, 1, 1, INK);
            for (int k = 0; k < 3; k++) rect(k, 159 - k, 1, 1, INK);
        }
        if (active) for (int k = 0; k < 4; k++) rect(-3 + k, 39 + k, 7 - 2 * k, 1, accent);
    }

    private void pick(int x, int lift) {
        rect(0, 146, 267, 9, INK);
        rect(0, 147, 267, 6, 0xff17232c);
        int grip = 26 + Math.round((x - 50) * .08f), y = 151 - Math.round(lift / 2f);
        rect(grip, y - 2, x - grip - 6, 5, INK);
        rect(grip, y - 1, x - grip - 6, 3, 0xff647989);
        rect(grip, y - 1, x - grip - 6, 1, 0xffe2f0f2);
        for (int j = 0; j <= 8; j++) {
            int h = y + Math.round((144 - lift - y) * j * j / 64f);
            rect(x - 8 + j, h - 2, 4, 5, INK);
            rect(x - 8 + j, h - 1, 3, 3, 0xff94b5c1);
            rect(x - 8 + j, h - 1, 2, 1, 0xfff4feff);
        }
        bevel(-5, y - 6, grip + 5, 13, 0xff27616a, 0xff83c2bf, 0xff153843);
        for (int i = grip - 10; i > 0; i -= 6) {
            rect(i, y - 4, 2, 8, 0xff173a43);
            rect(i + 2, y - 4, 1, 8, 0xff427e82);
        }
        brass(grip - 6, y - 6, 7, 13);
        rect(grip - 4, y - 4, 1, 8, PALE);
    }

    private void button(boolean pressed, boolean hover) {
        if (s.warnsBeforeStart()) skull();
        int y = pressed ? 207 : 206;
        for (int x : new int[]{86, 199}) bevel(x, 194, 15, 25, 0xff6a7a80, 0xffa5b4b4, 0xff2a3740);
        bevel(73, 204, 154, 32, STEEL, LIGHT, DARK);
        bolt(81, 219);
        bolt(218, 219);
        if (s.lastTurn() && s.playing()) bevel(87, y, 126, 27, hover ? PALE : GOLD, 0xffffe6a2, 0xff96642e);
        else bevel(87, y, 126, 27, hover ? 0xff49848b : 0xff35636b, 0xff78a5a4, 0xff142a32);
        for (int x : new int[]{101, 198}) {
            diamond(x, y + 13, 4, s.lastTurn() && s.playing() ? 0xff48321b : s.stage() == WON ? JADE : GOLD);
            rect(x - 1, y + 11, 2, 2, 0x99ffffff);
        }
        String label = switch (s.stage()) {
            case READY -> "START";
            case WON -> "OPEN";
            case JAMMED, TIMEOUT -> "CLOSE";
            default -> "SET PIN";
        };
        text(label, 150, y + 13, 82, 1.8f, s.lastTurn() && s.playing() ? 0xff382511 : 0xfffff9e9);
    }

    private void skull() {
        int shadow = 0xffba5b40, bone = 0xffffd9ab;
        rect(54, 211, 10, 15, INK);
        rect(52, 212, 14, 11, INK);
        rect(51, 214, 16, 7, INK);
        rect(55, 212, 8, 15, INK);
        rect(53, 213, 12, 9, shadow);
        rect(52, 215, 14, 5, shadow);
        rect(55, 212, 8, 10, bone);
        rect(53, 214, 11, 6, bone);
        rect(55, 213, 6, 1, 0xfffff4d8);
        rect(54, 216, 4, 3, INK);
        rect(60, 216, 4, 3, INK);
        rect(58, 219, 2, 2, INK);
        rect(55, 222, 8, 3, shadow);
        for (int x = 55; x <= 61; x += 3) rect(x, 222, 2, 3, bone);
    }

    private void status() {
        bevel(41, 170, 218, 30, STEEL, LIGHT, DARK);
        bevel(44, 173, 212, 24, 0xff101c22, 0xff0c131a, 0xff546366);
        rect(107, 176, 1, 17, 0xff426069);
        rect(192, 176, 1, 17, 0xff426069);
        if (s.showsLoot()) {
            text("LOOT", 76, 179, 58, .9f, 0xffe6d3ae);
            text("+" + (s.stage() == WON ? s.lootPercent() : s.basePercent()) + "%", 76, 190, 56, 1, GOLD);
        }
        text(s.difficulty().name(), 150, 179, 78, .9f, 0xffe6d3ae);
        text("MISSES LEFT", 224, 179, 57, .88f, 0xffe6d3ae);
        if (s.missesLeft() == 0 || s.allowed() > 6) {
            text(s.missesLeft() == 0 ? "NONE" : Integer.toString(s.missesLeft()), 224, 190, 56, 1,
                    s.missesLeft() == 0 ? RED : GOLD);
        } else for (int i = 0; i < s.allowed(); i++) {
            int x = 224 + (2 * i - s.allowed() + 1) * 5, color = i < s.missesLeft() ? GOLD : 0xff415059;
            rect(x - 3, 185, 4, 1, color);
            rect(x, 186, 1, 3, color);
            rect(x - 1, 189, 3, 4, color);
        }
        String label = s.index() + "/" + s.pins().size() + " SET";
        int color = 0xffd7e7eb;
        if (s.stage() == LAST_TURN && age < 1800) {
            label = "PICK WILL BREAK";
            color = GOLD;
        } else if (age < 650) {
            if (s.stage() == MISS) { label = "MISS"; color = RED; }
            else if (s.bonus() > 0) {
                label = "PERFECT " + seconds(s.bonus());
                color = GOLD;
            }
            else if (s.stage() == HIT) { label = "PIN SET"; color = JADE; }
        }
        text(label, 150, 190, 78, 1, color);
    }

    private static String seconds(long millis) {
        return "+" + BigDecimal.valueOf(millis, 3).stripTrailingZeros().toPlainString() + "s";
    }

    private void text(String value, int x, int y, int width, float scale, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y).scale(Math.min(scale, (float) width / font.width(value)));
        g.text(font, value, -font.width(value) / 2, -4, color, true);
        g.pose().popMatrix();
    }

    private void plank(int y, int height) {
        bevel(13, y, 274, height, 0xff71412c, 0xffb27243, 0xff3d2725);
        for (int i = 0; i < 21; i++) rect(16 + (i * 43 + y) % 250, y + 3 + (i * 17 + 13) % (height - 6),
                4 + i % 15, 1, i % 2 == 0 ? 0xff603625 : 0xff814c31);
    }

    private void brass(int x, int y, int w, int h) { bevel(x, y, w, h, 0xffac763a, 0xfff3cb7b, 0xff654029); }

    private void bolt(int x, int y) {
        bevel(x - 3, y - 3, 7, 7, 0xff957148, 0xffedd191, 0xff58392c);
        for (int k = -1; k <= 1; k++) rect(x + k, y - k, 1, 1, 0xff342630);
    }

    private void diamond(int x, int y, int r, int color) {
        for (int j = -r; j <= r; j++) rect(x - r + Math.abs(j), y + j, 2 * (r - Math.abs(j)) + 1, 1, color);
    }

    private void bevel(int x, int y, int w, int h, int fill, int hi, int lo) {
        rect(x + 1, y, w - 2, h, INK);
        rect(x, y + 1, w, h - 2, INK);
        rect(x + 1, y + 1, w - 2, h - 2, fill);
        rect(x + 2, y + 1, w - 4, 1, hi);
        rect(x + 1, y + 2, 1, h - 4, hi);
        rect(x + 2, y + h - 3, w - 4, 2, lo);
        rect(x + w - 2, y + 2, 1, h - 4, lo);
    }

    private void rect(int x, int y, int width, int height, int color) {
        if (width > 0 && height > 0) g.fill(x, y, x + width, y + height, color);
    }
}
