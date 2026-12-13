package com.huntersandgates.test.client;

import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeGrowthState;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.NativePowerState;
import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.NpcGrowthProfile;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.platform.NpcPowerProfiles;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.platform.PowerRuntime;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.combat.HunterSkillLibrary;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.phys.Vec3;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;

import static com.huntersandgates.society.NpcGrowthProfile.HumanRank.*;

/**
 * Test-only probe across the rendered runner's actual singleplayer save/reopen.
 * The fixture chooses a known family and target. The cast itself must be made by
 * the normal native combat tick, then observed in server damage and client frames.
 * This does not claim natural encounter selection or physical-input playtesting.
 */
public final class NativeSocietyClientProbe {
    private static UUID fixtureId;
    private static boolean rare;
    private static String sourceAbility;
    private static Map<String,Object> rareQualification=Map.of();
    private static NativeNpcJobPolicyFixture rareNpcPolicy;
    private static Map<String,Object> nativeTrainingEvidence=Map.of();
    private static volatile Map<String,Object> classCombatEvidence=Map.of();
    private static NativeGrowthState expectedGrowth;
    private static NativePowerState expectedPowers;
    private static long expectedNativeXp;
    private static int expectedFatigue;
    private static long expectedSkillsUsed;
    private static Object originalProfile;
    private static UUID originalPresenceId;
    private static UUID targetId;
    private static float targetHealthBefore;
    private static int fatigueBefore;
    private static long skillsBefore;
    private static long releaseTick, releaseSkills;
    private static Map<String,Long> mageSupportDeadlines=Map.of();
    private static int releaseProfileFatigue, releaseBodyFatigue;
    private static volatile UUID observedConstructId;
    private static volatile Map<String, Object> combatEvidence = Map.of();

    private NativeSocietyClientProbe() {}

    public static boolean ready(ServerPlayer player) {
        var server = player.getServer();
        return server != null && server.isSameThread() && NpcGuildBootstrap.isComplete(server)
                && HunterSocietySavedData.get(server.overworld()).isWorldAgeInitialized();
    }

