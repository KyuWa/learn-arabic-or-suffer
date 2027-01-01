package me.fennec.ustadh;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;

/** Draw a letter or a word with the mouse. The first times there is a faint letter to trace. */
final class WriteScreen extends QuestionScreen {
    private static final int SIZE = 112;
    private final int boxW;
    private final Letters.Letter letter;
    private final boolean guide;
    final List<float[]> ink = new ArrayList<>();
    private float[] pen;

    WriteScreen(Quiz.Question q) {
        super(q, Letters.isWord(Letters.of(q.phrase())) ? 5 : 3);
        letter = Letters.of(q.phrase());
        boxW = Letters.isWord(letter) ? 250 : SIZE;
        guide = Config.word(q.phrase().id()).right == 0;
    }
    @Override String question() { return (guide ? "Trace this " : "Write this ") + (Letters.isWord(letter) ? "word" : "letter"); }
    @Override boolean arabicShown() { return false; }
    @Override int bodyHeight() { return SIZE + 14; }
    private int x0() { return width / 2 - boxW / 2; }
    private boolean inside(double x, double y) { return x >= x0() && x < x0() + boxW && y >= top() && y < top() + SIZE; }

    private void to(double x, double y) {
        float[] p = {(float) x, (float) y};
        if (pen != null) {
            int n = (int) Math.ceil(Math.hypot(p[0] - pen[0], p[1] - pen[1]));
            for (int i = 1; i < n; i++) ink.add(new float[] {pen[0] + (p[0] - pen[0]) * i / n, pen[1] + (p[1] - pen[1]) * i / n});
        }
        ink.add(p);
        pen = p;
    }
    @Override boolean clicked(double x, double y, int button) {
        if (done) onClose();
        else if (button == 1) ink.clear();
        else if (inside(x, y)) { pen = null; to(x, y); }
        return true;
    }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (!done && button == 0 && pen != null && inside(x, y)) to(x, y);
        return true;
    }
    @Override public boolean mouseReleased(double x, double y, int button) { pen = null; return true; }
    void submit() {
        if (done || ink.size() < 3) return;
        boolean ok = Letters.right(ink, letter);
        finish(ok, ok ? "Right!" : "Not quite, look at the green one");
    }
    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (!done && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) { submit(); return true; }
        if (!done && key == GLFW.GLFW_KEY_BACKSPACE) { ink.clear(); return true; }
        return super.keyPressed(key, scan, mods);
    }
    @Override void body(GuiGraphics g, int y, int mx, int my) {
        g.fill(x0(), y, x0() + boxW, y + SIZE, 0xE0F4ECD8);
        g.renderOutline(x0(), y, boxW, SIZE, 0xFF6A5638);
        if (guide || done) {
            int cell = Math.max(1, Math.min((boxW - 24) / letter.w(), (SIZE - 24) / letter.h())), ox = x0() + (boxW - cell * letter.w()) / 2, oy = y + (SIZE - cell * letter.h()) / 2;
            for (int r = 0; r < letter.h(); r++) for (int c = 0; c < letter.w(); c++)
                if (letter.ink(c, r)) g.fill(ox + c * cell, oy + r * cell, ox + (c + 1) * cell, oy + (r + 1) * cell, done ? 0xFF5FAF70 : 0xFFD0C4A4);
        }
        for (float[] p : ink) g.fill((int) p[0] - 1, (int) p[1] - 1, (int) p[0] + 2, (int) p[1] + 2, 0xFF20304A);
        g.drawCenteredString(font, "Enter: done   Backspace: start over", width / 2, y + SIZE + 4, 0xFFB8C4D8);
    }
}
