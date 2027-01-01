package me.fennec.ustadh;

import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;

final class ChoiceScreen extends QuestionScreen {
    private static final int GAP = 4;
    private final boolean toArabic;
    private final int h;
    private int chosen = -1;

    ChoiceScreen(Quiz.Question q) {
        super(q, 1);
        toArabic = q.kind() == Quiz.Kind.TRANSLATE;
        h = toArabic ? 34 : 26;
    }
    @Override String question() {
        return switch (q.kind()) { case READ -> "What does this mean?"; case LISTEN -> "What did you hear?  (R: again)"; default -> "How do you say this?"; };
    }
    @Override boolean arabicShown() { return q.kind() == Quiz.Kind.READ; }
    @Override int bodyHeight() { return 4 * (h + GAP); }

    private void answer(int i) {
        if (done) return;
        chosen = i;
        boolean ok = q.options().get(i) == q.phrase();
        finish(ok, ok ? "Right!" : "Wrong!");
    }
    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_4) { answer(key - GLFW.GLFW_KEY_1); return true; }
        if (key >= GLFW.GLFW_KEY_KP_1 && key <= GLFW.GLFW_KEY_KP_4) { answer(key - GLFW.GLFW_KEY_KP_1); return true; }
        if (key == GLFW.GLFW_KEY_R && !toArabic) { Teacher.play(q.phrase()); return true; }
        return super.keyPressed(key, scan, mods);
    }
    private int at(double mx, double my) {
        for (int i = 0; i < 4; i++) {
            int y = top() + i * (h + GAP);
            if (mx >= left() && mx < left() + W && my >= y && my < y + h) return i;
        }
        return -1;
    }
    @Override boolean clicked(double mx, double my, int button) {
        int i = at(mx, my);
        if (done) onClose(); else if (i >= 0) answer(i);
        return true;
    }
    @Override void body(GuiGraphics g, int y, int mx, int my) {
        for (int i = 0; i < 4; i++) {
            Phrase o = q.options().get(i);
            int oy = y + i * (h + GAP);
            int colour = done && o == q.phrase() ? 0xFF2A7D45 : done && i == chosen ? 0xFF94363A : !done && at(mx, my) == i ? 0xFF2F7F9A : Ui.FIELD;
            Ui.box(g, left(), oy, W, h, colour);
            Ui.box(g, left() + 5, oy + h / 2 - 8, 16, 16, 0xFF3A4A68);
            g.drawCenteredString(font, (i + 1) + "", left() + 13, oy + h / 2 - 4, 0xFFFFFFFF);
            if (toArabic) {
                ArabicText.centered(g, o.ar(), width / 2, oy + 3, W - 50, 2);
                g.drawCenteredString(font, o.latin(), width / 2, oy + 23, 0xFFB8C4D8);
            } else {
                if (Config.get.pictures) ItemWords.picture(g, o.stack(), left() + W - 24, oy + h / 2 - 8);
                g.drawCenteredString(font, o.en(), width / 2, oy + h / 2 - 4, 0xFFFFFFFF);
            }
        }
    }
}
