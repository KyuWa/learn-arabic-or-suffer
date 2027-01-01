package me.fennec.ustadh;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Settings (ustadh.json) and learning progress (ustadh-progress.json) in the config folder. */
public final class Config {
    enum Penalty { NONE, DEBUFF, DAMAGE, MONSTERS, HEARTS, DEATH }
    enum ItemWords { LEARNED, KNOWN, OFF }
    enum Score { LEFT, RIGHT, OFF }
    enum TextSize { SMALL, MEDIUM, LARGE, HUGE }
    enum Latin { ALWAYS, NEW, HOLD, NEVER }
    enum Look { WOMAN, FOX }
    enum Place { BOTTOM, MIDDLE, TOP }
    enum Corner { RIGHT, LEFT, OFF }
    enum Angry { DROP, DELETE, OFF }
    enum Forget { NEVER, DEATH, HOUR }
    enum Topic { MINING, PLACING, PICKUP, HOLDING, THROWING, FIGHTING, ACTIONS, WEATHER, PLACES, HEALTH, MOVEMENT }

    // teacher
    boolean enabled = true, muted = false, guideSeen = false, slow = false, sayLearned = true, tooltips = true;
    int volume = 100, sameAgain = 10, movementAgain = 90;
    Set<Topic> quietTopics = new HashSet<>();
    // questions
    boolean quiz = true, askChoice = true, askListening = true, askTyping = true, askSpeaking = true, askWriting = true, askWords = true, pauseForQuiz = true;
    int quizEvery = 60, answerTime = 12, learnAfter = 2, typingStrict = 65, askAgain = 120;
    boolean pictures = true;
    Forget forget = Forget.NEVER;
    boolean perWorld = false;
    // exams
    int examEvery = 20, examLength = 20, examWritten = 3;
    boolean examPenalty = false, examChoice = true, examTyping = true, examSpeaking = false, examWriting = false, examWords = false;
    // rewards and penalties
    boolean reward = true;
    Penalty penalty = Penalty.DEBUFF;
    Angry angry = Angry.DROP;
    int angryAfter = 5;
    boolean guests = true;
    Set<String> effectsOff = new HashSet<>();
    // screen
    boolean showEnglish = true, colours = true, backdrop = false, timer = true, easySpelling = true;
    ItemWords itemWords = ItemWords.LEARNED;
    Score score = Score.LEFT;
    int scoreSize = 100;
    Latin latin = Latin.ALWAYS;
    TextSize textSize = TextSize.MEDIUM;
    Place place = Place.BOTTOM;
    Corner teacher = Corner.RIGHT;
    Look look = Look.WOMAN;
    int teacherSize = 3, showSeconds = 3;
    // voice answers
    int speechPass = 70;
    String microphone = "";

    static final class Word { int heard, right, wrong; boolean learned; long learnedAt; }
    static final class Progress { Map<String, Word> words = new HashMap<>(); int deaths, examsPassed, examsFailed; }
    private static final class Worlds { Map<String, Progress> worlds = new HashMap<>(); }

    static Config get = new Config();
    static Progress progress = new Progress();
    private static Worlds all = new Worlds();
    static final Logger LOG = LoggerFactory.getLogger("ustadh");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    boolean says(Topic t) { return !quietTopics.contains(t); }
    static Word word(String id) { return progress.words.computeIfAbsent(id, k -> new Word()); }
    static boolean learned(String id) {
        Word w = progress.words.get(id);
        if (w == null || !w.learned) return false;
        if (get.forget == Forget.HOUR && System.currentTimeMillis() - w.learnedAt > 3_600_000) { w.learned = false; w.right = 0; return false; }
        return true;
    }
    static long learnedCount() { return progress.words.values().stream().filter(w -> w.learned).count(); }
    static void died() {
        progress.deaths++;
        if (get.forget == Forget.DEATH) progress.words.values().forEach(w -> { w.learned = false; w.right = 0; });
        save();
    }
    static void forgetAll() { progress.words.clear(); progress.deaths = progress.examsPassed = progress.examsFailed = 0; save(); }

    /** Switches to the progress of the world being played, or to the shared one. */
    static void choose() {
        Minecraft mc = Minecraft.getInstance();
        String key = "all";
        if (get.perWorld && mc.getSingleplayerServer() != null) key = "world:" + mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName();
        else if (get.perWorld && mc.getCurrentServer() != null) key = "server:" + mc.getCurrentServer().ip;
        progress = all.worlds.computeIfAbsent(key, k -> new Progress());
    }

    private static Path file(String name) { return FabricLoader.getInstance().getConfigDir().resolve(name); }
    private static <T> T read(String name, Class<T> type, T fallback) {
        Path f = file(name);
        if (!Files.exists(f)) return fallback;
        try {
            T t = GSON.fromJson(Files.readString(f), type);
            if (t != null) return t;
        } catch (Exception e) {
            LOG.warn("Could not read {}, keeping a copy and starting fresh", f, e);
        }
        try { Files.copy(f, file(name + ".broken"), StandardCopyOption.REPLACE_EXISTING); } catch (Exception ignored) { }
        return fallback;
    }

    static void load() {
        get = read("ustadh.json", Config.class, new Config());
        Config c = get, d = new Config();
        if (c.penalty == null) c.penalty = d.penalty;
        if (c.angry == null) c.angry = d.angry;
        if (c.latin == null) c.latin = d.latin;
        if (c.textSize == null) c.textSize = d.textSize;
        if (c.itemWords == null) c.itemWords = d.itemWords;
        if (c.score == null) c.score = d.score;
        if (c.look == null) c.look = d.look;
        if (c.place == null) c.place = d.place;
        if (c.teacher == null) c.teacher = d.teacher;
        if (c.forget == null) c.forget = d.forget;
        if (c.microphone == null) c.microphone = "";
        if (c.quietTopics == null) c.quietTopics = d.quietTopics;
        if (c.effectsOff == null) c.effectsOff = d.effectsOff;
        Referee.guestsAllowed = c.guests;
        c.teacherSize = Math.clamp(c.teacherSize, 1, 4);
        all = read("ustadh-progress.json", Worlds.class, new Worlds());
        if (all.worlds == null) all.worlds = new HashMap<>();
        all.worlds.values().removeIf(p -> p == null || p.words == null);
        all.worlds.values().forEach(p -> p.words.values().removeIf(w -> w == null));
        progress = all.worlds.computeIfAbsent("all", k -> new Progress());
    }
    static void save() {
        write("ustadh.json", get);
        write("ustadh-progress.json", all);
    }
    private static void write(String name, Object o) {
        try {
            Path tmp = file(name + ".tmp");
            Files.writeString(tmp, GSON.toJson(o));
            Files.move(tmp, file(name), StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            LOG.warn("Could not save {}", name, e);
        }
    }
}