    /** Prepare only fixtures; this method never calls the power engine or combat adapter. */
    public static void prepareCombat(ServerPlayer player){prepareCombat(player,true);}
    private static void prepareCombat(ServerPlayer player,boolean advanced){
        rare=advanced;sourceAbility=rare?"gaster_blaster":"fire_1";
        var server = player.getServer();
        require(server != null && server.isSameThread(), "Native society save probe requires the server thread");
        require(expectedGrowth == null && fixtureId == null, "Native society save probe was already prepared");
        HunterSocietySavedData data = HunterSocietySavedData.get(server.overworld());
        require(NpcGuildBootstrap.isComplete(server) && data.isWorldAgeInitialized(),
                "Native society bootstrap and history must finish before the reconnect probe");

        UUID id = UUID.randomUUID();
        SocietyHunterProfile profile = new SocietyHunterProfile(
                id, null, "HG CLIENT TEST ONLY - "+(rare?"earned Soul Warden":"native Mage persistence"), "E", rare?"Fighter":"Mage");
        profile.level=rare?100:41; // Explicit native fixture level; rank remains E.
        profile.potential = 50;
        profile.awakeningPower = 100;
        profile.powerCeiling = 200;
        HunterProgressionRules.recalculatePower(profile);
        data.putHunterProfile(profile);
        try {
            NativeSocietyGrowthBridge.enroll(profile);
            NativeGrowthCarrier carrier = carrier(profile);
            NativeGrowthState initial = carrier.hg$getGrowth();
            require(initial != null, "Native society fixture was not enrolled after initialization");
            var preparedGrowth = new NativeGrowthState(initial.hunterId(),
                    NpcGrowthProfile.awaken(E, D, X), initial.curve(), initial.baseAwakeningPower(),
                    initial.basePowerCeiling(), rare?100:initial.nativeMasteryPotential(), initial.trainingSessions(),
                    initial.raids(), initial.wins(), initial.lastEvaluationCycle(), initial.sequence());
            boolean boundedWorld = com.huntersandgates.monarch.MonarchWorldSettings.active(server);
            // This explicitly supplied baseline must use the world's existing
            // policy before the real award. Adoption consumes old counters; it
            // must not consume this new training event as historical activity.
            if (boundedWorld) preparedGrowth = preparedGrowth.adoptBounded(
                    profile.trainingSessions, profile.raids, profile.wins);
            require(profile.trainingSessions == 0 && profile.raids == 0 && profile.wins == 0
                            && profile.xp == 0 && preparedGrowth.sequence() == 0,
                    "Native training fixture must begin with no prior activity or XP");
            carrier.hg$setGrowth(preparedGrowth);
            int nativeLevelBefore = profile.level;
            long nativeXpBefore = profile.xp;
            require(nativeLevelBefore == (rare?100:41), "Native training retains the declared fixture mastery level");
            profile.trainingSessions++;
            // The pinned native method returns levels gained. At its level-100
            // cap it returns zero before adding XP; training still counts once.
            int nativeLevelsGained = HunterProgressionRules.awardXp(profile, 20);
            long expectedXpAfter = nativeXpBefore + (rare?0:21);
            NativeGrowthState trained = carrier.hg$getGrowth();
            require(trained != null && carrier.hg$getQuarantinedGrowth() == null
                            && trained.hunterId().equals(id) && trained.trainingSessions() == 1
                            && trained.sequence() == preparedGrowth.sequence() + 1
                            && trained.raids() == 0 && trained.wins() == 0
                            && profile.trainingSessions == 1 && profile.raids == 0 && profile.wins == 0
                            && nativeLevelsGained == 0 && profile.xp == expectedXpAfter && profile.level == nativeLevelBefore,
                    "Native society training must retain one activity observation and exact capped or uncapped native mastery XP");
            require(trained.curve().equals(preparedGrowth.curve())
                            && trained.baseAwakeningPower() == preparedGrowth.baseAwakeningPower()
                            && trained.basePowerCeiling() == preparedGrowth.basePowerCeiling()
                            && trained.nativeMasteryPotential() == preparedGrowth.nativeMasteryPotential()
                            && trained.lastEvaluationCycle() == preparedGrowth.lastEvaluationCycle()
                            && trained.bounded() == boundedWorld
                            && trained.growth().equals(new NpcGrowthProfile(E, E, D, X, E, boundedWorld ? 0 : 4))
                            && java.util.Objects.equals(trained.boundedProgress(), preparedGrowth.boundedProgress()),
                    "Ordinary native training must retain bounded raw rank and ceilings, or the exact legacy four-unit award");
            nativeTrainingEvidence=Map.ofEntries(
                    Map.entry("scope","controlled_native_training_counter_and_mastery_cap"),Map.entry("profile_id",id.toString()),
                    Map.entry("raw_xp_input",20),Map.entry("native_mastery_capped",rare),
                    Map.entry("native_levels_gained",nativeLevelsGained),
                    Map.entry("native_level_before",nativeLevelBefore),Map.entry("native_level_after",profile.level),
                    Map.entry("native_xp_before",nativeXpBefore),Map.entry("native_xp_after",profile.xp),
                    Map.entry("training_sessions_before",preparedGrowth.trainingSessions()),Map.entry("training_sessions_after",trained.trainingSessions()),
                    Map.entry("growth_sequence_before",preparedGrowth.sequence()),Map.entry("growth_sequence_after",trained.sequence()),
                    Map.entry("growth_rules",trained.curve().id()),Map.entry("raw_growth_training_progress",trained.growth().trainingProgress()));

            fixtureId = id;
            expectedGrowth = trained;
            expectedNativeXp = profile.xp;
            originalProfile = profile;
            profile.presenceAnchored = true;
            profile.presenceX = player.getX() + 1;
            profile.presenceY = player.getY();
            profile.presenceZ = player.getZ() + 1;
            profile.presenceLastSeenTick = player.serverLevel().getGameTime();

            HunterEntity hunter = (HunterEntity) SololevelingModEntities.HUNTER.get().create(player.serverLevel());
            require(hunter != null, "Native hunter combat fixture could not be created");
            hunter.setPos(profile.presenceX, profile.presenceY, profile.presenceZ);
            hunter.setYRot(0);
            hunter.setNoAi(true); // Released only after the client has armed its capture.
            hunter.setNoGravity(true);
            profile.presenceEntityId = hunter.getUUID();
            HunterPresenceManager.syncIdentity(profile, hunter, player.serverLevel().getGameTime());
            require(player.serverLevel().addFreshEntity(hunter), "Native hunter combat fixture could not join");
            originalPresenceId = hunter.getUUID();

            NativePowerStorage.ensure(hunter);
            if(rare){
                rareNpcPolicy=NativeNpcJobPolicyFixture.open(player,hunter.getUUID());
                rareQualification=com.huntersandgates.test.monarch.NativeSocietyMonarchQualificationFixture.qualify(hunter,"judgment");
                require(com.huntersandgates.classes.HunterAdvancements.definition(hunter).filter(job->job.id().equals("judgment")).isPresent(),
                        "Actual saved native NPC owns its earlier earned class advancement and unique world claim");
            }
            long heldUntil=player.serverLevel().getGameTime()+72_000;
            var held=new LinkedHashMap<String,Long>();
            for(var ability:com.huntersandgates.classes.HunterClassAccess.skills(hunter))
                if(!ability.id().equals(sourceAbility)&&com.huntersandgates.platform.PowerEvolution.canUse(hunter,ability))held.put(ability.id(),heldUntil);
            require(held.size()<=NativePowerState.MAX_COOLDOWNS,"Original bounded native cooldown inventory cannot be exceeded by fixture setup");
            var current=NativePowerStorage.state(hunter).orElseThrow();
            NativePowerStorage.setState(hunter,new NativePowerState(profile.hunterId,current.familyId(),0,held,current.earnedMastery(),current.portfolio()));
            require(!hunter.getPersistentData().contains("huntersgates_family_v1")
                    &&com.huntersandgates.classes.HunterClassAccess.role(hunter).filter(role->role==(rare?
                        com.huntersandgates.classes.HunterRole.FIGHTER:com.huntersandgates.classes.HunterRole.MAGE)).isPresent(),
                    "The actual synced native class supplies the base kit without an independent family draw");
            fatigueBefore = profile.combatFatigue;
            skillsBefore = profile.combatSkillsUsed;

            Husk target = EntityType.HUSK.create(player.serverLevel());
            require(target != null, "Native NPC hostile target could not be created");
            target.setPos(profile.presenceX, profile.presenceY, profile.presenceZ + 16);
            target.setNoAi(true);
            target.setNoGravity(true);
            target.setPersistenceRequired();
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
            target.setHealth(200);
            require(player.serverLevel().addFreshEntity(target), "Native NPC target could not join");
            targetId = target.getUUID();
            targetHealthBefore = target.getHealth();
            data.setDirty();
        } catch (RuntimeException failure) {
            data.allHunterProfiles().remove(profile);
            data.setDirty();
            throw failure;
        }
    }

