package me.fennec.ustadh;

import com.google.gson.Gson;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** The 28 letters as small pictures, and the check whether a drawing looks like one. */
final class Letters {
    record Letter(String id, String ch, String name, List<String> rows) {
        boolean ink(int x, int y) { return y >= 0 && y < rows.size() && x >= 0 && x < rows.get(y).length() && rows.get(y).charAt(x) == '#'; }
        int w() { return rows.get(0).length(); }
        int h() { return rows.size(); }
    }
    static List<Letter> all = List.of(), words = List.of();

    static void load() {
        try (var in = new InputStreamReader(Letters.class.getResourceAsStream("/assets/ustadh/letters.json"), StandardCharsets.UTF_8)) {
            all = List.of(new Gson().fromJson(in, Letter[].class));
            try (var more = new InputStreamReader(Letters.class.getResourceAsStream("/assets/ustadh/words.json"), StandardCharsets.UTF_8)) {
                words = List.of(new Gson().fromJson(more, Letter[].class));
            }
        } catch (Exception e) {
            throw new IllegalStateException("Learn Arabic or Suffer could not read its letters", e);
        }
    }
    static boolean isWord(Letter l) { return l.id().startsWith("this."); }
    static Letter of(Phrase p) { return (p.verb().equals("letter") ? all : words).stream().filter(l -> l.id().equals(p.id())).findFirst().orElse(null); }

    /** The letter as points, and how much of a 12 x 12 grid over it has ink. */
    private static final double WORD_LIMIT = 0.16;
    private static List<float[]> dots(Letter l, int fine) {
        List<float[]> d = new java.util.ArrayList<>();
        for (int y = 0; y < l.h(); y++) for (int x = 0; x < l.w(); x++) if (l.ink(x, y))
            for (int i = 0; i < fine; i++) for (int j = 0; j < fine; j++) d.add(new float[] {x + (i + .5f) / fine - .5f, y + (j + .5f) / fine - .5f});
        return d;
    }
    private static float[] box(List<float[]> points) {
        float x0 = 1e9f, y0 = 1e9f, x1 = -1e9f, y1 = -1e9f;
        for (float[] p : points) { x0 = Math.min(x0, p[0]); x1 = Math.max(x1, p[0]); y0 = Math.min(y0, p[1]); y1 = Math.max(y1, p[1]); }
        return new float[] {x0, y0, x1 - x0, y1 - y0, Math.max(1e-3f, Math.max(x1 - x0, y1 - y0))};
    }
    private static int filled(List<float[]> points) {
        float[] b = box(points);
        return (int) points.stream().map(p -> (int) ((p[0] - b[0]) / b[4] * 11.99f) * 12 + (int) ((p[1] - b[1]) / b[4] * 11.99f)).distinct().count();
    }

    /** How far the drawing and the letter are apart once both have the same size and centre; 0 is perfect. */
    static double distance(List<float[]> points, Letter l) {
        List<float[]> dots = dots(l, 1);
        float[] a = box(points), b = box(dots);
        float size = Math.max(1, b[4]), scale = size / a[4];
        double[] nearest = new double[dots.size()];
        java.util.Arrays.fill(nearest, 1e9);
        double stray = 0, missed = 0;
        for (float[] p : points) {
            float x = (p[0] - a[0] - a[2] / 2) * scale + b[0] + b[2] / 2, y = (p[1] - a[1] - a[3] / 2) * scale + b[1] + b[3] / 2;
            double best = 1e9;
            for (int i = 0; i < nearest.length; i++) {
                float dx = dots.get(i)[0] - x, dy = dots.get(i)[1] - y;
                double d = dx * dx + dy * dy;
                best = Math.min(best, d);
                nearest[i] = Math.min(nearest[i], d);
            }
            stray += best;
        }
        for (double d : nearest) missed += d;
        return (Math.sqrt(stray / points.size()) + Math.sqrt(missed / nearest.length)) / size;
    }

    /** Close enough, not scribbled over, and no other letter is clearly closer. The limits come from simulated shaky drawings. */
    static boolean right(List<float[]> points, Letter l) {
        if (points.size() < 3 || filled(points) > 1.6 * filled(dots(l, 6))) return false;
        double own = distance(points, l);
        return own < (isWord(l) ? WORD_LIMIT : 0.22) && (isWord(l) ? words : all).stream().noneMatch(o -> o != l && distance(points, o) < own - 0.01);
    }
}
