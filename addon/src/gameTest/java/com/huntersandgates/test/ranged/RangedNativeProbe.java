package com.huntersandgates.test.ranged;

import java.lang.reflect.InvocationTargetException;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

/** Test-module-only access to actual package-private components. No replacement
 * algorithm, production diagnostic API, grants or synthetic outcome flags. */
final class RangedNativeProbe {
    @SuppressWarnings("unchecked")
    static java.util.Optional<com.huntersandgates.families.sans.ranged.RangedCombatObservation> actionObservation(LivingEntity owner,double range,java.util.UUID focus,java.util.function.Predicate<LivingEntity> boundary,int limit){
        return (java.util.Optional<com.huntersandgates.families.sans.ranged.RangedCombatObservation>)call("RangedCombatObservation","captureForAction",
                new Class<?>[]{LivingEntity.class,double.class,java.util.UUID.class,java.util.function.Predicate.class,int.class},owner,range,focus,boundary,limit);
    }
    @SuppressWarnings("unchecked")
    static java.util.Optional<com.huntersandgates.families.sans.ranged.RangedCombatObservation> continuationObservation(LivingEntity owner,double range,java.util.UUID focus,java.util.function.Predicate<LivingEntity> boundary,int limit,List<LivingEntity> preceding){
        return (java.util.Optional<com.huntersandgates.families.sans.ranged.RangedCombatObservation>)call("RangedCombatObservation","captureForContinuation",
                new Class<?>[]{LivingEntity.class,double.class,java.util.UUID.class,java.util.function.Predicate.class,int.class,List.class},owner,range,focus,boundary,limit,preceding);
    }

