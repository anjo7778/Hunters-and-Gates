package com.huntersandgates.test.client;

import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.society.NativePowerState;
import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.combat.HunterSkillLibrary;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;

/** Actual Tank guard and paid Bulwark through original native AI; retired charge stays unavailable. */
public final class NativeTankGuardClientProbe {
    private static final String DEFENSE_COOLDOWN = "slr_hunter_defense_cd";
    private static final long GUARD_FIXTURE_SEED = 4096L;
    private static UUID hunterId, presenceId, targetId;
    private static SocietyHunterProfile originalProfile;
    private static NativePowerState savedPowers;
    private static int savedFatigue;
    private static long savedSkills;
    private static int fatigueBefore;
    private static long skillsBefore;
    private static float targetHealthBefore;
    private static volatile UUID observedEffectId;
    private static volatile Map<String, Object> evidence = Map.of();

    private NativeTankGuardClientProbe() {}
    public static boolean isFixturePresence(net.minecraft.world.entity.Entity entity){
        return hunterId!=null&&entity.getPersistentData().getString(HunterPresenceManager.TAG_PROFILE_ID).equals(hunterId.toString());
    }

    /** Setup holds native support skills; it never deals damage or grants charge/resources. */
    public static void prepare(ServerPlayer player) {
        require(player.server.isSameThread() && hunterId == null, "Tank probe requires a fresh server-thread fixture");
        require(NativeSocietyClientProbe.ready(player), "Native society initialization must finish before Tank proof");
        var data = HunterSocietySavedData.get(player.server.overworld());
        var profile = new SocietyHunterProfile(UUID.randomUUID(), null,
                "HG CLIENT TEST ONLY - native Tank fixture", "E", "Tanker");
        profile.level=1; // Actual ordinary native Tank class, without an independent family/job.
        profile.potential = 50;
        profile.awakeningPower = 100;
        profile.powerCeiling = 200;
        HunterProgressionRules.recalculatePower(profile);
        data.putHunterProfile(profile);
        NativeSocietyGrowthBridge.enroll(profile);
        profile.presenceAnchored = true;
        profile.presenceX = player.getX() + 1;
        profile.presenceY = player.getY();
        profile.presenceZ = player.getZ() + 1;
        profile.presenceLastSeenTick = player.serverLevel().getGameTime();

        HunterEntity hunter = (HunterEntity) SololevelingModEntities.HUNTER.get().create(player.serverLevel());
        require(hunter != null, "Native Tank presence could not be created");
        hunter.setPos(profile.presenceX, profile.presenceY, profile.presenceZ);
        hunter.setYRot(0);
        hunter.setNoAi(true); // Enabled only after the client arms the wave capture.
        hunter.setNoGravity(true);
        hunter.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        profile.presenceEntityId = hunter.getUUID();
        HunterPresenceManager.syncIdentity(profile, hunter, player.serverLevel().getGameTime());
        require(player.serverLevel().addFreshEntity(hunter), "Native Tank presence could not join");
        NativePowerStorage.ensure(hunter);
        require(NativePowerStorage.state(hunter).orElseThrow().familyId().equals("barriers"),
                "Tank fixture must resolve its native character's stable family");
        require(PowerCombat.kineticEnergy(hunter) == 0 && hunter.getPersistentData().getInt(DEFENSE_COOLDOWN) == 0,
                "Fresh Tank fixture already had guard energy or a defense cooldown");
        var powers=NativePowerStorage.state(hunter).orElseThrow();
        var held=new LinkedHashMap<String,Long>();
        for(var ability:com.huntersandgates.classes.HunterClassAccess.skills(hunter))
            if(!ability.id().equals("barriers_2"))held.put(ability.id(),player.server.overworld().getGameTime()+72_000);
        NativePowerStorage.setState(hunter,new NativePowerState(powers.hunterId(),powers.familyId(),0,held,powers.earnedMastery(),powers.portfolio()));
        require(!hunter.getPersistentData().contains("huntersgates_family_v1")&&powers.portfolio().families().isEmpty(),
                "Fresh ordinary Tank creates no independent family or progression");
        // The squad probe separately proves emergency native support priority.
        // Hold those class skills once, before combat, so this guard demonstration
        // reaches an offensive/unused native slot without changing its defense timer.
        for (var skill : HunterSkillLibrary.skillsFor(profile)) {
            switch (skill.kind()) {
                case HEAL, GROUP_HEAL, DEFENSE, TAUNT, BUFF, STEALTH, ESCAPE ->
                        hunter.getPersistentData().putLong("hs_ai_cd_" + skill.name()
                                .toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "_"), Long.MAX_VALUE);
                default -> { }
            }
        }

