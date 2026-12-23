package com.betterspawnprotect;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PlaceOnWaterBlockItem;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.stream.Stream;

public final class Protection {
    private static final Component DENIED = Component.literal("Spawn is protected");
    private static final int FULL_FOOD = 20;
    private static final float RESTED_SATURATION = 5.0F;

    @SubscribeEvent
    public void onBreak(BlockEvent.BreakEvent event) {
        if (buildDenied(event.getPlayer(), event.getLevel(), event.getPos())) {
            event.setCanceled(true);
            notifyDenied(event.getPlayer());
        }
    }

    @SubscribeEvent
    public void onMobBreak(LivingDestroyBlockEvent event) {
        if (buildDenied(event.getEntity(), event.getEntity().level(), event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onTrample(BlockEvent.FarmlandTrampleEvent event) {
        if (buildDenied(event.getEntity(), event.getLevel(), event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onPlace(BlockEvent.EntityPlaceEvent event) {
        Stream<BlockPos> placed = event instanceof BlockEvent.EntityMultiPlaceEvent multi
                ? multi.getReplacedBlockSnapshots().stream().map(BlockSnapshot::getPos)
                : Stream.of(event.getPos());
        if (placed.anyMatch(pos -> buildDenied(event.getEntity(), event.getLevel(), pos))) {
            event.setCanceled(true);
            notifyDenied(event.getEntity());
        }
    }

    @SubscribeEvent
    public void onUseItemOnBlock(UseItemOnBlockEvent event) {
        ItemStack stack = event.getItemStack();
        if (!(event.getPlayer() instanceof ServerPlayer player) || stack.isEmpty()
                || !buildDenied(player, event.getPos(), event.getFace())) {
            return;
        }
        // Passing on keeps doors and containers usable while the held item does nothing.
        event.cancelWithResult(ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION);
        if (event.getUsePhase() == UseItemOnBlockEvent.UsePhase.ITEM_AFTER_BLOCK
                && stack.getUseAnimation() == UseAnim.NONE) {
            notifyDenied(player);
        }
    }

    @SubscribeEvent
    public void onUseItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getEntity() instanceof ServerPlayer player && placesWithoutBlockClick(event.getItemStack())
                && aimsAtProtectedBlock(player)) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
            notifyDenied(player);
        }
    }

    @SubscribeEvent
    public void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (entityDenied(event.getEntity(), event.getTarget())) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
            notifyDenied(event.getEntity());
        }
    }

    @SubscribeEvent
    public void onInteractAt(PlayerInteractEvent.EntityInteractSpecific event) {
        if (entityDenied(event.getEntity(), event.getTarget())) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
            notifyDenied(event.getEntity());
        }
    }

    @SubscribeEvent
    public void onAttack(AttackEntityEvent event) {
        if (entityDenied(event.getEntity(), event.getTarget())) {
            event.setCanceled(true);
            notifyDenied(event.getEntity());
        }
    }

    @SubscribeEvent
    public void onPlayerDamage(LivingIncomingDamageEvent event) {
        // Void damage and /kill must still work, or a player below the world would fall forever.
        if (event.getEntity() instanceof ServerPlayer player && BetterSpawnProtect.config().noDamage
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && inZone(player) && !bypasses(player)) {
            event.setCanceled(true);
        }
    }

