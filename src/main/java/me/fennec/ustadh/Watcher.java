package me.fennec.ustadh;

import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** Notices what the player does and turns it into phrases. */
public final class Watcher {
    private static final EquipmentSlot[] ARMOUR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static LocalPlayer player;
    private static Map<String, Integer> bag = Map.of();
    private static final Map<String, Integer> lasting = new HashMap<>();
    private static final String[] worn = new String[4];
    private static String held;
    private static int heldFor, screenCooldown, age, food, xp, attackedAt, placeTicks;
    private static float health;
    private static long hurtAt;
    /** When the player last moved, looked around or answered; and until when their hands are full. */
    static long activeAt;
    private static long busyUntil;
    private static boolean monsterNear;
    private static net.minecraft.world.phys.Vec3 lastPos = net.minecraft.world.phys.Vec3.ZERO;
    private static float lastYaw, lastPitch;
    static void active() { activeAt = System.currentTimeMillis(); }

    /** Why a question would come at a bad moment, as the end of "Next question ...", or null if now is fine. */
    static String badMoment(Minecraft mc) {
        LocalPlayer p = mc.player;
        long now = System.currentTimeMillis();
        if (!p.isAlive()) return "after you respawn";
        if (now - hurtAt < 5000 || monsterNear) return "once you are safe";
        if (now < busyUntil) return "when you finish";
        if (p.isSleeping()) return "when you wake up";
        if (p.isPassenger()) return "when you dismount";
        if (p.isInWater()) return "out of the water";
        if (!p.onGround() || p.isFallFlying()) return "when you land";
        return now - activeAt >= 20_000 ? "when you move again" : null;
    }
    private static void moment(Minecraft mc, LocalPlayer p) {
        if (p.position().distanceToSqr(lastPos) > 1e-4 || p.getYRot() != lastYaw || p.getXRot() != lastPitch) active();
        lastPos = p.position();
        lastYaw = p.getYRot();
        lastPitch = p.getXRot();
        if (mc.gameMode.isDestroying() || mc.options.keyAttack.isDown() || p.isUsingItem()) busyUntil = System.currentTimeMillis() + 1500;
        if (age % 10 == 0) monsterNear = !p.isCreative() && !p.isSpectator() && !p.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(16, 8, 16), m -> threat(m, p)).isEmpty();
    }
    /** A monster with nothing solid between it and the player. Endermen, piglins and wolves only count once they are angry. */
    private static boolean threat(net.minecraft.world.entity.Mob m, LocalPlayer p) {
        if (!m.isAlive() || m.distanceToSqr(p) > 16 * 16) return false;
        boolean mild = m instanceof net.minecraft.world.entity.NeutralMob || m instanceof net.minecraft.world.entity.monster.piglin.AbstractPiglin;
        return (mild ? m.isAggressive() : m instanceof net.minecraft.world.entity.monster.Enemy) && p.hasLineOfSight(m);
    }
    private static boolean using, raining, night, dead;
    private static LivingEntity attacked;
    private static Block placing;
    private static BlockPos placeA, placeB;
    private static Level level;

    static void register() {
        AttackBlockCallback.EVENT.register((p, world, hand, pos, side) -> {
            if (mine(p, world)) Teacher.say(Phrasebook.find(Phrasebook.word(world.getBlockState(pos).getBlock()), "dig", "mine", "chop", "pick"), Config.Topic.MINING);
            return InteractionResult.PASS;
        });
        AttackEntityCallback.EVENT.register((p, world, hand, entity, hit) -> {
            if (mine(p, world) && entity instanceof LivingEntity living) {
                attacked = living;
                attackedAt = age;
                Teacher.say(Phrasebook.find(Phrasebook.word(entity.getType()), "attack"), Config.Topic.FIGHTING);
            }
            return InteractionResult.PASS;
        });
        UseBlockCallback.EVENT.register((p, world, hand, hit) -> {
            if (mine(p, world) && !p.isSpectator()) use(p, world, hand, hit);
            return InteractionResult.PASS;
        });
    }
    private static boolean mine(Player p, Level world) { return world.isClientSide && p == Minecraft.getInstance().player; }

    private static void use(Player p, Level world, InteractionHand hand, BlockHitResult hit) {
        BlockPos pos = hit.getBlockPos();
        if (!p.isSecondaryUseActive()) {
            Phrase phrase = Phrasebook.find(Phrasebook.word(world.getBlockState(pos).getBlock()), "open", "use");
            if (phrase != null) { Teacher.say(phrase, Config.Topic.ACTIONS); return; }
        }
        if (p.getItemInHand(hand).getItem() instanceof BlockItem item) {
            placeA = pos.immutable();
            placeB = pos.relative(hit.getDirection());
            if (world.getBlockState(placeA).is(item.getBlock())) placeA = placeB;
            if (world.getBlockState(placeB).is(item.getBlock())) return;
            placing = item.getBlock();
            placeTicks = 5;
        }
    }

    /** Crafting and throwing, reported by the mixins. */
    public static void item(String verb, ItemStack stack) {
        if (Minecraft.getInstance().isSameThread() && !stack.isEmpty()) Teacher.say(Phrasebook.find(Phrasebook.word(stack.getItem()), verb), verb.equals("drop") ? Config.Topic.THROWING : Config.Topic.ACTIONS);
    }

    /** "What is this?" */
    static Phrase lookedAt(Minecraft mc) {
        HitResult hit = mc.hitResult;
        if (hit instanceof EntityHitResult e) return Phrasebook.find(Phrasebook.word(e.getEntity().getType()), "this");
        if (hit instanceof BlockHitResult b && hit.getType() == HitResult.Type.BLOCK)
            return Phrasebook.find(Phrasebook.word(mc.level.getBlockState(b.getBlockPos()).getBlock()), "this");
        return mc.player.getMainHandItem().isEmpty() ? null : Phrasebook.find(Phrasebook.word(mc.player.getMainHandItem().getItem()), "this");
    }

    private static Map<String, Integer> count(LocalPlayer p) {
        Map<String, Integer> m = new HashMap<>();
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            String w = s.isEmpty() ? null : Phrasebook.word(s.getItem());
            if (w != null) m.merge(w, s.getCount(), Integer::sum);
        }
        return m;
    }

    private static void start(LocalPlayer p) {
        boolean travelled = level != null && player != null && player.getUUID().equals(p.getUUID()) && level.dimension() != p.level().dimension();
        boolean home = travelled && p.level().dimension() == Level.OVERWORLD;
        player = p;
        level = p.level();
        bag = count(p);
        lasting.clear();
        for (int i = 0; i < 4; i++) worn[i] = Phrasebook.word(p.getItemBySlot(ARMOUR[i]).getItem());
        held = Phrasebook.word(p.getMainHandItem().getItem());
        heldFor = 1000;
        screenCooldown = 40;
        age = 0;
        monsterNear = false;
        active();
        food = p.getFoodData().getFoodLevel();
        xp = p.experienceLevel;
        health = p.getHealth();
        using = dead = false;
        raining = level.isRaining();
        night = isNight();
        attacked = null;
        placing = null;
        if (home) Teacher.event("overworld", Config.Topic.PLACES);
    }
    private static boolean isNight() { long t = level.getDayTime() % 24000; return t >= 13000 && t < 23000; }

    /** Fires once each time a condition has held for the given number of ticks. */
    private static void when(String event, boolean now, int ticks, Config.Topic topic) {
        if (!now) { lasting.remove(event); return; }
        if (lasting.merge(event, 1, Integer::sum) == ticks) Teacher.event(event, topic);
    }

    /** Also called when the server says so: with instant respawn the player never looks dead. */
    public static void died() {
        if (dead) return;
        dead = true;
        Config.died();
        Teacher.reset();
        Teacher.event("died", Config.Topic.HEALTH);
    }

    static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) { player = null; level = null; return; }
        if (p != player || p.level() != level) { start(p); return; }
        age++;
        moment(mc, p);

        if (p.isDeadOrDying()) {
            died();
            return;
        }
        if (p.getHealth() < health) hurtAt = System.currentTimeMillis();
        if (health - p.getHealth() >= 1) Teacher.event("hurt", Config.Topic.HEALTH);
        health = p.getHealth();

        if (attacked != null) {
            if (attacked.isDeadOrDying()) { Teacher.say(Phrasebook.find(Phrasebook.word(attacked.getType()), "kill"), Config.Topic.FIGHTING); attacked = null; }
            else if (age - attackedAt > 100) attacked = null;
        }
        if (placing != null) {
            if (level.getBlockState(placeA).is(placing) || level.getBlockState(placeB).is(placing)) {
                Teacher.say(Phrasebook.find(Phrasebook.word(placing), "place", "plant"), Config.Topic.PLACING);
                placing = null;
            } else if (--placeTicks <= 0) placing = null;
        }
        items(mc, p);
        states(p);
    }

    private static void items(Minecraft mc, LocalPlayer p) {
        Map<String, Integer> now = count(p);
        if (mc.screen != null) screenCooldown = 10; else if (screenCooldown > 0) screenCooldown--;
        if (screenCooldown == 0) now.forEach((w, n) -> {
            if (n > bag.getOrDefault(w, 0)) { Teacher.say(Phrasebook.find(w, "pickup"), Config.Topic.PICKUP); if (w.equals(Phrasebook.word(p.getMainHandItem().getItem()))) { held = w; heldFor = 1000; } }
        });
        bag = now;

        String hand = Phrasebook.word(p.getMainHandItem().getItem());
        if (!java.util.Objects.equals(hand, held)) { held = hand; heldFor = 0; }
        else if (++heldFor == 3 && hand != null) Teacher.name(Phrasebook.find(hand, "name")); // not for every slot while scrolling

        for (int i = 0; i < 4; i++) {
            String w = Phrasebook.word(p.getItemBySlot(ARMOUR[i]).getItem());
            if (w != null && !w.equals(worn[i])) Teacher.say(Phrasebook.find(w, "wear"), Config.Topic.ACTIONS);
            worn[i] = w;
        }
        boolean use = p.isUsingItem();
        if (use && !using) {
            UseAnim a = p.getUseItem().getUseAnimation();
            if (a == UseAnim.EAT || a == UseAnim.DRINK) Teacher.say(Phrasebook.find(Phrasebook.word(p.getUseItem().getItem()), "eat", "drink"), Config.Topic.ACTIONS);
        }
        using = use;
    }

    private static void states(LocalPlayer p) {
        BlockPos pos = p.blockPosition();
        boolean moving = p.getDeltaMovement().horizontalDistanceSqr() > 0.002, free = !p.isPassenger() && !p.isSwimming() && !p.isInWater();
        when("danger", p.getHealth() <= 6, 20, Config.Topic.HEALTH);
        when("burning", p.isOnFire(), 2, Config.Topic.HEALTH);
        when("drowning", p.getAirSupply() < 60, 2, Config.Topic.HEALTH);
        when("sleep", p.isSleeping(), 5, Config.Topic.ACTIONS);
        when("fall", p.fallDistance > 5 && !p.isFallFlying(), 1, Config.Topic.HEALTH);
        when("fish", p.fishing != null, 5, Config.Topic.ACTIONS);
        when("fly", p.isFallFlying() || p.getAbilities().flying, 20, Config.Topic.MOVEMENT);
        when("ride", p.isPassenger(), 10, Config.Topic.MOVEMENT);
        when("swim", p.isInWater() && moving, 20, Config.Topic.MOVEMENT);
        when("climb", p.onClimbable() && Math.abs(p.getDeltaMovement().y) > 0.05, 10, Config.Topic.MOVEMENT);
        when("sneak", p.isShiftKeyDown() && free, 20, Config.Topic.MOVEMENT);
        when("run", p.isSprinting() && free && p.onGround(), 30, Config.Topic.MOVEMENT);
        when("walk", moving && free && !p.isSprinting() && !p.isShiftKeyDown() && p.onGround(), 40, Config.Topic.MOVEMENT);
        when("jump", p.getDeltaMovement().y > 0.3 && !p.onGround() && free && !p.getAbilities().flying && !p.onClimbable(), 1, Config.Topic.MOVEMENT);

        int f = p.getFoodData().getFoodLevel();
        if (f <= 6 && food > 6) Teacher.event("hungry", Config.Topic.HEALTH);
        if (f >= 20 && food < 20) Teacher.event("full", Config.Topic.HEALTH);
        food = f;
        if (p.experienceLevel > xp) Teacher.event("level_up", Config.Topic.ACTIONS);
        xp = p.experienceLevel;

        when("nether", level.dimension() == Level.NETHER, 60, Config.Topic.PLACES);
        when("the_end", level.dimension() == Level.END, 60, Config.Topic.PLACES);
        if (level.dimension() != Level.OVERWORLD) return;

        boolean dark = isNight();
        if (dark != night) Teacher.event(dark ? "night" : "morning", Config.Topic.WEATHER);
        night = dark;
        var biome = level.getBiome(pos);
        Biome.Precipitation falling = biome.value().getPrecipitationAt(pos);
        boolean rain = level.isRaining();
        if (rain != raining && falling != Biome.Precipitation.NONE)
            Teacher.event(!rain ? "rain_stop" : falling == Biome.Precipitation.SNOW ? "snow_start" : "rain_start", Config.Topic.WEATHER);
        raining = rain;
        when("thunder", level.isThundering(), 40, Config.Topic.WEATHER);

        boolean under = pos.getY() < 50 && !level.canSeeSky(pos) && !p.isInWater();
        when("cave", under, 100, Config.Topic.PLACES);
        when("desert", !under && biome.is(Biomes.DESERT), 200, Config.Topic.PLACES);
        when("forest", !under && biome.is(BiomeTags.IS_FOREST), 200, Config.Topic.PLACES);
        when("ocean", biome.is(BiomeTags.IS_OCEAN), 200, Config.Topic.PLACES);
        when("mountain", !under && biome.is(BiomeTags.IS_MOUNTAIN), 200, Config.Topic.PLACES);
        if (age % 40 == 0) when("village", level.getEntitiesOfClass(Villager.class, p.getBoundingBox().inflate(32)).size() > 1, 3, Config.Topic.PLACES);
    }
}
