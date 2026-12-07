package com.huntersandgates.test;

import com.google.gson.Gson;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.country.RegionalSimulationMetrics;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.NativeSocietyCountryBridge;
import com.mojang.logging.LogUtils;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.nexshey.huntersociety.simulation.HunterSocietySimulation;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.guild.GuildSavedData;
import net.solocraft.init.SololevelingModEntities;

/** Sustained real-tick workload at the pinned native presence cap; no hardware-independent timing claim. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyPopulationGameTests {
    private static final int LOADED = 48, HOSTILES = 24, OFFSCREEN = 1024;
    private static final int PREPARATION_TIMEOUT = 2000, WARMUP = 120, ACTIVE_TICKS = 1200;
    private static final String[] FAMILIES = {"sans", "lightning", "spirit_arsenal", "kinetic"};
    private static final String[] ROLES = {"Mage", "Healer", "Fighter", "Tanker"};
    private static final Gson GSON = new Gson();

    @GameTest(template = "empty", batch = "huntersgates_population_workload", timeoutTicks = 12000)
    public static void sustainedNativeCohortKeepsIdentityResourcesWorkAndCleanupBounded(GameTestHelper helper) {
        var fixture = new Cohort(helper);
        try { fixture.prepare(); }
        catch (RuntimeException | Error error) { fixture.close(); throw error; }
        helper.onEachTick(() -> {
            if (fixture.closed) return;
            try {
                if (!fixture.populated) {
                    if (!fixture.arenaReady()) {
                        if (fixture.age() >= PREPARATION_TIMEOUT)
                            helper.assertTrue(false, fixture.preparationDiagnostic());
                        // Unpaced GameTest ticks may outrun native chunk/entity IO.
                        // Service the original queued tasks for at most one ordinary tick,
                        // then let the normal entity manager advance. Keep all 25 chunks
                        // and the original preparation and workload tick limits.
                        long sliceEnd = System.nanoTime() + 50_000_000L;
                        fixture.level.getServer().managedBlock(() ->
                                fixture.arenaReady() || System.nanoTime() >= sliceEnd);
                        return;
                    }
                    fixture.populate();
                }
                fixture.tick();
                if (fixture.active && fixture.age() >= fixture.activeSince + ACTIVE_TICKS) {
                    fixture.finish();
                    fixture.close();
                    fixture.assertClean();
                    fixture.report();
                    helper.succeed();
                }
            } catch (RuntimeException | Error error) {
                fixture.close();
                throw error;
            }
        });
    }

    private static final class Cohort implements AutoCloseable {
        final GameTestHelper helper;
        final ServerLevel level;
        final HunterSocietySavedData society;
        final long preparationStarted = System.nanoTime();
        final long startedEpochMillis = System.currentTimeMillis();
        final String measurementId = UUID.randomUUID().toString();
        final String sourceCommit = System.getenv().getOrDefault("GITHUB_SHA", "local-unbound");
        Map<String, Object> benchmarkResult;
        long startedAt;
        final List<SocietyHunterProfile> profiles = new ArrayList<>();
        final List<SocietyHunterProfile> offscreen = new ArrayList<>();
        final List<HunterEntity> hunters = new ArrayList<>();
        final List<Husk> hostiles = new ArrayList<>();
        final Set<UUID> identities = new HashSet<>();
        final Set<UUID> presenceIds = new HashSet<>();
        final Set<Long> arenaTickets = new HashSet<>();
        final Set<Long> originalForced = new HashSet<>();
        final Map<UUID, Map<String, Long>> previousCooldowns = new HashMap<>();
        final Map<String, Integer> customCasts = new LinkedHashMap<>();
        final List<Long> warmupNanos = new ArrayList<>(), activeNanos = new ArrayList<>();
        final Map<LivingIncomingDamageEvent, Double> beforeGuard = new IdentityHashMap<>();
        final BlockPos center = new BlockPos(102408, 96, 102408);
        final AABB arena = new AABB(net.minecraft.world.phys.Vec3.atLowerCornerOf(center.offset(-35, -3, -35)),
                net.minecraft.world.phys.Vec3.atLowerCornerOf(center.offset(36, 24, 36)));
        final Consumer<ServerTickEvent.Pre> beforeTick = this::beforeTick;
        final Consumer<ServerTickEvent.Post> afterTick = this::afterTick;
        final Consumer<LivingIncomingDamageEvent> beforeDamage = this::beforeDamage;
        final Consumer<LivingIncomingDamageEvent> afterDamage = this::afterDamage;
        TestHunters observer;
        CountryState countries;
        Set<Long> allowedForced = Set.of();
        int enrolledBefore, maxEnrollmentsPerTick, replacements, maxConstructs, maxEffects, maxRuntime;
        int minLoaded = LOADED, maxLoaded, nativeGuardCredits;
        int countryCitizensBefore, maxCountryRegistrationsPerTick;
        long activeSince=-1;
        long tickStarted, nativeDailyNanos;
        boolean closed, listeners, active, populated;

        Cohort(GameTestHelper helper) {
            this.helper = helper; this.level = helper.getLevel();
            this.society = HunterSocietySavedData.get(level.getServer().overworld());
            this.startedAt = helper.getTick();
            for (String family : FAMILIES) customCasts.put(family, 0);
        }
        long age() { return helper.getTick() - startedAt; }

        void beforeTick(ServerTickEvent.Pre event) {
            if (event.getServer() == level.getServer() && !closed) tickStarted = System.nanoTime();
        }
        void afterTick(ServerTickEvent.Post event) {
            if (event.getServer() == level.getServer() && !closed && tickStarted != 0) {
                long elapsed = Math.max(0, System.nanoTime() - tickStarted);
                if (!active) warmupNanos.add(elapsed);
                else if (age() < activeSince + ACTIVE_TICKS) activeNanos.add(elapsed);
            }
        }
        void beforeDamage(LivingIncomingDamageEvent event) {
            if (event.getEntity() instanceof HunterEntity hunter && presenceIds.contains(hunter.getUUID()))
                beforeGuard.put(event, PowerCombat.kineticEnergy(hunter));
        }
        void afterDamage(LivingIncomingDamageEvent event) {
            var previous = beforeGuard.remove(event);
            if (previous != null && event.isCanceled()
                    && PowerCombat.kineticEnergy(event.getEntity()) > previous) nativeGuardCredits++;
        }

        void prepare() {
            LogUtils.getLogger().info("HG_PHASE8_POPULATION_BEGIN {}", GSON.toJson(Map.of(
                    "schema", 1, "fixture", "native_phase3_population", "run_id", measurementId,
                    "source_commit", sourceCommit, "started_epoch_ms", startedEpochMillis)));
            NativeSocietyEncounterGameTests.prepareNativeBridge(helper);
            helper.assertTrue(HunterPresenceManager.MAX_MATERIALIZED_GLOBAL == LOADED,
                    "The workload matches the exact pinned native global presence cap");
            helper.assertTrue(NativeSocietyCountryBridge.PROFILES_PER_TICK == 16,
                    "The regional workload uses the approved 16-profile reconciliation budget");
            for (long chunk : level.getForcedChunks()) originalForced.add(chunk);
            int cx = center.getX() >> 4, cz = center.getZ() >> 4;
            // Fixture preparation alone loads/forces a finite arena. Production AI,
            // powers and reconciliation may not add any additional forced chunks.
            for (int x = cx - 2; x <= cx + 2; x++) for (int z = cz - 2; z <= cz + 2; z++) {
                long key = ChunkPos.asLong(x, z);
                arenaTickets.add(key); level.getChunk(x, z); level.setChunkForced(x, z, true);
            }
            allowedForced = new HashSet<>(originalForced); allowedForced.addAll(arenaTickets);
            for (int x = -30; x <= 30; x++) for (int z = -30; z <= 30; z++) {
                level.setBlock(center.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
                if (Math.abs(x) == 30 || Math.abs(z) == 30)
                    for (int y = 0; y < 7; y++) level.setBlock(center.offset(x, y, z), Blocks.STONE.defaultBlockState(), 2);
            }
        }

        int readyChunks() {
            int ready = 0;
            for (long chunk : arenaTickets) {
                BlockPos position = new BlockPos((ChunkPos.getX(chunk) << 4) + 8, center.getY(),
                        (ChunkPos.getZ(chunk) << 4) + 8);
                if (level.areEntitiesLoaded(chunk) && level.isPositionEntityTicking(position)) ready++;
            }
            return ready;
        }
        boolean arenaReady() { return readyChunks() == arenaTickets.size(); }

        String preparationDiagnostic() {
            int loaded = 0, ticking = 0;
            var pending = new ArrayList<String>();
            for (long chunk : arenaTickets) {
                int x = ChunkPos.getX(chunk), z = ChunkPos.getZ(chunk);
                boolean ioLoaded = level.areEntitiesLoaded(chunk);
                boolean entityTicking = level.isPositionEntityTicking(
                        new BlockPos((x << 4) + 8, center.getY(), (z << 4) + 8));
                if (ioLoaded) loaded++;
                if (entityTicking) ticking++;
                if (!ioLoaded || !entityTicking)
                    pending.add("(" + x + "," + z + "):loaded=" + ioLoaded + ",ticking=" + entityTicking);
            }
            pending.sort(String::compareTo);
            return "The preloaded arena becomes entity-ticking before cohort creation; ready chunks="
                    + readyChunks() + "/" + arenaTickets.size() + ", loaded=" + loaded
                    + ", entity-ticking=" + ticking + ", preparation ticks=" + age()
                    + ", elapsed ms=" + Math.max(0, System.nanoTime() - preparationStarted) / 1_000_000L
                    + ", pending=" + pending;
        }

        void populate() {
            // Loading block data does not make an entity section query-visible immediately.
            // Native reconciliation counts only visible hunters near players; create the
            // complete query-visible cohort before exposing its observer in this same tick.
            UUID[] groups = new UUID[12];
            for (int i = 0; i < groups.length; i++) groups[i] = UUID.randomUUID();
            for (int i = 0; i < LOADED; i++) {
                var profile = profile("B", ROLES[i % 4], 1000, 61, "HG cohort " + i);
                profile.presenceAnchored = true; profile.presenceAmbient = false;
                profile.presenceGroupId = groups[i / 4];
                BlockPos cell = cell(i / 4);
                profile.presenceX = cell.getX() + (i % 2) * 2;
                profile.presenceY = cell.getY();
                profile.presenceZ = cell.getZ() - (i % 4 >= 2 ? 2 : 0);
                NativeSocietyGrowthBridge.enroll(profile);
                var hunter = (HunterEntity) SololevelingModEntities.HUNTER.get().create(level);
                helper.assertTrue(hunter != null, "Native cohort hunter can be created");
                hunters.add(hunter); presenceIds.add(hunter.getUUID());
                hunter.setPos(profile.presenceX, profile.presenceY, profile.presenceZ);
                hunter.setNoAi(true);
                profile.presenceEntityId = hunter.getUUID();
                HunterPresenceManager.syncIdentity(profile, hunter, level.getGameTime());
                hunter.getPersistentData().putString("huntersgates_family_v1", FAMILIES[i % 4]);
                helper.assertTrue(level.addFreshEntity(hunter), "Native cohort presence joins its real loaded arena");
                NativePowerStorage.ensure(hunter);
                var state = NativePowerStorage.state(hunter).orElseThrow();
                helper.assertTrue(state.familyId().equals(FAMILIES[i % 4])
                                && PowerCombat.kineticEnergy(hunter) == 0 && profile.combatFatigue == 0,
                        "Cohort starts with stable existing families, real fresh native fatigue and no fabricated guard energy");
                previousCooldowns.put(hunter.getUUID(), state.readyAt());
            }
            int visible = level.getEntitiesOfClass(HunterEntity.class, arena,
                    entity -> presenceIds.contains(entity.getUUID()) && entity.isAlive()).size();
            helper.assertTrue(visible == LOADED
                            && hunters.stream().allMatch(hunter -> level.getEntity(hunter.getUUID()) == hunter),
                    "All 48 cohort presences are query-visible before registering their observer: visible=" + visible);
            observer = TestHunters.unawakened(helper);
            observer.player.setGameMode(GameType.CREATIVE);
            observer.player.setNoGravity(true);
            observer.player.setPos(center.getX() + .5, center.getY() + 14, center.getZ() + .5);
            level.addNewPlayer(observer.player);
            // Player registration stays outside the measured NPC reconciliation budget.
            CountryServer.snapshot(observer.player);
            countries = CountryServer.data(level.getServer()).state();
            HunterPresenceManager.reconcile(level.getServer(), false);
            assertManagedCap();
            for (int i = 0; i < OFFSCREEN; i++)
                offscreen.add(profile("E", "Fighter", 100, 1, "HG offscreen " + i));
            for (int i = 0; i < HOSTILES; i++) hostiles.add(spawnHostile(i));
            enrolledBefore = countEnrolled();
            countryCitizensBefore = countries.citizenCount();
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, ServerTickEvent.Pre.class, beforeTick);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, ServerTickEvent.Post.class, afterTick);
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, LivingIncomingDamageEvent.class, beforeDamage);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, LivingIncomingDamageEvent.class, afterDamage);
            listeners = true;
            startedAt = helper.getTick();
            populated = true;
        }

        SocietyHunterProfile profile(String rank, String role, long innate, int mastery, String name) {
            var profile = new SocietyHunterProfile(UUID.randomUUID(), null, name, rank, role);
            profile.level = mastery; profile.potential = 75;
            profile.awakeningPower = innate; profile.powerCeiling = innate * 3;
            HunterProgressionRules.recalculatePower(profile);
            society.putHunterProfile(profile); profiles.add(profile); identities.add(profile.hunterId);
            return profile;
        }
        BlockPos cell(int squad) { return center.offset(-20 + squad % 4 * 12, 0, -17 + squad / 4 * 13); }
        Husk spawnHostile(int slot) {
            var target = EntityType.HUSK.create(level);
            helper.assertTrue(target != null, "Cohort hostile can be created");
            var point = cell(slot / 2).offset(slot % 2 * 3, 0, 5);
            target.setPos(point.getX() + .5, point.getY(), point.getZ() + .5);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
            target.setHealth(500); target.setPersistenceRequired(); target.setNoAi(!active);
            target.setTarget(hunters.get(slot / 2 * 4 + 3));
            helper.assertTrue(level.addFreshEntity(target), "A bounded replacement hostile joins the encounter");
            return target;
        }
        int countEnrolled() {
            int count = 0;
            for (var profile : offscreen) if (((NativeGrowthCarrier) (Object) profile).hg$getGrowth() != null) count++;
            return count;
        }
        void tick() {
            long age = age();
            int countryCitizens = countries.citizenCount();
            int countryRegistrations = countryCitizens - countryCitizensBefore;
            maxCountryRegistrationsPerTick = Math.max(maxCountryRegistrationsPerTick, countryRegistrations);
            helper.assertTrue(countryRegistrations >= 0
                            && countryRegistrations <= NativeSocietyCountryBridge.PROFILES_PER_TICK,
                    "Country registration keeps native identities within its 16-profile tick budget: " + countryRegistrations);
            countryCitizensBefore = countryCitizens;
            if (!active) {
                int enrolled = countEnrolled();
                maxEnrollmentsPerTick = Math.max(maxEnrollmentsPerTick, enrolled - enrolledBefore);
                helper.assertTrue(enrolled >= enrolledBefore && enrolled - enrolledBefore <= 32,
                        "Offscreen native enrollment consumes at most the actual 32-profile tick budget");
                enrolledBefore = enrolled;
            }
            // Sixteen is a maximum, not a promised throughput: the production
            // regional bridge also stops at its one-millisecond deadline. Wait
            // for its actual bounded reconciliation before the measured battle;
            // never seed records directly or increase that production budget.
            if (!active && age >= WARMUP && countEnrolled()==OFFSCREEN
                    &&profiles.stream().allMatch(p->countries.citizen(p.hunterId)!=null)) {
                active = true;activeSince=age;
                for (var hunter : hunters) hunter.setNoAi(false);
                for (var target : hostiles) target.setNoAi(false);
                for (int i = 0; i < hunters.size(); i++) hunters.get(i).setTarget(hostiles.get(i / 4 * 2));
            }
            if (!active) return;
            for (int i = 0; i < hostiles.size(); i++) {
                if (!hostiles.get(i).isAlive() || hostiles.get(i).isRemoved()) {
                    hostiles.get(i).discard(); hostiles.set(i, spawnHostile(i)); replacements++;
                }
            }
            for (int i = 0; i < hunters.size(); i++) {
                var hunter = hunters.get(i);
                if (hunter.isAlive() && (hunter.getTarget() == null || !hunter.getTarget().isAlive()))
                    hunter.setTarget(hostiles.get(i / 4 * 2));
            }
            if (age % 20 == 0 || age >= activeSince + ACTIVE_TICKS) inspect();
        }
        void inspect() {
            helper.assertTrue(new HashSet<Long>(level.getForcedChunks()).equals(allowedForced),
                    "Native AI, custom powers and offscreen records add no force-loaded chunks beyond fixture preparation");
            var live = level.getEntitiesOfClass(HunterEntity.class, arena, entity -> presenceIds.contains(entity.getUUID()) && entity.isAlive());
            minLoaded = Math.min(minLoaded, live.size()); maxLoaded = Math.max(maxLoaded, live.size());
            helper.assertTrue(live.size() == LOADED,
                    "All 48 native Hunters remain materialized and alive for the sustained workload");
            assertManagedCap();
            Set<UUID> seen = new HashSet<>();
            for (var hunter : live) {
                var profile = HunterPresenceManager.profileFor(society, hunter);
                helper.assertTrue(profile != null && seen.add(profile.hunterId)
                                && society.getHunterProfile(profile.hunterId) == profile
                                && hunter.getUUID().equals(profile.presenceEntityId),
                        "Loaded/native identity reconciliation keeps exactly one presence for each stable character");
                int fatigue = hunter.getPersistentData().getInt("hs_ai_fatigue");
                helper.assertTrue(fatigue >= 0 && fatigue <= 100 && profile.combatFatigue >= 0 && profile.combatFatigue <= 100
                                && Float.isFinite(hunter.getHealth()) && hunter.getHealth() > 0,
                        "Ordinary native actions and recovery retain finite bounded resources without fixture refills");
                helper.assertTrue(PowerCombat.activeConstructs(hunter) <= 12 && PowerRuntime.activeCount(hunter) <= 4
                                && PowerCombat.kineticEnergy(hunter) >= 0 && PowerCombat.kineticEnergy(hunter) <= 40,
                        "Per-character construct, runtime and earned guard energy bounds hold under sustained load");
                var state = NativePowerStorage.state(hunter).orElseThrow();
                var old = previousCooldowns.put(hunter.getUUID(), state.readyAt());
                for (var entry : state.readyAt().entrySet())
                    if (entry.getValue() > old.getOrDefault(entry.getKey(), 0L))
                        customCasts.merge(state.familyId(), 1, Integer::sum);
            }
            int constructs = level.getEntitiesOfClass(PowerConstructEntity.class, arena).size();
            int effects = level.getEntitiesOfClass(PowerEffectEntity.class, arena).size();
            int runtime = PowerRuntime.activeCount();
            maxConstructs = Math.max(maxConstructs, constructs); maxEffects = Math.max(maxEffects, effects); maxRuntime = Math.max(maxRuntime, runtime);
            helper.assertTrue(constructs <= 256 && effects <= 128 && runtime <= 512,
                    "The shared world construct/effect/runtime caps hold for the full mixed cohort");
            helper.assertTrue(level.getEntitiesOfClass(Husk.class, arena, entity -> hostiles.contains(entity)).size() <= HOSTILES,
                    "Controlled hostile replenishment does not accumulate extra encounter actors");
            // Vanilla drops are irrelevant to the AI workload; collect them as an
            // ordinary nearby player would, rather than benchmark unbounded item litter.
            for (var drop : level.getEntitiesOfClass(ItemEntity.class, arena)) drop.discard();
        }

        void assertManagedCap() {
            var managed = level.getEntitiesOfClass(HunterEntity.class, arena, HunterPresenceManager::isManagedPresence);
            if (managed.size() <= LOADED) return;
            var extras = managed.stream().filter(hunter -> !presenceIds.contains(hunter.getUUID())).limit(16).map(hunter -> {
                var profile = HunterPresenceManager.profileFor(society, hunter);
                return "entity=" + hunter.getUUID() + ", ticks=" + hunter.tickCount + ", position=" + hunter.blockPosition()
                        + (profile == null ? ", missing profile" : ", profile=" + profile.hunterId + ", name=" + profile.name
                        + ", origin=" + (identities.contains(profile.hunterId) ? "fixture" : "native")
                        + ", ambient=" + profile.presenceAmbient + ", anchored=" + profile.presenceAnchored
                        + ", linkedEntity=" + profile.presenceEntityId + ", state=" + profile.operationalState);
            }).toList();
            helper.assertTrue(managed.size() <= LOADED,
                    "Native presence reconciliation does not exceed its global cap inside the controlled cohort: age="
                            + age() + ", populated=" + populated + ", managed=" + managed.size()
                            + ", expected=" + LOADED + ", extras=" + extras);
        }
        void finish() {
            inspect();
            helper.assertTrue(activeNanos.size() >= ACTIVE_TICKS - 2 && nativeGuardCredits > 0,
                    "The workload observes sustained real server ticks and naturally earned native Kinetic blocks");
            for (String family : FAMILIES) helper.assertTrue(customCasts.get(family) > 0,
                    "Every supported family actually casts through ordinary native AI: " + family);
            // Exercise the loaded-coordinate branch in the sustained arena that
            // already runs real native AI. A local bounded geometry covers this
            // deliberately remote fixture; it never replaces the world's geography.
            var physicalCountries = new CountryState(741, new CountryConfig(16, 65536, 0));
            helper.assertTrue(level == level.getServer().overworld(), "The loaded country fixture uses the actual Overworld");
            int loadedLocationProofs = 0;
            for (var hunter : hunters) {
                var profile = HunterPresenceManager.profileFor(society, hunter);
                helper.assertTrue(level.getEntity(hunter.getUUID()) == hunter
                                && profile != null && society.getHunterProfile(profile.hunterId) == profile
                                && hunter.getUUID().equals(profile.presenceEntityId),
                        "Before country observation, actual loaded UUID lookup resolves this exact native character");
                helper.assertTrue(physicalCountries.countryAt(hunter.getX(), hunter.getZ()) == 15,
                        "The live cohort's actual coordinates are inside its bounded country-15 fixture region");
                var before = profile.save();
                NativeSocietyCountryBridge.reconcile(level.getServer(), physicalCountries, profile, society.getSimulationCycle());
                var citizen = physicalCountries.citizen(profile.hunterId);
                helper.assertTrue(citizen != null && citizen.nationality() == 15 && citizen.residence() == 15
                                && citizen.physicalCountry() == 15 && profile.save().equals(before),
                        "A verified loaded presence establishes exact physical country without altering native progress");
                loadedLocationProofs++;
            }
            int offscreenCountryCitizens = 0, loadedCountryCitizens = 0;
            for (var profile : profiles) {
                var citizen = countries.citizen(profile.hunterId);
                helper.assertTrue(citizen != null && !citizen.player() && citizen.id().equals(profile.hunterId)
                                && society.getHunterProfile(citizen.id()) == profile,
                        "Every sustained fixture has one country record bound to its existing native identity: " + profile.hunterId);
                if (offscreen.contains(profile)) offscreenCountryCitizens++;
                else loadedCountryCitizens++;
            }
            helper.assertTrue(offscreenCountryCitizens == OFFSCREEN && loadedCountryCitizens == LOADED,
                    "Bounded regional reconciliation reaches all 1,024 offscreen and 48 loaded native characters");
            for (var profile : offscreen) {
                var growth = ((NativeGrowthCarrier) (Object) profile).hg$getGrowth();
                helper.assertTrue(growth != null && growth.sequence() == 0
                                && growth.trainingSessions() == 0 && growth.raids() == 0,
                        "Loaded combat and repeated offscreen reconciliation do not invent offscreen activity rewards");
            }
            // One on-demand snapshot after the measured interval. Each phase has
            // its own bounded execution window; it is not a full-run distribution.
            var regional = CountryServer.regionalMetrics(level.getServer());
            long measuredGameTime = level.getGameTime();
            helper.assertTrue(regional.latest() != null && regional.totalSamples() >= ACTIVE_TICKS - 2
                            && regional.latest().mode() == RegionalSimulationMetrics.Mode.NATIVE_SOCIETY
                            && regional.latest().status() == RegionalSimulationMetrics.Status.RUNNING,
                    "The real native regional worker contributes independently observed timing and backlog samples");
            helper.assertTrue(regional.latest().gameTime() >= measuredGameTime - 1
                            && regional.latest().gameTime() <= measuredGameTime,
                    "Regional observations are from the current or previous real server tick, allowing post-tick sampling order");
            // Exercise the upstream whole-society daily pass separately. Its actual
            // synchronous cost is reported, not described as part of our bounded bridge.
            long started = System.nanoTime();
            HunterSocietySimulation.runCycle(level.getServer(), false, false);
            nativeDailyNanos = Math.max(0, System.nanoTime() - started);
            var result = new LinkedHashMap<String, Object>();
            result.put("schema", 1); result.put("fixture", "native_phase3_population");
            result.put("loaded_hunters", LOADED); result.put("hostile_limit", HOSTILES); result.put("offscreen_profiles", OFFSCREEN);
            result.put("native_registered_rank", "B"); result.put("native_mastery_level", 61);
            result.put("warmup_ticks", activeSince);result.put("minimum_warmup_ticks",WARMUP);result.put("warmup_waits_for_bounded_reconciliation",true);result.put("active_ticks", ACTIVE_TICKS); result.put("sampled_active_ticks", activeNanos.size());
            result.put("warmup_ms", timings(warmupNanos)); result.put("active_ms", timings(activeNanos));
            result.put("native_daily_cycle_ms", nativeDailyNanos / 1_000_000.0);
            result.put("native_daily_cycle_budgeted", false);
            result.put("max_offscreen_enrollments_per_tick", maxEnrollmentsPerTick);
            result.put("country_profile_budget_per_tick", NativeSocietyCountryBridge.PROFILES_PER_TICK);
            result.put("max_country_registrations_per_tick", maxCountryRegistrationsPerTick);
            result.put("offscreen_country_citizens", offscreenCountryCitizens);
            result.put("loaded_country_citizens", loadedCountryCitizens);
            result.put("loaded_uuid_and_country_location_proofs", loadedLocationProofs);
            result.put("loaded_fixture_country", 15);
            result.put("duplicate_country_identities", 0);
            result.put("loaded_min", minLoaded); result.put("loaded_max", maxLoaded);
            result.put("hostile_replacements", replacements); result.put("native_guard_credits", nativeGuardCredits);
            result.put("observed_custom_cooldown_advances", customCasts);
            result.put("peak_constructs", maxConstructs); result.put("peak_effects", maxEffects); result.put("peak_runtime", maxRuntime);
            result.put("arena_preloaded_chunks", arenaTickets.size()); result.put("additional_forced_chunks", 0);
            result.put("duplicate_presence_identities", 0); result.put("unearned_offscreen_outcomes", 0);
            result.put("npc_resource_refills", 0); result.put("fabricated_guard_charge", false);
            var phase8 = new LinkedHashMap<String, Object>();
            phase8.put("schema", 1); phase8.put("source_commit", sourceCommit); phase8.put("run_id", measurementId);
            phase8.put("started_epoch_ms", startedEpochMillis);
            phase8.put("measured_epoch_ms", System.currentTimeMillis());
            phase8.put("measured_game_time", measuredGameTime);
            phase8.put("window_capacity", RegionalSimulationMetrics.WINDOW_CAPACITY);
            phase8.put("phase_soft_budget_nanos", RegionalSimulationMetrics.SOFT_BUDGET_NANOS);
            phase8.put("regional", regional); phase8.put("latest_cycle_lag", regional.latest().cycleLag());
            phase8.put("regional_window_scope", "server_process_recent_executions");
            phase8.put("independent_phase_windows", true);
            phase8.put("regional_total_includes_native_daily_cycle", false);
            phase8.put("regional_total_includes_player_registration", false);
            phase8.put("country_advance_includes_opening_day_sort", true);
            phase8.put("runtime", Map.of("java_version", System.getProperty("java.version"),
                    "vm_name", System.getProperty("java.vm.name"), "os_name", System.getProperty("os.name"),
                    "os_arch", System.getProperty("os.arch"), "logical_processors", Runtime.getRuntime().availableProcessors(),
                    "max_heap_bytes", Runtime.getRuntime().maxMemory()));
            result.put("phase8", phase8);
            benchmarkResult = result;
        }
        void report() {
            // Report only after the existing fixture cleanup assertions succeed.
            // The independent collector also requires this case's original XML pass.
            LogUtils.getLogger().info("HG_POPULATION_BENCH {}", GSON.toJson(benchmarkResult));
        }
        Map<String, Double> timings(List<Long> values) {
            if (values.isEmpty()) return Map.of("p50", 0.0, "p95", 0.0, "max", 0.0);
            var sorted = values.stream().sorted().toList();
            return Map.of("p50", sorted.get((sorted.size() - 1) / 2) / 1_000_000.0,
                    "p95", sorted.get(Math.min(sorted.size() - 1, (int) Math.ceil(sorted.size() * .95) - 1)) / 1_000_000.0,
                    "max", sorted.getLast() / 1_000_000.0);
        }
        @Override public void close() {
            if (closed) return;
            closed = true;
            if (listeners) {
                NeoForge.EVENT_BUS.unregister(beforeTick); NeoForge.EVENT_BUS.unregister(afterTick);
                NeoForge.EVENT_BUS.unregister(beforeDamage); NeoForge.EVENT_BUS.unregister(afterDamage);
            }
            beforeGuard.clear();
            for (var hunter : hunters) { PowerCombat.clear(hunter); PowerRuntime.clear(hunter); hunter.discard(); }
            for (var target : hostiles) target.discard();
            // Real daily processing may assign an independent fixture to a native
            // guild; remove only our unique IDs from any roster after that exercise.
            var guilds = GuildSavedData.get(level.getServer().overworld());
            for (var guild : guilds.allGuilds()) {
                guild.hunters.removeIf(member -> identities.contains(member.id));
                guild.recruitPool.removeIf(member -> identities.contains(member.id));
                for (var team : guild.teams) team.memberIds.removeIf(identities::contains);
            }
            society.allHunterProfiles().removeIf(profile -> identities.contains(profile.hunterId));
            society.setDirty(); guilds.markDirty();
            if (observer != null) {
                level.removePlayerImmediately(observer.player, Entity.RemovalReason.DISCARDED);
                observer.close();
            }
            for (long chunk : arenaTickets) if (!originalForced.contains(chunk))
                level.setChunkForced(ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false);
        }
        void assertClean() {
            helper.assertTrue(hunters.stream().allMatch(Entity::isRemoved)
                            && hunters.stream().allMatch(hunter -> PowerRuntime.activeCount(hunter) == 0 && PowerCombat.kineticEnergy(hunter) == 0)
                            && level.getEntitiesOfClass(PowerConstructEntity.class, arena, construct -> hunters.stream().anyMatch(construct::ownedBy)).isEmpty()
                            && level.getEntitiesOfClass(PowerEffectEntity.class, arena, effect -> hunters.stream().anyMatch(effect::ownedBy)).isEmpty()
                            && society.allHunterProfiles().stream().noneMatch(profile -> identities.contains(profile.hunterId))
                            && new HashSet<Long>(level.getForcedChunks()).equals(originalForced),
                    "Cohort cleanup releases actual effects, presences, profiles and only its own chunk tickets");
        }
    }
}
