package com.betterspawnprotect;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Path;

@Mod(BetterSpawnProtect.MOD_ID)
public final class BetterSpawnProtect {
    public static final String MOD_ID = "betterspawnprotect";
    private static final Logger LOGGER = LogUtils.getLogger();

    // Volatile because spawn events also fire on world generation threads.
    private static volatile Config config = new Config();

    public BetterSpawnProtect() {
        config = loadOrDefaults(path());

        IEventBus events = NeoForge.EVENT_BUS;
        events.register(new Protection());
        events.register(new Border());
        events.register(new Commands());
        events.addListener(Access::register);
    }

    static Config config() {
        return config;
    }

    static Path path() {
        return FMLPaths.CONFIGDIR.get().resolve(MOD_ID + ".json");
    }

    static void replace(Config next) {
        config = next;
    }

    // A bad config file must not leave spawn unprotected; it stays untouched until an admin fixes it.
    private static Config loadOrDefaults(Path path) {
        try {
            return Config.load(path);
        } catch (IOException e) {
            LOGGER.error("Could not load {}, protecting spawn with the default settings until it is fixed", path, e);
            return new Config();
        }
    }
}
