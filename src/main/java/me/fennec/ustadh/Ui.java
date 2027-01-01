package me.fennec.ustadh;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/** The look shared by all of the mod's screens. */
final class Ui {
    static final int PANEL = 0xF0181E2B, EDGE = 0xFF3C4A66, LINE = 0xFF242D40, HOVER = 0xFF273249, FIELD = 0xFF2C3850, ACCENT = 0xFF3FA9C9, GREEN = 0xFF4FBF73, GOLD = 0xFFFFD98A, TEXT = 0xFFF2F5FA, SOFT = 0xFF9FADC4, RED = 0xFFC9505C;

    /** A box with its corners taken off. */
    static void box(GuiGraphics g, int x, int y, int w, int h, int colour) {
        g.fill(x + 2, y, x + w - 2, y + 1, colour);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, colour);
        g.fill(x, y + 2, x + w, y + h - 2, colour);
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, colour);
        g.fill(x + 2, y + h - 1, x + w - 2, y + h, colour);
    }
    static void panel(GuiGraphics g, int x, int y, int w, int h) {
        box(g, x - 1, y - 1, w + 2, h + 2, EDGE);
        box(g, x, y, w, h, PANEL);
    }

    /** A flat button in the mod's colours. */
    static final class Btn extends AbstractButton {
        private final Runnable run;
        private final boolean main;
        Btn(int x, int y, int w, String label, boolean main, Runnable run) { super(x, y, w, 20, Component.literal(label)); this.main = main; this.run = run; }
        @Override public void onPress() { run.run(); }
        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float dt) {
            box(g, getX(), getY(), width, height, isHoveredOrFocused() ? main ? ACCENT : EDGE : main ? 0xFF2F7F9A : FIELD);
            g.drawCenteredString(Minecraft.getInstance().font, getMessage(), getX() + width / 2, getY() + 6, 0xFFFFFFFF);
        }
    }
}
