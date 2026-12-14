package com.example.thaiblockhunt;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** แปลงบล็อก -> ชื่อไทย -> พยัญชนะตัวแรก (ข้าม เ แ โ ใ ไ) */
public final class ThaiNames {
    private static final Map<Block, String> CACHE = new HashMap<>();
    private static List<String> pool = new ArrayList<>();
    private static Map<String, String> names = new HashMap<>();
    private static boolean loaded = false;

    public static synchronized void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        try {
            Path file = FMLPaths.CONFIGDIR.get().resolve("thaiblockhunt_names.json");
            if (!Files.exists(file)) {
                try (InputStream in = ThaiNames.class.getResourceAsStream("/data/thaiblockhunt/thai_names.json")) {
                    Files.copy(in, file);
                }
            }
            try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                Map<String, String> m = new Gson().fromJson(r, new TypeToken<Map<String, String>>() {}.getType());
                if (m != null) names = m;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        Map<String, Integer> count = new HashMap<>();
        for (String n : names.values()) {
            String c = initialOf(n);
            if (!c.isEmpty()) count.merge(c, 1, Integer::sum);
        }
        pool = new ArrayList<>();
        count.forEach((k, v) -> { if (v >= 2) pool.add(k); });
        Collections.sort(pool);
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
        ensureLoaded();
        return CACHE.computeIfAbsent(b, k -> {
            String n = names.get(BuiltInRegistries.BLOCK.getKey(k).toString());
            return n == null ? "" : initialOf(n);
        });
    }

    public static boolean isSafe(Block b, String letter) {
        return initialOf(b).equals(letter);
    }

    public static String randomLetter(Random r) {
        ensureLoaded();
        return pool.isEmpty() ? "ก" : pool.get(r.nextInt(pool.size()));
    }
}
