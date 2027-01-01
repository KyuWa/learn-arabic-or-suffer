package me.fennec.ustadh;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.glfw.GLFW;

/** What all questions share: the teacher, the sentence, the clock and the verdict. */
abstract class QuestionScreen extends Screen {
    static final int W = 280;
    final Quiz.Question q;
    final long limit;
    boolean done, right;
    String verdict = "";
    private boolean started;
    private long spent, last = System.currentTimeMillis(), closeAt;

    QuestionScreen(Quiz.Question q, float timeFactor) {
        super(Component.literal("Arabic question"));
        this.q = q;
        limit = (long) (Config.get.answerTime * 1000L * timeFactor);
    }

    abstract String question();
    abstract int bodyHeight();
    abstract void body(GuiGraphics g, int y, int mx, int my);
    /** The sentence under the title: Arabic if the learner may see it, else English. */
    abstract boolean arabicShown();
    boolean clockStopped() { return false; }

    @Override public boolean isPauseScreen() { return Config.get.pauseForQuiz; }
    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float dt) {
        g.fill(0, 0, width, height, 0x70080C14);
        int top = Math.max(2, top() - 78);
        Ui.panel(g, left() - 14, top, W + 28, Math.min(height - 2, top() + bodyHeight() + 10) - top);
    }
    int left() { return width / 2 - W / 2; }
    int top() { return Math.min(height - bodyHeight() - 2, Math.max(90, height / 2 - 30)); }

    @Override public void tick() {
        long now = System.currentTimeMillis();
        // the game goes on behind the question in multiplayer: being attacked ends it, without a penalty
        if (!done && minecraft.player != null && minecraft.player.hurtTime > 0 && !(minecraft.hasSingleplayerServer() && !minecraft.getSingleplayerServer().isPublished())) {
            Quiz.skipped(q);
            Exam.cancel();
            minecraft.setScreen(null);
            return;
        }
        if (!started) {
            started = true;
            if (q.kind() == Quiz.Kind.READ || q.kind() == Quiz.Kind.LISTEN) Teacher.play(q.phrase());
        }
        if (!done && !clockStopped()) spent += now - last;
        last = now;
        if (done) { if (now >= closeAt) onClose(); }
        else if (limit > 0 && spent > limit) { long was = Watcher.activeAt; finish(false, "Too slow!"); Watcher.activeAt = was; } // no answer: maybe nobody is there
    }

    void finish(boolean isRight, String text) {
        if (done) return;
        done = true;
        Watcher.active();
        right = isRight;
        closeAt = System.currentTimeMillis() + (right ? 1600 : 4200);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(right ? SoundEvents.PLAYER_LEVELUP : SoundEvents.VILLAGER_NO, 1, 0.5f));
        Quiz.answered(q, right);
        verdict = right && Config.learned(q.phrase().id()) ? "Right! Learned." : text;
        if (!right || q.kind() != Quiz.Kind.READ && q.kind() != Quiz.Kind.LISTEN) Teacher.play(q.phrase());
    }

    @Override public void onClose() { Quiz.closed(); }
    @Override public void removed() { Voice.cancel(); Quiz.postpone(); }

    private boolean overStop(double x, double y) { return Exam.running() && x >= width - 90 && y < 22; }
    @Override public final boolean mouseClicked(double x, double y, int button) {
        if (!overStop(x, y)) return clicked(x, y, button);
        Exam.cancel();
        minecraft.setScreen(null);
        return true;
    }
    boolean clicked(double x, double y, int button) { return super.mouseClicked(x, y, button); }
    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (done && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_SPACE)) { onClose(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override public void render(GuiGraphics g, int mx, int my, float dt) {
        super.render(g, mx, my, dt);
        int y = top(), tx = left() + 66 + (W - 66) / 2;
        Hud.teacher(g, left() - 4, y - 72, 2);
        String exam = Exam.label();
        g.drawCenteredString(font, exam + question(), tx, y - 66, Ui.GOLD);
        if (arabicShown() || done) {
            ArabicText.centered(g, q.phrase().ar(), tx, y - 53, W - 66, 2);
            g.drawCenteredString(font, q.phrase().latin(), tx, y - 28, 0xFFB8C4D8);
        } else if (q.kind() == Quiz.Kind.LISTEN) Hud.centered(g, Component.literal("♪ ♫"), tx, y - 50, W - 66, 2, 0xFFFFFFFF);
        else Hud.centered(g, Component.literal(q.phrase().en()), tx, y - 44, W - 66, 1.5f, 0xFFFFFFFF);

        if (done) g.drawCenteredString(font, verdict, tx, y - 14, right ? 0xFF80FF90 : 0xFFFF7060);
        else if (limit > 0) {
            float rest = Math.max(0, 1 - spent / (float) limit);
            g.fill(left(), y - 8, left() + W, y - 5, Ui.FIELD);
            g.fill(left(), y - 8, left() + (int) (W * rest), y - 5, rest < 0.3f ? Ui.RED : Ui.GREEN);
        }
        body(g, y, mx, my);
        if (Exam.running()) {
            g.fill(width - 90, 4, width - 4, 20, overStop(mx, my) ? 0xE0803040 : 0xC0402030);
            g.drawCenteredString(font, "Stop the exam", width - 47, 8, 0xFFFFFFFF);
        }
    }
}
