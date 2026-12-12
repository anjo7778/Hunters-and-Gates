package com.huntersandgates.test;

import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.society.*;
import java.lang.reflect.*;
import java.util.Map;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;

/** Optional fixture boundary: the absence suite never loads the native fixture class. */
final class ManagedFamilyFixture implements AutoCloseable {
    final Object nativeFixture,profile;
    final HunterEntity hunter;
    final LivingEntity target;
    private final TestHunters observer;
    private final GameTestHelper helper;
    private String qualifiedMonarch="";
    private String preparedMovementRole="";
    private Map<String,Object> movementPreparation=Map.of();
    ManagedFamilyFixture(GameTestHelper helper,PowerFamily family){
        this.helper=helper;
        try{
            var type=Class.forName("com.huntersandgates.test.NativeSocietyCombatGameTests");
            Method create=type.getDeclaredMethod("fixture",GameTestHelper.class,PowerFamily.class);create.setAccessible(true);
            nativeFixture=create.invoke(null,helper,family);
            hunter=(HunterEntity)access("hunter");target=(LivingEntity)access("target");profile=access("profile");
            observer=TestHunters.awakened(helper);observer.observeNativePresences();
            observer.player.connection.teleport(hunter.getX(),hunter.getY(),hunter.getZ()-3,0,0);observer.player.setNoGravity(true);
            profile.getClass().getField("presenceEntityId").set(profile,hunter.getUUID());
            profile.getClass().getField("presenceAnchored").setBoolean(profile,true);
            profile.getClass().getField("presenceX").setDouble(profile,hunter.getX());
            profile.getClass().getField("presenceY").setDouble(profile,hunter.getY());
            profile.getClass().getField("presenceZ").setDouble(profile,hunter.getZ());
            profile.getClass().getField("presenceLastSeenTick").setLong(profile,hunter.level().getGameTime());
            profile.getClass().getField("level").setInt(profile,100);
            var carrier=(NativeGrowthCarrier)profile;var g=carrier.hg$getGrowth();
            carrier.hg$setGrowth(new NativeGrowthState(g.hunterId(),g.growth(),g.curve(),g.baseAwakeningPower(),g.basePowerCeiling(),100,g.trainingSessions(),g.raids(),g.wins(),g.lastEvaluationCycle(),g.sequence(),g.boundedProgress()));
            reset();
        }catch(ReflectiveOperationException error){throw new IllegalStateException("Cannot create real native family fixture",error);}
    }
    private Object access(String name)throws ReflectiveOperationException{var m=nativeFixture.getClass().getDeclaredMethod(name);m.setAccessible(true);return m.invoke(nativeFixture);}
    void reset(){
        PowerCombat.clear(hunter);
        preparedMovementRole="";
        movementPreparation=Map.of();
        // A newly earned native job certifies its own groups lazily. Resolve
        // that real owner before the mechanics fixture restores prior research;
        // otherwise only the ordinary class's archived primary gets restored,
        // and the first advanced cast later creates a new Master-only group.
        if(com.huntersandgates.classes.HunterAdvancements.definition(hunter).isPresent())
            SocietyPowerAccess.portfolio(hunter).orElseThrow();
        var old=NativePowerStorage.state(hunter).orElseThrow();
        var portfolio=old.portfolio();
        if(!portfolio.families().isEmpty()){
            if(!portfolio.owns(old.familyId()))throw new AssertionError("Existing archived native portfolio lost its own primary key");
            // This explicit mechanics matrix supplies already-earned research
            // for EVERY actual job group, not only the old class-derived cache
            // key. No production entitlement, native class or claim is granted.
            for(String family:new java.util.TreeSet<>(portfolio.families().keySet())){
                var progress=portfolio.families().get(family);
                portfolio=portfolio.progress(family,progress.preserveLegacy(PowerMastery.TRANSCENDENT,progress.legacyAbilities()));
            }
        }
        // An ordinary class intentionally has no portfolio. Reset only declared
        // fixture cooldowns/resources; do not manufacture another power owner.
        NativePowerStorage.setState(hunter,new NativePowerState(old.hunterId(),old.familyId(),0,Map.of(),PowerMastery.TRANSCENDENT,portfolio));
        // Use the exact pinned native names through reflection, not guessed resource tags.
        nativeTag("TAG_FATIGUE",0);nativeTag("TAG_GLOBAL_READY",0L);
        nativeTag("TAG_LAST_DECISION",Long.MAX_VALUE);nativeTag("TAG_LAST_SKILL","native_fixture");
        try{profile.getClass().getField("combatFatigue").setInt(profile,0);}catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    void allowNativeDecisions(){nativeTag("TAG_LAST_DECISION",hunter.level().getGameTime()-20);}
    @SuppressWarnings("unchecked")
    Map<String,Long> holdNativeSupportUntil(long deadline){
        try{
            var method=Class.forName("com.huntersandgates.test.NativeSocietyCombatGameTests")
                    .getDeclaredMethod("holdNativeSupportForOffensiveFixture",nativeFixture.getClass(),long.class);
            method.setAccessible(true);
            return (Map<String,Long>)method.invoke(null,nativeFixture,deadline);
        }catch(ReflectiveOperationException error){throw new IllegalStateException("Cannot declare the native offensive fixture window",error);}
    }
    boolean prepareForAbility(com.huntersandgates.platform.PowerCatalog.Ability ability){return prepareForAbility(ability,target);}
    boolean prepareForAbility(com.huntersandgates.platform.PowerCatalog.Ability ability,LivingEntity trialTarget){
        if(!reacquireTrialTarget(trialTarget))return false;
        qualifyMonarch(ability);
        if(ability.steps().stream().noneMatch(s->s.type()==com.huntersandgates.platform.PowerCatalog.Operator.TELEPORT
                ||s.type()==com.huntersandgates.platform.PowerCatalog.Operator.DASH||s.type()==com.huntersandgates.platform.PowerCatalog.Operator.PORTAL
                ||s.type()==com.huntersandgates.platform.PowerCatalog.Operator.CONTROL&&s.text("mode","").equals("blink_strike")
                ||com.huntersandgates.platform.extensions.FamilyModules.nativeMovement(ability.family(),s)))return true;
        try{
            boolean impact=ability.steps().stream().anyMatch(s->s.type()==com.huntersandgates.platform.PowerCatalog.Operator.DASH)
                    &&ability.steps().stream().anyMatch(s->s.type()==com.huntersandgates.platform.PowerCatalog.Operator.AREA_ATTACK);
            String role=com.huntersandgates.classes.HunterRole.forSkill(ability.id())
                    .map(r->r==com.huntersandgates.classes.HunterRole.TANKER?"Tanker":r.displayName())
                    .orElse(impact?"Tanker":"Fighter");
            boolean begin=!role.equals(preparedMovementRole);
            if(begin){
                profile.getClass().getField("hunterClass").set(profile,role);profile.getClass().getField("combatPersonality").set(profile,"AGGRESSIVE");profile.getClass().getField("combatStrategy").set(profile,"PRESSURE");
                hunter.getEntityData().set(HunterEntity.DATA_HunterClass,role);hunter.setHealth(hunter.getMaxHealth());
            }
            var movement=Class.forName("com.nexshey.huntersociety.combat.HunterCombatMovementManager");
            var before=movementSnapshot(movement);
            // begin() clears the donor's intent, think and attack deadlines.
            // Initialize a declared setup/role once; retries observe the same
            // native engagement instead of restarting its decision lifecycle.
            if(begin){movement.getMethod("begin",HunterEntity.class).invoke(null,hunter);preparedMovementRole=role;}
            movement.getMethod("tick",HunterEntity.class).invoke(null,hunter);
            // Native tactics can legitimately choose a strafe or evasion even for
            // an aggressive Fighter. Observe a later decision window instead of
            // overwriting its intent or assuming a random seed means CHASE.
            boolean ranger="wind_2".equals(ability.id())&&com.huntersandgates.classes.HunterClassAccess.role(hunter)
                    .filter(r->r==com.huntersandgates.classes.HunterRole.RANGER).isPresent();
            boolean ready=ranger?SocietyPowerAccess.classDashMotion(hunter,ability.id()).isPresent():SocietyPowerAccess.mayAdvance(hunter);
            movementPreparation=Map.of("ability",ability.id(),"ranger_slipstream",ranger,"ready",ready,
                    "original_begin_applied",begin,"before_original_preparation",before,"after_original_tick",movementSnapshot(movement));
            return ready;
        }catch(ReflectiveOperationException e){throw new IllegalStateException("Cannot prepare the native movement fixture",e);}
    }
    /** Bounded read-only evidence for the exact original movement owner. A
     * failed family window previously omitted every intent/destination gate. */
    private Map<String,Object> movementSnapshot(Class<?> movement)throws ReflectiveOperationException{
        var result=new java.util.LinkedHashMap<String,Object>();var tag=hunter.getPersistentData();
        result.put("world_tick",hunter.level().getGameTime());result.put("position",hunter.position());
        result.put("native_class",profile.getClass().getField("hunterClass").get(profile));
        result.put("resolved_class",com.huntersandgates.classes.HunterClassAccess.role(hunter).map(Enum::name).orElse("none"));
        result.put("passenger",hunter.isPassenger());result.put("target",hunter.getTarget()==null?"none":hunter.getTarget().getUUID().toString());
        for(String field:java.util.List.of("TAG_INTENT","TAG_INTENT_UNTIL","TAG_TARGET_ID","TAG_DEST_X","TAG_DEST_Y","TAG_DEST_Z","TAG_NEXT_THINK","TAG_LAST_MOVE_COMMAND","TAG_ATTACK_COMMIT_UNTIL","TAG_NEXT_BACKLINE_ATTACK","TAG_LAST_BACKLINE_ATTACK")){
            String key=(String)movement.getField(field).get(null);var value=tag.get(key);
            String text=value==null?"missing":value.toString();
            result.put(field,(value==null?0:value.getId())+":"+(text.length()>160?text.substring(0,160):text));
        }
        return java.util.Collections.unmodifiableMap(result);
    }
    /** Ordinary AI may clear its opponent between scheduled native windows,
     * including nonmovement authority casts. Restore only Trial's still-valid
     * controlled target; preserve every native resource and decision deadline. */
    boolean reacquireTrialTarget(LivingEntity trialTarget){
        if(!SocietyPowerAccess.validTarget(hunter,trialTarget))return false;
        if(hunter.getTarget()!=trialTarget)hunter.setTarget(trialTarget);
        return true;
    }
    boolean cooldown(String id){return !NativePowerStorage.state(hunter).orElseThrow().ready(id,hunter.getServer().overworld().getGameTime());}
    void nativeClass(com.huntersandgates.classes.HunterRole role){
        String name=role==com.huntersandgates.classes.HunterRole.TANKER?"Tanker":role.displayName();
        try{profile.getClass().getField("hunterClass").set(profile,name);hunter.getEntityData().set(HunterEntity.DATA_HunterClass,name);}
        catch(ReflectiveOperationException error){throw new IllegalStateException("Cannot prepare the actual native class fixture",error);}
    }
    void deniedWithoutPayment(Runnable action){
        var old=NativePowerStorage.state(hunter).orElseThrow();int before=fatigue();
        try{
            long uses=profile.getClass().getField("combatSkillsUsed").getLong(profile);
            int level=profile.getClass().getField("level").getInt(profile);
            Object rank=profile.getClass().getField("rank").get(profile),role=profile.getClass().getField("hunterClass").get(profile);
            action.run();
            helper.assertTrue(old.equals(NativePowerStorage.state(hunter).orElseThrow())&&fatigue()==before
                            &&uses==profile.getClass().getField("combatSkillsUsed").getLong(profile)
                            &&level==profile.getClass().getField("level").getInt(profile)
                            &&java.util.Objects.equals(rank,profile.getClass().getField("rank").get(profile))
                            &&java.util.Objects.equals(role,profile.getClass().getField("hunterClass").get(profile)),
                    "A denied class technique preserves actual native fatigue, counters, cooldown state, level, rank and class");
        }catch(ReflectiveOperationException error){throw new IllegalStateException("Cannot inspect the native denied-cast fixture",error);}
    }
    void qualifyMonarch(com.huntersandgates.platform.PowerCatalog.Ability ability){
        var required=com.huntersandgates.monarch.MonarchTechniques.requiredIdentity(ability.id());
        if(required.isEmpty()&&com.huntersandgates.classes.HunterRole.forSkill(ability.id()).isEmpty())
            required=com.huntersandgates.monarch.MonarchRoster.definitions().stream()
                    .filter(job->com.huntersandgates.classes.HunterAdvancements.supports(job,ability))
                    .map(com.huntersandgates.monarch.MonarchRoster.Definition::id).findFirst();
        if(required.isEmpty()||required.get().equals(qualifiedMonarch))return;
        try{
            Class.forName("com.huntersandgates.test.NativeSocietyMonarchFixtures")
                    .getMethod("qualifyWithExplicitNpcOptIn",GameTestHelper.class,HunterEntity.class,String.class)
                    .invoke(null,helper,hunter,required.get());
            qualifiedMonarch=required.get();
        }catch(ReflectiveOperationException error){throw new IllegalStateException("Cannot qualify the real native Monarch fixture",error);}
    }
    int fatigue(){try{return profile.getClass().getField("combatFatigue").getInt(profile);}catch(ReflectiveOperationException e){throw new IllegalStateException(e);}}
    String diagnostic(String id){return " eligible="+SocietyPowerAccess.eligible(hunter)+" admitted="+PowerCombat.canUseAbility(hunter,id)
            +" removed="+hunter.isRemoved()+" noAi="+hunter.isNoAi()+" fatigue="+fatigue()+" family="+SocietyPowerAccess.family(hunter)
            +" target_valid="+SocietyPowerAccess.validTarget(hunter,hunter.getTarget())+" aim="+PowerCombat.aim(hunter)
            +" los="+(hunter.getTarget()!=null&&PowerCombat.hasLoadedLineOfSight(hunter,hunter.getTarget()))
            +" ray_end="+(hunter.getTarget()==null?"none":PowerCombat.blockedEnd((net.minecraft.server.level.ServerLevel)hunter.level(),hunter,hunter.getEyePosition(),hunter.getTarget().getEyePosition()))
            +" eye="+hunter.getEyePosition()+" target_eye="+(hunter.getTarget()==null?"none":hunter.getTarget().getEyePosition())
            +" target="+hunter.getTarget()+" position="+hunter.position()+" native_state="+NativePowerStorage.state(hunter)
            +" original_movement_preparation="+movementPreparation;}
    void nativeTag(String field,Object value){
        try{String key=(String)Class.forName("com.nexshey.huntersociety.combat.HunterCombatAIManager").getField(field).get(null);
            if(value instanceof Integer n)hunter.getPersistentData().putInt(key,n);else if(value instanceof Long n)hunter.getPersistentData().putLong(key,n);else hunter.getPersistentData().putString(key,value.toString());
        }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    void nativeBlock(LivingEntity attacker,float amount){
        try{
            var type=Class.forName("com.huntersandgates.test.NativeSocietyKineticGameTests");
            var force=type.getDeclaredMethod("forceClass",nativeFixture.getClass(),String.class);force.setAccessible(true);force.invoke(null,nativeFixture,"Tanker");
            hunter.getPersistentData().putInt("slr_hunter_defense_cd",0);
            var hit=type.getDeclaredMethod("hit",HunterEntity.class,LivingEntity.class,float.class,long.class,boolean.class);hit.setAccessible(true);
            hit.invoke(null,hunter,attacker,amount,4096L,false);
            helper.assertTrue(PowerCombat.kineticEnergy(hunter)>0,"Real managed native block supplies earned charge");
        }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    @Override public void close(){try{
        if(!qualifiedMonarch.isEmpty())Class.forName("com.huntersandgates.test.NativeSocietyMonarchFixtures")
                .getMethod("release",HunterEntity.class).invoke(null,hunter);
        observer.close();((AutoCloseable)nativeFixture).close();
    }catch(Exception e){throw new IllegalStateException(e);}}
}
