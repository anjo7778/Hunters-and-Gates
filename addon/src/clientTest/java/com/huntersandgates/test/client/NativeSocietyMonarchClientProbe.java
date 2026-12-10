package com.huntersandgates.test.client;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monarch.MonarchNativeAccess;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeGrowthState;
import com.huntersandgates.society.NativePowerState;
import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.SocietyPowerAccess;
import com.huntersandgates.test.monarch.NativeSocietyMonarchQualificationFixture;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.phys.Vec3;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;
import net.solocraft.util.VesselClaimSavedData;

/** Actual optional NPC actors for the two Shadow-only rendered cases; never player-cast evidence. */
public final class NativeSocietyMonarchClientProbe {
    private static HunterEntity hunter;
    private static Husk target;
    private static SocietyHunterProfile profile;
    private static String abilityId;
    private static float targetHealth;
    private static int fatigue;
    private static long skills;
    private static double attack, armor, baseScale;
    private static volatile UUID actorId;
    private static volatile String activeAbility;
    private static volatile Map<UUID,String> deployedBodies=Map.of();
    private static volatile Map<String,Object> frame=Map.of();
    private static final Map<String,Map<String,Object>> QUALIFICATIONS=new LinkedHashMap<>();
    private static final Map<String,Map<String,Object>> GAMEPLAY=new LinkedHashMap<>();
    private static final Set<String> CASTS=new LinkedHashSet<>();

    private NativeSocietyMonarchClientProbe() {}

