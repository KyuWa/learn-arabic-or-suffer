package me.fennec.ustadh;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class Hud {
    private static final ResourceLocation TEACHER = ResourceLocation.fromNamespaceAndPath("ustadh", "textures/gui/teacher.png"),
            WOMAN = ResourceLocation.fromNamespaceAndPath("ustadh", "textures/gui/teacher_woman.png");

    /** Draws text centred on x, scaled down if it would be wider than max. */
    static void centered(GuiGraphics g, Component text, int x, int y, int max, float scale, int colour) {
        var font = Minecraft.getInstance().font;
        int w = Math.max(1, font.width(text));
        float s = Math.min(scale, max / (float) w);
        g.pose().pushPose();
        g.pose().translate(x - w * s / 2, y, 0);
        g.pose().scale(s, s, 1);
        g.drawString(font, text, 0, 0, colour);
        g.pose().popPose();
    }

    /** Draws text from x, scaled down if it would be wider than max. */
    static void left(GuiGraphics g, String text, int x, int y, int max, float scale, int colour) {
        var font = Minecraft.getInstance().font;
        float s = Math.min(scale, max / (float) Math.max(1, font.width(text)));
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(s, s, 1);
        g.drawString(font, text, 0, 0, colour);
        g.pose().popPose();
    }

    static void teacher(GuiGraphics g, int x, int y, int scale) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        var mood = Teacher.mood();
        int frame = mood == Teacher.Mood.TALK && System.currentTimeMillis() / 140 % 2 == 0 ? 0 : mood.ordinal();
        boolean fox = Config.get.look == Config.Look.FOX;
        int size = fox ? 32 : 256;
        g.blit(fox ? TEACHER : WOMAN, 0, 0, 32, 32, frame * (float) size, 0, size, size, size * 4, size);
        g.pose().popPose();
    }

    /** Whether to show the Latin letters for this phrase. In a question holding the key is not possible. */
    static boolean latin(Phrase p, boolean question) {
        return switch (Config.get.latin) {
            case ALWAYS -> true;
            case NEVER -> false;
            case NEW -> Config.word(p.id()).right == 0;
            case HOLD -> question ? Config.word(p.id()).right == 0 : Ustadh.latin.isDown();
        };
    }

    private record Part(ItemStack icon, String text, int colour) {
        Part(Item icon, String text, int colour) { this(new ItemStack(icon), text, colour); }
        int width(Font font) { return 13 + font.width(text); }
    }

    /** Score, countdowns and "sound off" in one corner, each with a small picture. */
    private static void corner(GuiGraphics g, Minecraft mc, Config c, int w) {
        final int gold = 0xFFFFE08A, white = 0xFFE6ECF5;
        List<List<Part>> lines = new ArrayList<>();
        if (c.score != Config.Score.OFF) lines.add(List.of(new Part(Items.ENCHANTED_BOOK, "Learned: " + Config.learnedCount(), gold), new Part(Items.SKELETON_SKULL, "Deaths: " + Config.progress.deaths, gold)));
        String question = c.timer ? Quiz.timer(mc) : null, exam = c.timer ? Exam.timer() : null;
        if (question != null) lines.add(List.of(new Part(Items.WRITABLE_BOOK, question, white)));
        if (exam != null) lines.add(List.of(new Part(Items.CLOCK, exam, white)));
        if (c.muted) lines.add(List.of(new Part(Items.NOTE_BLOCK, "Sound off (" + Ustadh.mute.getTranslatedKeyMessage().getString() + ")", white)));
        float s = c.scoreSize / 100f;
        boolean right = c.score == Config.Score.RIGHT;
        g.pose().pushPose();
        // on the right Minecraft shows potion effects in two rows
        g.pose().translate(right ? w - 4 : 4, right && !mc.player.getActiveEffects().isEmpty() ? 54 : 4, 0);
        g.pose().scale(s, s, 1);
        int y = 0;
        for (List<Part> line : lines) {
            int x = right ? 6 - line.stream().mapToInt(p -> p.width(mc.font) + 6).sum() : 0;
            for (Part p : line) {
                g.pose().pushPose();
                g.pose().translate(x, y, 0);
                g.pose().scale(0.625f, 0.625f, 0.625f);
                ItemWords.picture(g, p.icon, 0, 0);
                g.pose().popPose();
                g.drawString(mc.font, p.text, x + 13, y + 1, p.colour);
                x += p.width(mc.font) + 6;
            }
            y += 12;
        }
        g.pose().popPose();
    }

    static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        Config c = Config.get;
        if (!c.enabled || mc.player == null || mc.options.hideGui || mc.screen instanceof QuestionScreen || mc.screen instanceof Exam.Result || mc.getDebugOverlay().showDebugScreen()) return;
        int w = g.guiWidth(), h = g.guiHeight();
        if (c.teacher != Config.Corner.OFF) {
            int size = 32 * c.teacherSize;
            teacher(g, c.teacher == Config.Corner.RIGHT ? w - size - 4 : 4, h - size - 2, c.teacherSize);
        }
        corner(g, mc, c, w);
        Phrase p = Teacher.shown;
        if (p == null || System.currentTimeMillis() > Teacher.shownUntil) return;
        boolean latin = latin(p, false);
        int max = Math.max(120, w - 150);
        float scale = ArabicText.scale(p.ar(), max, switch (c.textSize) { case SMALL -> 1.4f; case MEDIUM -> 2; case LARGE -> 3.4f; case HUGE -> 5; });
        int arabic = (int) (10 * scale), total = arabic + (latin ? 11 : 0) + (c.showEnglish ? 11 : 0);
        int y = switch (c.place) { case BOTTOM -> h - 62 - total; case MIDDLE -> h / 2 + 16; case TOP -> 24; };
        int half = (int) (ArabicText.width(p.ar()) * scale);
        if (latin) half = Math.max(half, mc.font.width(p.latin()));
        if (c.showEnglish) half = Math.max(half, mc.font.width(p.en()));
        half = half / 2 + 8;
        if (c.backdrop) g.fill(w / 2 - half, y - 4, w / 2 + half, y + total + 2, 0x80101820);
        ArabicText.centered(g, p.ar(), w / 2, y, max, scale);
        y += arabic;
        if (latin) { g.drawCenteredString(mc.font, p.latin(), w / 2, y, 0xFFB8C4D8); y += 11; }
        if (c.showEnglish) g.drawCenteredString(mc.font, p.en(), w / 2, y, 0xFFFFFFFF);
    }
}