    private static int observedBodyFatigue(HunterEntity hunter) {
        var data = hunter.getPersistentData();
        return data.contains(HunterCombatAIManager.TAG_FATIGUE, net.minecraft.nbt.Tag.TAG_INT)
                ? data.getInt(HunterCombatAIManager.TAG_FATIGUE) : -1;
    }

    public static void startCombat(ServerPlayer player) {
        HunterEntity hunter = hunter(player);
        // Independent observation only. Keep the original pre-capture counters
        // as the assertion baseline even if the profile changes before release.
        var current = profile(player);
        releaseTick = player.serverLevel().getGameTime();
        releaseSkills = current.combatSkillsUsed;
        releaseProfileFatigue = current.combatFatigue;
        releaseBodyFatigue = observedBodyFatigue(hunter);
        // Match the dedicated Mage offensive fixture. A native support action
        // may otherwise spend a separate window before the observed projectile.
        // Only this new fixture body is touched. No extension after AI release.
        var held=new LinkedHashMap<String,Long>();
        if(!rare)for(var skill:HunterSkillLibrary.skillsFor(current)){
            switch(skill.kind()){
                case HEAL,GROUP_HEAL,DEFENSE,TAUNT,BUFF,STEALTH,ESCAPE -> {
                    String key="hs_ai_cd_"+skill.name().toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+","_");
                    long until=Math.max(hunter.getPersistentData().getLong(key),releaseTick+40);
                    hunter.getPersistentData().putLong(key,until);
                    held.put(key,until);
                }
                default -> { }
            }
        }
        mageSupportDeadlines=Map.copyOf(held);
        hunter.setNoAi(false);
        hunter.setTarget(target(player));
        hunter.getPersistentData().putLong(HunterCombatAIManager.TAG_GLOBAL_READY, 0);
        hunter.getPersistentData().putLong(HunterCombatAIManager.TAG_LAST_DECISION,
                player.serverLevel().getGameTime() - 20);
    }

