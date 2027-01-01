package me.fennec.ustadh;

import java.util.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.*;

/** Plays by itself, checks what the teacher says, takes screenshots, quits. */
public class Smoke implements ClientModInitializer {
    record Step(int ticks, Runnable run) {}
    final Deque<Step> steps = new ArrayDeque<>();
    final List<String> failed = new ArrayList<>();
    int wait, checks; boolean started; final long born = System.currentTimeMillis();
    Minecraft mc;

    void then(int ticks, Runnable r) { steps.add(new Step(ticks, r)); }
    void check(String what, boolean ok) { checks++; System.out.println("SMOKE " + (ok ? "ok   " : "FAIL ") + what); if (!ok) failed.add(what); }
    void cmd(String c) { var s = mc.getSingleplayerServer(); s.execute(() -> s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), c)); }
    void shot(String n) { then(3, () -> Screenshot.grab(mc.gameDirectory, n + ".png", mc.getMainRenderTarget(), m -> {})); }
    void quiet() { Teacher.reset(); }
    void expect(String id, int ticks, Runnable r) {
        then(4, () -> { quiet(); r.run(); });
        then(ticks, () -> check(id + " (said " + (Teacher.shown == null ? null : Teacher.shown.id()) + (mc.screen == null ? "" : ", menu open: " + mc.screen.getClass().getSimpleName()) + ")", Config.word(id).heard > 0));
    }
    BlockPos ground() { return mc.player.blockPosition().below().east(2); }
    BlockHitResult top(BlockPos p) { return new BlockHitResult(Vec3.atCenterOf(p).add(0, .5, 0), Direction.UP, p, false); }

    @Override public void onInitializeClient() { ClientTickEvents.END_CLIENT_TICK.register(m -> { mc = m; try { tick(); } catch (Throwable t) { t.printStackTrace(); System.out.println("SMOKE FAIL crash " + t); mc.stop(); } }); }

    boolean watch, handsOff;
    void tick() {
        if (watch && mc.player != null) { System.out.println("SMOKE watch screen=" + (mc.screen == null ? null : mc.screen.getClass().getSimpleName()) + " hurtTime=" + mc.player.hurtTime + " health=" + mc.player.getHealth() + " mobs=" + mc.level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, mc.player.getBoundingBox().inflate(4)).size()); if (mc.screen == null) watch = false; }
        if (System.currentTimeMillis() - born > 200_000) { System.out.println("SMOKE FAIL timeout"); mc.stop(); return; }
        if (Boolean.getBoolean("smoke.host")) host();
        if (!started) {
            if (mc.getOverlay() != null || mc.screen == null) return;
            if (Boolean.getBoolean("smoke.guest")) {
                if (!new java.io.File(System.getProperty("smoke.flag", "../run-host/open")).exists()) return;
                started = true; Config.progress = new Config.Progress(); Config.get = new Config(); Config.get.guideSeen = true; Config.get.quiz = false; Config.get.examEvery = 0; Config.get.askSpeaking = false; guest();
                var at = new net.minecraft.client.multiplayer.ServerData("t", "127.0.0.1:25599", net.minecraft.client.multiplayer.ServerData.Type.OTHER);
                ConnectScreen.startConnecting(mc.screen, mc, net.minecraft.client.multiplayer.resolver.ServerAddress.parseString(at.ip), at, false, null);
                return;
            }
            started = true;
            Config.progress = new Config.Progress(); Config.get = new Config(); Config.get.guideSeen = true; Config.get.quiz = false; for (var t : Config.Topic.values()) if (t == Config.Topic.MOVEMENT) Config.get.quietTopics.add(t);
            var rules = new GameRules();
            mc.createWorldOpenFlows().createFreshLevel("smoke" + System.currentTimeMillis(), new LevelSettings("smoke", GameType.SURVIVAL, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(1, false, false), r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
            script();
            return;
        }
        if (mc.player == null || mc.level == null || (mc.screen instanceof ReceivingLevelScreen)) return;
        if (handsOff && mc.screen == null && mc.mouseHandler.isMouseGrabbed()) mc.mouseHandler.releaseMouse(); // somebody may be using this PC
        if (wait-- > 0 || steps.isEmpty()) return;
        Step s = steps.poll(); s.run.run(); wait = steps.isEmpty() ? 0 : steps.peek().ticks;
    }

    void script() {
        wait = 60;
        if (Boolean.getBoolean("smoke.host")) return;
        if (Boolean.getBoolean("smoke.new")) { news(); return; }
        then(2, () -> { SettingsScreen.page = SettingsScreen.Page.VOICE; mc.setScreen(new SettingsScreen(null)); });
        shot("0-no-voice");
        then(3, () -> { check("no helper running: " + Voice.status(), !Voice.ready()); setting("Voice helper", 50); });
        then(3, () -> check("its button asks before opening the site", mc.screen instanceof net.minecraft.client.gui.screens.ConfirmLinkScreen));
        shot("0-link");
        then(3, () -> { mc.screen.onClose(); SettingsScreen.page = SettingsScreen.Page.TEACHER; mc.setScreen(null); });
        then(1, () -> { cmd("gamerule doMobSpawning false"); cmd("gamerule keepInventory true"); cmd("time set noon"); cmd("weather clear"); mc.player.setXRot(10); });
        expect("dig.grass_block", 5, () -> { mc.gameMode.startDestroyBlock(ground(), Direction.UP); mc.gameMode.stopDestroyBlock(); });
        shot("1-dig");
        expect("pickup.apple", 20, () -> cmd("give @a apple 5"));
        then(1, () -> check("picking up into an empty hand is not cut off by the name: " + Teacher.shown, Teacher.shown != null && Teacher.shown.en().equals("I picked up the apple") && mc.player.getMainHandItem().is(net.minecraft.world.item.Items.APPLE)));
        then(2, () -> cmd("item replace entity @a hotbar.5 with diamond_pickaxe"));
        then(60, () -> {});
        expect("name.diamond_pickaxe", 5, () -> mc.player.getInventory().selected = 5);
        expect("drop.diamond_pickaxe", 6, () -> mc.player.drop(true));
        then(2, () -> cmd("item replace entity @a weapon.mainhand with crafting_table 4"));
        then(30, () -> {});
        expect("place.crafting_table", 12, () -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, top(ground())));
        expect("use.crafting_table", 12, () -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, top(ground().above())));
        then(2, () -> { check("crafting screen open", mc.screen != null); mc.player.closeContainer(); cmd("item replace entity @a weapon.mainhand with oak_log 4"); });
        then(30, () -> { mc.setScreen(new InventoryScreen(mc.player)); });
        expect("craft.planks", 12, () -> {
            var menu = mc.player.inventoryMenu; int slot = 36 + mc.player.getInventory().selected;
            mc.gameMode.handleInventoryMouseClick(menu.containerId, slot, 0, net.minecraft.world.inventory.ClickType.PICKUP, mc.player);
            mc.gameMode.handleInventoryMouseClick(menu.containerId, 1, 0, net.minecraft.world.inventory.ClickType.PICKUP, mc.player);
            steps.addFirst(new Step(8, () -> mc.gameMode.handleInventoryMouseClick(menu.containerId, 0, 0, net.minecraft.world.inventory.ClickType.QUICK_MOVE, mc.player)));
        });
        then(2, () -> { mc.player.closeContainer(); cmd("item replace entity @a weapon.mainhand with bread 4"); cmd("effect give @a hunger 3 200 true"); });
        then(70, () -> {});
        expect("eat.bread", 6, () -> mc.options.keyUse.setDown(true));
        then(40, () -> { mc.options.keyUse.setDown(false); cmd("item replace entity @a weapon.mainhand with golden_boots"); });
        then(70, () -> {});
        expect("wear.golden_boots", 12, () -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND));
        then(2, () -> cmd("execute at @p run summon cow ~2 ~ ~ {NoAI:1b}"));
        then(12, () -> {});
        expect("attack.cow", 6, () -> mc.gameMode.attack(mc.player, mc.level.getEntitiesOfClass(net.minecraft.world.entity.animal.Cow.class, mc.player.getBoundingBox().inflate(6)).get(0)));
        expect("kill.cow", 12, () -> cmd("kill @e[type=cow]"));
        expect("event.night", 25, () -> cmd("time set 13500"));
        expect("event.morning", 50, () -> cmd("time set 1000"));
        expect("event.rain_start", 140, () -> cmd("weather rain"));
        then(2, () -> cmd("weather clear"));
        expect("event.hurt", 10, () -> cmd("damage @p 3"));
        then(2, () -> { var p = Watcher.lookedAt(mc); mc.player.setXRot(80); });
        then(5, () -> { var p = Watcher.lookedAt(mc); check("name this: " + p, p != null && p.verb().equals("this")); Teacher.speak(Phrasebook.ALL.get("eat.steak")); });
        shot("2-long");
        then(2, () -> mc.setScreen(new InventoryScreen(mc.player)));
        for (Quiz.Kind k : List.of(Quiz.Kind.READ)) {
            then(4, () -> { cmd("effect clear @a"); Phrase p = Phrasebook.ALL.get("attack.cow"); Config.word("letter.ba").right = 0; if (k == Quiz.Kind.WRITE) p = Phrasebook.ALL.get("letter.ba"); Quiz.open(new Quiz.Question(p, k, Quiz.options(p, new ArrayList<>(Phrasebook.ALL.values())))); });
            shot("3-quiz-" + k);
        }
        then(2, () -> { quiet(); Teacher.speak(Phrasebook.ALL.get("attack.skeleton")); });
        then(2, () -> check("real question picked", Quiz.pick(false) != null));
        then(2, () -> answer(true));
        then(12, () -> check("right answer gives an effect", !server().getActiveEffects().isEmpty()));
        shot("4-right");
        then(30, () -> check("quiz closed itself", mc.screen == null));
        then(1, () -> answer(true));
        then(2, () -> check("learned after two right", Config.learned("dig.grass_block")));
        then(35, () -> cmd("effect clear @a"));
        for (int i = 0; i < 5; i++) { int n = i; then(8, () -> { if (n == 4) check("inventory kept before 5th wrong", !server().getInventory().isEmpty()); answer(false); }); if (i == 0) { then(5, () -> check("wrong answer gives an effect", !server().getActiveEffects().isEmpty())); shot("5-wrong"); } }
        then(5, () -> check("angry teacher empties inventory", server().getInventory().isEmpty()));
        then(2, () -> { mc.setScreen(null); Config.get.penalty = Config.Penalty.MONSTERS; cmd("effect clear @a"); cmd("effect give @a resistance 60 4 true"); answer(false); });
        then(8, () -> { check("monsters appear", server().serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class, server().getBoundingBox().inflate(16)).size() >= 5); cmd("kill @e[type=!player]"); mc.setScreen(null); answer(true); });
        then(8, () -> { check("friendly animals for a right answer", server().serverLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.Animal.class, server().getBoundingBox().inflate(16)).size() == 5); mc.setScreen(null); cmd("kill @e[type=!player]"); cmd("effect clear @a"); Config.get.penalty = Config.Penalty.HEARTS; answer(false); });
        then(8, () -> { check("one heart lost for good: " + mc.player.getMaxHealth(), mc.player.getMaxHealth() == 18); Consequence.healHearts(); });
        then(8, () -> { check("hearts given back", mc.player.getMaxHealth() == 20); for (int i = 0; i < 9; i++) Consequence.wrong(); });
        then(8, () -> { check("nine hearts lost, still alive: " + mc.player.getMaxHealth(), mc.player.getMaxHealth() == 2 && mc.player.isAlive()); Consequence.wrong(); });
        then(15, () -> { check("the tenth kills", mc.player.isDeadOrDying()); check("says I died", Config.word("event.died").heard > 0); mc.player.respawn(); });
        then(20, () -> { check("dying gives the hearts back: " + mc.player.getMaxHealth(), mc.player.isAlive() && mc.player.getMaxHealth() == 20); mc.setScreen(null); cmd("gamerule doImmediateRespawn true"); Config.get.penalty = Config.Penalty.DEATH; answer(false); });
        then(20, () -> check("instant respawn still counts the death: " + Config.progress.deaths, Config.progress.deaths == 2 && mc.player.isAlive()));
        then(2, () -> { cmd("gamerule doImmediateRespawn false"); mc.setScreen(null); });
        then(10, () -> Consequence.wrong());
        then(15, () -> { check("death penalty kills", mc.player.isDeadOrDying()); Config.save(); var before = Config.learnedCount(); Config.load(); check("progress survives reload", before == Config.learnedCount() && Config.word("dig.grass_block").wrong >= 5); });
        then(5, () -> { System.out.println("SMOKE DONE " + checks + " checks, failed: " + failed); mc.stop(); });
    }
    String held; int num(String s) { return Integer.parseInt(s.replaceAll("\\D", "")); }
    /** Clicks a setting's control, at so many pixels from its left. */
    void setting(String name, int at) {
        for (var c : mc.screen.children()) if (c instanceof net.minecraft.client.gui.components.AbstractWidget w && w.getMessage().getString().equals(name) && w.active && w.getWidth() > 200) { mc.screen.mouseClicked(w.getX() + w.getWidth() - 104 + at, w.getY() + 10, 0); mc.screen.mouseReleased(0, 0, 0); return; }
        check("setting exists: " + name, false);
    }
    void key(int k) { mc.screen.keyPressed(k, 0, 0); }
    /** 200 exams on paper: few typing questions, and only about what is known. */
    void fairExam() {
        var ids = Quiz.heard().stream().map(Phrase::id).toList();
        int most = 0, fewest = 99, unknown = 0, total = 0; boolean first = true;
        for (String id : ids) { var w = Config.word(id); w.right = w.wrong = 0; w.learned = false; } // earlier checks left some answers
        for (int i = 0; i < 8; i++) { if (i < 5) Config.word(ids.get(i)).right = 1; else Config.word(ids.get(i)).wrong = 1; }
        for (int n = 0; n < 200; n++) {
            Exam.begin(); int typed = 0;
            for (int i = 0; i < 20; i++) {
                var q = Exam.next(); if (q == null) break; total++;
                if (q.kind() == Quiz.Kind.TYPE) { typed++; if (Config.word(q.phrase().id()).right == 0) unknown++; }
                if (i < 8 && ids.indexOf(q.phrase().id()) >= 8) first = false;
            }
            most = Math.max(most, typed); fewest = Math.min(fewest, typed);
        }
        check("typing in 200 exams: " + fewest + " to " + most + " of 20", most <= 3 && most > 0 && total == 4000);
        check("typing only asks what was answered right before; wrong " + unknown, unknown == 0);
        check("practised phrases come first", first);
        Config.get.examChoice = false; Exam.begin(); int only = 0; for (int i = 0; i < 20; i++) { var q = Exam.next(); if (q != null && q.kind() == Quiz.Kind.TYPE) only++; } Config.get.examChoice = true;
        check("typing-only exam still works: " + only, only == 20);
        for (String id : ids) { Config.word(id).right = 0; Config.word(id).wrong = 0; }
        Exam.begin();
    }
    void logic() {
        int bad = 0, wrongLetter = 0; var r = new Random(5);
        for (var l : Letters.all) {
            List<float[]> pts = new ArrayList<>();
            for (int y = 0; y < l.h(); y++) for (int x = 0; x < l.w(); x++) if (l.ink(x, y)) for (int n = 0; n < 4; n++) pts.add(new float[] {200 + x * 7 + r.nextFloat() * 6 - 3, 90 + y * 7 + r.nextFloat() * 6 - 3});
            if (!Letters.right(pts, l)) { bad++; System.out.println("SMOKE letter refused " + l.id() + " " + Letters.distance(pts, l)); }
            for (var o : Letters.all) if (o != l && Letters.right(pts, o)) { wrongLetter++; System.out.println("SMOKE letter mixed up " + l.id() + " as " + o.id()); }
        }
        check("good drawings of all letters accepted", bad == 0);
        check("no letter taken for another", wrongLetter == 0);
        List<float[]> scribble = new ArrayList<>(); for (int i = 0; i < 400; i++) scribble.add(new float[] {r.nextInt(100), r.nextInt(100)});
        check("scribble refused", Letters.all.stream().noneMatch(l -> Letters.right(scribble, l)));
        Phrase dirt = Phrasebook.ALL.get("dig.dirt"), cow = Phrasebook.ALL.get("attack.cow");
        for (String a : new String[] {"ahfiru t-turab", "ahfir al turab", "aHfiru at-turaab", "ahfir al-turab", "ahfiru turab", "أحفر التراب", "احفر التراب", "أَحْفِرُ التُّرَابَ."}) check("accepts " + a, Answers.right(a, dirt, 75));
        for (String a : new String[] {"", "ahfiru r-raml", "ada'u t-turab", "أحفر الرمل", "hello", "turab"}) check("refuses '" + a + "'", !Answers.right(a, dirt, 75));
        check("accepts uhajimu l-baqara", Answers.right("uhajim al-baqara", cow, 75)); check("accepts Arabic cow", Answers.right("أهاجم البقره", cow, 75));
        check("speech 100% takes the exact sentence", Answers.spoken("أحفر التراب", dirt, 100) && Answers.spoken("أَحْفِرُ التُّرَابَ.", dirt, 100));
        check("speech 100% refuses one wrong sound, 80% takes it", !Answers.spoken("أحفر الطراب", dirt, 100) && Answers.spoken("أحفر الطراب", dirt, 80));
        check("speech 50% still needs the last word", !Answers.spoken("أحفر", dirt, 50) && !Answers.spoken("أهاجم", cow, 50));
        int spoken = 0; for (Phrase p : Phrasebook.ALL.values()) if (!Answers.spoken(p.ar(), p, 100)) { spoken++; System.out.println("SMOKE spoken " + p); }
        check("every phrase can be said at 100%", spoken == 0);
        int easy = 0; for (Phrase p : Phrasebook.ALL.values()) if (!Answers.right(p.easy(), p, 90) || !p.easy().matches("[a-zA-Z' -]+")) { easy++; if (easy < 12) System.out.println("SMOKE easy " + p.tr() + " -> " + p.easy() + " " + Answers.likeness(p.easy(), p)); }
        check("every phrase can be typed on a plain keyboard", easy == 0);
        check("easy spelling: " + Phrasebook.ALL.get("eat.apple").easy(), Phrasebook.ALL.get("eat.apple").easy().equals("akul al-tuffaha"));
        int self = 0; for (Phrase p : Phrasebook.ALL.values()) if (!Answers.right(p.ar(), p, 95) || !Answers.right(p.tr(), p, 95)) { self++; System.out.println("SMOKE self " + p); }
        check("every phrase accepts itself", self == 0);
    }
    Quiz.Question question(Quiz.Kind k, String id) { Phrase p = Phrasebook.ALL.get(id); return new Quiz.Question(p, k, Quiz.options(p, new ArrayList<>(Phrasebook.ALL.values()))); }
    void news() {
        then(1, () -> { cmd("gamerule doMobSpawning false"); cmd("time set noon"); cmd("weather clear"); cmd("kill @e[type=!player]"); Config.get.examEvery = 0; logic(); });
        then(4, () -> Quiz.open(question(Quiz.Kind.TYPE, "dig.dirt")));
        shot("a-type-first");
        then(6, () -> { check("keys are J M U I K N V B: ", Ustadh.words.getDefaultKey().getValue() == 74 && Ustadh.words.saveString().endsWith(".j") && Ustadh.guide.saveString().endsWith(".u") && Ustadh.mute.saveString().endsWith(".m") && Ustadh.settings.saveString().endsWith(".i")); ((TypeScreen) mc.screen).type("ahfir al-turab"); });
        shot("a-type");
        then(2, () -> { key(257); check("typed answer right", ((QuestionScreen) mc.screen).right); key(257); });
        then(3, () -> { check("closed after Enter", mc.screen == null); Quiz.open(question(Quiz.Kind.TYPE, "dig.dirt")); ((TypeScreen) mc.screen).type("ahfiru r-raml"); key(257); check("typed answer wrong", !((QuestionScreen) mc.screen).right && ((QuestionScreen) mc.screen).done); mc.setScreen(null); });
        then(3, () -> Quiz.open(question(Quiz.Kind.WRITE, "letter.ba")));
        then(4, () -> {
            var l = Letters.of(Phrasebook.ALL.get("letter.ba")); int cell = 88 / Math.max(l.w(), l.h()), ox = mc.screen.width / 2 - cell * l.w() / 2, oy = ((QuestionScreen) mc.screen).top() + (112 - cell * l.h()) / 2;
            for (int y = 0; y < l.h(); y++) for (int x = 0; x < l.w(); x++) if (l.ink(x, y)) { double px = ox + (x + .3) * cell, py = oy + (y + .5) * cell; mc.screen.mouseClicked(px, py, 0); mc.screen.mouseDragged(px + cell * .4, py, 0, 1, 0); mc.screen.mouseReleased(px, py, 0); }
        });
        shot("b-write");
        then(2, () -> { ((WriteScreen) mc.screen).submit(); check("drawn letter right", ((QuestionScreen) mc.screen).right); mc.setScreen(null); });
        then(60, () -> check("game found the helper: " + Voice.status(), Voice.ready()));
        then(2, () -> Quiz.open(question(Quiz.Kind.SPEAK, "dig.dirt")));
        shot("c-speak");
        then(2, () -> Voice.recognise(new byte[40000]).whenComplete((t, e) -> mc.execute(() -> ((SpeakScreen) mc.screen).judge(t, e))));
        then(20, () -> { check("spoken answer through the helper", ((QuestionScreen) mc.screen).right); mc.setScreen(null); });
        then(2, () -> Quiz.open(question(Quiz.Kind.SPEAK, "attack.cow")));
        then(2, () -> { for (int i = 0; i < 3; i++) { check("still trying " + i, !((QuestionScreen) mc.screen).done); ((SpeakScreen) mc.screen).judge("أحفر التراب", null); } check("three wrong tries fail", ((QuestionScreen) mc.screen).done && !((QuestionScreen) mc.screen).right); mc.setScreen(null); });
        then(2, () -> { var m = Voice.microphones(); System.out.println("SMOKE microphones on this PC: " + m.size()); });
        then(2, () -> { for (String w : List.of("dig.dirt", "attack.cow", "eat.bread", "place.torch", "name.apple", "event.night", "open.chest", "craft.planks", "kill.zombie", "mine.stone", "drop.stick", "name.torch", "eat.apple", "attack.pig", "kill.spider", "pickup.coal", "wear.boots", "use.furnace", "dig.sand", "chop.log", "event.rain_start", "event.swim")) Config.word(w).heard = 1; fairExam(); Config.get.examTyping = false; check("exam starts", Exam.start()); });
        for (int i = 0; i < 20; i++) { int n = i; then(3, () -> { var q = ((QuestionScreen) mc.screen).q; int at = q.options().indexOf(q.phrase()); key(49 + (n % 5 == 1 ? (at + 1) % 4 : at)); }); if (i == 0) shot("d-exam"); then(2, () -> key(257)); }
        then(5, () -> check("20-question exam passed with 16 right", mc.screen instanceof Exam.Result res && res.passed && Config.progress.examsPassed == 1));
        shot("e-result");
        then(3, () -> { mc.setScreen(null); Config.get.quiz = true; Config.get.examEvery = 20; Config.get.muted = true; Config.get.quizEvery = 60; Quiz.postpone(); Exam.schedule(); Teacher.reset(); });
        then(50, () -> { String q = Quiz.timer(mc), e = Exam.timer(); check("countdowns run: " + q + " / " + e, q.matches("Next question in 5[6-9] s") && e.matches("Exam in 19:5[6-9]")); held = q; mc.setScreen(new InventoryScreen(mc.player)); });
        then(50, () -> { check("countdown waits while a menu is open", Quiz.timer(mc).equals(held) || Quiz.timer(mc).compareTo(held) == 0 || Math.abs(num(Quiz.timer(mc)) - num(held)) <= 1); mc.setScreen(null); cmd("clear @a"); });
        then(3, () -> { handsOff = true; mc.mouseHandler.releaseMouse(); cmd("gamemode survival @a"); cmd("difficulty easy"); cmd("effect clear @a"); Watcher.active(); Teacher.reset(); });
        then(130, () -> { String bad = Watcher.badMoment(mc); check("quiet spot, a question may come: " + bad, bad == null); cmd("execute at @p run summon husk ~5 ~ ~ {NoAI:1b,Silent:1b,Tags:[\"t\"]}"); });
        then(25, () -> { Quiz.soon(); Exam.schedule(); Watcher.active(); check("monster near: " + Quiz.timer(mc), "Next question once you are safe".equals(Quiz.timer(mc))); });
        then(30, () -> { check("no question next to a monster", mc.screen == null); Quiz.postpone(); cmd("execute at @p run fill ~2 ~ ~-3 ~2 ~4 ~3 stone"); });
        then(25, () -> { Watcher.active(); String bad = Watcher.badMoment(mc); check("a monster behind a wall does not count: " + bad, bad == null); cmd("execute at @p run fill ~2 ~ ~-3 ~2 ~4 ~3 air"); cmd("kill @e[tag=t]"); cmd("execute at @p run summon enderman ~5 ~ ~ {NoAI:1b,Silent:1b,Tags:[\"t\"]}"); });
        then(45, () -> { Watcher.active(); String bad = Watcher.badMoment(mc); check("a calm enderman does not count: " + bad, bad == null); cmd("kill @e[tag=t]"); Watcher.activeAt = System.currentTimeMillis() - 20_000; Quiz.soon(); });
        then(20, () -> { check("not moving for 20 s: " + Quiz.timer(mc), mc.screen == null && "Next question when you move again".equals(Quiz.timer(mc))); mc.options.keyAttack.setDown(true); });
        then(3, () -> { check("hitting: " + Watcher.badMoment(mc), "when you finish".equals(Watcher.badMoment(mc))); mc.options.keyAttack.setDown(false); });
        then(40, () -> { check("still away (window in front: " + mc.isWindowActive() + ", mouse caught: " + mc.mouseHandler.isMouseGrabbed() + ")", mc.screen == null); Teacher.reset(); mc.player.setYRot(mc.player.getYRot() + 20); });
        then(12, () -> { check("looking around brings the question", mc.screen instanceof QuestionScreen); mc.setScreen(null); cmd("damage @p 1"); });
        then(10, () -> { check("just hurt: " + Watcher.badMoment(mc), "once you are safe".equals(Watcher.badMoment(mc))); cmd("effect give @p instant_health 1 5"); Teacher.reset(); handsOff = false; });
        then(5, () -> { for (String w : List.of("dig.dirt", "eat.bread", "eat.apple", "place.torch", "use.furnace", "pickup.coal", "name.diamond_pickaxe")) Config.word(w).learned = true; String[] it = {"dirt", "bread", "apple", "torch", "furnace", "coal", "diamond_pickaxe", "bucket", "stick"}; for (int i = 0; i < 9; i++) cmd("item replace entity @a hotbar." + i + " with " + it[i] + (i < 6 ? " 12" : "")); });
        then(30, () -> { check("learned item shows its word, others the picture", ItemWords.known("bread") && !ItemWords.known("stick")); Teacher.speak(Phrasebook.ALL.get("eat.apple")); });
        shot("h-hud");
        then(4, () -> { Config.get.muted = true; mc.player.getInventory().selected = 1; });
        then(6, () -> { check("switching says just the name: " + Teacher.shown, Teacher.shown != null && Teacher.shown.id().equals("name.bread") && Teacher.shown.en().equals("Bread")); mc.player.getInventory().selected = 2; });
        then(6, () -> check("and again at once for the next item: " + Teacher.shown, Teacher.shown.id().equals("name.apple")));
        then(2, () -> { mc.player.setXRot(80); });
        then(4, () -> { var p = Watcher.lookedAt(mc); check("V says what it is: " + p, p != null && p.id().startsWith("this.")); mc.player.setXRot(10); });
        then(3, () -> mc.setScreen(new InventoryScreen(mc.player)));
        shot("i-inventory");
        then(3, () -> { Config.get.muted = false; Config.get.quiz = false; Config.get.examEvery = 0; mc.setScreen(null); check("exam starts again", Exam.start()); });
        shot("j-exam-stop");
        then(3, () -> { mc.screen.mouseClicked(mc.screen.width - 20, 10, 0); check("exam stopped by its button", mc.screen == null && !Exam.running()); Config.word("this.apple").right = 0; Quiz.open(question(Quiz.Kind.WRITE, "this.apple")); });
        then(4, () -> {
            var l = Letters.of(Phrasebook.ALL.get("this.apple")); int cell = Math.min(226 / l.w(), 88 / l.h()), ox = mc.screen.width / 2 - cell * l.w() / 2, oy = ((QuestionScreen) mc.screen).top() + (112 - cell * l.h()) / 2;
            for (int y = 0; y < l.h(); y++) for (int x = 0; x < l.w(); x++) if (l.ink(x, y)) { double px = ox + (x + .3) * cell, py = oy + (y + .5) * cell; mc.screen.mouseClicked(px, py, 0); mc.screen.mouseDragged(px + cell * .4, py, 0, 1, 0); mc.screen.mouseReleased(px, py, 0); }
        });
        shot("k-word");
        then(2, () -> { ((WriteScreen) mc.screen).submit(); check("drawn word right", ((QuestionScreen) mc.screen).right); mc.setScreen(null); });
        then(2, () -> { var seen = new HashSet<String>(); for (int i = 0; i < 400; i++) { var q = Quiz.pick(false); if (q != null && q.kind() == Quiz.Kind.WRITE) seen.add(q.phrase().verb()); } check("letters and words both come up for drawing: " + seen, seen.contains("letter") && seen.contains("this")); });
        then(2, () -> { Config.get.guideSeen = false; });
        then(5, () -> { check("guide opens by itself the first time", mc.screen instanceof GuideScreen); });
        for (int i = 0; i < 6; i++) { int n = i; shot("l-guide-" + i); then(2, () -> ((net.minecraft.client.gui.components.AbstractButton) mc.screen.children().get(n == 0 ? 0 : 1)).onPress()); }
        then(3, () -> check("guide done", mc.screen == null && Config.get.guideSeen));
        then(3, () -> { SettingsScreen.page = SettingsScreen.Page.TEACHER; mc.setScreen(new SettingsScreen(null)); Config.get.volume = 50; });
        then(4, () -> { setting("Volume", 90); check("arrow right: volume " + Config.get.volume, Config.get.volume == 75); setting("Volume", 5); setting("Volume", 5); check("arrow left twice: volume " + Config.get.volume, Config.get.volume == 25); Config.get.volume = 100;
            boolean m = Config.get.muted; setting("Sound", 90); check("switch", Config.get.muted != m); setting("Sound", 90); check("the woman is the default look", new Config().look == Config.Look.WOMAN); });
        then(3, () -> { for (int i = 0; i < 40; i++) mc.screen.mouseScrolled(mc.screen.width / 2, mc.screen.height / 2, 0, -1); });
        shot("m-scrolled");
        then(2, () -> { int none = 0; for (Phrase p : Phrasebook.ALL.values()) for (String k : new String[] {"wn/", "ws/"}) { var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("ustadh", k + p.id()); if (mc.getSoundManager().getSoundEvent(id) == null || mc.getResourceManager().getResource(id.withPath(x -> "sounds/" + x + ".ogg")).isEmpty()) none++; } check("every phrase has its recordings, normal and slow; missing " + none, none == 0); });
        then(2, () -> { SettingsScreen.page = SettingsScreen.Page.QUESTIONS; mc.setScreen(new SettingsScreen(null)); Config.get.askAgain = 120; });
        then(3, () -> { for (int i = 0; i < 40; i++) mc.screen.mouseScrolled(mc.screen.width / 2, mc.screen.height / 2, 0, -1); });
        then(3, () -> { var seen = new ArrayList<Integer>(); for (int i = 0; i < 8; i++) { setting("Ask again", 90); seen.add(Config.get.askAgain); } check("ask again in steps of 15 s: " + seen, seen.equals(List.of(15, 30, 45, 60, 75, 90, 105, 120))); setting("Ask again", 5); check("ask again, one back: " + Config.get.askAgain, Config.get.askAgain == 105); Config.get.askAgain = 120; });
        then(2, () -> { SettingsScreen.page = SettingsScreen.Page.EXAMS; mc.setScreen(new SettingsScreen(null)); });
        then(3, () -> { setting("Typing and writing", 90); check("typing limit can be changed: " + Config.get.examWritten, Config.get.examWritten == 5); Config.get.examWritten = 3; });
        shot("f-EXAMS2");
        then(3, () -> mc.setScreen(new WordsScreen(null)));
        then(3, () -> { var box = (net.minecraft.client.gui.components.EditBox) mc.screen.children().get(1); box.setValue("apple"); });
        shot("n-words");
        then(2, () -> { int all = ((net.minecraft.client.gui.components.AbstractSelectionList<?>) mc.screen.children().get(0)).children().size(); check("search finds only apples: " + all, all >= 1 && all <= 4); });
        for (var p : SettingsScreen.Page.values()) { then(3, () -> { SettingsScreen.page = p; mc.setScreen(new SettingsScreen(null)); }); shot("f-" + p); }
        then(2, () -> { mc.setScreen(null); cmd("effect clear @a"); Referee.BAD.forEach(e -> Config.get.effectsOff.add(e.key())); Consequence.wrong(); });
        then(8, () -> { check("switched-off effects never come", server().getActiveEffects().isEmpty()); Config.get.angry = Config.Angry.OFF; cmd("give @a apple"); });
        then(8, () -> Consequence.angry());
        then(8, () -> { check("angry OFF keeps items", !server().getInventory().isEmpty()); Config.get.angry = Config.Angry.DELETE; Consequence.angry(); });
        then(8, () -> { check("angry DELETE empties", server().getInventory().isEmpty()); Config.get.latin = Config.Latin.HOLD; Config.get.textSize = Config.TextSize.LARGE; Config.get.place = Config.Place.TOP; Config.get.teacher = Config.Corner.LEFT; Teacher.reset(); Teacher.say(Phrasebook.ALL.get("mine.diamond_ore"), Config.Topic.MINING); });
        shot("g-custom");
        then(2, () -> { Config.get.quietTopics.add(Config.Topic.MINING); Teacher.reset(); Teacher.say(Phrasebook.ALL.get("mine.coal_ore"), Config.Topic.MINING); check("quiet topic stays quiet", Teacher.shown == null); });
        then(2, () -> { Config.word("eat.bread").learned = true; Config.get.forget = Config.Forget.DEATH; Config.died(); check("learned phrases come back after death", !Config.learned("eat.bread")); Config.get.forget = Config.Forget.NEVER; });
        then(5, () -> { System.out.println("SMOKE DONE " + checks + " checks, failed: " + failed); mc.stop(); });
    }
    boolean open, met;
    void host() {
        var s = mc.getSingleplayerServer();
        if (s == null || mc.player == null) return;
        if (!open) { open = true; s.setUsesAuthentication(false); check("world opened", s.publishServer(GameType.SURVIVAL, true, 25599)); cmd("gamerule doMobSpawning false"); cmd("kill @e[type=!player]"); try { new java.io.File("open").createNewFile(); } catch (Exception e) { } return; }
        for (var p : s.getPlayerList().getPlayers()) if (!p.getUUID().equals(mc.player.getUUID())) {
            met = true;
            Referee.guestsAllowed = !p.getTags().contains("noguests");
            if (p.getTags().contains("nomod")) { p.removeTag("nomod"); net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.unregisterReceiver(p.connection, Referee.Request.TYPE.id()); }
        }
        if (Boolean.getBoolean("smoke.soul")) { if (met && s.getPlayerList().getPlayers().size() == 1) { System.out.println("SMOKE DONE host " + checks + " checks, failed: " + failed); mc.stop(); } return; }
        if (met && s.getPlayerList().getPlayers().size() == 1) { check("host untouched by the guest's results", mc.player.getActiveEffects().isEmpty() && mc.player.isAlive()); System.out.println("SMOKE DONE host " + checks + " checks, failed: " + failed); mc.stop(); }
    }
    void say(String c) { mc.player.connection.sendCommand(c); }
    int effects() { return mc.player.getActiveEffects().size(); }
    int apples() { return mc.player.getInventory().countItem(net.minecraft.world.item.Items.APPLE); }
    int dropped() { return mc.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, mc.player.getBoundingBox().inflate(40)).stream().filter(e -> e.getItem().is(net.minecraft.world.item.Items.APPLE)).mapToInt(e -> e.getItem().getCount()).sum(); }
    net.minecraft.world.entity.player.Player friend() { return mc.level.players().stream().filter(p -> p != mc.player).findFirst().orElseThrow(); }
    void soul() {
        wait = 80;
        then(1, () -> { say("clear @s"); say("effect clear @a"); say("gamerule keepInventory true"); say("gamerule doImmediateRespawn true"); });
        then(20, () -> { Teacher.reset(); say("give Host apple 5"); });
        then(30, () -> { check("Soul Link shares the friend's apples: " + apples(), apples() == 5); });
        then(70, () -> { check("teacher announces the friend's pickup (shown " + Teacher.shown + ", busy " + Teacher.busy() + ")", Config.word("pickup.apple").heard > 0); });
        then(5, () -> answer(true));
        then(12, () -> { check("reward works", effects() >= 1); mc.setScreen(null); say("effect clear @a"); });
        then(10, () -> Consequence.angry());
        then(8, () -> { int n = dropped() + apples(); check("angry teacher empties the shared inventory, nothing doubled: in bag " + apples() + ", on the ground " + dropped(), n == 5 && dropped() > 0); say("kill @e[type=item]"); });
        then(40, () -> { check("still empty for both afterwards", apples() == 0); say("give Host apple 5"); });
        then(20, () -> { Config.get.angry = Config.Angry.DELETE; Consequence.angry(); });
        then(20, () -> { check("DELETE empties it for both", apples() == 0 && dropped() == 0); say("effect give @a instant_health 1 5"); });
        then(20, () -> { Config.get.penalty = Config.Penalty.DAMAGE; Consequence.wrong(); });
        then(20, () -> check("lost health is shared: me " + mc.player.getHealth() + ", friend " + friend().getHealth(), mc.player.getHealth() < 20 && Math.abs(mc.player.getHealth() - friend().getHealth()) < 0.6));
        then(5, () -> { say("effect give @a instant_health 1 5"); Config.get.penalty = Config.Penalty.HEARTS; Consequence.wrong(); });
        then(30, () -> { check("a lost heart works with Soul Link: me " + mc.player.getHealth() + " of " + mc.player.getMaxHealth() + ", friend " + friend().getHealth() + " of " + friend().getMaxHealth(), mc.player.getMaxHealth() == 18 && mc.player.isAlive() && friend().isAlive()); });
        then(5, () -> { Config.get.penalty = Config.Penalty.DEATH; Consequence.wrong(); });
        then(15, () -> check("death penalty ran: deaths counted " + Config.progress.deaths, Config.progress.deaths == 1));
        then(40, () -> check("alive again", mc.player.isAlive()));
        then(5, () -> { System.out.println("SMOKE DONE guest " + checks + " checks, failed: " + failed); mc.level.disconnect(); mc.stop(); });
    }
    void guest() {
        if (Boolean.getBoolean("smoke.soul")) { soul(); return; }
        wait = 60;
        then(1, () -> check("joined a friend's world, host has the mod", mc.getSingleplayerServer() == null && Consequence.link() == Consequence.Link.HOST_HAS_MOD));
        expect("pickup.apple", 20, () -> say("give @s apple 3"));
        expect("dig.grass_block", 6, () -> { mc.gameMode.startDestroyBlock(ground(), Direction.UP); mc.gameMode.stopDestroyBlock(); });
        then(20, () -> say("give @s torch 5"));
        then(60, () -> { for (int i = 0; i < 9; i++) if (mc.player.getInventory().getItem(i).is(net.minecraft.world.item.Items.TORCH)) mc.player.getInventory().selected = i; });
        then(40, () -> {});
        expect("place.torch", 15, () -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, top(mc.player.blockPosition().below().west(2))));
        then(5, () -> answer(true));
        then(10, () -> check("guest: right answer brings two good effects", effects() == 2));
        shot("mp-quiz");
        then(30, () -> say("effect clear @s"));
        then(8, () -> answer(false));
        then(10, () -> { check("guest: wrong answer punished", effects() == 1); mc.setScreen(null); say("effect clear @s"); SettingsScreen.page = SettingsScreen.Page.RESULTS; mc.setScreen(new SettingsScreen(null)); });
        shot("mp-settings");
        then(5, () -> { Quiz.open(question(Quiz.Kind.READ, "attack.cow")); say("damage @s 2"); });
        then(12, () -> check("being attacked closes the question", mc.screen == null));
        then(230, () -> { for (int i = 0; i < 30; i++) Consequence.angry(); });
        then(10, () -> { check("guest: angry teacher drops items", mc.player.getInventory().isEmpty()); say("effect clear @s"); for (int i = 0; i < 5; i++) Consequence.right(); });
        then(10, () -> { check("host limits how often", effects() == 0); say("tag @s add noguests"); });
        then(220, () -> Consequence.right());
        then(10, () -> { check("host can switch it off", effects() == 0); say("tag @s remove noguests"); });
        then(6, () -> Consequence.right());
        then(10, () -> { check("and on again", effects() == 2); say("effect clear @s"); say("tag @s add nomod"); });
        then(10, () -> { check("host without the mod is noticed", Consequence.link() == Consequence.Link.TALK_ONLY); Consequence.right(); Consequence.wrong(); answer(true); watch = true; });
        then(10, () -> check("then lessons still work and nothing happens", effects() == 0 && mc.screen instanceof QuestionScreen qs && qs.right));
        then(5, () -> { System.out.println("SMOKE DONE guest " + checks + " checks, failed: " + failed); mc.level.disconnect(); mc.stop(); });
    }
    ServerPlayer server() { return mc.getSingleplayerServer().getPlayerList().getPlayers().get(0); }
    void answer(boolean right) {
        Config.get.pauseForQuiz = false;
        check("grass plant and grass block have their own words", Phrasebook.ALL.get("this.short_grass").ar().equals("هذا عشب") && Phrasebook.ALL.get("this.grass_block").ar().equals("هذه كتلة عشب"));
        Phrase p = Phrasebook.ALL.get("dig.grass_block"); var o = Quiz.options(p, new ArrayList<>(Phrasebook.ALL.values()));
        Quiz.open(new Quiz.Question(p, Quiz.Kind.READ, o));
        int i = o.indexOf(p); if (!right) i = (i + 1) % 4;
        mc.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_1 + i, 0, 0);
    }
}
