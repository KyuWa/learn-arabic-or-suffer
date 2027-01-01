package me.fennec.ustadh;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** One sentence the teacher can say. Arabic is stored in logical order. */
public record Phrase(String id, String verb, String ar, String tr, String en, String icon) {
    public ItemStack stack() {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(icon)));
    }

    /** The pronunciation as shown: easy to type, or exact with all marks. */
    String latin() { return Config.get.easySpelling ? easy() : tr; }

    /** Only keys every keyboard has: "akul al-tuffaha" for "ākulu t-tuffāḥa". */
    String easy() {
        String[] words = tr.split(" ");
        for (int i = 0; i < words.length; i++) {
            String w = words[i].replaceAll("^a?(sh|th|dh|\\p{L}\\p{M}*)-", "al-");
            if (i < words.length - 1 && w.length() > 2) w = w.replaceAll("[aiu]$", ""); // endings nobody says in everyday speech
            words[i] = java.text.Normalizer.normalize(w, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").replaceAll("[ʿʾ]", "");
        }
        return String.join(" ", words);
    }

    /** What the sentence is about: "apple" in "eat.apple". */
    String noun() { return id.substring(id.indexOf('.') + 1); }

    /** Roughly how long the recording is; used to avoid talking over the last sentence. */
    public long millis(boolean slow) {
        int[] real = Phrasebook.LENGTHS.get(id);
        if (real != null) return real[slow ? 1 : 0];
        return (long) ((700 + tr.length() * 62L) * (slow ? 1.55 : 1));
    }
}
