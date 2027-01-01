package me.fennec.ustadh;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Several questions in a row, then a mark. */
final class Exam {
    private record Row(Phrase phrase, boolean right) {}
    private static final int MIN_HEARD = 8;
    private static List<Row> rows;
    private static int length, written;
    /** Typing and drawing questions so far in this exam. */
    static int written() { return written; }
    private static final java.util.Set<String> used = new java.util.HashSet<>();
    static boolean used(Phrase p) { return used.contains(p.id()); }
    private static long left, retry;

    static void schedule() { rows = null; left = Config.get.examEvery * 60_000L; }
    static void play(long millis) { left = Math.max(0, left - millis); }
    static boolean running() { return rows != null; }
    static String label() { return running() ? "Exam " + Math.min(length, rows.size() + 1) + "/" + length + ": " : ""; }

    static String timer() {
        if (Config.get.examEvery <= 0) return null;
        if (left > 0) { long s = (left + 999) / 1000; return String.format("Exam in %d:%02d", s / 60, s % 60); }
        int missing = MIN_HEARD - Quiz.heard().size();
        if (missing > 0) return "Exam after " + missing + " more new phrase" + (missing == 1 ? "" : "s");
        String bad = Watcher.badMoment(net.minecraft.client.Minecraft.getInstance());
        return "Exam " + (bad != null ? bad : "now");
    }
    static boolean tick() {
        if (Config.get.examEvery <= 0 || left > 0 || System.currentTimeMillis() < retry) return false;
        if (start()) return true;
        retry = System.currentTimeMillis() + 3000;
        return false;
    }
    /** False if there is not enough to ask about yet. */
    static boolean start() {
        if (Quiz.heard().size() < MIN_HEARD) return false;
        begin();
        Quiz.Question q = next();
        if (q == null) return false;
        rows = new ArrayList<>();
        length = Math.min(Config.get.examLength, Quiz.heard().size());
        Quiz.open(q);
        return true;
    }
    static void begin() { used.clear(); written = 0; }
    static Quiz.Question next() {
        Quiz.Question q = Quiz.pick(true);
        if (q == null) return null;
        used.add(q.phrase().id());
        if (q.kind() == Quiz.Kind.TYPE || q.kind() == Quiz.Kind.WRITE) written++;
        return q;
    }
    static void cancel() { if (running()) schedule(); }
    static void record(Quiz.Question q, boolean right) { rows.add(new Row(q.phrase(), right)); }
    static void skipped() { if (running()) length--; }

    /** Opens the next question or the result. False when no exam is going on. */
    static boolean advance() {
        if (!running()) return false;
        Quiz.Question q = rows.size() < length ? next() : null;
        if (q != null) { Quiz.open(q); return true; }
        List<Row> result = rows;
        schedule();
        if (result.isEmpty()) return false;
        long good = result.stream().filter(Row::right).count();
        boolean passed = good * 100 >= result.size() * 60L;
        if (passed) { Config.progress.examsPassed++; Consequence.right(); } else { Config.progress.examsFailed++; Consequence.wrong(); }
        Teacher.mood(passed ? Teacher.Mood.HAPPY : Teacher.Mood.ANGRY, 60_000);
        Config.save();
        Minecraft.getInstance().setScreen(new Result(result, good, passed));
        return true;
    }

    static final class Result extends Screen {
        private final List<Row> result;
        private final long good;
        final boolean passed;
        Result(List<Row> result, long good, boolean passed) { super(Component.literal("Exam result")); this.result = result; this.good = good; this.passed = passed; }
        @Override protected void init() {
            addRenderableWidget(new Ui.Btn(width / 2 - 60, height - 27, 120, "Done", true, this::onClose));
        }
        @Override public void removed() { Teacher.mood(Teacher.Mood.IDLE, 0); }
        @Override public boolean isPauseScreen() { return Config.get.pauseForQuiz; }
        @Override public void renderBackground(GuiGraphics g, int mx, int my, float dt) {
            g.fill(0, 0, width, height, 0x70080C14);
            int w = Math.min(width - 8, 450);
            Ui.panel(g, width / 2 - w / 2, 3, w, height - 6);
        }
        @Override public void render(GuiGraphics g, int mx, int my, float dt) {
            super.render(g, mx, my, dt);
            Hud.teacher(g, width / 2 - 150, 6, 2);
            Hud.centered(g, Component.literal(passed ? "Exam passed!" : "Exam failed"), width / 2 + 20, 16, 220, 2, passed ? 0xFF80FF90 : 0xFFFF7060);
            g.drawCenteredString(font, good + " of " + result.size() + " right", width / 2 + 20, 40, 0xFFFFFFFF);
            int columns = result.size() > 8 && width >= 340 ? 2 : 1, lines = (result.size() + columns - 1) / columns;
            int step = Math.min(26, (height - 104) / lines), w = Math.min(210, (width - 36) / columns);
            for (int i = 0; i < result.size(); i++) {
                Row r = result.get(i);
                int x = width / 2 - columns * w / 2 + i / lines * w, y = 74 + i % lines * step;
                g.drawString(font, r.right ? "✔" : "✘", x, y, r.right ? 0xFF80FF90 : 0xFFFF7060);
                g.drawString(font, font.plainSubstrByWidth(r.phrase.en(), w - 18), x + 12, y, 0xFFFFFFFF);
                if (step >= 22) ArabicText.centered(g, r.phrase.ar(), x + w / 2, y + 10, w - 20, 1.4f);
            }
        }
    }
}
