package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.level.ExplosionKnockbackEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Voluntary native movement observations and deterministic, cross-owner Blue/Orange exclusion. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class SansBoneMotionRules {
    private record Field(LivingEntity owner,boolean blue,Vec3 center,double radius,double height,long created,BooleanSupplier active){}
    private static final Map<Entity,Field> FIELDS=new IdentityHashMap<>();
    private static final Map<LivingEntity,Motion> MOTION=new WeakHashMap<>();
    private static final class Motion {long forcedUntil=-1,playerInputUntil=-1,jumpUntil=-1;}
    private SansBoneMotionRules(){}
    public static boolean register(Entity source,LivingEntity owner,boolean blue,Vec3 center,double radius,double height,BooleanSupplier active){
        if(source==null||owner==null||source.level().isClientSide||source.level()!=owner.level()||radius<=0||radius>4||height<=0||height>3)return false;
        FIELDS.entrySet().removeIf(entry->entry.getKey().isRemoved()||entry.getValue().owner.isRemoved());
        if(FIELDS.size()>=256&&!FIELDS.containsKey(source))return false;
        FIELDS.put(source,new Field(owner,blue,center,radius,height,source.level().getGameTime(),active));return true;
    }
    public static void remove(Entity source){FIELDS.remove(source);}
    private static Motion motion(LivingEntity target){
        if(target.level().isClientSide||!target.level().getServer().isSameThread())return null;
        if(MOTION.size()>=512&&!MOTION.containsKey(target))return null;
        return MOTION.computeIfAbsent(target,key->new Motion());
    }
    /** Native knockback/piston/teleport hooks only record observation; they grant no gameplay effect. */
    public static void forced(LivingEntity target,int ticks){
        if(FIELDS.isEmpty())return;var state=motion(target);if(state!=null){state.forcedUntil=Math.max(state.forcedUntil,target.level().getGameTime()+Math.min(40,Math.max(1,ticks)));state.playerInputUntil=-1;state.jumpUntil=-1;}
    }
    public static void acceptedPlayerMove(ServerPlayer player,Vec3 start,Vec3 end){
        if(FIELDS.isEmpty()||start==null||end==null)return;double distance=start.distanceToSqr(end);
        if(distance<=.0001||distance>2.25)return;var state=motion(player);if(state==null)return;
        if(!forced(player,state)&&(end.subtract(start).horizontalDistanceSqr()>.0001||state.jumpUntil>=player.level().getGameTime()))state.playerInputUntil=player.level().getGameTime()+2;
    }
    private static boolean forced(LivingEntity target,Motion state){
        return target.isPassenger()||PowerOperations.externalMotionBlocked(target)||target.level().getGameTime()<=state.forcedUntil;
    }
    public static boolean voluntarilyMoving(LivingEntity target,Vec3 previous){
        var state=motion(target);if(state==null||previous==null||forced(target,state)||target.position().distanceToSqr(previous)<=.0025)return false;
        long now=target.level().getGameTime();
        if(target instanceof ServerPlayer)return state.playerInputUntil>=now||state.jumpUntil>=now;
        return target instanceof Mob mob&&(mob.getMoveControl().hasWanted()||Math.abs(mob.xxa)+Math.abs(mob.zza)>.001||state.jumpUntil>=now);
    }
    public static boolean voluntarilyStill(LivingEntity target,Vec3 previous){
        var state=motion(target);return state!=null&&previous!=null&&!forced(target,state)
                &&target.level().getGameTime()>state.jumpUntil&&target.position().distanceToSqr(previous)<=.0025;
    }
    /** An older active contradictory field wins for each eligible shared target, regardless of tick order. */
    public static boolean ruleAllowed(Entity source,LivingEntity target){
        var own=FIELDS.get(source);if(own==null||!own.active.getAsBoolean())return false;
        for(var entry:List.copyOf(FIELDS.entrySet())){
            var other=entry.getKey();var field=entry.getValue();
            if(other.isRemoved()||field.owner.isRemoved()){FIELDS.remove(other);continue;}
            if(other==source||other.level()!=target.level()||field.blue==own.blue||!field.active.getAsBoolean())continue;
            boolean older=field.created<own.created||field.created==own.created&&other.getId()<source.getId();
            if(!older||!NativeHunterAccess.isValidTarget(field.owner,target)||!PowerCombat.hasLoadedLineOfSight(field.owner,target))continue;
            if(target.position().multiply(1,0,1).distanceToSqr(field.center.multiply(1,0,1))<field.radius*field.radius
                    &&Math.abs(target.getY()-field.center.y)<field.height)return false;
        }
        return true;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void knockback(LivingKnockBackEvent event){
        var resistance=event.getEntity().getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if(!event.isCanceled()&&event.getStrength()>0&&(resistance==null||resistance.getValue()<1))forced(event.getEntity(),20);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void explosion(ExplosionKnockbackEvent event){
        if(event.getAffectedEntity() instanceof LivingEntity living&&event.getKnockbackVelocity().lengthSqr()>.0001)forced(living,20);
    }
    @SubscribeEvent public static void jump(LivingEvent.LivingJumpEvent event){
        if(FIELDS.isEmpty())return;var target=event.getEntity();var state=motion(target);if(state!=null&&!forced(target,state))state.jumpUntil=target.level().getGameTime()+14;
    }
    @SubscribeEvent public static void stop(ServerStoppedEvent event){FIELDS.clear();MOTION.clear();}
}