    /** Observe a normal native-tick cast; never invokes the cast implementation. */
    public static boolean observeCast(ServerPlayer player) {
        HunterEntity hunter = hunter(player);
        var profile = profile(player);
        var constructs = player.serverLevel().getEntitiesOfClass(PowerConstructEntity.class,
                hunter.getBoundingBox().inflate(32), construct -> construct.ownedBy(hunter)
                        &&construct.kind()==(rare?PowerConstructEntity.BLASTER:PowerConstructEntity.SPELL)&&construct.sourceAbility().equals(sourceAbility));
        if (constructs.isEmpty()) return false;
        require(constructs.size()==1,"One original native NPC decision creates exactly one paid class/job projectile");
        require(mageSupportDeadlines.entrySet().stream().allMatch(e->
                        hunter.getPersistentData().getLong(e.getKey())==e.getValue()),
                "The Mage offensive decision must leave native support deadlines intact");
        observedConstructId = constructs.getFirst().getUUID();
        var cue=com.huntersandgates.families.sans.SansCastMotions.cue(hunter);
        if(rare)castPresentationEvidence=Map.of("server_tick",player.serverLevel().getGameTime(),"actor",hunter.getUUID().toString(),
                "entity_id",hunter.getId(),"busy",com.huntersandgates.families.sans.SansCastMotions.busy(hunter),
                "cue",cue.<Map<String,Object>>map(c->Map.of("generation",c.generation(),"source",c.source(),
                        "gesture",c.gesture().name(),"until",c.until(),"native_playback",c.nativePlayback())).orElse(Map.of()));
        NativePowerState state = NativePowerStorage.state(hunter).orElseThrow();
        require(!state.ready(sourceAbility,player.serverLevel().getGameTime()),
                "NPC's successful cast must record its persistent cooldown");
        require(profile.combatFatigue > fatigueBefore && profile.combatSkillsUsed == skillsBefore + 1,
                "NPC cast must charge native fatigue and count one skill use"
                        + " ability=" + sourceAbility + " elapsed=" + (player.serverLevel().getGameTime()-releaseTick)
                        + " projectile_age=" + constructs.getFirst().tickCount
                        + " profile_fatigue(setup/release/observed)=" + fatigueBefore + "/" + releaseProfileFatigue + "/" + profile.combatFatigue
                        + " body_fatigue(release/observed, -1=absent)=" + releaseBodyFatigue + "/" + observedBodyFatigue(hunter)
                        + " skills(setup/release/observed)=" + skillsBefore + "/" + releaseSkills + "/" + profile.combatSkillsUsed
                        + " same_profile=" + (profile == originalProfile) + " same_body=" + hunter.getUUID().equals(originalPresenceId));
        // Prevent unrelated native skills from damaging the target while this
        // already-created beam charges. Its damage is still the real engine path.
        hunter.getPersistentData().putLong(HunterCombatAIManager.TAG_GLOBAL_READY,
                player.serverLevel().getGameTime() + 1_200);
        hunter.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        hunter.setDeltaMovement(Vec3.ZERO);
        return true;
    }

    public static boolean observeDamage(ServerPlayer player) {
        Husk target = target(player);
        if (target.getHealth() >= targetHealthBefore) return false;
        var profile = profile(player);
        require(observedConstructId != null && profile.combatSkillsUsed == skillsBefore + 1,
                "Damage must follow the observed single NPC cast");
        var evidence = new LinkedHashMap<String, Object>();
        evidence.put("family",rare?"sans":"fire");evidence.put("ability",sourceAbility);
        evidence.put("native_training",nativeTrainingEvidence);
        evidence.put("native_class",com.huntersandgates.classes.HunterClassAccess.role(hunter(player)).orElseThrow().nativeId());
        evidence.put("native_job",com.huntersandgates.classes.HunterAdvancements.definition(hunter(player)).map(job->job.id()).orElse(""));
        evidence.put("native_job_fixture",rare?rareQualification:Map.of());evidence.put("no_family_assignment",true);
        evidence.put("normal_native_tick", true);
        evidence.put("caster_entity_uuid", originalPresenceId.toString());
        evidence.put("construct_uuid", observedConstructId.toString());
        evidence.put("native_fatigue_before", fatigueBefore);
        evidence.put("native_fatigue_after", profile.combatFatigue);
        evidence.put("native_skill_uses", profile.combatSkillsUsed - skillsBefore);
        if(!rare){
            evidence.put("offensive_fixture_release_tick",releaseTick);
            evidence.put("offensive_fixture_support_deadlines",mageSupportDeadlines);
        }
        evidence.put("target_health_before", targetHealthBefore);
        evidence.put("target_health_after", target.getHealth());
        if(rare)combatEvidence=Map.copyOf(evidence);else classCombatEvidence=Map.copyOf(evidence);
        return true;
    }