    /** The known mastery, level and initial actor are declared disposable test preconditions. */
    public static UUID prepare(ServerPlayer observer,PowerCatalog.Ability ability){
        require(NativeSocietyClientProbe.ready(observer),"Native Society must initialize before an NPC Monarch gallery");
        require(hunter==null&&MonarchTechniques.npcOnly(ability.id()),"Only one explicit NPC-only gallery fixture may be active");
        var server=observer.server;var level=observer.serverLevel();var data=HunterSocietySavedData.get(server.overworld());
        abilityId=ability.id();activeAbility=abilityId;
        profile=new SocietyHunterProfile(UUID.randomUUID(),null,"HG CLIENT TEST ONLY - Shadow Monarch","E","Fighter");
        profile.level=100;profile.potential=100;profile.awakeningPower=100;profile.powerCeiling=200;
        HunterProgressionRules.recalculatePower(profile);data.putHunterProfile(profile);
        try{
            NativeSocietyGrowthBridge.enroll(profile);
            var carrier=(NativeGrowthCarrier)(Object)profile;var growth=carrier.hg$getGrowth();
            require(growth!=null,"The disposable native Hunter must enroll through its original owner");
            carrier.hg$setGrowth(new NativeGrowthState(growth.hunterId(),growth.growth(),growth.curve(),
                    growth.baseAwakeningPower(),growth.basePowerCeiling(),100,growth.trainingSessions(),
                    growth.raids(),growth.wins(),growth.lastEvaluationCycle(),growth.sequence(),growth.boundedProgress()));
            hunter=(HunterEntity)SololevelingModEntities.HUNTER.get().create(level);
            require(hunter!=null,"The actual native Hunter body must be available");
            hunter.setPos(observer.getX()+2,observer.getY(),observer.getZ()+3);hunter.setNoGravity(true);hunter.setNoAi(false);
            hunter.setYRot(0);hunter.setXRot(0);hunter.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            profile.presenceAnchored=true;profile.presenceEntityId=hunter.getUUID();
            profile.presenceX=hunter.getX();profile.presenceY=hunter.getY();profile.presenceZ=hunter.getZ();
            profile.presenceLastSeenTick=level.getGameTime();
            HunterPresenceManager.syncIdentity(profile,hunter,level.getGameTime());
            hunter.getPersistentData().putString("huntersgates_family_v1","necromancy");
            require(level.addFreshEntity(hunter),"The saved native Hunter body joins the integrated server");
            actorId=hunter.getUUID();NativePowerStorage.ensure(hunter);SocietyPowerAccess.portfolio(hunter);
            var old=NativePowerStorage.state(hunter).orElseThrow();var portfolio=old.portfolio();
            var progress=portfolio.families().get("necromancy");
            require(progress!=null,"The native fixture owns its declared primary Necromancy family");
            portfolio=portfolio.progress("necromancy",progress.preserveLegacy(PowerMastery.TRANSCENDENT,progress.legacyAbilities()));
            NativePowerStorage.setState(hunter,new NativePowerState(old.hunterId(),old.familyId(),0,Map.of(),PowerMastery.TRANSCENDENT,portfolio));
            hunter.getPersistentData().putLong(HunterCombatAIManager.TAG_LAST_DECISION,Long.MAX_VALUE);
            hunter.getPersistentData().putLong(HunterCombatAIManager.TAG_GLOBAL_READY,0);
            hunter.getPersistentData().putInt(HunterCombatAIManager.TAG_FATIGUE,0);profile.combatFatigue=0;
            QUALIFICATIONS.put(abilityId,NativeSocietyMonarchQualificationFixture.qualify(hunter,"shadow"));
            require(MonarchNativeAccess.identity(hunter).filter("shadow"::equals).isPresent(),"The real saved NPC must own its native Shadow claim");
            target=EntityType.HUSK.create(level);require(target!=null,"The hostile render target exists");
            target.setPos(hunter.getX(),hunter.getY(),hunter.getZ()+5);target.setNoAi(true);target.setNoGravity(true);target.setPersistenceRequired();
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);target.setHealth(500);
            require(level.addFreshEntity(target),"The real hostile target joins the integrated server");
            hunter.setTarget(target);require(NativeHunterAccess.isValidTarget(hunter,target),"The NPC gallery target passes original native hostility");
            fatigue=profile.combatFatigue;skills=profile.combatSkillsUsed;targetHealth=target.getHealth();
            attack=hunter.getAttributeValue(Attributes.ATTACK_DAMAGE);armor=hunter.getAttributeValue(Attributes.ARMOR);
            baseScale=hunter.getAttributeValue(Attributes.SCALE);data.setDirty();return actorId;
        }catch(Throwable failure){cleanup(observer);throw failure;}
    }

    /** Uses the paid original NPC admission adapter; no cooldown or fatigue is changed after setup. */
    public static void cast(ServerPlayer observer){
        require(hunter!=null&&hunter.getServer()==observer.server,"The original native actor remains loaded");
        hunter.setTarget(target);hunter.setDeltaMovement(Vec3.ZERO);
        require(PowerEngine.castNpc(hunter,PowerCatalog.get().abilities().get(abilityId)),"The real paid NPC Shadow cast commits");
        require(profile.combatFatigue>fatigue&&profile.combatSkillsUsed==skills+1,
                "Exactly one native NPC cast consumes fatigue and records one skill use");
        require(!NativePowerStorage.state(hunter).orElseThrow().ready(abilityId,observer.serverLevel().getGameTime()),
                "The paid NPC Shadow cast commits its original cooldown");
        var receipt=new LinkedHashMap<String,Object>();
        receipt.put("actor_scope","npc_only");receipt.put("native_cast_path","paid_native_npc_adapter");
        receipt.put("caster_entity_uuid",hunter.getUUID().toString());receipt.put("native_hunter_uuid",profile.hunterId.toString());
        receipt.put("native_monarch_id","shadow");receipt.put("native_unique_claim",true);
        receipt.put("native_fatigue_before",fatigue);receipt.put("native_fatigue_after",profile.combatFatigue);
        receipt.put("native_skill_uses",profile.combatSkillsUsed-skills);receipt.put("native_cooldown_committed",true);
        receipt.put("base_scale",baseScale);receipt.put("target_health_before",targetHealth);
        GAMEPLAY.put(abilityId,receipt);CASTS.add(abilityId);collectBodies();
    }

    public static boolean observeOutcome(ServerPlayer observer){
        require(hunter!=null&&GAMEPLAY.containsKey(abilityId),"A paid NPC cast must precede its functional observation");
        collectBodies();boolean retinue=abilityId.equals(MonarchTechniques.SHADOW_RETINUE);
        boolean actual=retinue?!deployedBodies.isEmpty()&&target.getHealth()<targetHealth
                :PowerRuntime.activeCount(hunter)>0&&(hunter.getAttributeValue(Attributes.ATTACK_DAMAGE)!=attack
                    ||hunter.getAttributeValue(Attributes.ARMOR)!=armor||hunter.getAttributeValue(Attributes.SCALE)!=baseScale);
        if(!actual)return false;
        var receipt=new LinkedHashMap<>(GAMEPLAY.get(abilityId));
        receipt.put("functional_outcome",retinue?"saved_retainer_deployed_and_damaged_hostile":"paid_manifestation_attributes_changed");
        receipt.put("target_health_after",target.getHealth());receipt.put("deployed_body_count",deployedBodies.size());
        receipt.put("deployed_body_types",deployedBodies.values().stream().distinct().sorted().toList());
        GAMEPLAY.put(abilityId,Map.copyOf(receipt));return true;
    }

    private static void collectBodies(){
        var bodies=new LinkedHashMap<UUID,String>();
        for(var body:hunter.level().getEntitiesOfClass(LivingEntity.class,hunter.getBoundingBox().inflate(32),
                entity->entity.getPersistentData().getString("huntersgates_summoner").equals(hunter.getUUID().toString())))
            bodies.put(body.getUUID(),BuiltInRegistries.ENTITY_TYPE.getKey(body.getType()).toString());
        deployedBodies=Map.copyOf(bodies);
    }

    /** Correlate the same server identities with actual visible client bodies in the captured world frame. */
    public static void frame(Frustum frustum){
        var mc=Minecraft.getInstance();String source=activeAbility;UUID actor=actorId;
        if(source==null||actor==null||mc.level==null){frame=Map.of();return;}
        boolean visibleActor=false;double scale=1,centerDot=-1;var visibleBodies=new LinkedHashSet<String>();
        for(var entity:mc.level.entitiesForRendering())if(frustum.isVisible(entity.getBoundingBoxForCulling())){
            if(entity.getUUID().equals(actor)&&entity instanceof HunterEntity nativeHunter){
                visibleActor=true;scale=nativeHunter.getAttributeValue(Attributes.SCALE);
                var camera=mc.gameRenderer.getMainCamera();var look=camera.getLookVector();
                centerDot=entity.position().add(0,entity.getBbHeight()*.55,0).subtract(camera.getPosition()).normalize()
                        .dot(new Vec3(look.x(),look.y(),look.z()).normalize());
            }
            String type=deployedBodies.get(entity.getUUID());
            if(type!=null&&type.equals(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString()))visibleBodies.add(type);
        }
        frame=Map.of("actor_scope","npc_only","source_ability",source,"caster_entity_uuid",actor.toString(),
                "native_actor_visible",visibleActor,"client_actor_scale",scale,"native_actor_center_dot",centerDot,
                "visible_retainer_types",visibleBodies.stream().sorted().toList());
    }

    public static boolean frameReady(String source){
        return source.equals(activeAbility)&&Boolean.TRUE.equals(frame.get("native_actor_visible"))
                &&(!source.equals(MonarchTechniques.SHADOW_RETINUE)||frame.get("visible_retainer_types") instanceof java.util.List<?> types&&!types.isEmpty());
    }
    public static Map<String,Object> frameEvidence(){return frame;}
    public static double baseScale(){return baseScale;}
    public static UUID actorId(){return actorId;}
    public static Set<String> casts(){return Set.copyOf(CASTS);}
    public static Map<String,Map<String,Object>> gameplay(){return Map.copyOf(GAMEPLAY);}
    public static Map<String,Map<String,Object>> qualifications(){return Map.copyOf(QUALIFICATIONS);}

    public static void cleanup(ServerPlayer observer){
        var server=observer.server;var data=HunterSocietySavedData.get(server.overworld());
        try{
            if(hunter!=null){PowerCombat.clear(hunter);PowerRuntime.clear(hunter);hunter.discard();}
            if(target!=null)target.discard();
            if(profile!=null){
                VesselClaimSavedData.get(server.overworld()).release(profile.hunterId);
                var current=data.getHunterProfile(profile.hunterId);if(current==profile)data.allHunterProfiles().remove(current);
                require(!MonarchNativeAccess.hasAnyClaim(server,profile.hunterId)&&data.getHunterProfile(profile.hunterId)==null,
                        "Only the disposable NPC profile and its native claim are removed at gallery cleanup");
                data.setDirty();
            }
            if(abilityId!=null&&GAMEPLAY.containsKey(abilityId)){
                var receipt=new LinkedHashMap<>(GAMEPLAY.get(abilityId));receipt.put("fixture_profile_and_claim_removed",true);
                GAMEPLAY.put(abilityId,Map.copyOf(receipt));
            }
        }finally{hunter=null;target=null;profile=null;actorId=null;activeAbility=null;abilityId=null;deployedBodies=Map.of();frame=Map.of();}
    }
    private static void require(boolean condition,String message){if(!condition)throw new AssertionError(message);}
}
