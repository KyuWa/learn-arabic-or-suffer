package me.fennec.ustadh;

import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;

final class SpeakScreen extends QuestionScreen {
    private static final int TRIES = 3;
    private int tries;
    private boolean listening;
    private String heard = "", note = "";

    SpeakScreen(Quiz.Question q) { super(q, 2.5f); }
    @Override String question() { return arabicShown() ? "Say: " + q.phrase().en() : "Say this in Arabic"; }
    @Override boolean arabicShown() { return Hud.latin(q.phrase(), true); }
    @Override int bodyHeight() { return 62; }
    @Override boolean clockStopped() { return listening || Voice.recording(); }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (!done && !listening && Ustadh.talk.matches(key, scan)) { Teacher.hush(); Voice.start(); return true; }
        if (!done && !listening && key == GLFW.GLFW_KEY_BACKSPACE) { Quiz.skipped(q); onClose(); return true; }
        if (!done && !listening && key == GLFW.GLFW_KEY_R && arabicShown() && !Voice.recording()) { Teacher.play(q.phrase()); return true; }
        return super.keyPressed(key, scan, mods);
    }
    @Override public boolean keyReleased(int key, int scan, int mods) {
        if (!Ustadh.talk.matches(key, scan) || !Voice.recording()) return super.keyReleased(key, scan, mods);
        listening = true;
        Voice.finish().whenComplete((text, e) -> minecraft.execute(() -> judge(text, e)));
        return true;
    }
    void judge(String text, Throwable e) {
        listening = false;
        if (done || minecraft.screen != this) return;
        if (e != null) { note = e.getCause() != null ? e.getCause().getMessage() : e.getMessage(); return; }
        heard = text.strip();
        if (heard.isEmpty()) { note = "I heard nothing. Try again."; return; }
        if (Answers.spoken(heard, q.phrase(), Config.get.speechPass)) finish(true, "Well said!");
        else if (++tries >= TRIES) finish(false, "Not quite!");
        else note = "That was " + (int) (Answers.likeness(heard, q.phrase()) * 100) + "% right, you need " + Config.get.speechPass + "%. " + (TRIES - tries) + " more " + (TRIES - tries == 1 ? "try" : "tries");
    }
    @Override void body(GuiGraphics g, int y, int mx, int my) {
        String key = Ustadh.talk.getTranslatedKeyMessage().getString();
        boolean on = Voice.recording();
        g.fill(left(), y, left() + W, y + 24, on ? 0xE0702020 : 0xC0202C3C);
        if (on) g.fill(left(), y + 21, left() + (int) (W * Math.min(1, Voice.level * 1.6f)), y + 24, 0xFFFF9080);
        g.renderOutline(left(), y, W, 24, 0x80FFFFFF);
        g.drawCenteredString(font, done ? "" : listening ? "Listening..." : on ? "Speak, then let go of " + key : "Hold " + key + " and speak", width / 2, y + 8, 0xFFFFFFFF);
        if (!heard.isEmpty()) {
            if (Answers.isArabic(heard)) ArabicText.centered(g, heard.replaceAll("[^\\u0621-\\u064A ]", ""), width / 2, y + 28, W, 1.4f);
            else g.drawCenteredString(font, heard, width / 2, y + 30, 0xFFFFFFFF);
        }
        if (!done) g.drawCenteredString(font, note.isEmpty() ? "Backspace: skip, I can't talk now" : note, width / 2, y + 48, 0xFFB8C4D8);
    }
}
