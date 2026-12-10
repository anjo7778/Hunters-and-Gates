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
    private static volatile UUID observedConstructId;
    private static volatile Map<String, Object> combatEvidence = Map.of();

    private NativeSocietyClientProbe() {}

    public static boolean ready(ServerPlayer player) {
        var server = player.getServer();
        return server != null && server.isSameThread() && NpcGuildBootstrap.isComplete(server)
                && HunterSocietySavedData.get(server.overworld()).isWorldAgeInitialized();
    }

    /** Prepare only fixtures; this method never calls the power engine or combat adapter. */
    public static void prepareCombat(ServerPlayer player) {
        var server = player.getServer();
        require(server != null && server.isSameThread(), "Native society save probe requires the server thread");
        require(expectedGrowth == null && fixtureId == null, "Native society save probe was already prepared");
        HunterSocietySavedData data = HunterSocietySavedData.get(server.overworld());
        require(NpcGuildBootstrap.isComplete(server) && data.isWorldAgeInitialized(),
                "Native society bootstrap and history must finish before the reconnect probe");

        UUID id = UUID.randomUUID();
        SocietyHunterProfile profile = new SocietyHunterProfile(
                id, null, "HG CLIENT TEST ONLY - persistence fixture", "E", "Fighter");
        profile.level = 41; // Existing native Advanced mastery permits the beam; Hunter rank remains E.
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
            carrier.hg$setGrowth(new NativeGrowthState(initial.hunterId(),
                    NpcGrowthProfile.awaken(E, D, X), initial.curve(), initial.baseAwakeningPower(),
                    initial.basePowerCeiling(), initial.nativeMasteryPotential(), initial.trainingSessions(),
                    initial.raids(), initial.wins(), initial.lastEvaluationCycle(), initial.sequence()));
            profile.trainingSessions++;
            HunterProgressionRules.awardXp(profile, 20);
            NativeGrowthState trained = carrier.hg$getGrowth();
            require(trained.growth().trainingProgress() == 4 && trained.trainingSessions() == 1
                            && profile.trainingSessions == 1 && profile.xp == 21,
                    "Native society reconnect fixture did not receive exactly one real training award");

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
            hunter.getPersistentData().putString("huntersgates_family_v1", "sans");
            require(player.serverLevel().addFreshEntity(hunter), "Native hunter combat fixture could not join");
            originalPresenceId = hunter.getUUID();

            NativePowerStorage.ensure(hunter);
            // Hold the two other Sans moves on cooldown to make the visual
            // fixture deterministic without editing any production definition.
            long heldUntil = player.serverLevel().getGameTime() + 72_000;
            NativePowerStorage.setState(hunter, new NativePowerState(profile.hunterId, "sans", 0,
                    Map.of("bone_barrage", heldUntil, "shortcut", heldUntil),
                    NativePowerStorage.state(hunter).orElseThrow().earnedMastery()));
            require(NpcPowerProfiles.family(hunter).orElseThrow().id().equals("sans"),
                    "Managed NPC family must resolve through its native character");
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

    public static void startCombat(ServerPlayer player) {
        HunterEntity hunter = hunter(player);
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
                        && construct.kind() == PowerConstructEntity.BLASTER);
        if (constructs.isEmpty()) return false;
        require(constructs.size() == 1, "Native NPC created duplicate blasters for one decision");
        observedConstructId = constructs.getFirst().getUUID();
        var cue=com.huntersandgates.families.sans.SansCastMotions.cue(hunter);
        castPresentationEvidence=Map.of("server_tick",player.serverLevel().getGameTime(),"actor",hunter.getUUID().toString(),
                "entity_id",hunter.getId(),"busy",com.huntersandgates.families.sans.SansCastMotions.busy(hunter),
                "cue",cue.<Map<String,Object>>map(c->Map.of("generation",c.generation(),"source",c.source(),
                        "gesture",c.gesture().name(),"until",c.until(),"native_playback",c.nativePlayback())).orElse(Map.of()));
        NativePowerState state = NativePowerStorage.state(hunter).orElseThrow();
        require(!state.ready("gaster_blaster", player.serverLevel().getGameTime()),
                "NPC's successful cast must record its persistent cooldown");
        require(profile.combatFatigue > fatigueBefore && profile.combatSkillsUsed == skillsBefore + 1,
                "NPC cast must charge native fatigue and count one skill use");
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
        evidence.put("family", "sans");
        evidence.put("ability", "gaster_blaster");
        evidence.put("normal_native_tick", true);
        evidence.put("caster_entity_uuid", originalPresenceId.toString());
        evidence.put("construct_uuid", observedConstructId.toString());
        evidence.put("native_fatigue_before", fatigueBefore);
        evidence.put("native_fatigue_after", profile.combatFatigue);
        evidence.put("native_skill_uses", profile.combatSkillsUsed - skillsBefore);
        evidence.put("target_health_before", targetHealthBefore);
        evidence.put("target_health_after", target.getHealth());
        combatEvidence = Map.copyOf(evidence);
        return true;
    }

    public static UUID observedConstructId() { return observedConstructId; }
    public static UUID casterEntityId(){return originalPresenceId;}
    private static volatile Map<String,Object> castPresentationEvidence=Map.of();
    public static Map<String,Object> castPresentationEvidence(){return castPresentationEvidence;}
    public static Map<String, Object> combatEvidence() { return combatEvidence; }

    /** Freeze only this fixture before the real world save/reopen. */
    public static void beforeSave(ServerPlayer player) {
        var profile = profile(player);
        HunterEntity hunter = hunter(player);
        require(!combatEvidence.isEmpty(), "Native NPC combat was not verified before persistence");
        expectedGrowth = carrier(profile).hg$getGrowth();
        expectedPowers = NativePowerStorage.state(hunter).orElseThrow();
        expectedNativeXp = profile.xp;
        expectedFatigue = profile.combatFatigue;
        expectedSkillsUsed = profile.combatSkillsUsed;
        require(expectedPowers.familyId().equals("sans"), "Native NPC family changed after casting");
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
                        && !expectedPowers.ready("bone_barrage", player.serverLevel().getGameTime()),
                "A replacement presence must inherit saved family and cooldowns from the native character");
        require(NpcPowerProfiles.potential(replacement).orElseThrow().ceiling().name()
                        .equals(expectedGrowth.growth().potentialCeiling().name()),
                "Replacement presence must read the same native hidden potential, not roll another one");
        replacement.discard();

        // Remove only the test-owned UUID after every persistence assertion.
        data.allHunterProfiles().remove(restored);
        data.setDirty();
        fixtureId = null;
        expectedGrowth = null;
        expectedPowers = null;
        expectedNativeXp = 0;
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
