package com.huntersandgates.tournament;

import com.huntersandgates.HuntersGates;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Final server combat boundaries apply to native weapons, projectiles and contributed skills alike. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class TournamentEvents {
    private TournamentEvents() {}
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void incoming(LivingIncomingDamageEvent event) {
        if (event.getEntity().level().isClientSide) return;
        var target = event.getEntity(); var attacker = TournamentService.damageOwner(event.getSource().getEntity());
        if (attacker == null) attacker = TournamentService.damageOwner(event.getSource().getDirectEntity());
        if (TournamentService.protectedEntity(target) || attacker != null && TournamentService.protectedEntity(attacker)) {
            if (!TournamentService.opponents(attacker, target)) { event.setCanceled(true); return; }
            String issue = TournamentSuppression.equipmentIssue(attacker, TournamentSuppression.cap(attacker));
            if (!issue.isEmpty()) { event.setCanceled(true); TournamentService.disqualify(attacker); return; }
            event.setAmount(TournamentSuppression.limitDamage(attacker, event.getAmount()));
        }
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void finalDamage(LivingDamageEvent.Pre event) {
        LivingEntity target = event.getEntity();
        var attacker = TournamentService.damageOwner(event.getSource().getEntity());
        if (attacker == null) attacker = TournamentService.damageOwner(event.getSource().getDirectEntity());
        if (!TournamentService.participating(target)) {
            if (TournamentService.protectedEntity(target) && !TournamentService.opponents(attacker, target)) event.setNewDamage(0);
            return;
        }
        if (!TournamentService.opponents(attacker, target)) { event.setNewDamage(0); return; }
        float damage = TournamentSuppression.limitDamage(attacker, event.getNewDamage());
        if (!Float.isFinite(damage) || damage <= 0) { event.setNewDamage(0); return; }
        TournamentService.score(target, attacker, Math.min(damage, Math.max(0, target.getHealth() - 1)));
        if (damage >= Math.max(0, target.getHealth() - 1)) {
            event.setNewDamage(0); target.setHealth(Math.min(target.getHealth(), 1)); TournamentService.knockout(target);
        } else event.setNewDamage(damage);
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void death(LivingDeathEvent event) {
        if (!TournamentService.protectedEntity(event.getEntity())) return;
        var actor = TournamentService.damageOwner(event.getSource().getEntity());
        if (!TournamentService.participating(event.getEntity())
                && TournamentService.damageOwner(event.getEntity()) != event.getEntity()
                && TournamentService.opponents(actor, event.getEntity())) return;
        event.setCanceled(true); event.getEntity().setHealth(1);
        if (TournamentService.opponents(actor, event.getEntity())) TournamentService.knockout(event.getEntity());
        else TournamentService.disqualify(event.getEntity());
    }
    @SubscribeEvent
    public static void effect(MobEffectEvent.Applicable event) {
        if (TournamentSuppression.limited(event.getEntity()) && !TournamentSuppression.allowsEffect(event.getEntity(), event.getEffectInstance()))
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }
    @SubscribeEvent
    public static void itemUse(LivingEntityUseItemEvent.Start event) {
        if (!TournamentService.protectedEntity(event.getEntity())) return;
        ItemStack item = event.getItem();
        if (item.is(Items.POTION) || item.is(Items.SPLASH_POTION) || item.is(Items.LINGERING_POTION)
                || item.is(Items.MILK_BUCKET) || item.is(Items.CHORUS_FRUIT) || item.is(Items.ENDER_PEARL)
                || item.is(Items.GOLDEN_APPLE) || item.is(Items.ENCHANTED_GOLDEN_APPLE)) event.setCanceled(true);
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void potionImpact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof ThrownPotion potion) || !(potion.level() instanceof ServerLevel level)) return;
        // Vanilla applies splash/instant effects around this box before the
        // projectile advances. Damage cancellation alone cannot stop healing.
        if (TournamentService.protectedArea(level, potion.getBoundingBox().inflate(4, 2, 4))) {
            event.setCanceled(true);
            potion.discard();
        }
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void cloudTick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof AreaEffectCloud cloud) || !(cloud.level() instanceof ServerLevel level)) return;
        // Include growth applied by this upcoming vanilla tick, and inspect
        // existing clouds as well as ones created after registration opened.
        double growth = Math.max(0, Math.min(32, cloud.getRadius() + cloud.getRadiusPerTick()) - cloud.getRadius());
        if (TournamentService.protectedArea(level, cloud.getBoundingBox().inflate(growth, 0, growth))) {
            event.setCanceled(true);
            cloud.discard();
        }
    }
    @SubscribeEvent public static void broken(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level && TournamentService.protectedBlock(level, event.getPos())) event.setCanceled(true);
    }
    @SubscribeEvent public static void placed(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof ServerLevel level && TournamentService.protectedBlock(level, event.getPos())) event.setCanceled(true);
    }
    @SubscribeEvent public static void explosion(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        event.getAffectedBlocks().removeIf(pos -> TournamentService.protectedBlock(level, pos));
        event.getAffectedEntities().removeIf(TournamentService::protectedEntity);
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) { TournamentService.tick(event.getServer()); }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) TournamentService.joined(player);
    }
    @SubscribeEvent public static void join(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel && event.getEntity() instanceof LivingEntity living) TournamentService.joined(living);
    }
    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel && event.getEntity() instanceof LivingEntity living) TournamentService.departed(living);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) TournamentService.departed(player);
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) TournamentService.departed(player);
    }
    @SubscribeEvent public static void stopping(ServerStoppingEvent event) { TournamentService.stopped(event.getServer()); }
}