    private static final String ROOT="com.huntersandgates.families.sans.ranged.";
    private RangedNativeProbe(){}
    private static Object invoke(Object body,Class<?> type,String name,Class<?>[] signature,Object... args){
        try{
            var method=type.getDeclaredMethod(name,signature);method.setAccessible(true);return method.invoke(body,args);
        }catch(InvocationTargetException failure){
            if(failure.getCause() instanceof RuntimeException runtime)throw runtime;
            if(failure.getCause() instanceof Error error)throw error;
            throw new AssertionError("Actual native component failed",failure.getCause());
        }catch(ReflectiveOperationException failure){throw new AssertionError("Actual component API/module access changed",failure);}
    }
    private static Object call(String type,String name,Class<?>[] signature,Object... args){
        try{return invoke(null,Class.forName(ROOT+type),name,signature,args);}
        catch(ClassNotFoundException failure){throw new AssertionError("Actual component missing",failure);}
    }
    private static Object field(Object record,String field){return invoke(record,record.getClass(),field,new Class<?>[0]);}
    static int preserveGroupDeadlines(ServerPlayer owner){
        return (Integer)call("RangedNativeCooldownMigration","preserveGroupDeadlines",new Class<?>[]{ServerPlayer.class},owner);
    }
    static int currentGroupRemaining(ServerPlayer owner,String root){
        return (Integer)call("RangedNativeCooldownMigration","currentGroupRemaining",new Class<?>[]{ServerPlayer.class,String.class},owner,root);
    }
    static boolean allowed(LivingEntity owner,LivingEntity target,boolean focused){
        return (Boolean)call("RangedHostility","allowed",new Class<?>[]{LivingEntity.class,LivingEntity.class,boolean.class},owner,target,focused);
    }
    record Query(String denial,List<Entity> entities,boolean complete,int rootInspected,int partsInspected){}
    @SuppressWarnings("unchecked")
    static Query query(LivingEntity owner,AABB bounds,int limit){
        var actual=call("RangedNativeEntities","query",new Class<?>[]{LivingEntity.class,AABB.class,int.class},owner,bounds,limit);
        return new Query(((Enum<?>)field(actual,"denial")).name(),List.copyOf((List<Entity>)field(actual,"entities")),
                (Boolean)field(actual,"complete"),(Integer)field(actual,"rootInspected"),(Integer)field(actual,"partsInspected"));
    }
    static String space(LivingEntity owner,AABB bounds){
        return ((Enum<?>)call("RangedLoadedSpace","inspect",new Class<?>[]{LivingEntity.class,AABB.class},owner,bounds)).name();
    }
    static int workUse(LivingEntity owner){return (Integer)call("RangedWorldWorkBudget","observedOwnerUse",new Class<?>[]{LivingEntity.class},owner);}
    static boolean forecastBatch(LivingEntity owner,List<AABB> boxes){return (Boolean)call("RangedMobilityRoute","supportedForecasts",new Class<?>[]{LivingEntity.class,List.class},owner,boxes);}
    static boolean airborneCurrent(ServerPlayer owner,double gravity,net.minecraft.world.phys.Vec3 destination){return (Boolean)call("RangedAirborneEvasion","current",new Class<?>[]{ServerPlayer.class,double.class,net.minecraft.world.phys.Vec3.class},owner,gravity,destination);}
    @SuppressWarnings("unchecked")
    static List<AABB> airborneForecast(AABB body,net.minecraft.world.phys.Vec3 delta,net.minecraft.world.phys.Vec3 velocity,net.minecraft.world.phys.Vec3 translation,int ticks,double gravity){
        return (List<AABB>)call("RangedEvasionEnvelope","airborne",new Class<?>[]{AABB.class,net.minecraft.world.phys.Vec3.class,net.minecraft.world.phys.Vec3.class,net.minecraft.world.phys.Vec3.class,int.class,double.class},body,delta,velocity,translation,ticks,gravity);
    }
    @SuppressWarnings("unchecked")
    static List<AABB> evasionForecast(AABB body,net.minecraft.world.phys.Vec3 delta,net.minecraft.world.phys.Vec3 velocity,net.minecraft.world.phys.Vec3 translation,int ticks,boolean physical){
        return (List<AABB>)call("RangedEvasionEnvelope","forecast",new Class<?>[]{AABB.class,net.minecraft.world.phys.Vec3.class,net.minecraft.world.phys.Vec3.class,net.minecraft.world.phys.Vec3.class,int.class,boolean.class},body,delta,velocity,translation,ticks,physical);
    }
    @SuppressWarnings("unchecked")
    static List<net.minecraft.world.phys.Vec3> evasionDirections(net.minecraft.world.phys.Vec3 incoming){
        return (List<net.minecraft.world.phys.Vec3>)call("RangedEvasionPlanning","escapeDirections",new Class<?>[]{net.minecraft.world.phys.Vec3.class},incoming);
    }
    @SuppressWarnings("unchecked")
    static Query boneBatch(LivingEntity owner,List<AABB> footprints,List<LivingEntity> originals){
        var actual=call("RangedBoneSpatialBatch","collect",new Class<?>[]{LivingEntity.class,List.class,List.class},owner,footprints,originals);
        return new Query(((Enum<?>)field(actual,"denial")).name(),List.copyOf((List<Entity>)field(actual,"candidates")),
                (Boolean)field(actual,"complete"),(Integer)field(actual,"rootInspected"),(Integer)field(actual,"partsInspected"));
    }
    static String boneGeometry(ServerPlayer owner,com.huntersandgates.families.sans.ranged.RangedBoneProgram.Program program){
        return ((Enum<?>)call("RangedBonePlanning","geometry",new Class<?>[]{ServerPlayer.class,com.huntersandgates.families.sans.ranged.RangedBoneProgram.Program.class},owner,program)).name();
    }
    @SuppressWarnings("unchecked")
    static List<Integer> boneCounts(int count,boolean manual,com.huntersandgates.families.sans.ranged.RangedPreferences.BonePattern pattern){
        return (List<Integer>)call("RangedBonePlanning","countCandidates",new Class<?>[]{int.class,boolean.class,com.huntersandgates.families.sans.ranged.RangedPreferences.BonePattern.class},count,manual,pattern);
    }
    static boolean closeProjectileWarning(ServerPlayer owner,net.minecraft.world.entity.projectile.AbstractArrow body){
        double actual=com.huntersandgates.integration.NativeHunterAccess.perception(owner);var source=body.getOwner();
        return (Boolean)call("RangedEyePerception","projectileWarning",new Class<?>[]{net.minecraft.world.phys.Vec3.class,net.minecraft.world.phys.Vec3.class,double.class,double.class,boolean.class},
                body.position().subtract(owner.getEyePosition()),owner.getLookAngle(),actual,Math.min(48,8+Math.sqrt(actual)),body.isSilent()||source!=null&&source.isSilent());
    }
    static boolean closeMeleeWarning(ServerPlayer owner,net.minecraft.world.entity.Mob body){
        double actual=com.huntersandgates.integration.NativeHunterAccess.perception(owner);
        return (Boolean)call("RangedEyePerception","meleeWarning",new Class<?>[]{net.minecraft.world.phys.Vec3.class,net.minecraft.world.phys.Vec3.class,double.class,double.class,boolean.class},
                body.getEyePosition().subtract(owner.getEyePosition()),owner.getLookAngle(),actual,Math.min(48,8+Math.sqrt(actual)),body.isSilent());
    }
    static boolean consumeMuzzleWork(LivingEntity owner,AABB bounds){return (Boolean)call("RangedWorldWorkBudget","tryUse",new Class<?>[]{LivingEntity.class,AABB.class,int.class},owner,bounds,32);}
    static String muzzleStatus(com.huntersandgates.families.sans.ranged.RangedBlasterGeometryPlan.Plan plan){return invoke(plan,plan.getClass(),"muzzleStatus",new Class<?>[0]).toString();}
}