    public static UUID observedConstructId() { return observedConstructId; }
    public static UUID casterEntityId(){return originalPresenceId;}
    private static volatile Map<String,Object> castPresentationEvidence=Map.of();
    public static Map<String,Object> castPresentationEvidence(){return castPresentationEvidence;}
    public static Map<String, Object> combatEvidence() { return combatEvidence; }
    public static Map<String,Object> classCombatEvidence(){return classCombatEvidence;}

    /** End only this temporary rare owner after real paid damage/frame evidence.
     * A separate ordinary Mage supplies actual saved-profile/replacement proof. */
    public static void retireRareAndPrepareClassPersistence(ServerPlayer player){
        require(rare&&!combatEvidence.isEmpty(),"Real rare NPC gameplay must finish before releasing its unique claim");
        var original=profile(player);var actor=hunter(player);var data=HunterSocietySavedData.get(player.server.overworld());
        PowerCombat.clear(actor);PowerRuntime.clear(actor);target(player).discard();actor.discard();
        net.solocraft.util.VesselClaimSavedData.get(player.server.overworld()).release(original.hunterId);
        data.allHunterProfiles().remove(original);data.setDirty();
        require(data.getHunterProfile(original.hunterId)==null&&!com.huntersandgates.monarch.MonarchNativeAccess.hasAnyClaim(player.server,original.hunterId),
                "Only the completed disposable NPC profile and its own native claim are removed");
        rareNpcPolicy.close();
        var receipt=new LinkedHashMap<String,Object>(combatEvidence);receipt.put("fixture_profile_and_claim_removed",true);
        receipt.put("npc_eligibility_fixture",rareNpcPolicy.evidence());combatEvidence=Map.copyOf(receipt);rareNpcPolicy=null;
        fixtureId=null;expectedGrowth=null;expectedPowers=null;originalProfile=null;originalPresenceId=null;observedConstructId=null;targetId=null;
        prepareCombat(player,false);
    }

    /** Freeze only this fixture before the real world save/reopen. */
    public static void beforeSave(ServerPlayer player) {
        var profile = profile(player);
        HunterEntity hunter = hunter(player);
        require(!rare&&!classCombatEvidence.isEmpty(),"Actual ordinary Mage class combat must be verified before saved-world persistence");
        expectedGrowth = carrier(profile).hg$getGrowth();
        expectedPowers = NativePowerStorage.state(hunter).orElseThrow();
        expectedNativeXp = profile.xp;
        expectedFatigue = profile.combatFatigue;
        expectedSkillsUsed = profile.combatSkillsUsed;
        require(expectedPowers.familyId().equals("fire")&&expectedPowers.portfolio().families().isEmpty(),
                "Fresh ordinary native Mage keeps its class-derived cooldown key and has no independent power progression");
        profile.status = HunterLifeStatus.RETIRED;
        profile.presenceAnchored = false;
        profile.presenceEntityId = null;
        hunter.setTarget(null);
        PowerCombat.clear(hunter);
        PowerRuntime.clear(hunter);
        hunter.discard();
        target(player).discard();
        HunterSocietySavedData.get(player.server.overworld()).setDirty();
    }

    /** Call after the old integrated server has stopped and its saved world reopened. */
    public static void afterReconnect(ServerPlayer player) {
        var server = player.getServer();
        require(server != null && server.isSameThread(), "Native society reconnect probe requires the server thread");
        require(fixtureId != null && expectedGrowth != null && originalProfile != null,
                "Native society reconnect probe has no saved fixture expectation");
        HunterSocietySavedData data = HunterSocietySavedData.get(server.overworld());
        SocietyHunterProfile restored = data.getHunterProfile(fixtureId);
        require(restored != null, "Native society character was absent after the saved world reopened");
        require(restored != originalProfile, "Reconnect reused the original in-memory native character");
        NativeGrowthCarrier carrier = carrier(restored);
        require(expectedGrowth.equals(carrier.hg$getGrowth())
                        && restored.xp == expectedNativeXp
                        && restored.combatFatigue == expectedFatigue
                        && restored.combatSkillsUsed == expectedSkillsUsed
                        && restored.trainingSessions == expectedGrowth.trainingSessions()
                        && restored.raids == expectedGrowth.raids()
                        && restored.wins == expectedGrowth.wins(),
                "Native society identity, growth or reward checkpoint changed across actual world save/reopen");

        NativeSocietyGrowthBridge.onNativeAward(restored, 20);
        require(expectedGrowth.equals(carrier.hg$getGrowth()) && restored.xp == expectedNativeXp,
                "Reobserving the restored native outcome duplicated growth or native XP");
    }

