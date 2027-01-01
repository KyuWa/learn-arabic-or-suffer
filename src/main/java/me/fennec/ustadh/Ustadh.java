package me.fennec.ustadh;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public final class Ustadh implements ClientModInitializer {
    static KeyMapping talk, latin, mute, guide, settings, slow, words;

    private static KeyMapping key(String name, int code) {
        return KeyBindingHelper.registerKeyBinding(new KeyMapping("key.ustadh." + name, InputConstants.Type.KEYSYM, code, "key.categories.ustadh"));
    }

    @Override public void onInitializeClient() {
        Phrasebook.load();
        Letters.load();
        Config.load();
        Watcher.register();
        settings = key("settings", GLFW.GLFW_KEY_I);
        slow = key("slow", GLFW.GLFW_KEY_K);
        words = key("words", GLFW.GLFW_KEY_J);
        mute = key("mute", GLFW.GLFW_KEY_M);
        guide = key("guide", GLFW.GLFW_KEY_U);
        KeyMapping name = key("name", GLFW.GLFW_KEY_V), toggle = key("toggle", GLFW.GLFW_KEY_N), exam = key("exam", GLFW.GLFW_KEY_UNKNOWN);
        talk = key("talk", GLFW.GLFW_KEY_B);
        latin = key("latin", GLFW.GLFW_KEY_RIGHT_SHIFT);

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            Watcher.tick(mc);
            if (mc.player == null) return;
            Teacher.tick();
            Voice.tick();
            Quiz.tick(mc);
            while (settings.consumeClick()) mc.setScreen(new SettingsScreen(null));
            while (exam.consumeClick()) if (!Exam.start()) tell(mc, "Play a little longer first: the exam asks about phrases you have heard.");
            if (!Config.get.guideSeen && Config.get.enabled && mc.screen == null && mc.getOverlay() == null && mc.player.tickCount > 60) mc.setScreen(new GuideScreen(null));
            while (guide.consumeClick()) mc.setScreen(new GuideScreen(null));
            while (mute.consumeClick()) { Config.get.muted = !Config.get.muted; if (Config.get.muted) Teacher.hush(); tell(mc, "Teacher's sound: " + (Config.get.muted ? "off" : "on")); Config.save(); }
            while (words.consumeClick()) mc.setScreen(new WordsScreen(null));
            while (toggle.consumeClick()) { Config.get.enabled = !Config.get.enabled; tell(mc, "Arabic teacher: " + (Config.get.enabled ? "on" : "off")); Config.save(); }
            while (slow.consumeClick()) { Config.get.slow = !Config.get.slow; tell(mc, "Arabic speech: " + (Config.get.slow ? "slow" : "normal")); Config.save(); }
            while (name.consumeClick()) {
                Phrase p = Watcher.lookedAt(mc);
                if (p != null) Teacher.speak(p); else tell(mc, "The teacher has no word for this yet.");
            }
        });
        HudRenderCallback.EVENT.register((g, delta) -> Hud.render(g));
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
            if (!Config.get.tooltips || stack.isEmpty()) return;
            Phrase p = Phrasebook.find(Phrasebook.word(stack.getItem()), "this");
            if (p == null) return;
            String ar = p.ar().substring(p.ar().indexOf(' ') + 1), tr = p.latin().substring(p.latin().indexOf(' ') + 1);
            lines.add(Math.min(1, lines.size()), Component.empty().append(Component.literal(tr + "  ").withStyle(ChatFormatting.GRAY)).append(Component.literal(ar).withStyle(ChatFormatting.AQUA)));
        });
        ClientPlayConnectionEvents.JOIN.register((h, s, mc) -> { Config.choose(); Teacher.reset(); Quiz.postpone(); Exam.schedule(); });
        ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> Config.save());
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> Config.save());
    }
    static void chat(String text) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> { if (mc.player != null) mc.player.displayClientMessage(Component.literal("[Teacher] " + text).withStyle(ChatFormatting.GOLD), false); });
    }
    private static void tell(Minecraft mc, String text) { mc.player.displayClientMessage(Component.literal(text), true); }
}
