package me.fennec.ustadh;

import java.util.Comparator;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Every phrase heard so far; click one to hear it again. */
final class WordsScreen extends Screen {
    private final Screen parent;
    private Words list;
    private EditBox search;

    WordsScreen(Screen parent) { super(Component.literal("Phrases you have heard")); this.parent = parent; }

    @Override protected void init() {
        String before = search == null ? "" : search.getValue();
        search = new EditBox(font, width / 2 - 90, 24, 180, 16, Component.literal("Search"));
        search.setHint(Component.literal("Search...").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        search.setValue(before);
        list = addRenderableWidget(new Words());
        search.setResponder(t -> { list.fill(); list.setScrollAmount(0); });
        addRenderableWidget(search);
        addRenderableWidget(new Ui.Btn(width / 2 - 60, height - 27, 120, "Done", true, this::onClose));
    }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float dt) {
        if (minecraft.level == null) super.renderBackground(g, mx, my, dt); else g.fill(0, 0, width, height, 0x70080C14);
        int w = Math.min(width - 8, 420);
        Ui.panel(g, width / 2 - w / 2, 3, w, height - 6);
    }
    @Override public void render(GuiGraphics g, int mx, int my, float dt) {
        super.render(g, mx, my, dt);
        g.drawCenteredString(font, Quiz.heard().size() + " phrases heard, " + Config.learnedCount() + " learned. Click one to listen.", width / 2, 9, Ui.GOLD);
        if (list.children().isEmpty()) g.drawCenteredString(font, search.getValue().isBlank() ? "Nothing yet. Go and play!" : "No phrase like that", width / 2, height / 2, 0xFFFFFFFF);
    }
    @Override public void onClose() { minecraft.setScreen(parent); }

    private final class Words extends ObjectSelectionList<Words.Row> {
        Words() {
            super(WordsScreen.this.minecraft, WordsScreen.this.width, WordsScreen.this.height - 78, 46, 26);
            fill();
        }
        void fill() {
            clearEntries();
            String want = search.getValue().strip().toLowerCase(java.util.Locale.ROOT);
            Config.progress.words.entrySet().stream().filter(e -> e.getValue().heard > 0 && Phrasebook.ALL.containsKey(e.getKey()))
                    .map(e -> Phrasebook.ALL.get(e.getKey())).filter(p -> p.en().toLowerCase(java.util.Locale.ROOT).contains(want) || p.easy().toLowerCase(java.util.Locale.ROOT).contains(want) || p.ar().contains(want)).sorted(Comparator.comparing((Phrase p) -> Config.learned(p.id())).thenComparing(Phrase::en))
                    .forEach(p -> addEntry(new Row(p)));
        }
        @Override protected void renderListBackground(GuiGraphics g) { }
        @Override protected void renderListSeparators(GuiGraphics g) { }
        @Override public int getRowWidth() { return Math.min(360, width - 30); }
        @Override protected int getScrollbarPosition() { return getRowRight() + 4; }

        final class Row extends ObjectSelectionList.Entry<Row> {
            final Phrase p;
            Row(Phrase p) { this.p = p; }
            @Override public Component getNarration() { return Component.literal(p.en()); }
            @Override public boolean mouseClicked(double mx, double my, int button) { Teacher.play(p); return true; }
            @Override public void render(GuiGraphics g, int i, int top, int left, int w, int h, int mx, int my, boolean hover, float dt) {
                ItemWords.picture(g, p.stack(), left + 2, top + 3);
                g.drawString(font, p.en(), left + 24, top + 2, Config.learned(p.id()) ? 0xFF80FF90 : 0xFFFFFFFF);
                g.drawString(font, p.latin(), left + 24, top + 12, 0xFF9AA8BC);
                int max = Math.max(60, w - 36 - Math.max(font.width(p.en()), font.width(p.latin())));
                int aw = (int) (ArabicText.width(p.ar()) * ArabicText.scale(p.ar(), max, 1.5f));
                ArabicText.centered(g, p.ar(), left + w - 8 - aw / 2, top + 4, max, 1.5f);
            }
        }
    }
}
