package me.fennec.ustadh;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

/** Asks for rewards and punishments: directly in your own world, over the network if the host has the mod, else nothing happens. */
final class Consequence {
    enum Link { OWN_WORLD, HOST_HAS_MOD, TALK_ONLY }

    static Link link() {
        if (Minecraft.getInstance().getSingleplayerServer() != null) return Link.OWN_WORLD;
        return Minecraft.getInstance().getConnection() != null && ClientPlayNetworking.canSend(Referee.Request.TYPE) ? Link.HOST_HAS_MOD : Link.TALK_ONLY;
    }

    private static void ask(Referee.What what, String effect) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        switch (link()) {
            case TALK_ONLY -> { }
            case HOST_HAS_MOD -> ClientPlayNetworking.send(new Referee.Request(what.ordinal(), effect));
            case OWN_WORLD -> {
                var server = mc.getSingleplayerServer();
                var id = mc.player.getUUID();
                server.execute(() -> {
                    var p = server.getPlayerList().getPlayer(id);
                    if (p != null) Referee.apply(p, what, effect);
                });
            }
        }
    }
    private static void effect(List<Referee.Effect> all) {
        List<Referee.Effect> from = all.stream().filter(e -> !Config.get.effectsOff.contains(e.key())).toList();
        if (!from.isEmpty()) ask(Referee.What.EFFECT, from.get(ThreadLocalRandom.current().nextInt(from.size())).key());
    }

    /** Two different good effects, or friendly animals when wrong answers bring monsters. */
    static void right() {
        if (!Config.get.reward) return;
        if (Config.get.penalty == Config.Penalty.MONSTERS) { ask(Referee.What.FRIENDS, ""); return; }
        List<Referee.Effect> from = new java.util.ArrayList<>(Referee.GOOD.stream().filter(e -> !Config.get.effectsOff.contains(e.key())).toList());
        java.util.Collections.shuffle(from);
        from.stream().limit(2).forEach(e -> ask(Referee.What.EFFECT, e.key()));
    }
    static void healHearts() { ask(Referee.What.HEAL, ""); }
    static void wrong() {
        switch (Config.get.penalty) {
            case NONE -> { }
            case DEBUFF -> effect(Referee.BAD);
            case DAMAGE -> ask(Referee.What.DAMAGE, "");
            case HEARTS -> ask(Referee.What.HEARTS, "");
            case DEATH -> ask(Referee.What.DEATH, "");
            case MONSTERS -> ask(Referee.What.MONSTERS, "");
        }
    }
    static void angry() {
        switch (Config.get.angry) {
            case DROP -> ask(Referee.What.DROP, "");
            case DELETE -> ask(Referee.What.DELETE, "");
            case OFF -> { }
        }
    }
}
