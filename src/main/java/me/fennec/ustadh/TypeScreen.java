package me.fennec.ustadh;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

final class TypeScreen extends QuestionScreen {
    private EditBox box;

    TypeScreen(Quiz.Question q) { super(q, 3); }
    @Override String question() { return "Type this in Arabic"; }
    @Override boolean arabicShown() { return false; }
    @Override int bodyHeight() { return 60; }

    @Override protected void init() {
        String before = box == null ? "" : box.getValue();
        box = new EditBox(font, left(), top(), W, 20, Component.literal("Answer"));
        box.setMaxLength(80);
        box.setValue(before);
        addRenderableWidget(box);
        setInitialFocus(box);
    }
    /** The first time the whole sentence to copy, later the first letter of each word. */
    String hint() {
        String easy = q.phrase().easy();
        if (Config.word(q.phrase().id()).right == 0 && !Exam.running()) return "Copy it: " + easy;
        StringBuilder s = new StringBuilder("Starts with: ");
        for (String w : easy.split(" ")) { int n = w.startsWith("al-") ? 4 : 1; s.append(w, 0, Math.min(n, w.length())).append("...  "); }
        return s.toString().strip();
    }
    void submit() {
        if (done || box.getValue().isBlank()) return;
        boolean ok = Answers.right(box.getValue(), q.phrase(), Config.get.typingStrict);
        box.setEditable(false);
        finish(ok, ok ? "Right!" : "Wrong!");
    }
    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (!done && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) { submit(); return true; }
        return super.keyPressed(key, scan, mods);
    }
    void type(String s) { box.setValue(s); }
    @Override void body(GuiGraphics g, int y, int mx, int my) {
        g.drawCenteredString(font, "Small mistakes are fine. Enter: answer", width / 2, y + 41, 0xFFB8C4D8);
        if (!done) g.drawCenteredString(font, hint(), width / 2, y + 27, 0xFFFFE08A);
    }
}
