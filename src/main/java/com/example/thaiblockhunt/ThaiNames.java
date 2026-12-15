package com.example.thaiblockhunt;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Builds a Thai name for EVERY vanilla block by composing its registry ID with a Thai word list
 * (e.g. red_nether_bricks -> อิฐ + เนเธอร์ + สีแดง). Individual blocks can be overridden in
 * config/thaiblockhunt_overrides.json. The hunt letter is the first Thai consonant of the name
 * (leading vowels เ แ โ ใ ไ are skipped).
 */
public final class ThaiNames {
    private static final Map<Block, String> NAMES = new ConcurrentHashMap<>();
    private static final Map<Block, String> INITIALS = new ConcurrentHashMap<>();
    private static Map<String, String> colors = new HashMap<>(), woods = new HashMap<>(), words = new HashMap<>();
    private static Map<String, String> overrides = new HashMap<>();
    private static Set<String> needWoodPrefix = new HashSet<>();
    private static List<String> pool = new ArrayList<>();
    private static boolean loaded = false, poolBuilt = false;

    private static final int MIN_BLOCKS_PER_LETTER = 6;

    public static synchronized void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        try (InputStream in = ThaiNames.class.getResourceAsStream("/data/thaiblockhunt/thai_tokens.json");
             Reader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
            colors = toMap(o.getAsJsonObject("colors"));
            woods = toMap(o.getAsJsonObject("woods"));
            words = toMap(o.getAsJsonObject("words"));
            for (JsonElement e : (JsonArray) o.get("headsNeedWoodPrefix")) needWoodPrefix.add(e.getAsString());
        } catch (Exception e) {
            e.printStackTrace();
        }
        try {
            Path file = FMLPaths.CONFIGDIR.get().resolve("thaiblockhunt_overrides.json");
            if (!Files.exists(file)) Files.writeString(file, "{\n}\n", StandardCharsets.UTF_8);
            try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                Map<String, String> m = new Gson().fromJson(r, new TypeToken<Map<String, String>>() {}.getType());
                if (m != null) overrides = m;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static Map<String, String> toMap(JsonObject o) {
        Map<String, String> m = new HashMap<>();
        for (Map.Entry<String, JsonElement> e : o.entrySet()) m.put(e.getKey(), e.getValue().getAsString());
        return m;
    }

    /** Compose a Thai name from a vanilla block path. Returns null if a word is unknown. */
    static String compose(String path) {
        List<String> toks = new ArrayList<>(Arrays.asList(path.split("_")));
        String prefix = "";
        if (toks.get(0).equals("potted") && toks.size() > 1) { prefix = "กระถาง"; toks.remove(0); }
        String last = toks.get(toks.size() - 1);
        if (toks.contains("wall") && (last.equals("sign") || last.equals("banner") || last.equals("head")
                || last.equals("skull") || last.equals("torch") || last.equals("fan"))) toks.remove("wall");

        List<String> parts = new ArrayList<>();
        int i = 0;
        while (i < toks.size()) {
            String hit = null; int len = 0;
            for (int n = Math.min(4, toks.size() - i); n >= 1; n--) {
                String key = String.join("_", toks.subList(i, i + n));
                if (colors.containsKey(key) || woods.containsKey(key) || words.containsKey(key)) { hit = key; len = n; break; }
            }
            if (hit == null) return null;
            parts.add(hit);
            i += len;
        }
        Collections.reverse(parts);
        boolean mai = needWoodPrefix.contains(parts.get(0)) && parts.stream().anyMatch(woods::containsKey);
        StringBuilder sb = new StringBuilder(prefix);
        for (String p : parts) {
            if (colors.containsKey(p)) sb.append("สี").append(colors.get(p));
            else if (woods.containsKey(p)) sb.append(mai ? "ไม้" : "").append(woods.get(p));
            else sb.append(words.get(p));
        }
        return sb.toString();
    }

    /** Blocks nobody can realistically stand on / hold; they don't count when choosing a letter. */
    static boolean technical(String p) {
        return p.equals("air") || p.endsWith("_air") || p.startsWith("potted_") || p.contains("wall_sign")
                || p.contains("wall_hanging_sign") || p.contains("wall_banner") || p.contains("wall_torch")
                || p.contains("wall_head") || p.contains("wall_skull") || p.contains("wall_fan")
                || p.endsWith("_plant") || p.endsWith("_crop") || p.startsWith("attached_") || p.endsWith("_cauldron")
                || p.endsWith("_stem") && (p.contains("melon") || p.contains("pumpkin"))
                || Set.of("water", "lava", "fire", "soul_fire", "moving_piston", "piston_head", "tripwire",
                "bubble_column", "nether_portal", "end_portal", "end_gateway", "frosted_ice", "bedrock", "barrier",
                "light", "structure_void", "structure_block", "jigsaw", "command_block", "chain_command_block",
                "repeating_command_block", "redstone_wire", "cake", "candle_cake", "spawner").contains(p)
                || p.endsWith("_candle_cake");
    }

    public static String nameOf(Block b) {
        ensureLoaded();
        String v = NAMES.computeIfAbsent(b, k -> {
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(k);
            String o = overrides.get(id.toString());
            if (o != null) return o;
            if (!id.getNamespace().equals("minecraft")) return "";
            String c = compose(id.getPath());
            return c == null ? "" : c;
        });
        return v.isEmpty() ? null : v;
    }

    public static String initialOf(String name) {
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if ("เแโใไ".indexOf(c) >= 0 || Character.isWhitespace(c)) continue;
            if (c >= 'ก' && c <= 'ฮ') return String.valueOf(c);
            return "";
        }
        return "";
    }

    public static String initialOf(Block b) {
        return INITIALS.computeIfAbsent(b, k -> {
            String n = nameOf(k);
            return n == null ? "" : initialOf(n);
        });
    }

    public static boolean isSafe(Block b, String letter) {
        return initialOf(b).equals(letter);
    }

    private static synchronized void buildPool() {
        if (poolBuilt) return;
        ensureLoaded();
        Map<String, Integer> count = new HashMap<>();
        for (Block b : BuiltInRegistries.BLOCK) {
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(b);
            if (id.getNamespace().equals("minecraft") && technical(id.getPath())) continue;
            String c = initialOf(b);
            if (!c.isEmpty()) count.merge(c, 1, Integer::sum);
        }
        pool = new ArrayList<>();
        count.forEach((k, v) -> { if (v >= MIN_BLOCKS_PER_LETTER) pool.add(k); });
        Collections.sort(pool);
        poolBuilt = true;
    }

    public static String randomLetter(Random r) {
        buildPool();
        return pool.isEmpty() ? "ก" : pool.get(r.nextInt(pool.size()));
    }
}
