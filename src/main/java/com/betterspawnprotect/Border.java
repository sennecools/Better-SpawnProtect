package com.betterspawnprotect;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class Border {

    private static final int INTERVAL_TICKS = 5;
    private static final int CURTAIN_WIDTH = 16;
    private static final int PARTICLES_PER_COLUMN = 3;
    private static final double SPREAD = 0.15;
    private static final double HEIGHT_MARGIN = 3 * SPREAD;
    // Vanilla drops normal particles past 32 blocks; leave room for the curtain's half width and height.
    private static final double NORMAL_PARTICLE_DISTANCE = 20;

    private final Map<UUID, Boolean> insideByPlayer = new HashMap<>();

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        Config config = BetterSpawnProtect.config();
        int tick = event.getServer().getTickCount();
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (!player.isAlive()) {
                continue;
            }
            String dimension = player.serverLevel().dimension().location().toString();
            trackTransition(player, config.contains(dimension, player.getBlockX(), player.getBlockZ()));
            if (config.particleBorderEnabled
                    && (tick + player.getId()) % INTERVAL_TICKS == 0
                    && config.dimension.equals(dimension)) {
                drawCurtain(player, config, tick / INTERVAL_TICKS);
            }
        }
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        insideByPlayer.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        insideByPlayer.clear();
    }

    private void trackTransition(ServerPlayer player, boolean inside) {
        Boolean wasInside = insideByPlayer.put(player.getUUID(), inside);
        if (wasInside == null || wasInside == inside) {
            return;
        }
        Component message = inside
                ? Component.literal("✦ Entered Spawn Safe Zone").withStyle(ChatFormatting.GOLD)
                : Component.literal("⚔ Left Spawn Safe Zone — Wilderness").withStyle(ChatFormatting.RED);
        player.displayClientMessage(message, true);
        player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.5F, inside ? 1.2F : 0.8F);
    }

    private static void drawCurtain(ServerPlayer player, Config config, int wave) {
        BorderGeometry border = BorderGeometry.of(config.centerX, config.centerZ, config.radius);
        double distance = border.distance(player.getX(), player.getZ());
        if (distance > config.borderViewDistance) {
            return;
        }
        int rgb = Integer.parseInt(config.borderColorHex.substring(1), 16);
        DustParticleOptions dust = new DustParticleOptions(Vec3.fromRGB24(rgb).toVector3f(), 1.0F);
        boolean longDistance = distance > NORMAL_PARTICLE_DISTANCE;
        for (BorderGeometry.Column column : border.nearestColumns(player.getX(), player.getZ(), CURTAIN_WIDTH)) {
            double y = player.getY() + BorderGeometry.shimmerHeight(column.offset(), wave, HEIGHT_MARGIN);
            player.serverLevel().sendParticles(player, dust, longDistance, column.x(), y, column.z(), PARTICLES_PER_COLUMN,
                    column.alongX() ? SPREAD : 0, SPREAD, column.alongX() ? 0 : SPREAD, 0);
        }
    }
}
