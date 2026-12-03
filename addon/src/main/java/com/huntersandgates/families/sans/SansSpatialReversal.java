package com.huntersandgates.families.sans;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerCombat;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.solocraft.api.AbilityCooldowns;

/** Narrow native reflection and defense-following movement. Every reaction is
 * explicitly enabled, actually paid and revalidated at its native effect boundary. */
public final class SansSpatialReversal {
    public static final String REVERSAL="sans_soul_reversal",SPATIAL="sans_spatial_counter";
    private static final String REFLECTED="huntersgates_soul_reversal_owner";
    private static final String REFLECTED_SESSION="huntersgates_soul_reversal_session";
    private record Armed(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension,long until) {}
    private record Offer(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension,UUID attacker,long until) {}
    private static final Map<ServerPlayer,Armed> ARMED=new WeakHashMap<>();
    private static final Map<ServerPlayer,Offer> OFFERS=new WeakHashMap<>();
    private static boolean registered;
    private SansSpatialReversal() {}
    private static boolean permitted(ServerPlayer p){return p!=null&&!com.huntersandgates.tournament.TournamentSuppression.limited(p);}
    static void register(){if(!registered){NeoForge.EVENT_BUS.register(SansSpatialReversal.class);registered=true;}}

    /** One explicit six-tick input window. An unused or invalidated window is not refunded. */
    public static boolean requestReversal(ServerPlayer p) {
        if(!permitted(p)||!SansPassiveRules.qualified(p,45,PowerMastery.ADVANCED)||!SansReactionPreferences.enabled(p,"reversal")
                ||!SansNativeEvade.ready(p)||AbilityCooldowns.isOnCooldown(p,"huntersgates",REVERSAL)
                ||ARMED.containsKey(p)||ARMED.size()>=64||!SansNativeReactions.payManual(p,5))return false;
        AbilityCooldowns.set(p,"huntersgates",REVERSAL,300);
        ARMED.put(p,new Armed(p.level().dimension(),p.level().getGameTime()+6));
        p.serverLevel().sendParticles(ParticleTypes.ENCHANT,p.getX(),p.getY()+1,p.getZ(),12,.3,.4,.3,.05);return true;
    }
    /** Called only by the final observer of an actual resolved original native block/parry. */
    static void defended(ServerPlayer p,LivingEntity attacker) {
        if(!permitted(p)||!SansPassiveRules.qualified(p,50,PowerMastery.ADVANCED)||!SansReactionPreferences.enabled(p,"spatial")
                ||!NativeHunterAccess.isValidTarget(p,attacker)||p.distanceToSqr(attacker)>144
                ||AbilityCooldowns.isOnCooldown(p,"huntersgates",SPATIAL)
                ||AbilityCooldowns.isOnCooldown(p,"huntersgates",SansNativeEvade.MOVEMENT_RECOVERY)
                ||OFFERS.containsKey(p)||OFFERS.size()>=64)return;
        // A short offer survives the original block's recovery, but never cancels
        // its hold or animation. Manual Reflex wins by occupying the shared clock.
        OFFERS.put(p,new Offer(p.level().dimension(),attacker.getUUID(),p.level().getGameTime()+20));
    }
    private static boolean armed(ServerPlayer p) {
        var arm=ARMED.get(p);
        return arm!=null&&permitted(p)&&p.isAlive()&&!p.isRemoved()&&p.level().dimension().equals(arm.dimension())
                &&p.level().getGameTime()<arm.until()&&SansPassiveRules.qualified(p,45,PowerMastery.ADVANCED)
                &&SansReactionPreferences.enabled(p,"reversal");
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void impact(ProjectileImpactEvent event) {
        if(event.isCanceled()||!(event.getRayTraceResult() instanceof EntityHitResult hit)
                ||!(hit.getEntity() instanceof ServerPlayer p)||!armed(p)
                ||!(event.getProjectile() instanceof LargeFireball projectile)
                ||!projectile.getType().is(EntityTypeTags.REDIRECTABLE_PROJECTILE)
                ||projectile.getPersistentData().hasUUID(REFLECTED)
                ||!(projectile.getOwner() instanceof LivingEntity attacker)
                ||!NativeHunterAccess.isValidTarget(p,attacker))return;
        // Only native LargeFireball has a verified redirectable magic identity
        // and retains its projectile source for BOTH impact and explosion damage.
        // Dragon clouds, ignition projectiles, beams and protected sources remain excluded.
        ARMED.remove(p);
        UUID session=PowerCombat.castSession(p);
        if(!projectile.deflect(ProjectileDeflection.AIM_DEFLECT,p,p,false))return;
        projectile.getPersistentData().putUUID(REFLECTED,p.getUUID());
        projectile.getPersistentData().putUUID(REFLECTED_SESSION,session);
        event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void reflectedDamage(LivingIncomingDamageEvent event) {
        if(!(event.getSource().getDirectEntity() instanceof LargeFireball projectile)
                ||!projectile.getPersistentData().hasUUID(REFLECTED))return;
        var owner=reflectedOwner(projectile);
        if(owner==null||!NativeHunterAccess.isValidTarget(owner,event.getEntity())){
            event.setAmount(0);return;
        }
        if(Float.isFinite(event.getAmount())&&event.getAmount()>0)event.setAmount(event.getAmount()*.5f);
    }
    /** Native direct impact still runs. A retired paid source cannot then create
     * explosion knockback, terrain changes or unattributed environmental fire. */
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void reflectedExplosion(ExplosionEvent.Start event) {
        if(event.getLevel().isClientSide)return;
        if(event.getExplosion().getDirectSourceEntity() instanceof LargeFireball projectile
                &&projectile.getPersistentData().hasUUID(REFLECTED)&&reflectedOwner(projectile)==null)event.setCanceled(true);
    }
    private static ServerPlayer reflectedOwner(LargeFireball projectile) {
        var owner=projectile.getOwner();
        if(!(owner instanceof ServerPlayer p)||!p.getUUID().equals(projectile.getPersistentData().getUUID(REFLECTED))
                ||!projectile.getPersistentData().hasUUID(REFLECTED_SESSION)
                ||!PowerCombat.isCurrentSession(p,projectile.getPersistentData().getUUID(REFLECTED_SESSION))
                ||p.level()!=projectile.level()||!permitted(p)||!SansPassiveRules.awakened(p))return null;
        return p;
    }
    private static void offered(ServerPlayer p) {
        var offer=OFFERS.get(p);if(offer==null)return;
        if(!permitted(p)||!p.level().dimension().equals(offer.dimension())||p.level().getGameTime()>=offer.until()
                ||!SansPassiveRules.qualified(p,50,PowerMastery.ADVANCED)||!SansReactionPreferences.enabled(p,"spatial")
                ||AbilityCooldowns.isOnCooldown(p,"huntersgates",SPATIAL)
                ||AbilityCooldowns.isOnCooldown(p,"huntersgates",SansNativeEvade.MOVEMENT_RECOVERY)){
            OFFERS.remove(p);return;
        }
        if(armed(p)||!SansNativeEvade.ready(p))return;
        var entity=p.serverLevel().getEntity(offer.attacker());
        if(!(entity instanceof LivingEntity attacker)||!NativeHunterAccess.isValidTarget(p,attacker)
                ||p.distanceToSqr(attacker)>144||!PowerCombat.hasLoadedLineOfSight(p,attacker)){
            OFFERS.remove(p);return;
        }
        Vec3 direction=p.position().subtract(attacker.position()).multiply(1,0,1);
        if(direction.lengthSqr()<.01){OFFERS.remove(p);return;}
        direction=direction.normalize();var beside=new Vec3(-direction.z,0,direction.x).scale(1.5);
        Vec3 destination=null;
        for(Vec3 candidate:new Vec3[]{attacker.position().add(beside),attacker.position().subtract(beside)}){
            double distance=p.position().distanceToSqr(candidate);
            if(distance>=.25&&distance<=16&&PowerTargets.standable(p,candidate)
                    &&PowerCombat.isLoadedAndUnobstructed(p.serverLevel(),p,p.getBoundingBox().expandTowards(candidate.subtract(p.position())))){
                destination=candidate;break;
            }
        }
        OFFERS.remove(p);
        if(destination==null||!SansNativeReactions.payAutomatic(p,5))return;
        AbilityCooldowns.set(p,"huntersgates",SPATIAL,240);
        AbilityCooldowns.set(p,"huntersgates",SansNativeEvade.MOVEMENT_RECOVERY,160);
        // Native payment callbacks may invalidate the prepared boundary. Preserve
        // the debit/recovery, and never force movement through a new commitment.
        if(!SansNativeEvade.ready(p)||!PowerTargets.standable(p,destination))return;
        p.connection.teleport(destination.x,destination.y,destination.z,p.getYRot(),p.getXRot());
        p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;
        p.serverLevel().sendParticles(ParticleTypes.PORTAL,p.getX(),p.getY()+.8,p.getZ(),16,.3,.4,.3,.1);
    }
    public static void clear(ServerPlayer p){ARMED.remove(p);OFFERS.remove(p);}
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if(event.getEntity() instanceof ServerPlayer p){if(!armed(p))ARMED.remove(p);offered(p);}
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){if(event.getEntity() instanceof ServerPlayer p)clear(p);}
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event){if(event.getEntity() instanceof ServerPlayer p)clear(p);}
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){ARMED.clear();OFFERS.clear();}
}
