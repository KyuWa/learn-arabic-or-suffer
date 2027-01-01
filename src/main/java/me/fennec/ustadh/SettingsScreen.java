package me.fennec.ustadh;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

/** Pages on the left, settings with a short explanation on the right. */
final class SettingsScreen extends Screen {
    enum Page {
        TEACHER("Teacher", Items.BOOK), TOPICS("Topics", Items.GRASS_BLOCK), QUESTIONS("Questions", Items.WRITABLE_BOOK), EXAMS("Exams", Items.CLOCK),
        RESULTS("Right / wrong", Items.GOLDEN_APPLE), EFFECTS("Effects", Items.BREWING_STAND), SCREEN("Screen", Items.PAINTING), VOICE("Voice answers", Items.GOAT_HORN);
        final String title;
        final net.minecraft.world.item.Item icon;
        Page(String title, net.minecraft.world.item.Item icon) { this.title = title; this.icon = icon; }
    }
    static Page page = Page.TEACHER;
    private static final int SIDE = 104, HEAD = 26, FOOT = 28, ROW = 26;
    private final Screen parent;
    private final List<Row> rows = new ArrayList<>();
    private boolean sure, tooEarly, dragging;
    private double scroll;

    SettingsScreen(Screen parent) { super(Component.literal("Learn Arabic or Suffer")); this.parent = parent; }

    private int w() { return Math.min(width - 12, 470); }
    private int h() { return Math.min(height - 12, 330); }
    private int x0() { return (width - w()) / 2; }
    private int y0() { return (height - h()) / 2; }
    private int listTop() { return y0() + HEAD; }
    private int listHeight() { return h() - HEAD - FOOT; }
    private int content() { return rows.stream().mapToInt(AbstractWidget::getHeight).sum(); }
    private int furthest() { return Math.max(0, content() - listHeight()); }

    private enum Type { HEADER, NOTE, OPTION, ACTION }

    /** One line of the list. Arrow keys, Enter and the mouse all work. */
    private final class Row extends AbstractWidget {
        final Type type;
        final String name, help;
        final Supplier<String> value;
        final Runnable next;
        IntSupplier colour = () -> Ui.SOFT;
        boolean danger;

