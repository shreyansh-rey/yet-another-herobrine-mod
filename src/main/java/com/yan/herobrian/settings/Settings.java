package com.yan.herobrian.settings;

import com.yan.herobrian.devtools.Debug;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;

public final class Settings {

    public static final int CHUNKS_MIN = 4;
    public static final int CHUNKS_MAX = 64;
    private static final int CHUNKS_DEFAULT = 4;

    private static final String FILE = "herobrian.properties";
    private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve(FILE);

    private static Difficulty difficulty = Difficulty.STANDARD;
    private static TargetMobs targetMobs = TargetMobs.HOSTILE_MOBS;
    private static TargetPlayer targetPlayer = TargetPlayer.ON_SIGHT;
    private static DetectionMode detectionMode = DetectionMode.DETECTION_RADIUS;
    private static int detectionChunks = CHUNKS_DEFAULT;

    private static final Set<String> disabledBiomes = new HashSet<>();
    private static final Set<String> disabledStructures = new HashSet<>();

    static {
        load();
    }

    private Settings() {}

    public static Difficulty difficulty() {
        return difficulty;
    }

    public static void setDifficulty(Difficulty value) {
        difficulty = value;
        save();
    }

    public static TargetMobs targetMobs() {
        return targetMobs;
    }

    public static void setTargetMobs(TargetMobs value) {
        targetMobs = value;
        save();
    }

    public static TargetPlayer targetPlayer() {
        return targetPlayer;
    }

    public static void setTargetPlayer(TargetPlayer value) {
        targetPlayer = value;
        save();
    }

    public static DetectionMode detectionMode() {
        return detectionMode;
    }

    public static void setDetectionMode(DetectionMode value) {
        detectionMode = value;
        save();
    }

    public static int detectionChunks() {
        return detectionChunks;
    }

    public static void setDetectionChunks(int value) {
        detectionChunks = clampChunks(value);
        save();
    }

    public static int detectionRadiusBlocks() {
        return detectionChunks * 16;
    }

    public static boolean isBiomeEnabled(String id) {
        return !disabledBiomes.contains(id);
    }

    public static void setBiomeEnabled(String id, boolean on) {
        if (on) disabledBiomes.remove(id);
        else disabledBiomes.add(id);
        save();
    }

    public static boolean isStructureEnabled(String id) {
        return !disabledStructures.contains(id);
    }

    public static void setStructureEnabled(String id, boolean on) {
        if (on) disabledStructures.remove(id);
        else disabledStructures.add(id);
        save();
    }

    private static int clampChunks(int value) {
        return Math.max(CHUNKS_MIN, Math.min(CHUNKS_MAX, value));
    }

    private static void load() {
        if (!Files.exists(PATH)) return;

        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(PATH)) {
            p.load(in);
        } catch (IOException e) {
            Debug.LogWarning("settings load failed: " + e.getMessage());
            return;
        }

        difficulty = parseEnum(p, "difficulty", Difficulty.class, difficulty);
        targetMobs = parseEnum(p, "targetMobs", TargetMobs.class, targetMobs);
        targetPlayer = parseEnum(p, "targetPlayer", TargetPlayer.class, targetPlayer);
        detectionMode = parseEnum(p, "detectionMode", DetectionMode.class, detectionMode);
        detectionChunks = parseChunks(p.getProperty("detectionChunks"));

        disabledBiomes.clear();
        disabledBiomes.addAll(parseList(p.getProperty("disabledBiomes")));
        disabledStructures.clear();
        disabledStructures.addAll(parseList(p.getProperty("disabledStructures")));
    }

    private static void save() {
        Properties p = new Properties();
        p.setProperty("difficulty", difficulty.name());
        p.setProperty("targetMobs", targetMobs.name());
        p.setProperty("targetPlayer", targetPlayer.name());
        p.setProperty("detectionMode", detectionMode.name());
        p.setProperty("detectionChunks", Integer.toString(detectionChunks));
        p.setProperty("disabledBiomes", String.join(",", new TreeSet<>(disabledBiomes)));
        p.setProperty("disabledStructures", String.join(",", new TreeSet<>(disabledStructures)));

        try {
            Files.createDirectories(PATH.getParent());
            try (OutputStream out = Files.newOutputStream(PATH)) {
                p.store(out, "Herobrian settings");
            }
        } catch (IOException e) {
            Debug.LogWarning("settings save failed: " + e.getMessage());
        }
    }

    private static <E extends Enum<E>> E parseEnum(Properties p, String key, Class<E> type, E fallback) {
        try {
            return Enum.valueOf(type, p.getProperty(key, fallback.name()));
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    private static int parseChunks(String raw) {
        if (raw == null) return CHUNKS_DEFAULT;
        try {
            return clampChunks(Integer.parseInt(raw.trim()));
        } catch (NumberFormatException e) {
            return CHUNKS_DEFAULT;
        }
    }

    private static Set<String> parseList(String raw) {
        Set<String> out = new HashSet<>();
        if (raw == null) return out;
        for (String part : raw.split(",")) {
            String s = part.trim();
            if (!s.isEmpty()) out.add(s);
        }
        return out;
    }
}