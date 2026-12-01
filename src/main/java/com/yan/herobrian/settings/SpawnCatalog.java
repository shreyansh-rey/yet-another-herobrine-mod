package com.yan.herobrian.settings;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.yan.herobrian.devtools.Debug;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public final class SpawnCatalog {

    private static final String BIOMES = "/herobrian/spawn/biomes.json";
    private static final String STRUCTURES = "/herobrian/spawn/structures.json";

    private static final List<String> biomes = load(BIOMES);
    private static final List<String> structures = load(STRUCTURES);

    private SpawnCatalog() {}

    public static List<String> biomes() {
        return biomes;
    }

    public static List<String> structures() {
        return structures;
    }

    public static String label(String id) {
        String path = id.substring(id.indexOf(':') + 1);
        StringBuilder sb = new StringBuilder();
        for (String word : path.split("_")) {
            if (word.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return sb.toString();
    }

    private static List<String> load(String resource) {
        try (InputStream in = SpawnCatalog.class.getResourceAsStream(resource)) {
            if (in == null) {
                Debug.LogWarning("spawn catalog missing: " + resource);
                return List.of();
            }
            List<String> out = new ArrayList<>();
            JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                    .getAsJsonObject()
                    .getAsJsonArray("values")
                    .forEach((JsonElement e) -> out.add(e.getAsString()));
            return List.copyOf(out);
        } catch (IOException | RuntimeException e) {
            Debug.LogWarning("spawn catalog load failed: " + resource + " | " + e.getMessage());
            return List.of();
        }
    }
}