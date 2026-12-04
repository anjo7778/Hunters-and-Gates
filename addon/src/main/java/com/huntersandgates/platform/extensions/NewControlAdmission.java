package com.huntersandgates.platform.extensions;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Opt-in new hard-control admission. Observing legacy control never shortens or rewrites it. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class NewControlAdmission {
    private static final Map<LivingEntity,ControlWindow> HISTORY=new WeakHashMap<>();
    private static final Set<String> HARD=Set.of("root","stasis","soul_lock","suppress","tether","pull","metal_pull","lift","blue_soul","soul_slam","gravity_reverse","interrupt","confuse");
    private static final TagKey<EntityType<?>> IMMUNE=TagKey.create(Registries.ENTITY_TYPE,ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"control_immune"));
    private static final TagKey<EntityType<?>> NATIVE_BOSSES=TagKey.create(Registries.ENTITY_TYPE,ResourceLocation.fromNamespaceAndPath("minecraft","soloboss"));
    private static final TagKey<EntityType<?>> BOSSES=TagKey.create(Registries.ENTITY_TYPE,ResourceLocation.fromNamespaceAndPath("c","bosses"));
    private NewControlAdmission(){}
    public static boolean hard(String mode){return HARD.contains(mode);}
    public static void observe(LivingEntity target,Object source,String mode,int ticks){
        if(target.level().isClientSide||!hard(mode))return;
        if(HISTORY.size()>=512&&!HISTORY.containsKey(target))return;
        HISTORY.computeIfAbsent(target,k->new ControlWindow()).observe(source,target.level().getGameTime(),ticks);
    }
    public static void ended(LivingEntity target,Object source){var history=HISTORY.get(target);if(history!=null)history.ended(source,target.level().getGameTime());}
    public static int freedomTicks(LivingEntity target){
        var history=HISTORY.get(target);return history==null?200:history.freeTicks(target.level().getGameTime());
    }
    public static boolean immune(LivingEntity target){
        return target.getType().is(IMMUNE)||target.getType().is(NATIVE_BOSSES)||target.getType().is(BOSSES)
                ||target instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon
                ||target instanceof net.minecraft.world.entity.boss.wither.WitherBoss;
    }
    public static int quote(FamilyExecution execution,LivingEntity target,int requested){
        if(target==null||!execution.valid()||target.level()!=execution.level()||!target.isAlive()||target.isRemoved()
                ||!NativeHunterAccess.isValidTarget(execution.actor(),target)||immune(target)
                ||target.isPassenger()||target.isVehicle()||execution.actor().distanceToSqr(target)>execution.limits().range()*execution.limits().range()
                ||!PowerCombat.hasLoadedLineOfSight(execution.actor(),target)||HISTORY.size()>=512&&!HISTORY.containsKey(target))return 0;
        var resistance=target.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if(execution.family().equals("sans")&&execution.actor() instanceof net.minecraft.server.level.ServerPlayer p
                &&com.huntersandgates.families.sans.SansQualification.newTranscendent(p))requested=(int)Math.ceil(requested*1.2);
        if(execution.family().equals("sans"))requested=com.huntersandgates.families.sans.SansV2Scaling.soulStrength(requested,execution.lease().sansRefinement());
        return HISTORY.computeIfAbsent(target,k->new ControlWindow()).quote(execution.level().getGameTime(),requested,
                com.huntersandgates.families.sans.SansSoulRefinements.resistance(target,resistance==null?0:resistance.getValue()),PowerOperations.externalMotionBlocked(target));
    }
    public static void accepted(LivingEntity target){var history=HISTORY.get(target);if(history!=null)history.accepted();}
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){HISTORY.clear();}
}