    public static void afterPowerReconnect(ServerPlayer player) {
        var server = player.getServer();
        require(server != null && server.isSameThread() && expectedGrowth != null && expectedPowers != null,
                "Native power reconnect probe requires its saved server-side expectation");
        var data = HunterSocietySavedData.get(server.overworld());
        SocietyHunterProfile restored = profile(player);
        require(restored != originalProfile, "Power reconnect must use the newly loaded native character");

        HunterEntity replacement = (HunterEntity) SololevelingModEntities.HUNTER.get().create(player.serverLevel());
        require(replacement != null && !replacement.getUUID().equals(originalPresenceId),
                "Reconnect replacement must be a new native presence identity");
        HunterPresenceManager.syncIdentity(restored, replacement, player.serverLevel().getGameTime());
        require(expectedPowers != null && expectedPowers.equals(NativePowerStorage.state(replacement).orElseThrow())
                        && NpcPowerProfiles.family(replacement).orElseThrow().id().equals(expectedPowers.familyId())
                        && !expectedPowers.ready("fire_2",player.serverLevel().getGameTime()),
                "A replacement presence must inherit saved family and cooldowns from the native character");
        require(NpcPowerProfiles.potential(replacement).orElseThrow().ceiling().name()
                        .equals(expectedGrowth.growth().potentialCeiling().name()),
                "Replacement presence must read the same native hidden potential, not roll another one");
        require(com.huntersandgates.classes.HunterClassAccess.role(replacement).filter(role->role==com.huntersandgates.classes.HunterRole.MAGE).isPresent()
                        &&com.huntersandgates.classes.HunterAdvancements.definition(replacement).isEmpty(),
                "A genuine replacement presence retains the saved ordinary native Mage class and no unrelated rare job");
        var receipt=new LinkedHashMap<String,Object>(classCombatEvidence);receipt.put("actual_world_rejoined",true);
        receipt.put("exact_growth_and_native_xp_preserved",true);receipt.put("exact_cooldowns_and_fatigue_preserved",true);
        receipt.put("replacement_presence_uuid",replacement.getUUID().toString());receipt.put("original_profile_id",fixtureId.toString());
        classCombatEvidence=Map.copyOf(receipt);replacement.discard();

        // Remove only the test-owned UUID after every persistence assertion.
        data.allHunterProfiles().remove(restored);
        data.setDirty();
        fixtureId = null;
        expectedGrowth = null;
        expectedPowers = null;
        expectedNativeXp = 0;
        nativeTrainingEvidence = Map.of();
        expectedFatigue = 0;
        expectedSkillsUsed = 0;
        originalProfile = null;
    }

    private static SocietyHunterProfile profile(ServerPlayer player) {
        var profile = fixtureId == null ? null
                : HunterSocietySavedData.get(player.server.overworld()).getHunterProfile(fixtureId);
        require(profile != null, "Native NPC fixture profile is missing");
        return profile;
    }

    private static HunterEntity hunter(ServerPlayer player) {
        var entity = originalPresenceId == null ? null : player.serverLevel().getEntity(originalPresenceId);
        var profile=profile(player);
        require(entity instanceof HunterEntity, "Native NPC fixture presence is missing; current="+profile.presenceEntityId+" anchored="+profile.presenceAnchored+" status="+profile.status+" operation="+profile.operationalState);
        return (HunterEntity) entity;
    }
    public static boolean isFixturePresence(net.minecraft.world.entity.Entity entity){
        return fixtureId!=null&&entity.getPersistentData().getString(HunterPresenceManager.TAG_PROFILE_ID).equals(fixtureId.toString());
    }

    private static Husk target(ServerPlayer player) {
        var entity = targetId == null ? null : player.serverLevel().getEntity(targetId);
        require(entity instanceof Husk, "Native NPC fixture hostile target is missing");
        return (Husk) entity;
    }

    private static NativeGrowthCarrier carrier(SocietyHunterProfile profile) {
        return (NativeGrowthCarrier) (Object) profile;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
