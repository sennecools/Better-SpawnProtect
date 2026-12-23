package com.betterspawnprotect;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandsTest {
    private final CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
    private final List<String> messages = new ArrayList<>();
    @TempDir
    private Path folder;
    private Path path;
    private Config active;
    private Commands commands;

    private CommandSourceStack source(int permissionLevel, Vec3 position) {
        CommandSource output = new CommandSource() {
            @Override
            public void sendSystemMessage(Component message) {
                messages.add(message.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        return new CommandSourceStack(output, position, Vec2.ZERO, null, permissionLevel, "test",
                Component.literal("test"), null, null);
    }

    private int run(String command) throws CommandSyntaxException {
        return dispatcher.execute("spawnprotect " + command, source(2, Vec3.ZERO));
    }

    @BeforeEach
    void register() throws IOException {
        path = folder.resolve("betterspawnprotect.json");
        active = Config.load(path);
        commands = new Commands(() -> path, () -> active, next -> active = next);
        commands.register(dispatcher);
    }

    @Test
    void registersTheWholeTreeForOperatorsOnly() {
        CommandNode<CommandSourceStack> root = dispatcher.getRoot().getChild("spawnprotect");

        assertEquals(Set.of("info", "reload", "setradius", "setcenter"),
                root.getChildren().stream().map(CommandNode::getName).collect(Collectors.toSet()));
        assertFalse(root.canUse(source(1, Vec3.ZERO)));
        assertTrue(root.canUse(source(2, Vec3.ZERO)));
    }

    @Test
    void infoShowsTheActiveSettings() throws CommandSyntaxException {
        active.centerX = -5;
        active.centerZ = 12;
        active.noDamage = false;

        assertEquals(1, run("info"));

        assertEquals(List.of(
                "Spawn protection: minecraft:overworld, center -5 12, radius 150",
                "Build protection: on",
                "Hostile spawn blocking: on",
                "Damage protection: off",
                "Hunger protection: on",
                "Explosion protection: on",
                "Particle border: on, #F59E0B, visible within 18 blocks"), messages);
    }

    @Test
    void reloadActivatesTheFile() throws Exception {
        Files.writeString(path, "{\"radius\": 42, \"noExplosions\": false}");

        assertEquals(1, run("reload"));

        assertEquals(42, active.radius);
        assertFalse(active.noExplosions);
    }

    @Test
    void setRadiusSavesAndActivates() throws Exception {
        Config before = active;

        assertEquals(1, run("setradius 64"));

        assertEquals(64, active.radius);
        assertEquals(64, Config.load(path).radius);
        assertNotSame(before, active);
        assertEquals(150, before.radius);
        assertEquals(List.of("Spawn protection radius set to 64."), messages);
    }

    @ParameterizedTest
    @ValueSource(strings = {"setradius", "setradius 0", "setradius -5", "setradius 30000001", "setradius 1.5",
            "setradius big"})
    void invalidRadiusChangesNothing(String command) throws IOException {
        Config before = active;
        String file = Files.readString(path);

        assertThrows(CommandSyntaxException.class, () -> run(command));

        assertSame(before, active);
        assertEquals(file, Files.readString(path));
    }

    @Test
    void setCenterUsesTheBlockTheSourceStandsIn() throws Exception {
        assertEquals(1, commands.setCenter(source(2, new Vec3(12.9, 70, -0.5)), "minecraft:the_nether"));

        for (Config config : List.of(active, Config.load(path))) {
            assertEquals("minecraft:the_nether", config.dimension);
            assertEquals(12, config.centerX);
            assertEquals(-1, config.centerZ);
            assertEquals(150, config.radius);
        }
        assertEquals(List.of("Spawn protection center set to 12 -1 in minecraft:the_nether."), messages);
    }

    @Test
    void setCenterOutsideTheWorldChangesNothing() throws IOException {
        Config before = active;
        String file = Files.readString(path);

        assertThrows(CommandSyntaxException.class,
                () -> commands.setCenter(source(2, new Vec3(30_000_001, 70, 0)), "minecraft:overworld"));

        assertSame(before, active);
        assertEquals(file, Files.readString(path));
    }

    @Test
    void editsKeepHandEditsThatWereNotReloaded() throws Exception {
        Files.writeString(path, "{\"borderColorHex\": \"#112233\", \"noHungerLoss\": false}");

        run("setradius 30");

        assertEquals(30, active.radius);
        assertEquals("#112233", active.borderColorHex);
        assertFalse(Config.load(path).noHungerLoss);
    }

    @ParameterizedTest
    @ValueSource(strings = {"reload", "setradius 20"})
    void brokenFileIsReportedAndNeverOverwritten(String command) throws IOException {
        Config before = active;
        Files.writeString(path, "{ broken");

        CommandSyntaxException error = assertThrows(CommandSyntaxException.class, () -> run(command));

        assertTrue(error.getMessage().contains("Invalid config"));
        assertSame(before, active);
        assertEquals("{ broken", Files.readString(path));
    }
}
