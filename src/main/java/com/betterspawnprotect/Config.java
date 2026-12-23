package com.betterspawnprotect;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.regex.Pattern;

public final class Config {
    static final int MAX_COORDINATE = 30_000_000;
    static final int MAX_RADIUS = 30_000_000;
    static final int MAX_VIEW_DISTANCE = 128;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Pattern HEX_COLOR = Pattern.compile("#[0-9a-fA-F]{6}");

    String dimension = "minecraft:overworld";
    int centerX = 0;
    int centerZ = 0;
    int radius = 150;
    boolean protectBuild = true;
    boolean blockHostileSpawns = true;
    boolean noDamage = true;
    boolean noHungerLoss = true;
    boolean noExplosions = true;
    boolean particleBorderEnabled = true;
    int borderViewDistance = 18;
    String borderColorHex = "#F59E0B";

    /** Creates the file when missing; an existing file is never rewritten, and invalid content throws. */
    static Config load(Path file) throws IOException {
        if (Files.notExists(file)) {
            Config defaults = new Config();
            defaults.save(file);
            return defaults;
        }
        try {
            return parse(Files.readString(file));
        } catch (CharacterCodingException | JsonParseException | IllegalArgumentException e) {
            throw new IOException("Invalid config " + file + ": " + e.getMessage(), e);
        }
    }

    void save(Path file) throws IOException {
        validate();
        Path target = file.toAbsolutePath();
        Files.createDirectories(target.getParent());
        Path temporary = target.resolveSibling(target.getFileName() + ".tmp");
        try {
            try (FileChannel channel = FileChannel.open(temporary, StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
                ByteBuffer data = StandardCharsets.UTF_8.encode(GSON.toJson(this) + "\n");
                while (data.hasRemaining()) {
                    channel.write(data);
                }
                channel.force(true);
            }
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    /** Inclusive on every edge: radius 150 spans 301 blocks per axis. */
    boolean contains(String dimension, int x, int z) {
        return this.dimension.equals(dimension)
                && Math.abs((long) x - centerX) <= radius
                && Math.abs((long) z - centerZ) <= radius;
    }

    private static Config parse(String json) {
        if (!(JsonParser.parseString(json) instanceof JsonObject root)) {
            throw new IllegalArgumentException("expected a JSON object");
        }
        JsonObject settings = GSON.toJsonTree(new Config()).getAsJsonObject();
        root.asMap().forEach((key, value) -> {
            if (!settings.has(key)) {
                throw invalid(key, "is not a known setting, expected one of " + settings.keySet());
            }
            requireType(key, settings.getAsJsonPrimitive(key), value);
            settings.add(key, value);
        });
        Config config = GSON.fromJson(settings, Config.class);
        config.validate();
        return config;
    }

    private static void requireType(String key, JsonPrimitive expected, JsonElement json) {
        JsonPrimitive value = json instanceof JsonPrimitive primitive ? primitive : null;
        if (expected.isBoolean()) {
            if (value == null || !value.isBoolean()) {
                throw invalid(key, "must be true or false");
            }
        } else if (expected.isString()) {
            if (value == null || !value.isString()) {
                throw invalid(key, "must be text");
            }
        } else if (value == null || !value.isNumber() || !isInt(value)) {
            throw invalid(key, "must be a whole number in range");
        }
    }

    private static boolean isInt(JsonPrimitive value) {
        try {
            value.getAsBigDecimal().intValueExact();
            return true;
        } catch (ArithmeticException | NumberFormatException e) {
            return false;
        }
    }

    private void validate() {
        ResourceLocation id = dimension == null ? null : ResourceLocation.tryParse(dimension);
        if (id == null || !id.toString().equals(dimension)) {
            throw invalid("dimension", "must be a full id such as minecraft:overworld");
        }
        range("centerX", centerX, -MAX_COORDINATE, MAX_COORDINATE);
        range("centerZ", centerZ, -MAX_COORDINATE, MAX_COORDINATE);
        range("radius", radius, 1, MAX_RADIUS);
        range("borderViewDistance", borderViewDistance, 1, MAX_VIEW_DISTANCE);
        if (borderColorHex == null || !HEX_COLOR.matcher(borderColorHex).matches()) {
            throw invalid("borderColorHex", "must look like #F59E0B");
        }
    }

    private static void range(String key, int value, int min, int max) {
        if (value < min || value > max) {
            throw invalid(key, "must be between " + min + " and " + max);
        }
    }

    private static IllegalArgumentException invalid(String key, String problem) {
        return new IllegalArgumentException(key + " " + problem);
    }
}