    // LivingIncomingDamageEvent never fires for item frames, armor stands and vehicles.
    @SubscribeEvent
    public void onEntityDamage(EntityInvulnerabilityCheckEvent event) {
        Entity target = event.getEntity();
        if (event.isInvulnerable() || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        Entity attacker = event.getSource().getEntity();
        boolean decoration = target instanceof BlockAttachedEntity || target instanceof ArmorStand;
        if ((decoration || attacker instanceof Player) && entityDenied(attacker, target)) {
            event.setInvulnerable(true);
            notifyDenied(attacker);
        }
    }

    @SubscribeEvent
    public void onExplosion(ExplosionEvent.Detonate event) {
        if (!BetterSpawnProtect.config().noExplosions || event.getLevel().isClientSide()
                || bypasses(event.getExplosion().getIndirectSourceEntity())) {
            return;
        }
        event.getAffectedBlocks().removeIf(pos -> inZone(event.getLevel(), pos));
        event.getAffectedEntities().removeIf(Protection::inZone);
    }

    @SubscribeEvent
    public void onFinalizeSpawn(FinalizeSpawnEvent event) {
        Mob mob = event.getEntity();
        BlockPos pos = BlockPos.containing(event.getX(), event.getY(), event.getZ());
        // Cancelling the event only skips finalizeSpawn, and setSpawnCancelled throws once the mob is in the level.
        if (hostile(mob) && !mob.isAddedToLevel() && spawnDenied(event.getLevel().getLevel(), pos)) {
            event.setSpawnCancelled(true);
            event.setCanceled(true);
        }
    }

    // Slime splits, built withers and similar spawns skip FinalizeSpawnEvent.
    @SubscribeEvent
    public void onJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || event.getLevel().isClientSide() || !hostile(event.getEntity())) {
            return;
        }
        Mob mob = event.getEntity() instanceof Mob found ? found : null;
        // Dimension travel also joins as a new entity, so kept (name-tagged) mobs must not be deleted here.
        if (mob != null && mob.isPersistenceRequired()) {
            return;
        }
        if (spawnDenied(event.getLevel(), event.getEntity().blockPosition())) {
            event.setCanceled(true);
        }
    }

    // Blocking the converted hostile at spawn time would delete the original pig or villager.
    @SubscribeEvent
    public void onConversion(LivingConversionEvent.Pre event) {
        if (event.getOutcome().getCategory() == MobCategory.MONSTER
                && spawnDenied(event.getEntity().level(), event.getEntity().blockPosition())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !BetterSpawnProtect.config().noHungerLoss
                || !inZone(player) || bypasses(player)) {
            return;
        }
        FoodData food = player.getFoodData();
        food.setFoodLevel(Math.max(food.getFoodLevel(), FULL_FOOD));
        food.setSaturation(Math.max(food.getSaturationLevel(), RESTED_SATURATION));
        food.setExhaustion(0.0F);
    }

    private static boolean placesWithoutBlockClick(ItemStack stack) {
        Item item = stack.getItem();
        return item instanceof BucketItem || item instanceof PlaceOnWaterBlockItem
                || item instanceof BoatItem || item instanceof SpawnEggItem
                || stack.getUseAnimation() == UseAnim.NONE && stack.getCapability(Capabilities.FluidHandler.ITEM) != null;
    }

    // Items differ in which fluids their own ray trace stops at, so every mode is checked.
    private static boolean aimsAtProtectedBlock(ServerPlayer player) {
        Vec3 from = player.getEyePosition();
        Vec3 to = from.add(player.getViewVector(1.0F).scale(player.blockInteractionRange()));
        for (ClipContext.Fluid fluids : ClipContext.Fluid.values()) {
            BlockHitResult hit = player.level().clip(new ClipContext(from, to, ClipContext.Block.OUTLINE, fluids, player));
            if (hit.getType() == HitResult.Type.BLOCK && buildDenied(player, hit.getBlockPos(), hit.getDirection())) {
                return true;
            }
        }
        return false;
    }

    private static boolean buildDenied(ServerPlayer player, BlockPos clicked, Direction face) {
        return buildDenied(player, player.level(), clicked)
                || face != null && buildDenied(player, player.level(), clicked.relative(face));
    }

    private static boolean buildDenied(Entity actor, LevelAccessor accessor, BlockPos pos) {
        return BetterSpawnProtect.config().protectBuild && accessor instanceof Level level && !level.isClientSide()
                && inZone(level, pos) && !bypasses(actor);
    }

    private static boolean entityDenied(Entity actor, Entity target) {
        return !(target instanceof Player) && buildDenied(actor, target.level(), target.blockPosition());
    }

    // Spawn events do not identify an initiating player. Never infer one from unrelated actions.
    private static boolean spawnDenied(Level level, BlockPos pos) {
        return BetterSpawnProtect.config().blockHostileSpawns && inZone(level, pos);
    }

    // Permission handlers are not thread-safe, so off the server thread nobody bypasses.
    private static boolean bypasses(Entity entity) {
        return entity instanceof ServerPlayer player && player.server.isSameThread() && Access.canBypass(player);
    }

    private static boolean hostile(Entity entity) {
        return entity instanceof Enemy || entity.getType().getCategory() == MobCategory.MONSTER;
    }

    private static boolean inZone(Entity entity) {
        return inZone(entity.level(), entity.blockPosition());
    }

    private static boolean inZone(Level level, BlockPos pos) {
        return BetterSpawnProtect.config().contains(level.dimension().location().toString(), pos.getX(), pos.getZ());
    }

    // The client already predicted the action, so its inventory is resent along with the message.
    private static void notifyDenied(Entity actor) {
        if (actor instanceof ServerPlayer player) {
            player.displayClientMessage(DENIED, true);
            player.inventoryMenu.sendAllDataToRemote();
        }
    }
}