        Husk target = EntityType.HUSK.create(player.serverLevel());
        require(target != null, "Native Tank hostile target could not be created");
        target.setPos(profile.presenceX, profile.presenceY, profile.presenceZ + 4);
        target.setNoAi(true);
        target.setNoGravity(true);
        target.setPersistenceRequired();
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        target.setHealth(200);
        require(player.serverLevel().addFreshEntity(target), "Native Tank target could not join");
        hunterId = profile.hunterId;
        presenceId = hunter.getUUID();
        targetId = target.getUUID();
        originalProfile = profile;
        fatigueBefore = profile.combatFatigue;
        skillsBefore = profile.combatSkillsUsed;
        targetHealthBefore = target.getHealth();
        data.setDirty();
    }

    /** A real incoming hit chooses SLR's actual Tanker guard, without setting its outcome. */
    public static void earnGuard(ServerPlayer player) {
        HunterEntity hunter = hunter(player);
        Husk target = target(player);
        hunter.setNoAi(false);
        hunter.setTarget(target);
        require(hunter.getEntityData().get(HunterEntity.DATA_HunterClass).equals("Tanker"),
                "Native identity did not retain the Tanker defense class");
        require(PowerCombat.kineticEnergy(hunter) == 0 && hunter.getPersistentData().getInt(DEFENSE_COOLDOWN) == 0,
                "Guard proof must start with no fabricated charge or reset defense timer");
        float healthBefore = hunter.getHealth();
        LivingIncomingDamageEvent[] observed = new LivingIncomingDamageEvent[1];
        Consumer<LivingIncomingDamageEvent> seed = event -> {
            if (event.getEntity() == hunter && event.getSource().getEntity() == target) {
                observed[0] = event;
                // Fixture-only native RNG control. The normal SLR handler still
                // chooses, performs and cancels the block; no event is fabricated.
                hunter.level().random.setSeed(GUARD_FIXTURE_SEED);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, LivingIncomingDamageEvent.class, seed);
        try { hunter.hurt(hunter.damageSources().mobAttack(target), 12.0f); }
        finally { NeoForge.EVENT_BUS.unregister(seed); }
        require(observed[0] != null && observed[0].isCanceled(), "Actual native incoming hit did not finish as a guarded event");
        float blocked = observed[0].getAmount();
        double energy = PowerCombat.kineticEnergy(hunter);
        require(Float.isFinite(blocked) && blocked > 0 && hunter.getHealth() == healthBefore
                        &&energy==0,
                "Actual native Tank block must prevent health damage while retired charge remains zero");
        require(hunter.getPersistentData().getInt(DEFENSE_COOLDOWN) > 0,
                "Native block did not set its own defensive cooldown");
        require(profile(player).combatFatigue == fatigueBefore && profile(player).combatSkillsUsed == skillsBefore,
                "Fixture unexpectedly changed native combat resources before automatic release");
        var retired=com.huntersandgates.platform.PowerCatalog.get().abilities().get("kinetic_release");
        require(retired!=null&&retired.id().equals("kinetic_release")
                        &&retired.steps().stream().anyMatch(step->step.type()==com.huntersandgates.platform.PowerCatalog.Operator.KINETIC_RELEASE),
                "The refusal must exercise the actual retired Kinetic definition, not the current paid Tank Bulwark");
        var before=NativePowerStorage.state(hunter).orElseThrow();
        float targetHealth=target.getHealth();int effects=PowerRuntime.activeCount(hunter);
        require(!com.huntersandgates.platform.PowerEngine.castNpc(hunter,retired)
                        &&before.equals(NativePowerStorage.state(hunter).orElseThrow())&&target.getHealth()==targetHealth
                        &&PowerRuntime.activeCount(hunter)==effects&&PowerCombat.kineticEnergy(hunter)==0
                        &&profile(player).combatFatigue==fatigueBefore&&profile(player).combatSkillsUsed==skillsBefore,
                "A legitimate native guard cannot authorize the retired Kinetic definition, spend fatigue/cooldown or create an effect");
        // Block knockback must not move this controlled opponent out of release
        // range before the ordinary combat decision. Its health/resources stay intact.
        target.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        var record = new LinkedHashMap<String, Object>();
        record.put("family","barriers");record.put("ability","barriers_2");record.put("native_class","sololeveling:tanker");
        record.put("native_job",com.huntersandgates.classes.HunterAdvancements.definition(hunter).map(job->job.id()).orElse(""));
        record.put("no_family_assignment",true);record.put("retired_guard_denied",true);
        record.put("guard_source", "slr_hunter_ai_block");
        record.put("actual_damage_event", true); record.put("guard_event_canceled", true);
        record.put("fixture_rng_seed", GUARD_FIXTURE_SEED);
        record.put("caster_entity_uuid", presenceId.toString()); record.put("target_entity_uuid", targetId.toString());
        record.put("incoming_damage", 12.0f); record.put("blocked_damage", blocked);
        record.put("guard_health_before", healthBefore); record.put("guard_health_after", hunter.getHealth());
        record.put("energy_before", 0); record.put("energy_after_guard", energy);
        record.put("guard_game_tick", player.server.overworld().getGameTime());
        record.put("defense_cooldown_after_guard", hunter.getPersistentData().getInt(DEFENSE_COOLDOWN));
        evidence = Map.copyOf(record);
    }

    /** Read the completed ordinary AI cast; never calls the engine or resets a resource. */
    public static boolean observeBulwark(ServerPlayer player) {
        HunterEntity hunter = hunter(player);
        var state = NativePowerStorage.state(hunter).orElseThrow();
        long now = player.server.overworld().getGameTime();
        if (state.ready("barriers_2",now)) return false;
        var waves = player.serverLevel().getEntitiesOfClass(PowerEffectEntity.class, hunter.getBoundingBox().inflate(12),
                effect -> effect.ownedBy(hunter) && effect.style()==PowerEffectEntity.DOME
                        && "barriers_2".equals(effect.abilityId()));
        require(waves.size() == 1, "Native Tank cast must create exactly one owned protective dome");
        var wave = waves.getFirst();
        require(wave.age() < wave.lifetime(), "Native Tank dome expired before its paid cast was observed");
        var profile = profile(player);
        double energy = PowerCombat.kineticEnergy(hunter);
        require(energy == 0 && target(player).getHealth() < targetHealthBefore,
                "Actual native Tank Bulwark must damage its hostile target while retired charge remains zero");
        require(profile.combatFatigue > fatigueBefore && profile.combatSkillsUsed == skillsBefore + 1
                        && hunter.getPersistentData().getString(HunterCombatAIManager.TAG_LAST_SKILL).equals("huntersgates:barriers_2")
                        && state.globalReadyAt() > now && state.readyAt().getOrDefault("barriers_2",0L) > now,
                "Normal native Tank Bulwark must commit fatigue, exactly one skill use and both original cooldowns");
        observedEffectId = wave.getUUID();
        var record = new LinkedHashMap<>(evidence);
        record.put("normal_native_tick", true); record.put("effect_uuid", observedEffectId.toString());
        record.put("cast_game_tick", now); record.put("retired_energy_after_cast",energy);
        record.put("native_fatigue_before", fatigueBefore); record.put("native_fatigue_after", profile.combatFatigue);
        record.put("native_skill_uses", profile.combatSkillsUsed - skillsBefore);
        record.put("target_health_before", targetHealthBefore); record.put("target_health_after", target(player).getHealth());
        record.put("ability_ready_at", state.readyAt().get("barriers_2"));
        record.put("global_ready_at", state.globalReadyAt());
        evidence = Map.copyOf(record);
        return true;
    }

    /** Capture must finish before retirement makes transient effects ineligible. */
    public static void beforeSave(ServerPlayer player) {
        require(observedEffectId != null && !evidence.isEmpty(), "Tank proof did not observe an actual paid class Bulwark");
        var hunter = hunter(player);
        var profile = profile(player);
        savedPowers = NativePowerStorage.state(hunter).orElseThrow();
        savedFatigue = profile.combatFatigue;
        savedSkills = profile.combatSkillsUsed;
        profile.status = HunterLifeStatus.RETIRED;
        profile.presenceAnchored = false;
        profile.presenceEntityId = null;
        hunter.setTarget(null);
        PowerCombat.clear(hunter); PowerRuntime.clear(hunter);
        require(PowerCombat.kineticEnergy(hunter) == 0, "Completed native Tank fixture retained retired charge");
        hunter.discard(); target(player).discard();
        var record = new LinkedHashMap<>(evidence);
        record.put("transient_charge_cleared", true);
        evidence = Map.copyOf(record);
        HunterSocietySavedData.get(player.server.overworld()).setDirty();
    }

    public static void afterReconnect(ServerPlayer player) {
        var restored = profile(player);
        require(restored != originalProfile && savedPowers != null
                        && restored.combatFatigue == savedFatigue && restored.combatSkillsUsed == savedSkills,
                "Tank native profile or resource checkpoint did not survive actual save/rejoin");
        HunterEntity replacement = (HunterEntity) SololevelingModEntities.HUNTER.get().create(player.serverLevel());
        require(replacement != null && !replacement.getUUID().equals(presenceId), "Tank reconnect must use a fresh presence");
        HunterPresenceManager.syncIdentity(restored, replacement, player.serverLevel().getGameTime());
        require(savedPowers.equals(NativePowerStorage.state(replacement).orElseThrow())
                        && savedPowers.familyId().equals("barriers") && PowerCombat.kineticEnergy(replacement) == 0,
                "Actual Tank class-derived cooldowns must persist while retired guard charge remains empty");
        PowerCombat.clear(replacement);
        replacement.discard();
        require(savedPowers.portfolio().families().isEmpty()
                        &&com.huntersandgates.classes.HunterClassAccess.role(replacement).filter(role->role==com.huntersandgates.classes.HunterRole.TANKER).isPresent(),
                "Actual saved native Tank class/cooldowns survive replacement without independent progression");
        var record = new LinkedHashMap<>(evidence);
        record.put("save_rejoin_verified", true);
        evidence = Map.copyOf(record);
        var data = HunterSocietySavedData.get(player.server.overworld());
        data.allHunterProfiles().remove(restored); data.setDirty();
    }

    public static UUID observedEffectId() { return observedEffectId; }
    public static Map<String, Object> evidence() { return evidence; }

    private static SocietyHunterProfile profile(ServerPlayer player) {
        var profile = hunterId == null ? null : HunterSocietySavedData.get(player.server.overworld()).getHunterProfile(hunterId);
        require(profile != null, "Native Tank profile is missing");
        return profile;
    }
    private static HunterEntity hunter(ServerPlayer player) {
        var entity = presenceId == null ? null : player.serverLevel().getEntity(presenceId);
        require(entity instanceof HunterEntity, "Native Tank presence is missing");
        return (HunterEntity) entity;
    }
    private static Husk target(ServerPlayer player) {
        var entity = targetId == null ? null : player.serverLevel().getEntity(targetId);
        require(entity instanceof Husk, "Native Tank hostile target is missing");
        return (Husk) entity;
    }
    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
