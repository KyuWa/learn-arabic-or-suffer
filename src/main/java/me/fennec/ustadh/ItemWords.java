package me.fennec.ustadh;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

/** Shows the Arabic word in place of the item's picture once the word is known. */
public final class ItemWords {
    private static final Map<String, List<String>> PHRASES = new HashMap<>();
    private static boolean plain;

    /** Draws the real picture, for the mod's own screens. */
    static void picture(GuiGraphics g, ItemStack stack, int x, int y) {
        plain = true;
        try { g.renderItem(stack, x, y); } finally { plain = false; }
    }
    static boolean known(String word) {
        if (word == null || Config.get.itemWords == Config.ItemWords.OFF) return false;
        if (PHRASES.isEmpty()) for (Phrase p : Phrasebook.ALL.values()) PHRASES.computeIfAbsent(p.noun(), k -> new ArrayList<>()).add(p.id());
        for (String id : PHRASES.getOrDefault(word, List.of())) {
            Config.Word w = Config.progress.words.get(id);
            if (w != null && (Config.learned(id) || Config.get.itemWords == Config.ItemWords.KNOWN && w.right > 0)) return true;
        }
        return false;
    }
    public static boolean draw(GuiGraphics g, ItemStack stack, int x, int y) {
        if (plain || stack.isEmpty() || !Config.get.enabled) return false;
        String word = Phrasebook.word(stack.getItem());
        Phrase p = known(word) ? Phrasebook.find(word, "this") : null;
        if (p == null) return false;
        String[] parts = p.ar().substring(p.ar().indexOf(' ') + 1).split(" ", 2);
        g.pose().pushPose();
        g.pose().translate(0, 0, 150);
        g.fill(x, y, x + 16, y + 16, 0xFF2A3550);
        for (int i = 0; i < parts.length; i++) ArabicText.centered(g, parts[i], x + 8, y + (parts.length == 1 ? stack.getCount() > 1 ? 0 : 3 : i * 7), 15, parts.length == 1 ? 1.2f : 0.9f);
        g.pose().popPose();
        return true;
    }
}
