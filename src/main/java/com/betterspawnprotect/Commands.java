package com.betterspawnprotect;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/** The /spawnprotect command. */
public final class Commands {
    private static final int OP_LEVEL = 2;
    private static final DynamicCommandExceptionType FAILED =
            new DynamicCommandExceptionType(problem -> Component.literal(String.valueOf(problem)));

    private final Supplier<Path> path;
    private final Supplier<Config> active;
    private final Consumer<Config> replace;

    public Commands() {
        this(BetterSpawnProtect::path, BetterSpawnProtect::config, BetterSpawnProtect::replace);
    }

    Commands(Supplier<Path> path, Supplier<Config> active, Consumer<Config> replace) {
        this.path = path;
        this.active = active;
        this.replace = replace;
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(literal("spawnprotect")
                .requires(source -> source.hasPermission(OP_LEVEL))
                .then(literal("info")
                        .executes(context -> info(context.getSource())))
                .then(literal("reload")
                        .executes(context -> reload(context.getSource())))
                .then(literal("setradius")
                        .then(argument("blocks", IntegerArgumentType.integer(1, Config.MAX_RADIUS))
                                .executes(context -> setRadius(context.getSource(),
                                        IntegerArgumentType.getInteger(context, "blocks")))))
                .then(literal("setcenter")
                        .executes(context -> setCenter(context.getSource(),
                                context.getSource().getLevel().dimension().location().toString()))));
    }

    private int info(CommandSourceStack source) {
        for (String line : describe(active.get())) {
            source.sendSuccess(() -> Component.literal(line), false);
        }
        return 1;
    }

    static List<String> describe(Config config) {
        return List.of(
                "Spawn protection: " + config.dimension + ", center " + config.centerX + " " + config.centerZ
                        + ", radius " + config.radius,
                "Build protection: " + onOff(config.protectBuild),
                "Hostile spawn blocking: " + onOff(config.blockHostileSpawns),
                "Damage protection: " + onOff(config.noDamage),
                "Hunger protection: " + onOff(config.noHungerLoss),
                "Explosion protection: " + onOff(config.noExplosions),
                "Particle border: " + onOff(config.particleBorderEnabled) + ", " + config.borderColorHex
                        + ", visible within " + config.borderViewDistance + " blocks");
    }

    private static String onOff(boolean enabled) {
        return enabled ? "on" : "off";
    }

    private int reload(CommandSourceStack source) throws CommandSyntaxException {
        try {
            replace.accept(Config.load(path.get()));
        } catch (IOException e) {
            throw FAILED.create("Reload failed, keeping the current settings. " + e.getMessage());
        }
        source.sendSuccess(() -> Component.literal("Spawn protection reloaded."), true);
        return 1;
    }

    private int setRadius(CommandSourceStack source, int blocks) throws CommandSyntaxException {
        edit(config -> config.radius = blocks);
        source.sendSuccess(() -> Component.literal("Spawn protection radius set to " + blocks + "."), true);
        return 1;
    }

    int setCenter(CommandSourceStack source, String dimension) throws CommandSyntaxException {
        BlockPos center = BlockPos.containing(source.getPosition());
        edit(config -> {
            config.dimension = dimension;
            config.centerX = center.getX();
            config.centerZ = center.getZ();
        });
        source.sendSuccess(() -> Component.literal("Spawn protection center set to " + center.getX() + " "
                + center.getZ() + " in " + dimension + "."), true);
        return 1;
    }

    /** Edits what is on disk, so hand edits that were not reloaded yet survive. */
    private void edit(Consumer<Config> change) throws CommandSyntaxException {
        try {
            Config config = Config.load(path.get());
            change.accept(config);
            config.save(path.get());
            replace.accept(config);
        } catch (IOException | IllegalArgumentException e) {
            throw FAILED.create("Nothing was changed. " + e.getMessage());
        }
    }
}