        Row(Type type, String name, String help, Supplier<String> value, Runnable next) {
            super(0, 0, w() - SIDE - 14, type == Type.OPTION || type == Type.ACTION ? ROW : type == Type.HEADER ? 18 : 13, Component.literal(name));
            this.type = type; this.name = name; this.help = help; this.value = value; this.next = next;
            active = type == Type.OPTION || type == Type.ACTION;
        }
        boolean isSwitch() { String v = value.get(); return type == Type.OPTION && (v.equals("ON") || v.equals("OFF")) && !threeWay(); }
        private boolean threeWay() { return name.equals("Words on items") || name.equals("Angry teacher") || name.equals("Score"); }
        /** There is only a way forward, so back is all the way round but one. */
        void back() {
            String from = value.get();
            int n = 0;
            do { next.run(); n++; } while (!value.get().equals(from) && n < 40);
            for (int i = 1; i < n; i++) next.run();
        }
        private int controlX() { return getX() + width - 104; }
        @Override public void onClick(double mx, double my) {
            if (type == Type.OPTION && !isSwitch() && mx >= controlX() && mx < controlX() + 18) back(); else next.run();
        }
        @Override public boolean mouseClicked(double mx, double my, int button) {
            return my >= listTop() && my < listTop() + listHeight() && super.mouseClicked(mx, my, button);
        }
        @Override public boolean keyPressed(int key, int scan, int mods) {
            if (key == GLFW.GLFW_KEY_LEFT && type == Type.OPTION) { back(); return true; }
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_SPACE || key == GLFW.GLFW_KEY_RIGHT) { next.run(); return true; }
            return false;
        }
        @Override public void setFocused(boolean on) {
            super.setFocused(on);
            if (!on || !minecraft.getLastInputType().isKeyboard()) return;
            if (getY() < listTop()) scroll -= listTop() - getY(); else if (getY() + height > listTop() + listHeight()) scroll += getY() + height - listTop() - listHeight();
        }
        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }

        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float dt) {
            int x = getX(), y = getY();
            if (type == Type.HEADER) { g.drawString(font, name, x + 2, y + 7, Ui.GOLD); return; }
            if (type == Type.NOTE) { Hud.left(g, value.get(), x + 6, y + 3, width - 12, 1, colour.getAsInt()); return; }
            boolean over = isHovered() && my >= listTop() && my < listTop() + listHeight();
            Ui.box(g, x, y + 1, width, height - 2, isFocused() && minecraft.getLastInputType().isKeyboard() ? Ui.ACCENT : over ? Ui.HOVER : Ui.LINE);
            int room = width - 118;
            Hud.left(g, name, x + 7, y + 5, room, 1, Ui.TEXT);
            if (!help.isEmpty()) {
                String line = font.width(help) * 0.75f <= room ? help : font.plainSubstrByWidth(help, (int) (room / 0.75f) - 8) + "...";
                Hud.left(g, line, x + 7, y + 15, room, 0.75f, Ui.SOFT);
            }
            int cx = controlX(), cy = y + 5, cw = 98, ch = 16;
            String v = value.get();
            if (isSwitch()) {
                boolean on = v.equals("ON");
                int sx = cx + cw - 30;
                g.drawString(font, on ? "On" : "Off", sx - 6 - font.width(on ? "On" : "Off"), cy + 4, on ? Ui.GREEN : Ui.SOFT);
                Ui.box(g, sx, cy + 1, 30, 14, on ? Ui.GREEN : 0xFF4A556B);
                Ui.box(g, on ? sx + 17 : sx + 2, cy + 3, 11, 10, 0xFFFFFFFF);
            } else if (type == Type.ACTION) {
                Ui.box(g, cx, cy, cw, ch, danger ? Ui.RED : over ? Ui.ACCENT : 0xFF2F7F9A);
                Hud.centered(g, Component.literal(v), cx + cw / 2, cy + 4, cw - 6, 1, 0xFFFFFFFF);
            } else {
                Ui.box(g, cx, cy, cw, ch, Ui.FIELD);
                boolean l = over && mx >= cx && mx < cx + 18, rr = over && mx >= cx + cw - 18;
                g.drawCenteredString(font, "<", cx + 9, cy + 4, l ? 0xFFFFFFFF : Ui.ACCENT);
                g.drawCenteredString(font, ">", cx + cw - 9, cy + 4, rr ? 0xFFFFFFFF : Ui.ACCENT);
                String nice = v.equals("OFF") ? "Off" : v.equals("ON") ? "On" : v.substring(0, 1).toUpperCase(Locale.ROOT) + v.substring(1);
                Hud.centered(g, Component.literal(nice), cx + cw / 2, cy + 4, cw - 36, 1, Ui.TEXT);
            }
        }
    }
    private Row add(Row r) { rows.add(r); addWidget(r); return r; }
    private void header(String name) { add(new Row(Type.HEADER, name, "", () -> "", () -> { })); }
    private void note(Supplier<String> text, IntSupplier colour) { add(new Row(Type.NOTE, "", "", text, () -> { })).colour = colour; }
    private void option(String name, String help, Supplier<String> value, Runnable next) { add(new Row(Type.OPTION, name, help, value, next)); }
    private Row action(String name, String help, Supplier<String> label, Runnable run) { return add(new Row(Type.ACTION, name, help, label, run)); }

    private static String on(boolean b) { return b ? "ON" : "OFF"; }
    private static String low(Enum<?> e) { return e.name().toLowerCase(Locale.ROOT); }
    private static int cycle(int now, int... values) {
        for (int v : values) if (v > now) return v;
        return values[0];
    }
    private static <T extends Enum<T>> T next(T now) {
        T[] all = now.getDeclaringClass().getEnumConstants();
        return all[(now.ordinal() + 1) % all.length];
    }
    private static <T> void flip(Set<T> set, T item) { if (!set.remove(item)) set.add(item); }

    /** A page in the list on the left, or a button at the bottom. */
    private final class Tab extends AbstractWidget {
        final Runnable go;
        final ItemStack icon;
        final Page to;
        Tab(int x, int y, int w, int h, String name, ItemStack icon, Page to, Runnable go) { super(x, y, w, h, Component.literal(name)); this.icon = icon; this.to = to; this.go = go; }
        @Override public void onClick(double mx, double my) { go.run(); }
        @Override public boolean keyPressed(int key, int scan, int mods) { if (key != GLFW.GLFW_KEY_ENTER && key != GLFW.GLFW_KEY_SPACE) return false; go.run(); return true; }
        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float dt) {
            boolean here = to != null && to == page;
            int colour = here ? 0xFF2F7F9A : isHoveredOrFocused() ? Ui.HOVER : to == null ? Ui.FIELD : 0;
            if (to == null && go == done) colour = isHoveredOrFocused() ? Ui.ACCENT : 0xFF2F7F9A;
            if (colour != 0) Ui.box(g, getX(), getY(), width, height, colour);
            int ty = getY() + (height - 8) / 2;
            if (icon == null) { g.drawCenteredString(font, getMessage(), getX() + width / 2, ty, 0xFFFFFFFF); return; }
            ItemWords.picture(g, icon, getX() + 3, getY() + (height - 16) / 2);
            Hud.left(g, getMessage().getString(), getX() + 22, ty, width - 24, 1, here ? 0xFFFFFFFF : Ui.TEXT);
        }
    }
    private final Runnable done = this::onClose;

    @Override protected void init() {
        rows.clear();
        Config c = Config.get;
        int n = Page.values().length, step = Math.min(26, (h() - HEAD - 6) / n);
        for (Page p : Page.values()) addRenderableWidget(new Tab(x0() + 5, listTop() + p.ordinal() * step, SIDE - 10, step - 2, p.title, new ItemStack(p.icon), p, () -> { page = p; sure = tooEarly = false; scroll = 0; rebuildWidgets(); }));
        switch (page) {
            case TEACHER -> {
                option("Teacher", "Turns everything on or off.", () -> on(c.enabled), () -> c.enabled = !c.enabled);
                header("Voice");
                option("Sound", "Off: only text and questions.", () -> on(!c.muted), () -> { c.muted = !c.muted; if (c.muted) Teacher.hush(); });
                option("Volume", "Follows Minecraft's Voice volume too.", () -> c.volume + "%", () -> c.volume = cycle(c.volume, 0, 25, 50, 75, 100));
                option("Speech", "Slow speech is easier to follow.", () -> c.slow ? "slow" : "normal", () -> c.slow = !c.slow);
                header("Picture");
                option("Look", "Who you see on the screen.", () -> low(c.look), () -> c.look = next(c.look));
                option("Position", "Where the teacher sits.", () -> low(c.teacher), () -> c.teacher = next(c.teacher));
                option("Size", "How big the teacher is.", () -> c.teacherSize + "x", () -> c.teacherSize = cycle(c.teacherSize, 1, 2, 3, 4));
                header("When to speak");
                option("Say learned", "Keep saying phrases you have already learned.", () -> on(c.sayLearned), () -> c.sayLearned = !c.sayLearned);
                option("Same again", "How soon the same phrase may be said again.", () -> c.sameAgain + " s", () -> c.sameAgain = cycle(c.sameAgain, 3, 10, 20, 30, 60, 300));
                option("Movement again", "The same for walking, running, jumping and so on.", () -> c.movementAgain + " s", () -> c.movementAgain = cycle(c.movementAgain, 15, 30, 90, 300));
                header("Words and progress");
                option("Words on items", "The word takes the place of the picture.", () -> switch (c.itemWords) { case LEARNED -> "learned"; case KNOWN -> "1 right"; case OFF -> "OFF"; }, () -> c.itemWords = next(c.itemWords));
                option("Item names", "Arabic names in item tooltips.", () -> on(c.tooltips), () -> c.tooltips = !c.tooltips);
                option("Progress", "One for all worlds, or one per world.", () -> c.perWorld ? "each world" : "shared", () -> { c.perWorld = !c.perWorld; if (minecraft.player != null) Config.choose(); });
                action("Forget everything", "Deletes your progress for good.", () -> sure ? "Really?" : "Delete", () -> { if (sure) Config.forgetAll(); sure = !sure; }).danger = true;
            }
            case TOPICS -> {
                for (Config.Topic t : Config.Topic.values()) option(low(t).substring(0, 1).toUpperCase(Locale.ROOT) + low(t).substring(1), "Whether the teacher talks about this.", () -> on(c.says(t)), () -> flip(c.quietTopics, t));
            }
            case QUESTIONS -> {
                option("Ask me questions", "Questions about phrases you have heard.", () -> on(c.quiz), () -> c.quiz = !c.quiz);
                option("Ask every", "Time between questions.", () -> c.quizEvery + " s", () -> { c.quizEvery = cycle(c.quizEvery, 15, 30, 60, 120, 300, 600); Quiz.postpone(); });
                option("Answer time", "Typing and writing get more.", () -> c.answerTime == 0 ? "no limit" : c.answerTime + " s", () -> c.answerTime = cycle(c.answerTime, 0, 8, 12, 20, 30));
                option("Pause game", "Pauses singleplayer while a question is open.", () -> on(c.pauseForQuiz), () -> c.pauseForQuiz = !c.pauseForQuiz);
                header("Kinds of questions");
                option("Choosing", "Pick one of four answers.", () -> on(c.askChoice), () -> c.askChoice = !c.askChoice);
                option("Listening", "Only hear the phrase, then pick.", () -> on(c.askListening), () -> c.askListening = !c.askListening);
                option("Typing", "Type the phrase in Latin or Arabic letters.", () -> on(c.askTyping), () -> c.askTyping = !c.askTyping);
                option("Speaking", "Say it out loud. Needs the voice helper.", () -> on(c.askSpeaking), () -> c.askSpeaking = !c.askSpeaking);
                option("Writing letters", "Draw Arabic letters with the mouse.", () -> on(c.askWriting), () -> c.askWriting = !c.askWriting);
                option("Writing words", "Trace or draw a whole word with the mouse.", () -> on(c.askWords), () -> c.askWords = !c.askWords);
                header("Learning");
                option("Typing must match", "Lower forgives more mistakes.", () -> c.typingStrict + "%", () -> c.typingStrict = cycle(c.typingStrict, 50, 65, 75, 85, 95));
                option("Learned after", "Right answers in a row until a phrase counts as learned.", () -> c.learnAfter + " right", () -> c.learnAfter = cycle(c.learnAfter, 1, 2, 3, 5));
                option("Learned comes back", "When learned phrases are asked again.", () -> switch (c.forget) { case NEVER -> "never"; case DEATH -> "after death"; case HOUR -> "after 1 hour"; }, () -> c.forget = next(c.forget));
                option("Ask again", "How soon the same phrase may be asked again.", () -> c.askAgain + " s", () -> c.askAgain = cycle(c.askAgain, 15, 30, 45, 60, 75, 90, 105, 120));
                option("Pictures", "Item pictures next to the answers.", () -> on(c.pictures), () -> c.pictures = !c.pictures);
            }
            case EXAMS -> {
                option("Exam every", "Several questions in a row with a mark.", () -> c.examEvery == 0 ? "never" : c.examEvery + " min", () -> { c.examEvery = cycle(c.examEvery, 0, 10, 20, 40, 60); Exam.schedule(); });
                option("Exam length", "Questions in one exam.", () -> c.examLength + "", () -> c.examLength = cycle(c.examLength, 5, 10, 15, 20, 30));
                header("Kinds of questions");
                option("Choosing", "Pick one of four answers, read or heard.", () -> on(c.examChoice), () -> c.examChoice = !c.examChoice);
                option("Typing and writing", "At most this many in one exam.", () -> c.examWritten >= 30 ? "no limit" : c.examWritten + "", () -> c.examWritten = cycle(c.examWritten, 1, 2, 3, 5, 8, 30));
                option("Typing", "Only phrases you have answered right before.", () -> on(c.examTyping), () -> c.examTyping = !c.examTyping);
                option("Speaking", "Say the phrase. Needs the voice helper.", () -> on(c.examSpeaking), () -> c.examSpeaking = !c.examSpeaking);
                option("Writing letters", "Letters you have already written once.", () -> on(c.examWriting), () -> c.examWriting = !c.examWriting);
                option("Writing words", "Words you have already drawn once.", () -> on(c.examWords), () -> c.examWords = !c.examWords);
                header("More");
                option("Penalties in exams", "OFF: only the final mark counts.", () -> on(c.examPenalty), () -> c.examPenalty = !c.examPenalty);
                action("Start an exam now", "Needs at least 8 phrases you have heard.", () -> tooEarly ? "Play more" : "Start", () -> { Config.save(); tooEarly = minecraft.player == null || !Exam.start(); });
            }
            case RESULTS -> {
                if (minecraft.getConnection() != null) {
                    var link = Consequence.link();
                    note(() -> switch (link) { case OWN_WORLD -> "Your own world: rewards and penalties work."; case HOST_HAS_MOD -> "The host has this mod too: rewards and penalties work."; case TALK_ONLY -> "The host doesn't have this mod: lessons only, nothing happens to you."; }, () -> link == Consequence.Link.TALK_ONLY ? 0xFFFFB070 : 0xFF80FF90);
                }
                header("Right answers");
                option("Rewards", "2 good effects, or 5 animals if the penalty is monsters.", () -> on(c.reward), () -> c.reward = !c.reward);
                header("Wrong answers");
                option("Penalty", "What happens. A lost heart comes back when you die.", () -> switch (c.penalty) { case NONE -> "none"; case DEBUFF -> "bad effect"; case DAMAGE -> "damage"; case MONSTERS -> "5 monsters"; case HEARTS -> "lose a heart"; case DEATH -> "death"; }, () -> c.penalty = next(c.penalty));
                option("Angry teacher", "Drops your items. Delete: they are gone for good!", () -> low(c.angry), () -> c.angry = next(c.angry));
                option("Angry after", "Wrong answers in a row.", () -> c.angryAfter + " wrong", () -> c.angryAfter = cycle(c.angryAfter, 3, 5, 7, 10));
                action("Give my hearts back", "Undoes the penalty \"lose a heart\".", () -> "Heal", Consequence::healHearts);
                header("Multiplayer");
                option("Friends in my world", "Friends get rewards and penalties too.", () -> on(c.guests), () -> Referee.guestsAllowed = c.guests = !c.guests);
            }
            case EFFECTS -> {
                List<Referee.Effect> all = new ArrayList<>(Referee.GOOD);
                all.addAll(Referee.BAD);
                for (var e : all) { if (e == Referee.GOOD.get(0)) header("Good: for right answers"); if (e == Referee.BAD.get(0)) header("Bad: for wrong answers"); option(e.type().value().getDisplayName().getString(), Referee.GOOD.contains(e) ? "Can come as a reward." : "Can come as a penalty.", () -> on(!c.effectsOff.contains(e.key())), () -> flip(c.effectsOff, e.key())); }
            }
            case SCREEN -> {
                header("Subtitles");
                option("Text size", "Size of the Arabic.", () -> low(c.textSize), () -> c.textSize = next(c.textSize));
                option("Text place", "Where phrases appear.", () -> low(c.place), () -> c.place = next(c.place));
                option("Pronunciation", "Latin letters. Hold: only while you hold a key.", () -> low(c.latin), () -> c.latin = next(c.latin));
                option("Spelling", "Easy: akul al-tuffaha. Exact: ākulu t-tuffāḥa.", () -> c.easySpelling ? "easy" : "exact", () -> c.easySpelling = !c.easySpelling);
                option("English", "Shows the translation.", () -> on(c.showEnglish), () -> c.showEnglish = !c.showEnglish);
                option("Colours", "Verb and object in different colours.", () -> on(c.colours), () -> c.colours = !c.colours);
                option("Subtitle background", "A dark box behind the text.", () -> on(c.backdrop), () -> c.backdrop = !c.backdrop);
                option("Show for", "How long a phrase stays.", () -> c.showSeconds + " s", () -> c.showSeconds = cycle(c.showSeconds, 2, 3, 5, 8));
                header("Corner");
                option("Score", "Learned phrases and deaths.", () -> low(c.score), () -> c.score = next(c.score));
                option("Score size", "Also for the countdowns.", () -> c.scoreSize + "%", () -> c.scoreSize = cycle(c.scoreSize, 50, 75, 100, 125, 150, 200));
                option("Countdowns", "When the next question and the next exam come.", () -> on(c.timer), () -> c.timer = !c.timer);
            }
            case VOICE -> {
                header("Voice helper");
                action("Voice helper", "A free program for Windows.", () -> Voice.ready() ? "ready" : "Get it", () -> { if (!Voice.ready()) net.minecraft.client.gui.screens.ConfirmLinkScreen.confirmLinkNow(this, Voice.SITE); });
                note(() -> Voice.ready() ? "The voice helper is ready." : "Now: " + Voice.status() + ". Start the voice helper and keep its window open.", () -> Voice.ready() ? 0xFF80FF90 : 0xFFFFB070);
                note(() -> "Your voice stays on this computer and is not stored.", () -> Ui.SOFT);
                header("Speaking");
                List<String> mics = new ArrayList<>(List.of(""));
                mics.addAll(Voice.microphones());
                option("Speaking", "Questions you answer out loud.", () -> on(c.askSpeaking), () -> c.askSpeaking = !c.askSpeaking);
                option("Pronunciation needed", "100%: every sound right. Lower is easier.", () -> c.speechPass + "%", () -> c.speechPass = cycle(c.speechPass, 50, 60, 70, 80, 90, 100));
                option("Microphone", "Which microphone to use.", () -> c.microphone.isEmpty() ? "default" : font.plainSubstrByWidth(c.microphone, 78), () -> c.microphone = mics.get((mics.indexOf(c.microphone) + 1) % mics.size()));
            }
        }
        int by = y0() + h() - 23;
        addRenderableWidget(new Tab(x0() + w() - 94, by, 86, 18, "Done", null, null, done));
        addRenderableWidget(new Tab(x0() + SIDE + 4, by, 70, 18, "Guide", null, null, () -> minecraft.setScreen(new GuideScreen(this))));
        addRenderableWidget(new Tab(x0() + SIDE + 78, by, 86, 18, "Your phrases", null, null, () -> minecraft.setScreen(new WordsScreen(this))));
        place();
    }
    private void place() {
        scroll = Math.clamp(scroll, 0, furthest());
        int y = listTop() - (int) scroll;
        for (Row r : rows) { r.setPosition(x0() + SIDE + 4, y); y += r.getHeight(); }
    }
    @Override public boolean mouseScrolled(double mx, double my, double dx, double dy) { scroll -= dy * ROW; place(); return true; }
    private boolean onBar(double mx, double my) { return furthest() > 0 && mx >= x0() + w() - 9 && mx < x0() + w() && my >= listTop() && my < listTop() + listHeight(); }
    private void drag(double my) { scroll = (my - listTop()) / listHeight() * content() - listHeight() / 2.0; place(); }
    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (onBar(mx, my)) { dragging = true; drag(my); return true; }
        return super.mouseClicked(mx, my, button);
    }
    @Override public boolean mouseDragged(double mx, double my, int button, double dx, double dy) { if (!dragging) return super.mouseDragged(mx, my, button, dx, dy); drag(my); return true; }
    @Override public boolean mouseReleased(double mx, double my, int button) { dragging = false; return super.mouseReleased(mx, my, button); }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float dt) {
        if (minecraft.level == null) super.renderBackground(g, mx, my, dt); else g.fill(0, 0, width, height, 0x70080C14);
        Ui.panel(g, x0(), y0(), w(), h());
        g.fill(x0() + SIDE - 1, y0() + HEAD - 2, x0() + SIDE, y0() + h() - 6, Ui.LINE);
    }
    @Override public void render(GuiGraphics g, int mx, int my, float dt) {
        super.render(g, mx, my, dt);
        place();
        g.drawString(font, title, x0() + 10, y0() + 9, Ui.GOLD);
        g.drawString(font, page.title, x0() + w() - 12 - font.width(page.title), y0() + 9, Ui.SOFT);
        int top = listTop(), bottom = top + listHeight();
        g.enableScissor(x0() + SIDE, top, x0() + w(), bottom);
        Row under = null;
        for (Row r : rows) if (r.getY() + r.getHeight() > top && r.getY() < bottom) {
            r.render(g, mx, my, dt);
            if (r.isHovered() && my >= top && my < bottom && mx < r.controlX()) under = r;
        }
        g.disableScissor();
        if (furthest() > 0) {
            int bar = Math.max(20, listHeight() * listHeight() / content()), at = top + (int) (scroll / furthest() * (listHeight() - bar));
            g.fill(x0() + w() - 6, top, x0() + w() - 3, bottom, Ui.LINE);
            g.fill(x0() + w() - 6, at, x0() + w() - 3, at + bar, dragging || onBar(mx, my) ? Ui.ACCENT : 0xFF5A6A88);
        }
        // only when the line under the name had to be cut
        if (under != null && font.width(under.help) * 0.75f > under.getWidth() - 118) g.renderTooltip(font, font.split(Component.literal(under.help), 220), mx, my);
    }
    @Override public void onClose() { Config.save(); minecraft.setScreen(parent); }
}
