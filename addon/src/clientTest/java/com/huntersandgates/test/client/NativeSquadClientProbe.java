package com.huntersandgates.test.client;

import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.platform.PowerCatalog;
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
import com.nexshey.huntersociety.mixin.MobGoalSelectorAccessor;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;
import net.solocraft.entity.GoblinKingEntity;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;
import net.solocraft.init.SololevelingModItems;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Mixed native roles, one native group and the ordinary HunterEntity combat tick.
 * Physical goals are held only during fixture setup to isolate heal/beam attribution.
 * Movement, guard recurrence and full encounters have separate native runtime tests.
 */
public final class NativeSquadClientProbe {
    private static final Logger LOG = LoggerFactory.getLogger(NativeSquadClientProbe.class);
    private static SocietyHunterProfile healerProfile, allyProfile;
    private static HunterEntity healer, ally;
    private static GoblinKingEntity enemy;
    private static ItemEntity loot;
    private static Set<UUID> priorDrops = Set.of();
    private static volatile UUID healerId, allyId, targetId, beamId, lootId;
    private static volatile String lootItem;
    private static volatile int lootCount;
    private static volatile float healedHealth;
    private static float initialAllyHealth, initialTargetHealth;
    private static int initialFatigue;
    private static long initialSkills, nativeReadyAfterHeal, healTick;
    private static boolean healObserved, castObserved, defeatObserved;
    private record NativeAction(String skill,int profileFatigue,int entityFatigue,long uses,long decided,long ready){}
    private static NativeAction healAction,customAction;
    private static int customFatigueBefore=-1;
    private static volatile Map<String, Object> evidence = Map.of();
    private static NativeNpcJobPolicyFixture npcPolicy;

    private NativeSquadClientProbe() {}

    /** Read-only test observation at the real native decision return, before asynchronous rendering/polling. */
    public static void nativeDecisionReturned(HunterEntity hunter){
        if(healer==null||hunter!=healer||hunter.level().isClientSide)return;
        var tag=hunter.getPersistentData();String skill=tag.getString(HunterCombatAIManager.TAG_LAST_SKILL);
        var action=new NativeAction(skill,healerProfile.combatFatigue,tag.getInt(HunterCombatAIManager.TAG_FATIGUE),
                healerProfile.combatSkillsUsed,tag.getLong(HunterCombatAIManager.TAG_LAST_DECISION),tag.getLong(HunterCombatAIManager.TAG_GLOBAL_READY));
        if(healAction==null&&skill.equals("Heal Beam")&&action.uses()==initialSkills+1)healAction=action;
    }

