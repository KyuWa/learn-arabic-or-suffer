package me.fennec.ustadh;

import com.ibm.icu.text.ArabicShaping;
import com.ibm.icu.text.ArabicShapingException;
import java.text.Normalizer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

/**
 * Draws Arabic letter by letter from the right. Minecraft can shape Arabic, but leaves a pixel between all
 * letters, also those that should touch; here connected letters really connect.
 */
final class ArabicText {
    private static final String NEVER_JOIN_LEFT = "اأإآٱدذرزوؤةىء";
    private static final int VERB = 0xFFFFB82E, REST = 0xFF62F0F5, SHADOW = 0xFF10141C;
    private record Shaped(FormattedCharSequence[] glyphs, boolean[] joined, int firstWord) {}
    private static final java.util.Set<String> NAMES = new java.util.HashSet<>();
    static { for (Phrase p : Phrasebook.ALL.values()) if (p.verb().equals("name")) NAMES.add(p.ar()); }
    private static final Map<String, Shaped> CACHE = new HashMap<>();

    private static Shaped shape(String text) {
        return CACHE.computeIfAbsent(text, t -> {
            String s;
            try { s = new ArabicShaping(ArabicShaping.LETTERS_SHAPE).shape(t); } catch (ArabicShapingException e) { s = t; }
            int n = s.length(), cut = s.indexOf(' ');
            var glyphs = new FormattedCharSequence[n];
            var joined = new boolean[n];
            String before = " ";
            for (int i = 0; i < n; i++) {
                glyphs[i] = FormattedCharSequence.codepoint(s.charAt(i), Style.EMPTY);
                String base = Normalizer.normalize(s.substring(i, i + 1), Normalizer.Form.NFKC);
                char last = before.charAt(before.length() - 1);
                joined[i] = last != ' ' && NEVER_JOIN_LEFT.indexOf(last) < 0 && !base.equals(" ") && !base.equals("ء");
                before = base;
            }
            return new Shaped(glyphs, joined, NAMES.contains(t) ? 0 : cut < 0 ? n : cut); // a name has no verb to colour
        });
    }

    private static int advance(Font font, Shaped s, int i) { return font.width(s.glyphs[i]) - (s.joined[i] ? 1 : 0); }

    static int width(String text) {
        Font font = Minecraft.getInstance().font;
        Shaped s = shape(text);
        int w = 0;
        for (int i = 0; i < s.glyphs.length; i++) w += advance(font, s, i);
        return w;
    }

    /** Arabic glyphs are drawn at half size, so only some scales give whole screen pixels. Picks the nearest one that fits. */
    static float scale(String text, int max, float wanted) {
        float unit = 2f / (float) Minecraft.getInstance().getWindow().getGuiScale();
        int steps = Math.max(1, Math.round(wanted / unit)), w = Math.max(1, width(text));
        while (steps > 1 && w * steps * unit > max) steps--;
        return Math.min(steps * unit, max / (float) w);
    }

    static void centered(GuiGraphics g, String text, int x, int y, int max, float wanted) {
        Font font = Minecraft.getInstance().font;
        Shaped s = shape(text);
        float scale = scale(text, max, wanted), pixel = (float) (1 / Minecraft.getInstance().getWindow().getGuiScale());
        int w = width(text);
        g.pose().pushPose();
        g.pose().translate(Math.round((x - w * scale / 2) / pixel) * pixel, y, 0);
        g.pose().scale(scale, scale, 1);
        for (int pass = 0; pass < 2; pass++) {
            g.pose().pushPose();
            if (pass == 0) g.pose().translate(0.5f, 0.5f, 0); else g.pose().translate(0, 0, 0.1f);
            int at = w;
            for (int i = 0; i < s.glyphs.length; i++) {
                at -= advance(font, s, i);
                g.drawString(font, s.glyphs[i], at, 0, pass == 0 ? SHADOW : !Config.get.colours ? 0xFFFFFFFF : i < s.firstWord ? VERB : REST, false);
            }
            g.pose().popPose();
        }
        g.pose().popPose();
    }
}
