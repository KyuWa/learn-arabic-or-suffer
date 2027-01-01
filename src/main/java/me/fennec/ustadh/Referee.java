package me.fennec.ustadh;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import org.slf4j.LoggerFactory;

/**
 * The server side: gives the player who answered what they earned. Runs in the host's game or on a dedicated
 * server. Must not touch client classes. A player can only ever ask for things to happen to themselves.
 */
public final class Referee implements ModInitializer {
    record Effect(Holder<MobEffect> type, int seconds, int level) {
        String key() { return type.getRegisteredName(); }
    }
    static final List<Effect> GOOD = List.of(new Effect(MobEffects.REGENERATION, 10, 1), new Effect(MobEffects.MOVEMENT_SPEED, 45, 1),
            new Effect(MobEffects.DIG_SPEED, 45, 1), new Effect(MobEffects.DAMAGE_BOOST, 45, 0), new Effect(MobEffects.DAMAGE_RESISTANCE, 45, 0),
            new Effect(MobEffects.JUMP, 45, 1), new Effect(MobEffects.NIGHT_VISION, 90, 0), new Effect(MobEffects.ABSORPTION, 60, 0));
    static final List<Effect> BAD = List.of(new Effect(MobEffects.MOVEMENT_SLOWDOWN, 20, 1), new Effect(MobEffects.BLINDNESS, 8, 0),
            new Effect(MobEffects.CONFUSION, 10, 0), new Effect(MobEffects.POISON, 6, 0), new Effect(MobEffects.WEAKNESS, 30, 0),
            new Effect(MobEffects.DIG_SLOWDOWN, 20, 1), new Effect(MobEffects.HUNGER, 20, 1));
    private static final List<EntityType<?>> FRIENDS = List.of(EntityType.COW, EntityType.SHEEP, EntityType.PIG, EntityType.CHICKEN, EntityType.RABBIT);
    private static final int PACK = 5, CROWD = 25;
    private static final ResourceLocation LOST = ResourceLocation.fromNamespaceAndPath("ustadh", "lost_hearts");
    private static final List<EntityType<?>> MONSTERS = List.of(EntityType.ZOMBIE, EntityType.SKELETON, EntityType.SPIDER);

    enum What { EFFECT, MONSTERS, FRIENDS, DAMAGE, HEARTS, HEAL, DEATH, DROP, DELETE }

    record Request(int what, String effect) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("ustadh", "result"));
        static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Request::what, ByteBufCodecs.stringUtf8(64), Request::effect, Request::new);
        @Override public Type<Request> type() { return TYPE; }
    }

    /** The host's choice; always on for a dedicated server. */
    static volatile boolean guestsAllowed = true;
    private static final int MANY = 8, WHILE = 10_000;
    private static final Map<UUID, Deque<Long>> recent = new HashMap<>();

    @Override public void onInitialize() {
        PayloadTypeRegistry.playC2S().register(Request.TYPE, Request.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Request.TYPE, (r, context) -> {
            if (!guestsAllowed || r.what < 0 || r.what >= What.values().length || !fewEnough(context.player().getUUID())) return;
            apply(context.player(), What.values()[r.what], r.effect);
        });
        LoggerFactory.getLogger("ustadh").info("Learn Arabic or Suffer is ready for multiplayer");
    }
    private static boolean fewEnough(UUID id) {
        long now = System.currentTimeMillis();
        recent.values().removeIf(q -> q.isEmpty() || now - q.peekLast() > WHILE);
        Deque<Long> q = recent.computeIfAbsent(id, k -> new ArrayDeque<>());
        while (!q.isEmpty() && now - q.peekFirst() > WHILE) q.removeFirst();
        if (q.size() >= MANY) return false;
        q.add(now);
        return true;
    }

    /** On the server thread. */
    static void apply(ServerPlayer p, What what, String effect) {
        if (!p.isAlive() || p.isSpectator()) return;
        switch (what) {
            case EFFECT -> java.util.stream.Stream.concat(GOOD.stream(), BAD.stream()).filter(e -> e.key().equals(effect)).findFirst()
                    .ifPresent(e -> p.addEffect(new MobEffectInstance(e.type, e.seconds * 20, e.level)));
            case DAMAGE -> p.hurt(p.damageSources().magic(), 6);
            case HEARTS -> { if (p.getMaxHealth() <= 2) p.kill(); else loseHearts(p, lost(p) + 1); }
            case HEAL -> loseHearts(p, 0);
            case DEATH -> p.kill();
            case DROP -> p.getInventory().dropAll();
            case DELETE -> p.getInventory().clearContent();
            case MONSTERS -> spawn(p, MONSTERS);
            case FRIENDS -> {
                // one answer a minute would fill the world with animals
                if (p.serverLevel().getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(32)).size() < CROWD) spawn(p, FRIENDS);
            }
        }
    }
    private static void spawn(ServerPlayer p, List<EntityType<?>> kinds) {
        for (int i = 0; i < PACK; i++) {
            var at = p.blockPosition().offset(p.getRandom().nextInt(9) - 4, 0, p.getRandom().nextInt(9) - 4);
            if (!p.serverLevel().getBlockState(at).isAir()) at = p.blockPosition();
            kinds.get(p.getRandom().nextInt(kinds.size())).spawn(p.serverLevel(), at, MobSpawnType.EVENT);
        }
    }

    /** Hearts taken for good. The game saves them with the player; dying gives them back. */
    private static int lost(ServerPlayer p) {
        var m = p.getAttribute(Attributes.MAX_HEALTH).getModifier(LOST);
        return m == null ? 0 : (int) Math.round(-m.amount() / 2);
    }
    private static void loseHearts(ServerPlayer p, int hearts) {
        var max = p.getAttribute(Attributes.MAX_HEALTH);
        max.removeModifier(LOST);
        if (hearts > 0) max.addPermanentModifier(new AttributeModifier(LOST, -2 * hearts, AttributeModifier.Operation.ADD_VALUE));
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }
}
