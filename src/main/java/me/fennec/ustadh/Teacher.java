package me.fennec.ustadh;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;

/** Decides whether a sentence is said now, plays it, and remembers what is on screen. */
public final class Teacher {
    enum Mood { IDLE, TALK, HAPPY, ANGRY }

    private static final Map<String, Long> lastSaid = new HashMap<>();
    private static Phrase waiting;
    private static Config.Topic waitingTopic;
    private static long waitingUntil, busyUntil, moodUntil;
    private static Mood mood = Mood.IDLE;
    private static SoundInstance sound;
    static Phrase shown;
    static long shownUntil;

    static boolean busy() { return System.currentTimeMillis() < busyUntil; }

    /** Something happened in the game. */
    static void say(Phrase p, Config.Topic topic) {
        boolean movement = topic == Config.Topic.MOVEMENT;
        Config c = Config.get;
        if (p == null || !c.enabled || !c.says(topic) || (!c.sayLearned && Config.learned(p.id()))) return;
        long now = System.currentTimeMillis();
        if (now - lastSaid.getOrDefault(p.id(), 0L) < (movement ? c.movementAgain : c.sameAgain) * 1000L) return;
        if (busy() || Minecraft.getInstance().screen instanceof QuestionScreen) {
            if (!movement) { waiting = p; waitingTopic = topic; waitingUntil = now + 2500; }
            return;
        }
        speak(p);
    }
    /** The item just switched to: at once, even if something else is being said. */
    static void name(Phrase p) {
        Config c = Config.get;
        if (p == null || !c.enabled || !c.says(Config.Topic.HOLDING) || (!c.sayLearned && Config.learned(p.id())) || Minecraft.getInstance().screen instanceof QuestionScreen) return;
        speak(p);
    }
    static void event(String id, Config.Topic topic) { say(Phrasebook.ALL.get("event." + id), topic); }

    /** Says it now, whatever else is going on. */
    static void speak(Phrase p) {
        long now = System.currentTimeMillis(), length = p.millis(Config.get.slow);
        lastSaid.put(p.id(), now);
        Config.word(p.id()).heard++;
        play(p);
        busyUntil = now + length + 300;
        shown = p;
        shownUntil = now + Math.max(Config.get.showSeconds * 1000L, length + 1200);
        mood(Mood.TALK, length);
    }

    static void play(Phrase p) {
        var sounds = Minecraft.getInstance().getSoundManager();
        if (sound != null) sounds.stop(sound);
        if (Config.get.volume <= 0 || Config.get.muted) return;
        var id = ResourceLocation.fromNamespaceAndPath("ustadh", (Config.get.slow ? "ws/" : "wn/") + p.id());
        sound = new SimpleSoundInstance(id, SoundSource.VOICE, Config.get.volume / 100f, 1, SoundInstance.createUnseededRandom(),
                false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
        sounds.play(sound);
    }

    static void hush() { if (sound != null) Minecraft.getInstance().getSoundManager().stop(sound); }
    static void mood(Mood m, long millis) { mood = m; moodUntil = System.currentTimeMillis() + millis; }
    static Mood mood() { return System.currentTimeMillis() < moodUntil ? mood : Mood.IDLE; }

    static void tick() {
        if (waiting == null || busy()) return;
        Phrase p = waiting;
        waiting = null;
        if (System.currentTimeMillis() < waitingUntil) say(p, waitingTopic);
    }

    static void reset() { waiting = null; shown = null; busyUntil = 0; }
}
