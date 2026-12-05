package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.evolution.time.LivingTimeServer;
import com.huntersandgates.evolution.time.LivingTimeSettings;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.life.CivilAgeFraction;
import com.huntersandgates.society.life.HunterPhysiologyState;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.society.life.NativePhysiologyBridge;
import com.mojang.authlib.GameProfile;
import com.nexshey.huntersociety.combat.HunterThreatRules;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.InjurySeverity;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.equipment.HunterEquipmentManager;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.hunter.HunterStateManager;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.nexshey.huntersociety.reputation.HunterReputationManager;
import com.nexshey.huntersociety.simulation.HunterSocietySimulation;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;

/**
 * Real elapsed calendar fractions and original condition/power/file owners.
 * Known ages, valid ordinary power and the fast supported calendar are disclosed
 * setup; no historical years, physiological wear, source XP or death is seeded.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyPhysiologyGameTests {
    private static final LivingTimeSettings FAST = new LivingTimeSettings(true, 1, 1, 1, 1);
    private static final int INTERVAL = 1200;
    private static final java.lang.reflect.Method ORIGINAL_CONDITION = conditionMethod();

    private static java.lang.reflect.Method conditionMethod() {
        try {
            var method = HunterProgressionRules.class.getDeclaredMethod("conditionFactor", SocietyHunterProfile.class);
            method.setAccessible(true); return method;
        } catch (ReflectiveOperationException failure) { throw new ExceptionInInitializerError(failure); }
    }

    /** Reads the exact transformed private native method; it performs no fixture projection. */
    private static double originalCondition(SocietyHunterProfile profile) {
        try { return (double) ORIGINAL_CONDITION.invoke(null, profile); }
        catch (ReflectiveOperationException failure) { throw new IllegalStateException("Original condition observation failed", failure); }
    }

    public static final String PROPERTY = "huntersgates.npcPhysiology";
    public static final String TEST = "huntersgates:nativesocietyphysiologygametests.realelapsedconditionconsumespauseandreopensitsexactoriginalowner";

    @GameTestGenerator public static List<TestFunction> dedicatedPhysiology() {
        return Boolean.getBoolean(PROPERTY) ? List.of(new TestFunction("huntersgates_physiology", TEST,
                "huntersgates:empty", 6000, 0, true, helper -> {
                    try { realElapsedConditionConsumesPauseAndReopensItsExactOriginalOwner(helper); }
                    catch (Exception failure) { throw new IllegalStateException("Original physiology fixture failed", failure); }
                })) : List.of();
    }

    public static void realElapsedConditionConsumesPauseAndReopensItsExactOriginalOwner(GameTestHelper helper) throws Exception {
        var fixture = new Fixture(helper);
        helper.testInfo.addListener(new GameTestListener() {
            @Override public void testStructureLoaded(GameTestInfo info) {}
            @Override public void testPassed(GameTestInfo info, GameTestRunner runner) { fixture.closeUnchecked(); }
            @Override public void testFailed(GameTestInfo info, GameTestRunner runner) { fixture.failureBeforeCleanup(info.getError()); }
            @Override public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { fixture.closeUnchecked(); }
        });
        fixture.awaitReady(1000);
    }

    @FunctionalInterface private interface Checked { void run() throws Exception; }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final MinecraftServer server;
        final HunterSocietySavedData initialOwner;
        final SocietyServicesState previousServices;
        final Tag previousQuarantine;
        final TestHunters operator;
        final GameProfile previousOperator;
        final LivingTimeSettings previousClock;
        final long previousDay;
        final float previousFraction;
        final boolean previousDaylight;
        final UUID older = UUID.randomUUID(), younger = UUID.randomUUID();
        final List<Consumer<ServerTickEvent.Post>> observers = new ArrayList<>();
        final Map<String,Object> report = new LinkedHashMap<>();
        final Map<String,Object> phases = new LinkedHashMap<>();
        final List<Map<String,Object>> rounding = new ArrayList<>();
        final Map<UUID,CompoundTag> intrinsicBefore = new LinkedHashMap<>();
        final Path directory;
        HunterSocietySavedData data;
        HunterEntity olderBody, youngerBody;
        Zombie hostile;
        Consumer<LivingDamageEvent.Post> damageObserver;
        CivilAgeFraction startDays, firstWear, resumeDays;
        long initialPower;
        boolean closed, failed;

        Fixture(GameTestHelper helper) throws Exception {
            this.helper = helper; server = helper.getLevel().getServer();
            data = HunterSocietySavedData.get(server.overworld()); initialOwner = data;
            NpcGuildBootstrap.ensureNpcGuildsNow(server);
            for (int i = 0; i < 366 && !data.isWorldAgeInitialized(); i++) HunterSocietySimulation.tick(server);
            check(NpcGuildBootstrap.isComplete(server) && data.isWorldAgeInitialized() && data.getInitialWorldDay() == -1,
                    "Original Society initialization settled before any measured aging");
            var carrier = carrier(); previousServices = carrier.hg$getServices(); previousQuarantine = carrier.hg$getQuarantinedServices();
            check(previousQuarantine == null, "A quarantined original owner cannot become a successful physiology fixture");
            carrier.hg$setServices(new SocietyServicesState()); life().settings(false, false);
            actor(older, "Prospective native physiology", 60);
            actor(younger, "Younger native condition control", 40);
            var clock = LivingTimeServer.status(server);
            check(clock.healthy() && !clock.enabled(), "Dedicated physiology begins before calendar adoption");
            previousClock = clock.settings(); previousDay = server.overworld().getDayTime();
            previousFraction = server.overworld().getDayTimeFraction();
            previousDaylight = server.overworld().getGameRules().getBoolean(GameRules.RULE_DAYLIGHT);
            operator = TestHunters.unawakened(helper); previousOperator = server.getSingleplayerProfile();
            server.setSingleplayerProfile(operator.player.getGameProfile());
            server.overworld().getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(true, server);
            check(LivingTimeServer.apply(operator.player, clock.settingsRevision(), FAST).code().equals("applied"),
                    "The actual owner selects supported one-minute phases as a disclosed calendar prerequisite");
            directory = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().resolve("physiology-evidence");
            check(!Files.exists(directory), "A fresh dedicated physiology evidence directory is required");
            Files.createDirectory(directory);
            report.put("schema", 1); report.put("status", "running"); report.put("older", older.toString()); report.put("younger", younger.toString());
            report.put("interval_ticks", INTERVAL); report.put("phases", phases);
            report.put("native_rounding", rounding);
            report.put("prerequisites", List.of("Original Society bootstrap before measurement", "New native noncanonical S/Fighter profiles, level100, ordinary awakening900000/ceiling1200000; no continued-evolution adoption or earned-XP claim; original bounded rank metadata and native starting equipment are retained",
                    "Original biographies record known ages60/40 before prospective adoption", "Supported one-minute daylight/night/sunrise/sunset; no measured clock/day/cycle/age writes",
                    "Public owner pause/resume settles real elapsed fractions; native work is not fabricated", "Later one actual hostile Zombie mobAttack input1 and original two-day MINOR injury are independent controlled native-owner checks, not autonomous attack or age-death claims"));
            write();
        }

        SocietyServicesCarrier carrier() { return (SocietyServicesCarrier)(Object)data; }
        LifeState life() { return carrier().hg$getServices().life(); }
        SocietyHunterProfile profile(UUID id) { return data.getHunterProfile(id); }
        HunterPhysiologyState physiology(UUID id) { return life().person(id).physiology(); }
        long now() { return server.overworld().getGameTime(); }
        void check(boolean value, String message) { helper.assertTrue(value, message); }

        void actor(UUID id, String name, int age) {
            var p = new SocietyHunterProfile(id, null, name, "S", "Fighter");
            HunterReputationManager.ensureNpcDossier(p);
            p.level = 100; p.potential = 60; p.ambition = 60; p.discipline = 60; p.reliability = 60;
            p.awakeningPower = 900_000; p.powerCeiling = 1_200_000; p.marketGold = 500;
            p.createdCycle = data.getSimulationCycle(); p.operatorAffiliationOverride = true; p.careerAffiliationOverride = true;
            p.markIndependent();
            check(HunterEquipmentManager.ensureLoadout(p) && p.weaponLoadoutAssigned && !p.mainWeaponId.isBlank() && p.equipmentPowerBonus > 0,
                    "The original equipment owner initializes the ordinary class-appropriate loadout before any measured baseline");
            HunterProgressionRules.recalculatePower(p);
            var ready = p.save().copy();
            check(!HunterReputationManager.ensureNpcDossier(p) && !HunterEquipmentManager.ensureLoadout(p) && p.save().equals(ready),
                    "Original dossier and equipment initialization are fully idempotent before controlled native prerequisites");
            data.putHunterProfile(p);
            life().enroll(id, LifeState.Career.HUNTER, LifeState.Specialty.FRONTLINE, "Existing known age", false,
                    age, false, data.getSimulationCycle(), 0, 0);
            life().observe(id, data.getSimulationCycle(), 0, 0, true, false, 0, LifeState.Routine.AVAILABLE);
        }

        void awaitReady(int remaining) {
            helper.runAfterDelay(1, () -> guarded(() -> {
                if (life().backlog() != 0 || life().families().nextWork() != null) {
                    check(remaining > 0, "Original bounded life work settles before civil adoption"); awaitReady(remaining - 1); return;
                }
                check(command("hunterage adopt") == 1, "Actual owner adopts the original civil chronology");
                var before = Map.of(older, profile(older).save().copy(), younger, profile(younger).save().copy());
                var beforeGrowth = new LinkedHashMap<UUID, com.huntersandgates.society.NativeGrowthState>();
                for (UUID id : List.of(older, younger)) beforeGrowth.put(id, ((NativeGrowthCarrier)(Object)profile(id)).hg$getGrowth());
                check(command("hunterphysiology adopt") == 1 && life().physiologyPolicy().enabled(),
                        "The registered independent physiology option adopts prospectively");
                var adoptionChecks = new ArrayList<Map<String,Object>>(); report.put("adoption_checks", adoptionChecks);
                for (UUID id : List.of(older, younger)) {
                    var nativeGrowth = (NativeGrowthCarrier)(Object)profile(id); var currentGrowth = nativeGrowth.hg$getGrowth();
                    var saved = profile(id).save(); var keys = new java.util.TreeSet<>(before.get(id).getAllKeys()); keys.addAll(saved.getAllKeys());
                    var changed = keys.stream().filter(key -> !java.util.Objects.equals(before.get(id).get(key), saved.get(key))).toList();
                    boolean sameProfile = saved.equals(before.get(id)), zeroWear = physiology(id).wearYears().equals(CivilAgeFraction.ZERO);
                    boolean originalCondition = originalCondition(profile(id)) == 1.0;
                    boolean sameLegacyGrowth = java.util.Objects.equals(currentGrowth, beforeGrowth.get(id));
                    boolean noContinuation = currentGrowth == null || currentGrowth.evolution() == null;
                    boolean noQuarantine = nativeGrowth.hg$getQuarantinedGrowth() == null;
                    adoptionChecks.add(Map.of("hunter", id.toString(), "same_native_profile", sameProfile, "changed_native_fields", changed,
                            "zero_wear", zeroWear, "original_condition", originalCondition, "same_legacy_growth", sameLegacyGrowth,
                            "continued_evolution_absent", noContinuation, "growth_quarantine_absent", noQuarantine,
                            "growth_schema", saved.contains("huntersgates_growth") ? saved.getCompound("huntersgates_growth").getInt("schema") : -1));
                    check(sameProfile && zeroWear && originalCondition && sameLegacyGrowth && noContinuation && noQuarantine,
                            "Adoption preserves the complete original profile/legacy rank record and grants no wear, XP, resources or continued evolution: " + adoptionChecks.getLast());
                    intrinsicBefore.put(id, intrinsic(profile(id)));
                }
                initialPower = profile(older).power; startDays = life().civilAging().acceptedDays();
                check(initialPower >= 500_000, "The disclosed ordinary native baseline makes the real fraction representable in integer native power");
                snapshot("adopted"); afterTicks(INTERVAL, this::firstInterval);
            }));
        }

        void firstInterval() throws Exception {
            check(command("hunterphysiology pause") == 1, "Actual owner pause first settles the admitted future interval");
            firstWear = life().civilAging().acceptedDays().subtract(startDays).divide(365);
            check(firstWear.compareTo(CivilAgeFraction.ZERO) > 0 && physiology(older).wearYears().equals(firstWear),
                    "Only exact original admitted future years become physiological wear");
            verifyProjection(firstWear); check(profile(older).power < initialPower, "The original integer power consumer visibly reflects real elapsed condition");
            snapshot("first-paused"); afterTicks(INTERVAL, this::disabledInterval);
        }

        void disabledInterval() throws Exception {
            check(!life().physiologyPolicy().enabled() && physiology(older).wearYears().equals(firstWear),
                    "A real disabled interval retains condition without banked wear");
            snapshot("disabled-elapsed");
            check(command("hunterphysiology resume") == 1, "Actual owner resumes the same independent policy");
            check(physiology(older).wearYears().equals(firstWear), "Resume consumes every disabled boundary without charging it");
            resumeDays = life().civilAging().acceptedDays(); verifyProjection(firstWear);
            snapshot("resumed"); afterTicks(INTERVAL, this::secondInterval);
        }

        void secondInterval() throws Exception {
            check(command("hunterphysiology pause") == 1, "Later real progress settles at the second actual policy pause");
            var expected = firstWear.add(life().civilAging().acceptedDays().subtract(resumeDays).divide(365));
            check(physiology(older).wearYears().equals(expected), "Only the two enabled elapsed intervals contribute wear");
            verifyProjection(expected); snapshot("second-paused");
            reopen("second-paused"); verifyProjection(expected); snapshot("file-reopened");
            var bytes = life().toJson(); var saved = profile(older).save().copy();
            check(command("hunterphysiology status") == 1, "The real status command reads the current owner");
            NativePhysiologyBridge.observe(server, data, life(), older, data.getSimulationCycle());
            check(life().toJson().equals(bytes) && profile(older).save().equals(saved), "Read/replay on the same native clock cannot reapply wear or power");
            snapshot("same-tick-replay"); createBodies(); afterTicks(40, this::originalPhysicalOwners);
        }

        void verifyProjection(CivilAgeFraction expected) {
            for (UUID id : List.of(older, younger)) {
                check(intrinsic(profile(id)).equals(intrinsicBefore.get(id)),
                        "Elapsed physiology preserves original identity, XP, level, equipment, resources and injury inputs: " + id
                                + " expected=" + intrinsicBefore.get(id) + " actual=" + intrinsic(profile(id)));
            }
            double factor = 1.0 - expected.numerator().doubleValue() / expected.denominator().doubleValue() / 200.0;
            check(rounding.size() < 8, "Native counterfactual observations stay bounded");
            rounding.add(Map.of("tick", now(), "unconditioned_power", initialPower,
                    "wear_numerator", expected.numerator().toString(), "wear_denominator", expected.denominator().toString(),
                    "factor", factor, "rounded_without_wear", initialPower,
                    "rounded_with_wear", Math.max(1, Math.round(initialPower * factor)), "actual_power", profile(older).power));
            check(Double.compare(originalCondition(profile(older)), factor) == 0
                            && profile(older).power == Math.max(1, Math.round(initialPower * factor)),
                    "The transformed original condition function and original recalculatePower agree on the exact current owner");
            check(physiology(younger).wearYears().equals(CivilAgeFraction.ZERO)
                            && originalCondition(profile(younger)) == 1.0,
                    "An original younger biography keeps the ordinary native condition");
        }

        @SuppressWarnings("unchecked") void reopen(String phase) throws Exception {
            HunterSocietySavedData old = data; LifeState oldLife = life(); SocietyHunterProfile oldProfile = profile(older);
            var beforeLife = oldLife.toJson(); var beforeProfile = oldProfile.save().copy(); boolean dirty = old.isDirty();
            var field = HunterSocietySavedData.class.getDeclaredField("FACTORY"); field.setAccessible(true);
            var factory = (SavedData.Factory<HunterSocietySavedData>)field.get(null);
            var fresh = new DimensionDataStorage(directory.resolve(phase).resolve("data").toFile(), DataFixers.getDataFixer(), server.registryAccess());
            var loaded = fresh.get(factory, "hunter_society");
            check(loaded != null && loaded != old && loaded.getSimulationCycle() == old.getSimulationCycle(),
                    "The original native factory reads an actual saved file into a distinct original owner");
            var services = ((SocietyServicesCarrier)(Object)loaded).hg$getServices();
            check(services != null && ((SocietyServicesCarrier)(Object)loaded).hg$getQuarantinedServices() == null
                            && services.life().toJson().equals(beforeLife)
                            && loaded.getHunterProfile(older).save().equals(beforeProfile),
                    "Outer native load preserves exact life, profile and original power after validated load-only binding");
            check(originalCondition(loaded.getHunterProfile(older)) == 1.0,
                    "A factory-loaded noncurrent owner cannot expose a live physiology projection");
            server.overworld().getDataStorage().set("hunter_society", loaded); data = loaded;
            check(HunterSocietySavedData.get(server.overworld()) == loaded
                            && originalCondition(profile(older)) < 1
                            && originalCondition(oldProfile) == 1.0,
                    "Only the exact newly installed original owner projects; the stale old binding is refused");
            NativePhysiologyBridge.observe(server, old, oldLife, older, old.getSimulationCycle());
            check(oldLife.toJson().equals(beforeLife) && oldProfile.save().equals(beforeProfile) && old.isDirty() == dirty,
                    "Read-only stale-owner refusal does not rewrite its original profile, biography or dirty flag");
            report.put("owner_reopen", Map.of("factory", "HunterSocietySavedData.FACTORY", "source_phase", phase,
                    "distinct_owner", loaded != old, "distinct_profile", profile(older) != oldProfile,
                    "same_hunter", profile(older).hunterId.toString(), "stale_condition", originalCondition(oldProfile),
                    "current_condition", originalCondition(profile(older)), "stale_unchanged", true));
        }

        void createBodies() {
            var origin = helper.absolutePos(new BlockPos(2, 1, 2));
            for (int x = -2; x <= 4; x++) for (int z = -2; z <= 4; z++) {
                server.overworld().setBlockAndUpdate(origin.offset(x, -1, z), Blocks.STONE.defaultBlockState());
                for (int y = 0; y < 4; y++) server.overworld().setBlockAndUpdate(origin.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
            operator.observeNativePresences(); operator.player.setGameMode(GameType.SURVIVAL);
            operator.player.connection.teleport(origin.getX() + .5, origin.getY(), origin.getZ() - 1.5, 0, 0);
            operator.acknowledgeNativeTeleports();
            olderBody = body(older, origin.getX() + .5, origin.getY(), origin.getZ() + .5);
            youngerBody = body(younger, origin.getX() + 2.5, origin.getY(), origin.getZ() + .5);
            hostile = EntityType.ZOMBIE.create(server.overworld());
            check(hostile != null, "The original vanilla hostile factory is available");
            hostile.setPos(origin.getX() + .5, origin.getY(), origin.getZ() + 2.5);
            hostile.setNoAi(true); hostile.setPersistenceRequired();
            check(server.overworld().addFreshEntity(hostile), "The controlled original hostile source enters the actual registry");
            report.put("bodies", Map.of("older", olderBody.getStringUUID(), "younger", youngerBody.getStringUUID(), "hostile", hostile.getStringUUID()));
        }

        HunterEntity body(UUID id, double x, double y, double z) {
            var body = (HunterEntity)SololevelingModEntities.HUNTER.get().create(server.overworld());
            check(body != null, "Original Hunter entity factory is available");
            body.setPos(x, y, z); body.setNoAi(true); body.setPersistenceRequired();
            var p = profile(id); p.presenceAnchored = true; p.presenceAmbient = false; p.presenceEntityId = body.getUUID();
            p.presenceX = x; p.presenceY = y; p.presenceZ = z; p.presenceLastSeenTick = now(); p.presenceExpiresTick = 0;
            HunterPresenceManager.syncIdentity(p, body, now());
            check(server.overworld().addFreshEntity(body), "The original managed body enters the real entity registry"); return body;
        }

        void originalPhysicalOwners() throws Exception {
            check(server.overworld().getEntity(olderBody.getUUID()) == olderBody && olderBody.isAlive()
                            && HunterPresenceManager.profileFor(data, olderBody) == profile(older)
                            && HunterPresenceManager.profileFor(data, youngerBody) == profile(younger),
                    "The exact original body/profile identities remain current before the controlled damage input");
            boolean currentSource = server.overworld().getEntity(hostile.getUUID()) == hostile && hostile.isAlive();
            boolean originalHostility = HunterThreatRules.isHostile(olderBody, hostile);
            boolean originalAdmission = HunterThreatRules.mayTargetSocietyHunter(hostile, olderBody);
            var sourcePrerequisites = Map.<String,Object>of("id", hostile.getStringUUID(), "type", BuiltInRegistries.ENTITY_TYPE.getKey(hostile.getType()).toString(),
                    "tick", now(), "exact_registry", currentSource, "native_hostile", originalHostility, "native_may_target", originalAdmission,
                    "native_society_source", HunterPresenceManager.isSocietyCombatant(hostile),
                    "position", List.of(hostile.getX(), hostile.getY(), hostile.getZ()), "scope", "controlled_single_original_hurt_input_not_autonomous_attack");
            report.put("damage_source_prerequisites", sourcePrerequisites);
            check(currentSource && hostile.getType() == EntityType.ZOMBIE && originalHostility && originalAdmission
                            && !HunterPresenceManager.isSocietyCombatant(hostile),
                    "The original hostile source is admitted before the unchanged one-damage input: " + sourcePrerequisites);
            snapshot("before-physical");
            var observations = new ArrayList<Map<String,Object>>();
            boolean[] overflow = {false};
            damageObserver = event -> {
                if (event.getEntity() != olderBody || event.getSource().getEntity() != hostile) return;
                if (observations.size() >= 4) { overflow[0] = true; return; }
                observations.add(Map.of("tick", now(), "target", olderBody.getStringUUID(), "attacker", hostile.getStringUUID(),
                        "source", event.getSource().typeHolder().unwrapKey().map(k -> k.location().toString()).orElse("unregistered"),
                        "damage", event.getNewDamage(), "health", olderBody.getHealth()));
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDamageEvent.Post.class, damageObserver);
            float beforeHp = olderBody.getHealth(); boolean hurt;
            try { hurt = olderBody.hurt(olderBody.damageSources().mobAttack(hostile), 1.0f); }
            finally { NeoForge.EVENT_BUS.unregister(damageObserver); damageObserver = null; }
            report.put("damage", Map.of("requested", 1.0f, "accepted", hurt, "before_hp", beforeHp,
                    "after_hp", olderBody.getHealth(), "observations", observations, "observation_overflow", overflow[0]));
            check(hurt && !overflow[0] && olderBody.isAlive() && olderBody.getHealth() < beforeHp && observations.size() == 1
                            && ((Number)observations.getFirst().get("damage")).doubleValue() > 0,
                    "Original native damage still settles actual HP loss; physiology grants no damage immunity: " + report.get("damage"));
            var wear = physiology(older); float injuredHp = olderBody.getHealth(); int total = profile(older).totalInjuries;
            check(HunterStateManager.injure(profile(older), 2, InjurySeverity.MINOR, "physiology_native_owner_control", 0,
                            data.getSimulationCycle(), "Original controlled injury", "Native physiology injury-owner control"),
                    "The original injury owner accepts its separate controlled two-day MINOR injury");
            double condition = .84 * wear.conditionFactor();
            check(profile(older).status == HunterLifeStatus.INJURED && profile(older).operationalState == HunterOperationalState.RECOVERING
                            && profile(older).injuryDaysRemaining == 2 && profile(older).totalInjuries == total + 1
                            && physiology(older).equals(wear) && olderBody.getHealth() == injuredHp
                            && Math.abs(originalCondition(profile(older)) - condition) < 1e-12
                            && profile(older).power == Math.max(1, Math.round(initialPower * condition)),
                    "Original injury remains separate, multiplies the original condition once and cannot heal HP or erase wear");
            report.put("injury", Map.of("api", "HunterStateManager.injure", "days", 2, "severity", "MINOR", "native_base_condition", .84,
                    "before_hp", injuredHp, "after_hp", olderBody.getHealth(), "total_before", total, "total_after", profile(older).totalInjuries));
            snapshot("original-injury"); report.put("status", "passed"); write();
            // This one-shot Post observer was retired before action.run(); native GameTest.tick owns completion/reporting next.
            helper.runAfterDelay(1, helper::succeed);
        }

        void afterTicks(int ticks, Checked action) {
            long target = Math.addExact(now(), ticks);
            class Observation implements Consumer<ServerTickEvent.Post> {
                @Override public void accept(ServerTickEvent.Post event) {
                    if (event.getServer() != server || closed || now() < target) return;
                    NeoForge.EVENT_BUS.unregister(this); observers.remove(this);
                    guarded(() -> {
                        check(now() == target && life().civilAging().checkpoint().gameTime() == now(),
                                "Exactly the requested original ticks and the production civil Post owner reached this boundary");
                        action.run();
                    });
                }
            }
            var listener = new Observation(); observers.add(listener);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, ServerTickEvent.Post.class, listener);
        }

        void snapshot(String name) throws Exception {
            check(!phases.containsKey(name), "A physiology phase is observed once");
            data.setDirty(); server.saveEverything(false, true, true); IOUtilities.waitUntilIOWorkerComplete();
            var world = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize(); var destination = directory.resolve(name);
            Files.createDirectory(destination); var files = new LinkedHashMap<String,String>();
            for (String file : List.of("level.dat", "data/hunter_society.dat", "data/huntersgates_living_time.dat"))
                copy(world, file, destination, files);
            if (olderBody != null) {
                var names = new java.util.TreeSet<String>();
                for (var body : List.of(olderBody, youngerBody, hostile)) { var chunk = new ChunkPos(body.blockPosition()); names.add("r." + chunk.getRegionX() + "." + chunk.getRegionZ() + ".mca"); }
                for (String region : names) { copy(world, "region/" + region, destination, files); copy(world, "entities/" + region, destination, files); }
            }
            var values = new LinkedHashMap<String,Object>();
            values.put("game_time", now()); values.put("native_cycle", data.getSimulationCycle()); values.put("native_files", files);
            values.put("older_condition", originalCondition(profile(older)));
            values.put("younger_condition", originalCondition(profile(younger)));
            values.put("life_sha256", sha(life().toJson().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            phases.put(name, values); write();
        }

        void copy(Path world, String relative, Path destination, Map<String,String> files) throws Exception {
            var original = world.resolve(relative); check(Files.isRegularFile(original), "The original native save supplies " + relative);
            var target = destination.resolve(relative); Files.createDirectories(target.getParent());
            Files.copy(original, target, StandardCopyOption.COPY_ATTRIBUTES);
            check(Files.size(target) <= 64L * 1024 * 1024, "Controlled native evidence member remains bounded");
            files.put(relative, sha(Files.readAllBytes(target)));
        }
        int command(String value) throws Exception { return server.getCommands().getDispatcher().execute(value, operator.player.createCommandSourceStack()); }
        void write() throws Exception { Files.writeString(directory.resolve("result.json"), new GsonBuilder().setPrettyPrinting().serializeNulls().create().toJson(report) + "\n"); }
        static String sha(byte[] raw) throws Exception { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw)); }
        static CompoundTag intrinsic(SocietyHunterProfile profile) {
            var full = profile.save(); var result = new CompoundTag();
            for (String key : List.of("hunterId", "rank", "hunterClass", "canonical", "level", "xp", "potential", "awakeningPower", "powerCeiling",
                    "equipmentPowerBonus", "trainingSessions", "raids", "wins", "marketGold", "combatFatigue", "injuryDaysRemaining", "totalInjuries")) {
                Tag value = full.get(key); if (value != null) result.put(key, value.copy());
            }
            return result;
        }
        void guarded(Checked action) {
            if (closed || failed) return;
            try { action.run(); }
            catch (Throwable failure) {
                failed = true; report.put("status", "failed"); report.put("failure", failure.toString());
                try { snapshot("failure-native"); } catch (Throwable observation) { failure.addSuppressed(observation); }
                try { write(); } catch (Throwable observation) { failure.addSuppressed(observation); }
                helper.runAfterDelay(1, () -> helper.testInfo.fail(failure));
            }
        }
        void failureBeforeCleanup(Throwable failure) {
            if (!closed && !"passed".equals(report.get("status"))) {
                report.put("status", "failed"); report.put("failure", String.valueOf(failure));
                try { if (!phases.containsKey("failure-native")) snapshot("failure-native"); write(); }
                catch (Exception observation) { if (failure != null) failure.addSuppressed(observation); }
            }
            closeUnchecked();
        }
        void closeUnchecked() { try { close(); } catch (Exception failure) { throw new IllegalStateException(failure); } }
        @Override public void close() throws Exception {
            if (closed) return; closed = true;
            for (var observer : List.copyOf(observers)) NeoForge.EVENT_BUS.unregister(observer); observers.clear();
            if (damageObserver != null) NeoForge.EVENT_BUS.unregister(damageObserver);
            if (olderBody != null) olderBody.discard(); if (youngerBody != null) youngerBody.discard(); if (hostile != null) hostile.discard();
            try {
                var clock = LivingTimeServer.status(server);
                var result = LivingTimeServer.apply(operator.player, clock.settingsRevision(), previousClock);
                check(result.code().equals("applied") || result.code().equals("unchanged"), "Original calendar policy restores after retained evidence");
            } finally {
                server.overworld().setDayTime(previousDay); server.overworld().setDayTimeFraction(previousFraction);
                server.overworld().getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(previousDaylight, server);
                for (var original : List.of(initialOwner, data)) {
                    original.allHunterProfiles().removeIf(p -> p.hunterId.equals(older) || p.hunterId.equals(younger));
                    var carrier = (SocietyServicesCarrier)(Object)original;
                    carrier.hg$setServices(previousServices); carrier.hg$setQuarantinedServices(previousQuarantine); original.setDirty();
                }
                // Retain the canonical reloaded owner and its actual background
                // native progress. Cleanup must not roll it back to the stale object.
                server.overworld().getDataStorage().set("hunter_society", data);
                operator.close(); server.setSingleplayerProfile(previousOperator);
            }
        }
    }
}
