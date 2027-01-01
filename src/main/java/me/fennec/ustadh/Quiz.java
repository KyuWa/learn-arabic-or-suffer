package me.fennec.ustadh;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.Minecraft;

/** Picks when to ask, what to ask, and keeps score. */
final class Quiz {
    enum Kind { READ, LISTEN, TRANSLATE, TYPE, SPEAK, WRITE }
    record Question(Phrase phrase, Kind kind, List<Phrase> options) {}

    private static final Random RANDOM = new Random();
    private static final int MIN_HEARD = 4;
    private static final Map<String, Long> asked = new HashMap<>();
    private static long left = -1, retry, lastTick;
    static int wrongInARow;

    static void postpone() { left = Config.get.quizEvery * 1000L; }
    static void soon() { left = 0; }

    static boolean calm(Minecraft mc) {
        return mc.screen == null && mc.getOverlay() == null && !Teacher.busy() && Watcher.badMoment(mc) == null;
    }
    static void tick(Minecraft mc) {
        Config c = Config.get;
        long now = System.currentTimeMillis(), passed = Math.clamp(now - lastTick, 0, 250);
        lastTick = now;
        if (left < 0) postpone();
        if (!c.enabled) return;
        // only time spent playing counts, not time in menus
        if (mc.screen == null && mc.getOverlay() == null && !mc.isPaused()) { left = Math.max(0, left - passed); Exam.play(passed); }
        if (!calm(mc)) return;
        if (Exam.tick()) return;
        if (!c.quiz || left > 0 || now < retry) return;
        Question q = pick(false);
        if (q == null) retry = now + 3000; else open(q);
    }
    /** The line on the screen, or null. */
    static String timer(Minecraft mc) {
        Config c = Config.get;
        if (!c.quiz) return null;
        String s = "Next question ";
        if (left > 0) return s + "in " + (left + 999) / 1000 + " s";
        int missing = MIN_HEARD - heard().size();
        if (missing > 0) return s + "after " + missing + " more new phrase" + (missing == 1 ? "" : "s");
        String bad = Watcher.badMoment(mc);
        if (bad != null) return s + bad;
        return s + (now() < retry ? "when there is something new to ask" : "now");
    }
    private static long now() { return System.currentTimeMillis(); }
    static void open(Question q) {
        Minecraft.getInstance().setScreen(switch (q.kind()) {
            case READ, LISTEN, TRANSLATE -> new ChoiceScreen(q);
            case TYPE -> new TypeScreen(q);
            case SPEAK -> new SpeakScreen(q);
            case WRITE -> new WriteScreen(q);
        });
    }
    static void closed() {
        if (!Exam.advance()) Minecraft.getInstance().setScreen(null);
    }

    static List<Kind> kinds(boolean exam) {
        Config c = Config.get;
        List<Kind> k = new ArrayList<>();
        if (exam) {
            if (c.examChoice) { k.add(Kind.READ); k.add(Kind.TRANSLATE); if (c.volume > 0 && !c.muted) k.add(Kind.LISTEN); }
            if (c.examSpeaking && Voice.ready()) k.add(Kind.SPEAK);
            // typing and drawing are the hard ones: only a few per exam, unless there is nothing else
            if (k.isEmpty() || Exam.written() < c.examWritten) {
                if (c.examTyping) k.add(Kind.TYPE);
                if (c.examWriting || c.examWords) k.add(Kind.WRITE);
            }
            return k;
        }
        if (c.askChoice) { k.add(Kind.READ); k.add(Kind.TRANSLATE); }
        if (c.askListening && c.volume > 0 && !c.muted) k.add(Kind.LISTEN);
        if (c.askTyping) k.add(Kind.TYPE);
        if (c.askSpeaking && Voice.ready()) k.add(Kind.SPEAK);
        if (c.askWriting || c.askWords) k.add(Kind.WRITE);
        return k;
    }
    /** In an exam only what was drawn rightly before, else only what isn't learned. */
    private static boolean drawable(Phrase p, boolean exam, long now) {
        return exam ? !Exam.used(p) && (Config.word(p.id()).right > 0 || Config.learned(p.id())) : !Config.learned(p.id()) && now - asked.getOrDefault(p.id(), 0L) > Config.get.askAgain * 1000L;
    }
    static List<Phrase> heard() {
        List<Phrase> heard = new ArrayList<>();
        for (var e : Config.progress.words.entrySet()) {
            Phrase p = Phrasebook.ALL.get(e.getKey());
            if (p != null && e.getValue().heard > 0 && !p.verb().equals("letter")) heard.add(p);
        }
        return heard;
    }

