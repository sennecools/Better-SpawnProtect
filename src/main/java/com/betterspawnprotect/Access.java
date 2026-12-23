package com.betterspawnprotect;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.server.permission.PermissionAPI;
import net.neoforged.neoforge.server.permission.events.PermissionGatherEvent;
import net.neoforged.neoforge.server.permission.nodes.PermissionNode;
import net.neoforged.neoforge.server.permission.nodes.PermissionTypes;

import java.util.function.BooleanSupplier;
import java.util.function.IntPredicate;

final class Access {
    private static final int OP_LEVEL = 2;
    static final PermissionNode<Boolean> BYPASS = new PermissionNode<>(BetterSpawnProtect.MOD_ID, "bypass",
            PermissionTypes.BOOLEAN, (player, uuid, context) -> false);

    private Access() {
    }

    static void register(PermissionGatherEvent.Nodes event) {
        event.addNodes(BYPASS);
    }

    static boolean canBypass(ServerPlayer player) {
        return canBypass(player::hasPermissions, () -> PermissionAPI.getPermission(player, BYPASS));
    }

    static boolean canBypass(IntPredicate hasOpLevel, BooleanSupplier hasNode) {
        return hasOpLevel.test(OP_LEVEL) || hasNode.getAsBoolean();
    }
}
