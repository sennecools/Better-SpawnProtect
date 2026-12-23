package com.betterspawnprotect;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigTest {
    private static final String OVERWORLD = "minecraft:overworld";

    @TempDir
    private Path folder;

    private Config load(String json) throws IOException {
        Path file = folder.resolve("betterspawnprotect.json");
        Files.writeString(file, json);
        return Config.load(file);
    }

    private String rejection(String json) {
        return assertThrows(IOException.class, () -> load(json)).getMessage();
    }

    private static void assertDefaults(Config config) {
        assertEquals(OVERWORLD, config.dimension);
        assertEquals(0, config.centerX);
        assertEquals(0, config.centerZ);
        assertEquals(150, config.radius);
        assertEquals(18, config.borderViewDistance);
        assertEquals("#F59E0B", config.borderColorHex);
        assertTrue(config.protectBuild);
        assertTrue(config.blockHostileSpawns);
        assertTrue(config.noDamage);
        assertTrue(config.noHungerLoss);
        assertTrue(config.noExplosions);
        assertTrue(config.particleBorderEnabled);
    }

    @Test
    void createsDefaultsWhenMissing() throws IOException {
        Path file = folder.resolve("config/betterspawnprotect.json");

        assertDefaults(Config.load(file));

        JsonObject written = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        assertEquals(Set.of("dimension", "centerX", "centerZ", "radius", "protectBuild", "blockHostileSpawns",
                "noDamage", "noHungerLoss", "noExplosions", "particleBorderEnabled", "borderViewDistance",
                "borderColorHex"), written.keySet());
        assertDefaults(Config.load(file));
    }

    @Test
    void readsEverySetting() throws IOException {
        Config config = load("""
                {"dimension": "minecraft:the_nether", "centerX": -40, "centerZ": 75, "radius": 9,
                 "protectBuild": false, "blockHostileSpawns": false, "noDamage": false, "noHungerLoss": false,
                 "noExplosions": false, "particleBorderEnabled": false, "borderViewDistance": 32,
                 "borderColorHex": "#00ffAA"}""");

        assertEquals("minecraft:the_nether", config.dimension);
        assertEquals(-40, config.centerX);
        assertEquals(75, config.centerZ);
        assertEquals(9, config.radius);
        assertEquals(32, config.borderViewDistance);
        assertEquals("#00ffAA", config.borderColorHex);
        assertFalse(config.protectBuild);
        assertFalse(config.blockHostileSpawns);
        assertFalse(config.noDamage);
        assertFalse(config.noHungerLoss);
        assertFalse(config.noExplosions);
        assertFalse(config.particleBorderEnabled);
    }

    @Test
    void missingSettingsKeepDefaultsAndTheFileIsNotRewritten() throws IOException {
        String json = "{\"radius\": 20}";

        Config config = load(json);

        assertEquals(20, config.radius);
        config.radius = 150;
        assertDefaults(config);
        assertEquals(json, Files.readString(folder.resolve("betterspawnprotect.json")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "[]", "null", "5", "{ broken", "{\"radius\": 5} extra"})
    void rejectsAnythingButOneObject(String json) {
        assertTrue(rejection(json).startsWith("Invalid config "));
    }

    @Test
    void rejectsUnknownSettings() {
        assertTrue(rejection("{\"raduis\": 20}").contains("raduis is not a known setting"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            radius                | "150"
            radius                | 1.5
            radius                | null
            radius                | [5]
            radius                | 3000000000
            centerX               | true
            centerZ               | {}
            borderViewDistance    | "18"
            protectBuild          | "true"
            blockHostileSpawns    | 1
            noDamage              | null
            noHungerLoss          | "no"
            noExplosions          | []
            particleBorderEnabled | 0
            dimension             | 5
            dimension             | null
            borderColorHex        | 16096779
            borderColorHex        | null
            """)
    void rejectsWrongTypes(String key, String value) {
        assertTrue(rejection("{\"" + key + "\": " + value + "}").contains(key + " must be"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            radius             | 0
            radius             | -1
            radius             | 30000001
            centerX            | 30000001
            centerZ            | -30000001
            borderViewDistance | 0
            borderViewDistance | 129
            dimension          | ""
            dimension          | "overworld"
            dimension          | "Minecraft:Overworld"
            dimension          | "minecraft:the end"
            borderColorHex     | ""
            borderColorHex     | "F59E0B"
            borderColorHex     | "#F59"
            borderColorHex     | "#F59E0B00"
            borderColorHex     | "#GGGGGG"
            """)
    void rejectsInvalidValues(String key, String value) {
        assertTrue(rejection("{\"" + key + "\": " + value + "}").contains(key + " must"));
    }

    @Test
    void acceptsTheLimits() throws IOException {
        Config low = load("{\"radius\": 1, \"centerX\": -30000000, \"borderViewDistance\": 1}");
        Config high = load("{\"radius\": 30000000, \"centerX\": 30000000, \"borderViewDistance\": 128}");

        assertEquals(List.of(1, -30_000_000, 1), List.of(low.radius, low.centerX, low.borderViewDistance));
        assertEquals(List.of(30_000_000, 30_000_000, 128), List.of(high.radius, high.centerX, high.borderViewDistance));
    }

    @Test
    void rejectsTextThatIsNotUtf8() throws IOException {
        Path file = folder.resolve("binary.json");
        Files.write(file, new byte[]{(byte) 0xC3, (byte) 0x28});

        assertTrue(assertThrows(IOException.class, () -> Config.load(file)).getMessage().contains("binary.json"));
    }

    @Test
    void saveReplacesTheFileAndLeavesNoTemporaryFile() throws IOException {
        Path file = folder.resolve("betterspawnprotect.json");
        Config config = Config.load(file);
        config.dimension = "minecraft:the_end";
        config.centerX = -12;
        config.noDamage = false;

        config.save(file);

        Config saved = Config.load(file);
        assertEquals("minecraft:the_end", saved.dimension);
        assertEquals(-12, saved.centerX);
        assertFalse(saved.noDamage);
        try (Stream<Path> files = Files.list(folder)) {
            assertEquals(List.of(file), files.toList());
        }
    }

    @Test
    void saveRefusesInvalidSettingsAndKeepsTheFile() throws IOException {
        Path file = folder.resolve("betterspawnprotect.json");
        Config config = Config.load(file);
        String before = Files.readString(file);
        config.radius = 0;

        assertThrows(IllegalArgumentException.class, () -> config.save(file));

        assertEquals(before, Files.readString(file));
    }

    @ParameterizedTest
    @CsvSource({
            "10, -20, true",
            "13, -17, true",
            "7, -23, true",
            "13, -23, true",
            "7, -17, true",
            "14, -20, false",
            "6, -20, false",
            "10, -16, false",
            "10, -24, false",
            "14, -24, false"
    })
    void zoneIsAnInclusiveSquareAroundTheCenter(int x, int z, boolean inside) {
        Config config = new Config();
        config.centerX = 10;
        config.centerZ = -20;
        config.radius = 3;

        assertEquals(inside, config.contains(OVERWORLD, x, z));
    }

    @Test
    void zoneOnlyCoversItsOwnDimension() {
        Config config = new Config();

        assertTrue(config.contains(OVERWORLD, 0, 0));
        assertFalse(config.contains("minecraft:the_nether", 0, 0));
    }

    @Test
    void zoneDoesNotOverflowAtExtremeCoordinates() {
        Config config = new Config();
        config.centerX = Config.MAX_COORDINATE;
        config.centerZ = -Config.MAX_COORDINATE;

        assertFalse(config.contains(OVERWORLD, Integer.MIN_VALUE, -Config.MAX_COORDINATE));
        assertFalse(config.contains(OVERWORLD, Config.MAX_COORDINATE, Integer.MAX_VALUE));
        assertTrue(config.contains(OVERWORLD, Config.MAX_COORDINATE + 150, -Config.MAX_COORDINATE - 150));
    }
}
