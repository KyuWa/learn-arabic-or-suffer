package me.fennec.ustadh;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** A few pages on how everything works. Opens by itself once. */
final class GuideScreen extends Screen {
    static final int PAGES = 6;
    private final Screen parent;
    int page;

    GuideScreen(Screen parent) { super(Component.literal("How it works")); this.parent = parent; }

    private static String k(KeyMapping key) { return key.getTranslatedKeyMessage().getString(); }
    private static String[] text(int page) {
        Config c = Config.get;
        return switch (page) {
            case 0 -> new String[] {"Your teacher", "Play as usual. Whatever you do, the teacher says it in Arabic: digging, eating, fighting, the weather. Read along at the bottom of the screen.",
                    "The verb is orange, the rest is blue. Arabic is read from right to left.", "The pronunciation in Latin letters stands below it. Choose easy or exact spelling in the settings, page Screen."};
            case 1 -> new String[] {"Keys", k(Ustadh.settings) + ": settings      " + k(Ustadh.words) + ": phrases you have heard", k(Ustadh.slow) + ": slow speech      " + k(Ustadh.mute) + ": sound on or off",
                    k(Ustadh.talk) + ": hold to answer by voice      " + k(Ustadh.latin) + ": hold to see the pronunciation", k(Ustadh.guide) + ": this guide. You can change all keys in Minecraft's controls."};
            case 2 -> new String[] {"Questions", "Every " + c.quizEvery + " seconds of play the teacher asks about something you have heard. The countdown is in the corner. It waits while you are in danger or away.",
                    "Pick an answer with 1 to 4 or the mouse, type it, say it, or draw it. When you type, write it the way it sounds: akul al-tuffaha.", "After " + c.learnAfter + " right answers a phrase is learned, and the item's word takes the place of its picture."};
            case 3 -> new String[] {"Right and wrong", "A right answer brings good effects. A wrong or late one brings a bad effect, or something worse if you choose it in the settings.",
                    "After " + c.angryAfter + " wrong answers in a row the teacher gets angry and " + switch (c.angry) { case DROP -> "throws everything you carry on the ground."; case DELETE -> "takes everything you carry for good!"; case OFF -> "does nothing: the angry teacher is off."; }, "In a friend's world this only happens if the host has this mod too."};
            case 4 -> new String[] {"Exams", c.examEvery <= 0 ? "Exams only come when you start one in the settings." : "Every " + c.examEvery + " minutes of play there is an exam with up to " + c.examLength + " questions.",
                    "You pass with 60% right. Wrong answers in an exam are " + (c.examPenalty ? "punished like all others." : "not punished; only the final mark counts."), "You can stop an exam at any time with the button at the top right."};
            default -> new String[] {"Answering by voice", "You need the free voice helper for Windows. Get it in the settings, page Voice answers. Start it before you play and keep its window open.",
                    "When a spoken question comes, hold " + k(Ustadh.talk) + ", say the sentence, and let go.", "Your voice never leaves this computer."};
        };
    }
    @Override protected void init() {
        int y = height - 30;
        if (page > 0) addRenderableWidget(new Ui.Btn(width / 2 - 104, y, 100, "Back", false, () -> { page--; rebuildWidgets(); }));
        addRenderableWidget(new Ui.Btn(width / 2 + 4, y, 100, page < PAGES - 1 ? "Next" : "Got it", true, () -> { if (page == PAGES - 1) onClose(); else { page++; rebuildWidgets(); } }));
    }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float dt) {
        g.fill(0, 0, width, height, 0x70080C14);
        int w = Math.min(width - 12, 424), top = Math.max(4, height / 2 - 96);
        Ui.panel(g, width / 2 - w / 2, top, w, height - 4 - top);
    }
    @Override public void render(GuiGraphics g, int mx, int my, float dt) {
        super.render(g, mx, my, dt);
        int w = Math.min(width - 24, 400), x = width / 2 - w / 2, y = Math.max(12, height / 2 - 84);
        String[] t = text(page);
        Hud.teacher(g, x, y, 2);
        Hud.centered(g, Component.literal(t[0]), x + 76 + (w - 76) / 2, y + 4, w - 80, 1.6f, 0xFFFFE08A);
        g.drawCenteredString(font, (page + 1) + " / " + PAGES, x + 76 + (w - 76) / 2, y + 22, 0xFF9AA8BC);
        y += 38;
        for (int i = 1; i < t.length; i++) {
            for (var line : font.split(Component.literal(t[i]), w - 80)) { g.drawString(font, line, x + 78, y, 0xFFFFFFFF); y += 11; }
            y += 5;
        }
    }
    @Override public void onClose() { Config.get.guideSeen = true; Config.save(); minecraft.setScreen(parent); }
}