    /** Observe the exact custom commit. A later native return can follow fatigue regeneration,
     * whose entity pool is intentionally checkpointed to the profile only every 100 ticks. */
    public static void customCastEntered(HunterEntity hunter,PowerCatalog.Ability ability){
        if(hunter==healer&&ability.id().equals("gaster_blaster")&&customAction==null)
            customFatigueBefore=hunter.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE);
    }
    public static void customCastReturned(HunterEntity hunter,PowerCatalog.Ability ability,boolean success){
        if(hunter!=healer||!success||!ability.id().equals("gaster_blaster")||customAction!=null)return;
        var data=HunterSocietySavedData.get(hunter.getServer().overworld());
        var registered=HunterPresenceManager.profileFor(data,hunter);
        require(registered==healerProfile,"Custom action committed to a different native character record");
        var tag=hunter.getPersistentData();
        customAction=new NativeAction(tag.getString(HunterCombatAIManager.TAG_LAST_SKILL),registered.combatFatigue,
                tag.getInt(HunterCombatAIManager.TAG_FATIGUE),registered.combatSkillsUsed,
                tag.getLong(HunterCombatAIManager.TAG_LAST_DECISION),tag.getLong(HunterCombatAIManager.TAG_GLOBAL_READY));
        require(customAction.skill().equals("huntersgates:gaster_blaster")&&customAction.uses()==initialSkills+2
                        &&customFatigueBefore>=0&&customAction.entityFatigue()>customFatigueBefore
                        &&customAction.profileFatigue()==customAction.entityFatigue(),
                "Custom action did not atomically spend the existing native resource: before="+customFatigueBefore+", after="+customAction);
    }

    /** Every skill hold and fixture constraint is installed before combat begins. */
    public static void prepare(ServerPlayer player) {
        require(player.server.isSameThread() && healerId == null && NativeSocietyClientProbe.ready(player),
                "Native squad probe requires a fresh, initialized server-thread fixture");
        var data = HunterSocietySavedData.get(player.server.overworld());
        UUID group = UUID.randomUUID();
        healerProfile = character(player, "Squad healer", "Healer", 81, group,
                player.position().add(1, 0, 1));
        allyProfile = character(player, "Squad tank", "Tanker", 1, group,
                player.position().add(4, 0, 3));
        healer=presence(player,healerProfile);
        ally=presence(player,allyProfile);
        healerId = healer.getUUID();
        allyId = ally.getUUID();
        var carrier=(com.huntersandgates.society.NativeGrowthCarrier)(Object)healerProfile;var growth=carrier.hg$getGrowth();
        carrier.hg$setGrowth(new com.huntersandgates.society.NativeGrowthState(growth.hunterId(),growth.growth(),growth.curve(),
                growth.baseAwakeningPower(),growth.basePowerCeiling(),100,growth.trainingSessions(),growth.raids(),growth.wins(),
                growth.lastEvaluationCycle(),growth.sequence(),growth.boundedProgress()));
        npcPolicy=NativeNpcJobPolicyFixture.open(player,healer.getUUID());
        var nativeJob=com.huntersandgates.test.monarch.NativeSocietyMonarchQualificationFixture.qualify(healer,"judgment");
        require(com.huntersandgates.classes.HunterAdvancements.definition(healer).filter(job->job.id().equals("judgment")).isPresent()
                        &&com.huntersandgates.classes.HunterClassAccess.role(healer).filter(role->role==com.huntersandgates.classes.HunterRole.HEALER).isPresent(),
                "A genuine native Healer retains its base support class and owns the actual earlier earned Soul Warden job/claim for later beam offense");

        // Level 81 has all five E-rank healer skills. Keep the real Heal Beam ready,
        // holding the other skills to make the two successive action slots observable.
        var nativeSkills = HunterSkillLibrary.skillsFor(healerProfile);
        require(nativeSkills.stream().anyMatch(skill -> skill.name().equals("Heal Beam")),
                "Pinned native healer loadout does not contain Heal Beam");
        for (var skill : nativeSkills) {
            if (!skill.name().equals("Heal Beam")) healer.getPersistentData().putLong(cooldownKey(skill), Long.MAX_VALUE);
        }
        ally.getPersistentData().putLong(HunterCombatAIManager.TAG_GLOBAL_READY, Long.MAX_VALUE);
        // An earned job can certify the portfolio lazily during skill queries.
        // Bind through the same owner as the native squad test, then snapshot
        // resources only after every eligibility query has completed.
        var certified = com.huntersandgates.society.SocietyPowerAccess.portfolio(healer).orElseThrow();
        var held=new LinkedHashMap<String,Long>();
        for(var ability:com.huntersandgates.classes.HunterClassAccess.skills(healer))
            if(!ability.id().equals("gaster_blaster")&&com.huntersandgates.platform.PowerEvolution.canUse(healer,ability))held.put(ability.id(),Long.MAX_VALUE);
        require(held.size()<=NativePowerState.MAX_COOLDOWNS,"Class/job fixture cannot exceed original bounded native cooldown inventory");
        NativePowerState state = NativePowerStorage.state(healer).orElseThrow();
        require(!certified.families().isEmpty() && state.portfolio().preserves(certified),
                "The current healer must retain its original earned job portfolio before cooldown setup");
        NativePowerStorage.setState(healer,new NativePowerState(state.hunterId(),state.familyId(),state.globalReadyAt(),held,state.earnedMastery(),state.portfolio()));
        require(NativePowerStorage.state(healer).orElseThrow().portfolio().equals(state.portfolio()),
                "Holding unrelated skills must preserve all certified progress");

        ally.setHealth(ally.getMaxHealth() * .10f);
        initialAllyHealth = ally.getHealth();
        initialFatigue = healerProfile.combatFatigue;
        initialSkills = healerProfile.combatSkillsUsed;
        enemy = SololevelingModEntities.GOBLIN_KING.get().create(player.serverLevel());
        require(enemy != null, "Native squad hostile fixture could not be created");
        enemy.setPos(healer.position().add(0, 0, 16));
        enemy.setNoAi(true);
        enemy.setNoGravity(true);
        enemy.setPersistenceRequired();
        require(player.serverLevel().addFreshEntity(enemy), "Native squad hostile fixture could not join");
        enemy.setHealth(8); // Wounded fixture setup after native join initialization; subsequent damage is the real beam.
        priorDrops = Set.copyOf(player.serverLevel().getEntitiesOfClass(ItemEntity.class,
                enemy.getBoundingBox().inflate(6)).stream().map(ItemEntity::getUUID).toList());
        targetId = enemy.getUUID();
        initialTargetHealth = enemy.getHealth();
        var record = new LinkedHashMap<String, Object>();
        record.put("group_id", group.toString());
        record.put("caster_entity_uuid", healerId.toString());
        record.put("ally_entity_uuid", allyId.toString());
        record.put("target_entity_uuid", targetId.toString());
        record.put("target_type", BuiltInRegistries.ENTITY_TYPE.getKey(enemy.getType()).toString());
        record.put("roles", List.of("Healer", "Tanker"));
        record.put("family", "sans"); record.put("ability", "gaster_blaster");
        record.put("native_class","sololeveling:support_mage");record.put("native_job","judgment");
        record.put("native_job_fixture",nativeJob);record.put("no_family_assignment",true);
        record.put("physical_goals_held_in_fixture", true);
        record.put("completion_scope", "ordinary native heal, shared pacing, custom beam, attributed defeat and native crystal drop; no gate clear or deployment reward invocation");
        record.put("ally_health_before", initialAllyHealth);
        record.put("ally_max_health", ally.getMaxHealth());
        record.put("target_health_before", initialTargetHealth);
        record.put("native_fatigue_before", initialFatigue);
        evidence = Map.copyOf(record);
        data.setDirty();
    }

    /** Enable the real native tick; no engine call, damage or resource reset occurs here. */
    public static void start(ServerPlayer player) {
        require(player.server.isSameThread() && healer != null && enemy != null, "Native squad fixture is not ready");
        healer.setNoAi(false);
        ally.setNoAi(false);
        healer.setTarget(enemy);
        // The second hunter adopts this target through the native shared-group scan.
        ally.setTarget(null);
    }

    public static boolean observeHeal(ServerPlayer player) {
        if (healObserved) return true;
        if (ally.getHealth() <= initialAllyHealth||healAction==null) return false;
        var tag = healer.getPersistentData();
        String nativeSkill = healAction.skill();
        require(nativeSkill.equals("Heal Beam") && healAction.uses() == initialSkills + 1
                        &&healerProfile.combatSkillsUsed==initialSkills+1,
                "The first squad action was not exactly one real native Heal Beam");
        var powers = NativePowerStorage.state(healer).orElseThrow();
        require(powers.ready("gaster_blaster", player.server.overworld().getGameTime())
                        && player.serverLevel().getEntitiesOfClass(PowerConstructEntity.class,
                        healer.getBoundingBox().inflate(32), construct -> construct.ownedBy(healer)).isEmpty(),
                "Custom offense ran before the emergency native heal");
        require(healAction.profileFatigue() > initialFatigue&&healAction.profileFatigue()==healAction.entityFatigue(),
                "The heal did not spend the existing native fatigue pool at its commit: "+healAction);
        require(ally.getTarget() == enemy && allyProfile.combatSkillsUsed == 0,
                "The native teammate did not adopt the shared target or spent its held action slot");
        healTick = healAction.decided();
        nativeReadyAfterHeal = healAction.ready();
        require(nativeReadyAfterHeal > healTick, "Native heal did not establish a shared action delay");
        healedHealth = ally.getHealth();
        healObserved = true;
        var record = new LinkedHashMap<>(evidence);
        record.put("normal_native_tick", true);
        record.put("native_team_target_adopted", true);
        record.put("native_heal_skill", nativeSkill);
        record.put("heal_game_tick", healTick);
        record.put("native_ready_after_heal", nativeReadyAfterHeal);
        record.put("ally_health_after_heal", healedHealth);
        record.put("native_fatigue_after_heal", healAction.profileFatigue());
        record.put("native_resource_commit_observed", true);
        record.put("native_skill_uses_after_heal", healerProfile.combatSkillsUsed - initialSkills);
        record.put("custom_cooldown_untouched_at_heal", true);
        evidence = Map.copyOf(record);
        LOG.info("[huntersgates-squad] native heal before custom offense: ally {} -> {}, action tick {}, ready at {}",
                initialAllyHealth, healedHealth, healTick, nativeReadyAfterHeal);
        return true;
    }

    /** Observe the naturally scheduled second turn without changing any runtime timer. */
    public static boolean observeCast(ServerPlayer player) {
        if (castObserved) return true;
        var constructs = player.serverLevel().getEntitiesOfClass(PowerConstructEntity.class,
                healer.getBoundingBox().inflate(32), construct -> construct.ownedBy(healer)
                        && construct.kind() == PowerConstructEntity.BLASTER);
        if (constructs.isEmpty()||customAction==null) return false;
        require(healObserved && constructs.size() == 1, "Native squad beam appeared before its single observed heal");
        var state = NativePowerStorage.state(healer).orElseThrow();
        long readyAt = state.readyAt().getOrDefault("gaster_blaster", 0L);
        long castAt = readyAt - Math.max(50, PowerCatalog.get().abilities().get("gaster_blaster").cooldown());
        require(castAt >= nativeReadyAfterHeal && castAt > healTick
                        && healerProfile.combatSkillsUsed == initialSkills + 2
                        && healer.getPersistentData().getString(HunterCombatAIManager.TAG_LAST_SKILL)
                        .equals("huntersgates:gaster_blaster"),
                "The custom turn did not respect the natural native heal delay and shared skill counter");
        require(customAction.profileFatigue() > initialFatigue
                        && customAction.profileFatigue() == customAction.entityFatigue()
                        && state.globalReadyAt() > castAt,
                "The custom turn did not pay through the existing native fatigue and pacing state: "+customAction+", cast="+castAt+", ready="+state.globalReadyAt());
        beamId = constructs.getFirst().getUUID();
        castObserved = true;
        var record = new LinkedHashMap<>(evidence);
        record.put("construct_uuid", beamId.toString());
        record.put("cast_game_tick", castAt);
        record.put("native_fatigue_after_custom", customAction.profileFatigue());
        record.put("native_fatigue_before_custom_commit",customFatigueBefore);
        record.put("custom_resource_commit_observed",true);
        record.put("native_skill_uses_after_custom", healerProfile.combatSkillsUsed - initialSkills);
        record.put("ability_ready_at", readyAt);
        record.put("custom_global_ready_at", state.globalReadyAt());
        evidence = Map.copyOf(record);
        LOG.info("[huntersgates-squad] custom beam after native shared delay: cast tick {}, native ready {}, construct {}",
                castAt, nativeReadyAfterHeal, beamId);
        return true;
    }

    public static boolean observeDefeat(ServerPlayer player) {
        if (defeatObserved) return true;
        if (enemy.isAlive()) return false;
        require(castObserved && enemy.getHealth() <= 0 && enemy.getLastHurtByMob() == healer,
                "The observed squad enemy was not defeated by its actual native healer's attack");
        require(healerProfile.combatSkillsUsed == initialSkills + 2 && allyProfile.combatSkillsUsed == 0,
                "An unrelated class action obscured the observed heal-then-beam sequence");
        var drops = player.serverLevel().getEntitiesOfClass(ItemEntity.class, enemy.getBoundingBox().inflate(6),
                item -> !item.isRemoved() && !priorDrops.contains(item.getUUID())
                        && item.getItem().is(SololevelingModItems.MANA_CRYSTAL_A.get()));
        if (drops.isEmpty()) return false;
        require(drops.size() == 1 && drops.getFirst().getItem().getCount() == 1,
                "The native Goblin King death must create exactly one new native A-rank crystal drop");
        loot = drops.getFirst();
        lootId = loot.getUUID();
        lootItem = BuiltInRegistries.ITEM.getKey(loot.getItem().getItem()).toString();
        lootCount = loot.getItem().getCount();
        defeatObserved = true;
        var record = new LinkedHashMap<>(evidence);
        record.put("enemy_defeated", true);
        record.put("target_health_after", enemy.getHealth());
        record.put("defeat_game_tick", player.server.overworld().getGameTime());
        record.put("damage_owner_uuid", enemy.getLastHurtByMob().getUUID().toString());
        record.put("no_manual_cast_or_resource_action", true);
        record.put("native_loot_drop", true);
        record.put("loot_entity_uuid", lootId.toString());
        record.put("loot_item_id", lootItem);
        record.put("loot_count", lootCount);
        record.put("no_manual_reward_action", true);
        evidence = Map.copyOf(record);
        LOG.info("[huntersgates-squad] real enemy defeat attributed to healer {}, native skill uses {}, native drop {} {} x{}",
                healerId, healerProfile.combatSkillsUsed - initialSkills, lootId, lootItem, lootCount);
        return true;
    }

    /** Wait for the native 80-tick death animation; the reward is never moved or recreated. */
    public static boolean observeLootReady(ServerPlayer player) {
        require(player.server.isSameThread() && defeatObserved && enemy != null && loot != null,
                "Loot inspection requires the already observed native defeat and drop");
        if (!enemy.isRemoved() || player.serverLevel().getEntity(targetId) != null) return false;
        require(enemy.getRemovalReason() == net.minecraft.world.entity.Entity.RemovalReason.KILLED,
                "The native corpse must finish its own death animation before the loot frame");
        require(!loot.isRemoved() && player.serverLevel().getEntity(lootId) == loot
                        && BuiltInRegistries.ITEM.getKey(loot.getItem().getItem()).toString().equals(lootItem)
                        && loot.getItem().getCount() == lootCount,
                "The same automatically dropped crystal must remain after natural corpse removal");
        var record = new LinkedHashMap<>(evidence);
        record.put("corpse_cleared_naturally", true);
        record.put("corpse_removal_reason", enemy.getRemovalReason().name());
        record.put("corpse_clear_game_tick", player.server.overworld().getGameTime());
        record.put("loot_same_entity_after_corpse", true);
        evidence = Map.copyOf(record);
        return true;
    }

    /** Remove only the finished disposable scene after all framebuffer captures complete. */
    public static void finish(ServerPlayer player) {
        require(defeatObserved, "The native squad scene must finish before fixture cleanup");
        var data = HunterSocietySavedData.get(player.server.overworld());
        for (var pair : List.of(new Actor(healerProfile, healer), new Actor(allyProfile, ally))) {
            pair.profile.status = HunterLifeStatus.RETIRED;
            pair.profile.presenceAnchored = false;
            pair.profile.presenceEntityId = null;
            pair.entity.setTarget(null);
            PowerCombat.clear(pair.entity);
            PowerRuntime.clear(pair.entity);
            pair.entity.discard();
            net.solocraft.util.VesselClaimSavedData.get(player.server.overworld()).release(pair.profile.hunterId);
            data.allHunterProfiles().remove(pair.profile);
        }
        enemy.discard();
        loot.discard();
        data.setDirty();
        require(!com.huntersandgates.monarch.MonarchNativeAccess.hasAnyClaim(player.server,healerProfile.hunterId)
                        &&data.getHunterProfile(healerProfile.hunterId)==null&&data.getHunterProfile(allyProfile.hunterId)==null,
                "Finished disposable squad cleanup removes only its own two profiles and native job claim");
        npcPolicy.close();
        var receipt=new LinkedHashMap<String,Object>(evidence);receipt.put("fixture_profiles_and_claim_removed",true);
        receipt.put("npc_eligibility_fixture",npcPolicy.evidence());evidence=Map.copyOf(receipt);npcPolicy=null;
        healer = ally = null;
        enemy = null;
        loot = null;
    }

    public static UUID healerEntityId() { return healerId; }
    public static UUID allyEntityId() { return allyId; }
    public static UUID targetEntityId() { return targetId; }
    public static UUID observedConstructId() { return beamId; }
    public static UUID observedLootId() { return lootId; }
    public static String observedLootItem() { return lootItem; }
    public static int observedLootCount() { return lootCount; }
    public static float healedAllyHealth() { return healedHealth; }
    public static Map<String, Object> evidence() { return evidence; }

    private static SocietyHunterProfile character(ServerPlayer player, String name, String role,
            int level, UUID group, Vec3 position) {
        var profile = new SocietyHunterProfile(UUID.randomUUID(), null, "HG CLIENT TEST ONLY - " + name, "E", role);
        profile.level = level;
        profile.potential = 50;
        profile.awakeningPower = 100;
        profile.powerCeiling = 200;
        profile.combatPersonality = "SUPPORTIVE";
        profile.combatStrategy = role.equals("Healer") ? "TRIAGE" : "PROTECTOR";
        HunterProgressionRules.recalculatePower(profile);
        HunterSocietySavedData.get(player.server.overworld()).putHunterProfile(profile);
        NativeSocietyGrowthBridge.enroll(profile);
        profile.presenceGroupId = group;
        profile.presenceAnchored = true;
        profile.presenceX = position.x;
        profile.presenceY = position.y;
        profile.presenceZ = position.z;
        profile.presenceLastSeenTick = player.serverLevel().getGameTime();
        return profile;
    }

    private static HunterEntity presence(ServerPlayer player, SocietyHunterProfile profile) {
        var hunter = (HunterEntity) SololevelingModEntities.HUNTER.get().create(player.serverLevel());
        require(hunter != null, "Native squad presence could not be created");
        hunter.setPos(profile.presenceX, profile.presenceY, profile.presenceZ);
        hunter.setYRot(0);
        hunter.setNoAi(true);
        hunter.setNoGravity(true);
        profile.presenceEntityId = hunter.getUUID();
        HunterPresenceManager.syncIdentity(profile, hunter, player.serverLevel().getGameTime());
        require(player.serverLevel().addFreshEntity(hunter), "Native squad presence could not join");
        NativePowerStorage.ensure(hunter);
        // HunterEntity.baseTick still performs the production native combat decision.
        // Removing physical goal instances only in this disposable fixture prevents
        // basic attacks or a burst from obscuring the attributed beam/death capture.
        ((MobGoalSelectorAccessor) hunter).hunterSociety$getGoalSelector().removeAllGoals(goal -> true);
        hunter.setHealth(hunter.getMaxHealth());
        return hunter;
    }

    private static String cooldownKey(HunterSkillLibrary.Skill skill) {
        return "hs_ai_cd_" + skill.name().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }

    private record Actor(SocietyHunterProfile profile, HunterEntity entity) {}
}
