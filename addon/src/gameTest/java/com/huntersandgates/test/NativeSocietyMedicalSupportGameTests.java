package com.huntersandgates.test;

import com.huntersandgates.evolution.EvolutionPolicy;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.immersion.FirstAidPolicy;
import com.huntersandgates.immersion.ProfessionDutyService;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeGrowthCodec;
import com.huntersandgates.society.NativeGrowthState;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.nexshey.huntersociety.simulation.HunterSocietySimulation;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;

/**
 * Controlled prerequisites: native bootstrap, real registered medic bodies and
 * already-adopted continuation where stated, a survival player with finite food,
 * and a native hostile opponent of specified damage. Each positive source uses
 * Mob.doHurtTarget, actual native quiet ticks, ProfessionDutyService.interact,
 * native heal/cancellation, original work commitment and the original save codec.
 * Artificial health and fabricated civic reports occur only in negative controls.
 * These are codec reload checks, not a claim of process-restart gameplay.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMedicalSupportGameTests {
    private static final String EARNED = "huntersgates_medical_support_earned";
    private static final String DISABLED = "huntersgates_medical_support_disabled";
    private static final String NEGATIVE = "huntersgates_medical_support_negative";
    private static final Set<Fixture> ACTIVE = new LinkedHashSet<>();
    private static final int QUIET = FirstAidPolicy.COMBAT_QUIET_TICKS + 5;

    @BeforeBatch(batch = EARNED) public static void prepareEarned(ServerLevel level) { prepare(level); }
    @BeforeBatch(batch = DISABLED) public static void prepareDisabled(ServerLevel level) { prepare(level); }
    @BeforeBatch(batch = NEGATIVE) public static void prepareNegative(ServerLevel level) { prepare(level); }
    @AfterBatch(batch = EARNED) public static void closeEarned(ServerLevel level) { cleanup(level); }
    @AfterBatch(batch = DISABLED) public static void closeDisabled(ServerLevel level) { cleanup(level); }
    @AfterBatch(batch = NEGATIVE) public static void closeNegative(ServerLevel level) { cleanup(level); }
    private static void prepare(ServerLevel level) { NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level); }
    private static void cleanup(ServerLevel level) {
        for (var fixture : List.copyOf(ACTIVE)) fixture.closeUnchecked();
        NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level);
    }

    @GameTest(template = "empty", batch = EARNED, timeoutTicks = 12_000)
    public static void nativeMedicalWorkAwardsExactXpAndPersistsItsOwnReplayCheckpoint(GameTestHelper helper) {
        open(helper, fixture -> {
            var medic = fixture.medic(true);
            later(fixture, 80, () -> {
                fixture.patient.acknowledgeNativeTeleports();
                fixture.hit(false, false, false);
                int hitTick = fixture.patient.player.tickCount;
                helper.assertTrue(!fixture.treat(medic).ok(), "A recent native hostile hit still requires the original quiet period");
                later(fixture, QUIET, () -> {
                    helper.assertTrue(fixture.patient.player.tickCount - hitTick >= FirstAidPolicy.COMBAT_QUIET_TICKS,
                            "Actual native player ticks complete the medical quiet period");
                    NativeGrowthState earned = fixture.assertTreatment(medic, 2, 7, true);
                    CompoundTag after = fixture.profile(medic).save();
                    helper.assertTrue(!fixture.treat(medic).ok() && after.equals(fixture.profile(medic).save()),
                            "The same original professional-work day cannot replay its heal, cost or XP");
                    for (var topic : List.of(CivicState.Topic.RESCUE, CivicState.Topic.DISCOVERY))
                        CivicService.recordAchievement(fixture.base.server, UUID.randomUUID(), medic.id(), 0, topic, true);
                    helper.assertTrue(earned.equals(growth(fixture.profile(medic))),
                            "Generic civic rescue/discovery labels are negative controls and grant no XP");
                    fixture.reload();
                    helper.assertTrue(earned.equals(growth(fixture.profile(medic)))
                                    && !fixture.treat(medic).ok(),
                            "Native profile and life reload preserve the exact award and reject the actual producer's replay");
                    fixture.log("earned", medic);
                    fixture.finish();
                });
            });
        });
    }

    @GameTest(template = "empty", batch = DISABLED, timeoutTicks = 12_000)
    public static void disabledAndNeverAdoptedAppointmentsCannotBankSupportXp(GameTestHelper helper) {
        open(helper, fixture -> {
            var adopted = fixture.medic(true);
            fixture.enabled(false);
            var untouched = fixture.medic(false);
            later(fixture, 80, () -> {
                fixture.patient.acknowledgeNativeTeleports();
                fixture.hit(false, false, false);
                later(fixture, QUIET, () -> {
                    var before = growth(fixture.profile(adopted));
                    fixture.assertTreatment(adopted, 2, 0, true);
                    var consumed = growth(fixture.profile(adopted));
                    helper.assertTrue(consumed.evolution().progress().equals(before.evolution().progress())
                                    && consumed.evolution().medicalSupport() != null,
                            "An adopted but disabled actor consumes the actual work source without granting XP");
                    helper.assertTrue(fixture.treat(untouched).ok()
                                    && (growth(fixture.profile(untouched)) == null || growth(fixture.profile(untouched)).evolution() == null),
                            "Real healing cannot adopt a never-adopted NPC or manufacture a continued XP owner");
                    fixture.reload();
                    fixture.enabled(true);
                    helper.assertTrue(!fixture.treat(adopted).ok() && !fixture.treat(untouched).ok()
                                    && consumed.equals(growth(fixture.profile(adopted)))
                                    && (growth(fixture.profile(untouched)) == null || growth(fixture.profile(untouched)).evolution() == null),
                            "Reload and re-enable cannot replay disabled work or retrofit the untouched actor's appointment");
                    fixture.log("disabled-consumed", adopted);
                    fixture.finish();
                });
            });
        });
    }

    @GameTest(template = "empty", batch = NEGATIVE, timeoutTicks = 16_000)
    public static void onlyUncancelledAttributedRecoveryCanEarnMedicalSupportXp(GameTestHelper helper) {
        open(helper, fixture -> later(fixture, 80, () -> {
            fixture.patient.acknowledgeNativeTeleports();
            scenario(fixture, 0);
        }));
    }

    private enum Scenario { RAW_HEALTH, FARMED, FRIENDLY, CANCELLED_DAMAGE, CANCELLED_HEAL,
        PARTIAL_HEAL, GENERIC_RECOVERY, RAW_RECOVERY, RAW_DAMAGE_AFTER_WOUND, NESTED_HEAL }

    private static void scenario(Fixture fixture, int index) throws Exception {
        if (index == Scenario.values().length) { fixture.finish(); return; }
        Scenario kind = Scenario.values()[index]; var helper = fixture.base.helper;
        var player = fixture.patient.player;
        player.setHealth(player.getMaxHealth());
        var medic = fixture.medic(true);
        if (kind == Scenario.RAW_HEALTH) player.setHealth(player.getMaxHealth() - 4);
        else {
            fixture.hit(kind == Scenario.FARMED, kind == Scenario.FRIENDLY, kind == Scenario.CANCELLED_DAMAGE);
            if (kind == Scenario.CANCELLED_DAMAGE || kind == Scenario.FRIENDLY)
                player.setHealth(player.getMaxHealth() - 4);
            if (kind == Scenario.GENERIC_RECOVERY) {
                player.heal(player.getMaxHealth());
                helper.assertTrue(player.getHealth() == player.getMaxHealth(), "Ordinary native healing consumes the original wound budget");
                player.setHealth(player.getMaxHealth() - 4);
            }
            if (kind == Scenario.RAW_RECOVERY) {
                player.setHealth(player.getMaxHealth());
                player.setHealth(player.getMaxHealth() - 4);
            }
            if (kind == Scenario.RAW_DAMAGE_AFTER_WOUND) player.setHealth(player.getHealth() - 1);
        }
        int hitTick = player.tickCount;
        later(fixture, QUIET, () -> {
            helper.assertTrue(player.tickCount - hitTick >= FirstAidPolicy.COMBAT_QUIET_TICKS,
                    "The original entity's quiet period advances through actual native ticks for " + kind);
            var before = growth(fixture.profile(medic));
            if (kind == Scenario.CANCELLED_HEAL) {
                Consumer<LivingHealEvent> cancel = event -> { if (event.getEntity() == player) event.setCanceled(true); };
                NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, LivingHealEvent.class, cancel);
                try {
                    float health = player.getHealth(); int days = fixture.life().person(medic.id()).workDays();
                    helper.assertTrue(!fixture.treat(medic).ok() && player.getHealth() == health
                                    && fixture.life().person(medic.id()).workDays() == days
                                    && before.equals(growth(fixture.profile(medic))),
                            "A cancelled native heal commits neither a work appointment nor support XP");
                } finally { NeoForge.EVENT_BUS.unregister(cancel); }
                fixture.assertTreatment(medic, 2, 7, true);
            } else if (kind == Scenario.PARTIAL_HEAL) {
                Consumer<LivingHealEvent> partial = event -> { if (event.getEntity() == player) event.setAmount(1); };
                NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, LivingHealEvent.class, partial);
                try { fixture.assertTreatment(medic, 1, 3, true); }
                finally { NeoForge.EVENT_BUS.unregister(partial); }
            } else if (kind == Scenario.NESTED_HEAL) {
                boolean[] nested = {false};
                Consumer<LivingHealEvent> callback = event -> {
                    if (event.getEntity() != player || nested[0]) return;
                    nested[0] = true;
                    player.heal(2);
                    event.setCanceled(true);
                };
                NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, LivingHealEvent.class, callback);
                try { fixture.assertTreatment(medic, 2, 0, false); }
                finally { NeoForge.EVENT_BUS.unregister(callback); }
            } else fixture.assertTreatment(medic, 2, 0, false);
            fixture.log(kind.name(), medic);
            later(fixture, 1, () -> scenario(fixture, index + 1));
        });
    }

    @FunctionalInterface private interface Action { void run() throws Exception; }
    @FunctionalInterface private interface Start { void run(Fixture fixture) throws Exception; }
    private static void later(Fixture fixture, int ticks, Action action) {
        fixture.base.helper.runAfterDelay(ticks, () -> {
            try { action.run(); }
            catch (Throwable failure) { fixture.closeUnchecked(); rethrow(failure); }
        });
    }
    private static void rethrow(Throwable failure) {
        if (failure instanceof Error error) throw error;
        if (failure instanceof RuntimeException error) throw error;
        throw new IllegalStateException("Native medical-support fixture failed", failure);
    }
    private static void open(GameTestHelper helper, Start action) {
        var city = new com.huntersandgates.country.CountryState(56,
                new com.huntersandgates.country.CountryConfig(1, 65_536, 0)).country(0).cities().getFirst();
        ChunkPos center = new ChunkPos(new BlockPos(city.x(), 80, city.z()));
        boolean ready = true;
        for (int x = center.x - 1; x <= center.x + 1; x++) for (int z = center.z - 1; z <= center.z + 1; z++) {
            ChunkPos chunk = new ChunkPos(x, z);
            ready &= helper.getLevel().areEntitiesLoaded(chunk.toLong())
                    && helper.getLevel().isPositionEntityTicking(chunk.getMiddleBlockPosition(80));
        }
        if (!ready) {
            helper.assertTrue(helper.getTick() < 9_000, "The original capital chunks become entity-ticking before clinical actors are created");
            helper.runAfterDelay(1, () -> open(helper, action)); return;
        }
        Fixture fixture = null;
        try {
            var data = HunterSocietySavedData.get(helper.getLevel().getServer().overworld());
            NpcGuildBootstrap.ensureNpcGuildsNow(helper.getLevel().getServer());
            for (int i = 0; i < 366 && !data.isWorldAgeInitialized(); i++) HunterSocietySimulation.tick(helper.getLevel().getServer());
            helper.assertTrue(data.isWorldAgeInitialized(), "The original native world-age bootstrap is complete before measured care");
            fixture = new Fixture(helper); ACTIVE.add(fixture); action.run(fixture);
        } catch (Throwable failure) {
            if (fixture != null) fixture.closeUnchecked();
            rethrow(failure);
        }
    }

    private record Medic(UUID id, HunterEntity body) {}
    private static NativeGrowthState growth(SocietyHunterProfile profile) {
        return ((NativeGrowthCarrier) (Object) profile).hg$getGrowth();
    }
    private static final class Fixture implements AutoCloseable {
        final NativeSocietyGateRightsGameTests.Fixture base;
        final TestHunters patient;
        final List<Medic> medics = new ArrayList<>();
        final boolean previouslyEnabled;
        boolean closed;
        Fixture(GameTestHelper helper) throws Exception {
            base = new NativeSocietyGateRightsGameTests.Fixture(helper);
            previouslyEnabled = EvolutionPolicyServer.npcGrowthEnabled(base.server);
            enabled(true);
            patient = base.player(false);
            patient.observeNativePresences();
            patient.player.setGameMode(GameType.SURVIVAL);
            patient.player.getAbilities().instabuild = false;
            patient.player.getAbilities().invulnerable = false;
            patient.player.setNoGravity(true);
            patient.player.setPos(base.fixtureOrigin.getX() + .5, base.fixtureOrigin.getY(), base.fixtureOrigin.getZ() + .5);
            patient.player.getFoodData().setFoodLevel(10);
            patient.player.getFoodData().setSaturation(0);
            patient.acknowledgeNativeTeleports();
            helper.assertTrue(base.server.getPlayerList().getPlayer(patient.player.getUUID()) == patient.player,
                    "The actual native login provides a survival patient and a presence observer");
        }
        LifeState life() { return SocietyServices.state(base.server).life(); }
        SocietyHunterProfile profile(Medic medic) { return base.data.getHunterProfile(medic.id()); }
        Medic medic(boolean adopted) {
            var helper = base.helper;
            var profile = new SocietyHunterProfile(UUID.randomUUID(), null, "Medical support " + medics.size(), "E", "Healer");
            profile.level = 100; profile.potential = 50; profile.ambition = 50;
            profile.awakeningPower = 100; profile.powerCeiling = 200; profile.power = 100;
            profile.marketGold = 500; profile.markIndependent(); base.data.putHunterProfile(profile);
            life().enroll(profile.hunterId, LifeState.Career.MEDICAL_WORKER, LifeState.Specialty.MEDIC,
                    "Treat actual patients", false, 25, false, base.cycle(), 0, 0);
            base.countries.enroll(profile.hunterId, false, "", base.fixtureOrigin.getX(), base.fixtureOrigin.getZ(), true, null, base.cycle());
            SocietyServices.state(base.server).civic().observe(profile.hunterId, false, profile.name, 0, "E", CivicState.LicenseStatus.ACTIVE, base.cycle());
            if (adopted) {
                NativeSocietyGrowthBridge.enroll(profile);
                var before = growth(profile);
                helper.assertTrue(before != null, "The original native identity is enrollable before the controlled adopted-save prerequisite");
                var migrated = before.enableEvolution(profile.level, profile.xp, profile.power, profile.trainingSessions, profile.raids, profile.wins);
                var save = profile.save(); save.put(NativeGrowthCodec.TAG_KEY, NativeGrowthCodec.write(migrated));
                NativeSocietyGrowthBridge.readProfile(profile, save);
                helper.assertTrue(growth(profile).evolution() != null, "The saved adopted baseline uses the production inline codec");
            }
            var body = (HunterEntity) SololevelingModEntities.HUNTER.get().create(helper.getLevel());
            helper.assertTrue(body != null, "The pinned original Hunter entity factory exists");
            double angle = medics.size() * .6;
            body.setPos(patient.player.getX() + Math.cos(angle) * 2, patient.player.getY(), patient.player.getZ() + Math.sin(angle) * 2);
            body.setNoGravity(true); body.setNoAi(true);
            HunterPresenceManager.syncIdentity(profile, body, helper.getLevel().getGameTime());
            helper.assertTrue(helper.getLevel().addFreshEntity(body), "The real native medic body enters the loaded server entity lookup");
            profile.presenceEntityId = body.getUUID(); profile.presenceAnchored = true;
            profile.presenceX = body.getX(); profile.presenceY = body.getY(); profile.presenceZ = body.getZ();
            profile.presenceLastSeenTick = helper.getLevel().getGameTime();
            var medic = new Medic(profile.hunterId, body); medics.add(medic); return medic;
        }
        ProfessionDutyService.Result treat(Medic medic) { return ProfessionDutyService.interact(patient.player, medic.id()); }
        NativeGrowthState assertTreatment(Medic medic, float healed, long rawXp, boolean receipt) {
            var helper = base.helper; var profile = profile(medic);
            var before = growth(profile); float health = patient.player.getHealth();
            long gold = profile.marketGold, training = profile.trainingSessions, raids = profile.raids, wins = profile.wins;
            int work = life().person(medic.id()).workDays();
            var result = treat(medic);
            helper.assertTrue(result.ok(), "The original professional service completes the actual appointment: " + result.message());
            var after = growth(profile(medic));
            helper.assertTrue(patient.player.getHealth() == health + healed && life().person(medic.id()).workDays() == work + 1,
                    "Only actual native recovery commits the original finite professional-work day");
            helper.assertTrue(after.evolution().progress().equals(before.evolution().progress().award(rawXp, before.evolution().efficiencyPermille()))
                            && profile(medic).marketGold == gold && profile(medic).trainingSessions == training
                            && profile(medic).raids == raids && profile(medic).wins == wins
                            && after.growth().equals(before.growth()) && after.sequence() == before.sequence(),
                    "Support changes only canonical XP and its source receipt, preserving original gold, native activity counters and rank history");
            helper.assertTrue((after.evolution().medicalSupport() != null) == receipt,
                    "Only authenticated hostile recovery has a consumed medical source receipt");
            if (receipt) helper.assertTrue(after.evolution().medicalSupport().patient().equals(patient.player.getUUID())
                            && after.evolution().medicalSupport().hunter().equals(medic.id())
                            && after.evolution().medicalSupport().restoredMilliHealth() == (int) (healed * 1_000)
                            && after.evolution().medicalSupport().cycle() == life().person(medic.id()).lastWorkCycle(),
                    "The consumed source binds the original medic, patient, actual recovered health and native professional-work cycle");
            return after;
        }
        void hit(boolean farmed, boolean friendly, boolean cancelled) {
            var helper = base.helper; var level = helper.getLevel();
            Zombie hostile = EntityType.ZOMBIE.create(level);
            helper.assertTrue(hostile != null, "A native hostile opponent can be created for the controlled encounter");
            hostile.setNoAi(true); hostile.setNoGravity(true);
            hostile.setPos(patient.player.getX() + 1, patient.player.getY(), patient.player.getZ());
            hostile.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(8);
            hostile.setTarget(patient.player);
            if (farmed) hostile.getPersistentData().putBoolean("huntersgates_mastery_farm", true);
            helper.assertTrue(level.addFreshEntity(hostile), "The native opponent is a real server entity");
            var scoreboard = base.server.getScoreboard();
            var previousTeam = patient.player.getTeam();
            var team = friendly ? scoreboard.addPlayerTeam("med_" + UUID.randomUUID().toString().substring(0, 8)) : null;
            Consumer<LivingIncomingDamageEvent> cancel = event -> { if (event.getEntity() == patient.player) event.setCanceled(true); };
            if (team != null) {
                scoreboard.addPlayerToTeam(patient.player.getScoreboardName(), team);
                scoreboard.addPlayerToTeam(hostile.getScoreboardName(), team);
            }
            if (cancelled) NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, LivingIncomingDamageEvent.class, cancel);
            try {
                float health = patient.player.getHealth();
                boolean hit = hostile.doHurtTarget(patient.player);
                if (!cancelled && !friendly) helper.assertTrue(hit && health - patient.player.getHealth() >= 4,
                        "Mob.doHurtTarget commits measured native hostile damage after original defenses");
                if (cancelled) helper.assertTrue(patient.player.getHealth() == health,
                        "The native incoming-damage cancellation prevents health loss");
            } finally {
                if (cancelled) NeoForge.EVENT_BUS.unregister(cancel);
                if (team != null) {
                    scoreboard.removePlayerTeam(team);
                    if (previousTeam != null) scoreboard.addPlayerToTeam(patient.player.getScoreboardName(), scoreboard.getPlayerTeam(previousTeam.getName()));
                }
                hostile.discard();
            }
        }
        void reload() throws Exception {
            CompoundTag saved = base.data.save(new CompoundTag(), base.helper.getLevel().registryAccess());
            var load = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
            load.setAccessible(true);
            var restored = (HunterSocietySavedData) load.invoke(null, saved, base.helper.getLevel().registryAccess());
            for (var medic : medics) {
                var before = growth(profile(medic)); var loaded = restored.getHunterProfile(medic.id());
                base.helper.assertTrue(java.util.Objects.equals(before, growth(loaded)), "The original native profile codec retains exact canonical XP/source state");
                base.data.putHunterProfile(loaded);
            }
            base.carrier.hg$setServices(((SocietyServicesCarrier) (Object) restored).hg$getServices());
            base.data.setDirty();
        }
        void enabled(boolean value) {
            if (EvolutionPolicyServer.npcGrowthEnabled(base.server) == value) return;
            var snapshot = EvolutionPolicyServer.snapshot(base.server);
            EvolutionPolicyServer.edit(base.server.createCommandSourceStack().withPermission(4), snapshot.policy().revision(), EvolutionPolicy.Feature.NPC_GROWTH, value);
        }
        void log(String mode, Medic medic) {
            var state = growth(profile(medic)); var evolution = state.evolution();
            com.mojang.logging.LogUtils.getLogger().info("HG_NPC_MEDICAL_SUPPORT mode={} medic={} patient={} workCycle={} source={} xp={} fraction={} nativeTraining={} nativeRaids={} nativeWins={}",
                    mode, medic.id(), patient.player.getUUID(), life().person(medic.id()).lastWorkCycle(),
                    evolution.medicalSupport() == null ? "absent" : evolution.medicalSupport().event(),
                    evolution.progress().xp(), evolution.progress().fractionalXp(),
                    profile(medic).trainingSessions, profile(medic).raids, profile(medic).wins);
        }
        void finish() { closeUnchecked(); base.helper.succeed(); }
        void closeUnchecked() {
            try { close(); } catch (Exception failure) { throw new IllegalStateException("Medical fixture cleanup failed", failure); }
        }
        @Override public void close() throws Exception {
            if (closed) return; closed = true; ACTIVE.remove(this);
            try {
                for (var medic : medics) { medic.body().discard(); base.data.allHunterProfiles().removeIf(profile -> profile.hunterId.equals(medic.id())); }
                base.close();
            } finally { enabled(previouslyEnabled); }
        }
    }

    private NativeSocietyMedicalSupportGameTests() {}
}
