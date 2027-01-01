package me.fennec.ustadh;

import java.text.Normalizer;
import java.util.Locale;

/** Compares what was typed or said with the right phrase, forgiving spelling habits but not other words. */
final class Answers {
    static boolean isArabic(String s) { return s.codePoints().anyMatch(c -> c >= 0x0621 && c <= 0x064A); }

    static String arabic(String s) {
        return s.replaceAll("[\\u064B-\\u065F\\u0670\\u0640]", "").replaceAll("[أإآٱ]", "ا").replace('ى', 'ي').replace('ة', 'ه').replace('ؤ', 'و').replace('ئ', 'ي')
                .replaceAll("[^\\u0621-\\u064A ]", "").replace("ء", "").replaceAll(" +", " ").trim();
    }

    /** Latin letters without marks, doubled letters or the many ways to write long vowels; the article is always "al". */
    static String latin(String s) {
        s = s.toLowerCase(Locale.ROOT).replaceAll("[ʿʾ'’‘`]", "");
        s = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        s = s.replaceAll("(^| )(?:a|e)?(sh|th|dh|[tdrzsnl])[- ](?=\\2)", "$1al").replaceAll("(^| )[ae]?l[- ]", "$1al");
        s = s.replaceAll("[379]", "").replace("ee", "i").replace("oo", "u").replace("ou", "u").replace('e', 'i').replace('o', 'u').replaceAll("[^a-z ]", "");
        return s.replaceAll("(.)\\1+", "$1").replaceAll(" +", " ").trim();
    }

    /** 0 to 1. */
    static double likeness(String given, Phrase p) {
        if (isArabic(given)) return similar(arabic(given), arabic(p.ar()));
        String g = latin(given), t = latin(p.tr());
        // "ahfir al-turab", without the little vowel between the words, is just as right
        return Math.max(similar(g, t), similar(g, t.replaceAll("[aiu](?= )", "")));
    }

    static boolean right(String given, Phrase p, int percent) {
        if (given.isBlank()) return false;
        double own = likeness(given, p);
        if (own * 100 < percent) return false;
        // a typo is fine, another phrase is not
        return Phrasebook.ALL.values().stream().noneMatch(o -> !o.ar().equals(p.ar()) && likeness(given, o) > own + 1e-9);
    }

    /** The same for speech; the last word, which says what it is about, must also be at least half right. */
    static boolean spoken(String heard, Phrase p, int percent) {
        if (!right(heard, p, percent)) return false;
        boolean script = isArabic(heard);
        String all = (script ? arabic(heard) : latin(heard)).replace(" ", ""), words = script ? arabic(p.ar()) : latin(p.tr());
        String key = words.substring(words.lastIndexOf(' ') + 1);
        key = key.length() > 4 ? key.replaceFirst("^(ال|al)", "") : key;
        for (int from = 0; from < all.length(); from++)
            for (int n = Math.max(1, key.length() - 1); n <= key.length() + 1 && from + n <= all.length(); n++)
                if (similar(all.substring(from, from + n), key) >= 0.5) return true;
        return false;
    }

    static double similar(String a, String b) {
        a = a.replace(" ", "");
        b = b.replace(" ", "");
        if (a.isEmpty() || b.isEmpty()) return 0;
        int[] row = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) row[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int diagonal = row[0];
            row[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int up = row[j];
                row[j] = Math.min(Math.min(row[j], row[j - 1]) + 1, diagonal + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
                diagonal = up;
            }
        }
        return 1 - row[b.length()] / (double) Math.max(a.length(), b.length());
    }
}
