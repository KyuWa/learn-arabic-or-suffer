package me.fennec.ustadh;

import com.google.gson.Gson;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

public final class Phrasebook {
    private static final class Raw {
        Map<String, Entry> phrases;
        Map<String, String> items;
        Map<String, String> entities;
    }
    private record Entry(String ar, String tr, String en, String icon, String verb) {}

    public static final Map<String, Phrase> ALL = new LinkedHashMap<>();
    /** Milliseconds of the recordings, normal and slow. */
    static final Map<String, int[]> LENGTHS = new LinkedHashMap<>();
    private static Map<String, String> items = Map.of(), entities = Map.of();

    static void load() {
        try (var in = new InputStreamReader(Phrasebook.class.getResourceAsStream("/assets/ustadh/phrases.json"), StandardCharsets.UTF_8)) {
            Raw raw = new Gson().fromJson(in, Raw.class);
            raw.phrases.forEach((id, e) -> ALL.put(id, new Phrase(id, e.verb, e.ar, e.tr, e.en, e.icon)));
            try (var more = new InputStreamReader(Phrasebook.class.getResourceAsStream("/assets/ustadh/lengths.json"), StandardCharsets.UTF_8)) {
                LENGTHS.putAll(new Gson().fromJson(more, new com.google.gson.reflect.TypeToken<Map<String, int[]>>() { }));
            }
            items = raw.items;
            entities = raw.entities;
        } catch (Exception e) {
            throw new IllegalStateException("Learn Arabic or Suffer could not read its phrases", e);
        }
    }

    private static String lookup(Map<String, String> map, ResourceLocation id) {
        return id.getNamespace().equals("minecraft") ? map.get(id.getPath()) : null;
    }
    public static String word(Item item) { return lookup(items, BuiltInRegistries.ITEM.getKey(item)); }
    public static String word(Block block) { return lookup(items, BuiltInRegistries.BLOCK.getKey(block)); }
    public static String word(EntityType<?> type) { return lookup(entities, BuiltInRegistries.ENTITY_TYPE.getKey(type)); }

    /** The first of these verbs that exists for the word, or null. */
    public static Phrase find(String word, String... verbs) {
        if (word != null) for (String v : verbs) {
            Phrase p = ALL.get(v + "." + word);
            if (p != null) return p;
        }
        return null;
    }
}