    /** In an exam learned phrases come back too. */
    static Question pick(boolean exam) {
        long now = System.currentTimeMillis();
        List<Kind> kinds = kinds(exam);
        if (kinds.isEmpty()) return null;
        Kind kind = kinds.get(RANDOM.nextInt(kinds.size()));
        if (kind == Kind.WRITE) {
            List<Phrase> draw = new ArrayList<>();
            if (exam ? Config.get.examWriting : Config.get.askWriting) draw.addAll(Letters.all.stream().map(l -> Phrasebook.ALL.get(l.id())).filter(p -> drawable(p, exam, now)).limit(4).toList());
            if (exam ? Config.get.examWords : Config.get.askWords) {
                List<Phrase> words = heard().stream().map(p -> Phrasebook.ALL.get("this." + p.noun())).filter(p -> p != null && Letters.of(p) != null).distinct().filter(p -> drawable(p, exam, now)).collect(java.util.stream.Collectors.toCollection(ArrayList::new));
                Collections.shuffle(words, RANDOM);
                draw.addAll(words.subList(0, Math.min(4, words.size())));
            }
            if (!draw.isEmpty()) return new Question(draw.get(RANDOM.nextInt(draw.size())), kind, List.of());
            kinds.remove(kind);
            if (kinds.isEmpty()) return null;
            kind = kinds.get(RANDOM.nextInt(kinds.size()));
        }
        List<Phrase> heard = heard();
        if (heard.size() < MIN_HEARD) return null;
        List<Phrase> open = heard.stream().filter(p -> exam ? !Exam.used(p) : !Config.learned(p.id()) && now - asked.getOrDefault(p.id(), 0L) > Config.get.askAgain * 1000L).toList();
        if (open.isEmpty()) return null;
        if (exam) { // what was practised comes first, and typing only asks what was answered rightly before
            List<Phrase> practised = open.stream().filter(p -> { var w = Config.word(p.id()); return w.right + w.wrong > 0; }).toList();
            if (kind == Kind.TYPE) {
                List<Phrase> known = open.stream().filter(p -> Config.word(p.id()).right > 0).toList();
                if (!known.isEmpty()) practised = known;
                else {
                    kinds.removeIf(k -> k == Kind.TYPE || k == Kind.WRITE);
                    if (!kinds.isEmpty()) kind = kinds.get(RANDOM.nextInt(kinds.size()));
                }
            }
            if (!practised.isEmpty()) open = practised;
        }
        Phrase answer = open.get(RANDOM.nextInt(open.size()));
        return new Question(answer, kind, options(answer, heard));
    }

    /** Three wrong options: first ones sharing the verb or the noun, so the whole sentence has to be understood. */
    static List<Phrase> options(Phrase answer, List<Phrase> heard) {
        List<Phrase> result = new ArrayList<>(List.of(answer));
        String noun = answer.id().substring(answer.id().indexOf('.') + 1);
        List<Phrase> all = new ArrayList<>(Phrasebook.ALL.values().stream().filter(p -> !p.verb().equals("letter")).toList());
        Collections.shuffle(all, RANDOM);
        List<Phrase> known = new ArrayList<>(heard);
        Collections.shuffle(known, RANDOM);
        add(result, known.stream().filter(p -> p.verb().equals(answer.verb())).toList(), 2);
        if (!answer.verb().equals("event") && !answer.verb().equals("name")) add(result, all.stream().filter(p -> p.id().endsWith("." + noun) && !p.verb().equals("name")).toList(), 3);
        add(result, known, 3);
        add(result, all.stream().filter(p -> p.verb().equals(answer.verb())).toList(), 4);
        add(result, all, 4);
        Collections.shuffle(result, RANDOM);
        return result;
    }
    private static void add(List<Phrase> to, List<Phrase> from, int size) {
        for (Phrase p : from) {
            if (to.size() >= size) return;
            if (to.stream().noneMatch(o -> o.en().equals(p.en()) || o.ar().equals(p.ar()))) to.add(p);
        }
    }

    static void skipped(Question q) {
        asked.put(q.phrase().id(), System.currentTimeMillis());
        Exam.skipped();
    }
    static void answered(Question q, boolean right) {
        Phrase p = q.phrase();
        asked.put(p.id(), System.currentTimeMillis());
        Config.Word w = Config.word(p.id());
        boolean exam = Exam.running(), consequences = !exam || Config.get.examPenalty;
        if (exam) Exam.record(q, right);
        if (right) {
            wrongInARow = 0;
            if (++w.right >= Config.get.learnAfter && !w.learned) { w.learned = true; w.learnedAt = System.currentTimeMillis(); }
            Teacher.mood(Teacher.Mood.HAPPY, 2500);
            if (consequences) Consequence.right();
        } else {
            w.wrong++;
            w.right = 0;
            w.learned = false;
            Teacher.mood(Teacher.Mood.ANGRY, 4000);
            if (consequences) {
                Consequence.wrong();
                if (++wrongInARow >= Config.get.angryAfter) { wrongInARow = 0; Consequence.angry(); }
            }
        }
        Config.save();
    }
}
