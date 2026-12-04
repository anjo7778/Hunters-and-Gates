package com.huntersandgates.test.client;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.society.recognition.PublicRecognitionRules;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.nexshey.huntersociety.ranker.RankerCareerManager;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.solocraft.api.hunter.HunterClassRegistry;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;
import net.solocraft.network.SololevelingModVariables;

/**
 * Development-only integrated-client fixture. Awakening and twenty-five calls to the real native
 * clear recorder establish an explicitly disclosed public achievement; this is not a Gate-combat
 * playthrough. Recognition, commands, owner authority, UI packets and saving use production paths.
 * A second process restores only these expectations, never native or extension game state.
 */
public final class NativeRecognitionClientProbe {
    private static final String WITNESS_NAME = "Recognition acceptance witness";
    private static final int PAD_RADIUS = 4;
    private static final int MAX_OWNED_OBSERVERS = 129;
    private static final String PROVENANCE = "Fresh disposable survival owner; native Fighter awakening and "
            + "Association registration; 25 distinct calls to RankerCareerManager.recordGateClear publish the "
            + "public Veteran Hunter achievement. A supported elevated pad and stationary canonical native "
            + "Hunter bodies isolate the encounter. These callbacks are a test fixture, not a Gate-combat "
            + "playthrough. No recognition method, owner authority, clock or cooldown is replaced.";

    public record Observer(UUID profileId, UUID entityId) {}

    public record Snapshot(UUID playerId, UUID observerProfileId, UUID observerEntityId,
                           boolean canEdit, boolean enabled, long policyRevision, long gameTick,
                           long globalTick, long observerTick, int memoryCount, long nativeClears,
                           long civicClears, long wallet, double xp, String rank, List<String> learnedSkills,
                           boolean observerPresent, boolean observerConcealed, double observerDistance) {
        public Snapshot { learnedSkills = List.copyOf(learnedSkills); }
        public Map<String, Object> toMap() {
            var result = new LinkedHashMap<String, Object>();
            result.put("player_id", playerId.toString());
            result.put("observer_profile_id", observerProfileId.toString());
            result.put("observer_entity_id", observerEntityId.toString());
            result.put("can_edit", canEdit); result.put("enabled", enabled);
            result.put("policy_revision", policyRevision); result.put("game_tick", gameTick);
            result.put("global_tick", globalTick); result.put("observer_tick", observerTick);
            result.put("memory_count", memoryCount); result.put("native_clears", nativeClears);
            result.put("civic_clears", civicClears); result.put("wallet", wallet); result.put("xp", xp);
            result.put("rank", rank); result.put("learned_skills", learnedSkills);
            result.put("observer_present", observerPresent); result.put("observer_concealed", observerConcealed);
            result.put("observer_distance", observerDistance);
            return Map.copyOf(result);
        }
    }

    private final Map<UUID, Observer> owned = new LinkedHashMap<>();
    private final List<Map<String, Object>> controls = new ArrayList<>();
    private final Map<String, Object> checks = new LinkedHashMap<>();
    private volatile Map<String, Object> evidence = Map.of();
    private UUID playerId, initialBodyId;
    private Observer primary;
    private int country;
    private Vec3 position, previous, observerPosition;
    private float previousYaw, previousPitch;
    private boolean previousNoGravity, armed, restored, cleaned;
    private long reopenedAt = -1;
    private Map<String, Object> baseline = Map.of(), saved = Map.of(), savedMemory = Map.of();

    public NativeRecognitionClientProbe() {}

    public static boolean ready(ServerPlayer player) {
        if (player == null || player.getServer() == null || !player.server.isSameThread()) return false;
        return NpcGuildBootstrap.isComplete(player.server)
                && SocietyServices.nativeData(player.server).isWorldAgeInitialized()
                && SocietyServices.state(player.server) != null && CountryServer.data(player.server).healthy();
    }

    public Map<String, Object> evidence() { return evidence; }
    public Observer primaryObserver() { require(primary != null, "Primary witness is not prepared"); return primary; }
    public Vec3 position() { require(position != null, "Recognition pad is not prepared"); return position; }
    public boolean protectsBody(UUID id) { return owned.values().stream().anyMatch(value -> value.entityId().equals(id)); }
    public boolean restoredBodyLoaded(ServerPlayer player) {
        actor(player); require(restored && primary != null, "No persisted observer metadata was restored");
        var profile = SocietyServices.nativeData(player.server).getHunterProfile(primary.profileId());
        if (profile == null || profile.presenceEntityId == null) return false;
        Observer loaded = new Observer(primary.profileId(), profile.presenceEntityId);
        if (canonical(player, loaded) == null) return false;
        // Native profiles persist; native presence UUIDs can change on legitimate rematerialization.
        // Following the current native pointer changes only test metadata, never a profile or body.
        primary = loaded; owned.put(primary.profileId(), primary);
        return true;
    }

    /** Move the real owner first; native entity sections must finish loading before any witness is created. */
    public void prepareSite(ServerPlayer player) {
        require(playerId == null && ready(player) && CountryServer.canEdit(player),
                "Recognition fixture requires the actual fresh integrated owner after native bootstrap");
        require(player.level().dimension().equals(Level.OVERWORLD) && player.isAlive()
                        && !player.isCreative() && !player.isSpectator() && !NativeHunterAccess.isAwakened(player),
                "Recognition fixture must begin with the fresh unawakened survival owner");
        var services = services(player);
        require(!services.life().publicRecognitionEnabled() && services.life().lastPublicRecognitionTick() == -1,
                "Fresh recognition policy must start disabled with no previous encounter");
        playerId = player.getUUID(); previous = player.position(); previousYaw = player.getYRot();
        previousPitch = player.getXRot(); previousNoGravity = player.isNoGravity();
        require(HunterClassRegistry.assign(player, HunterClassRegistry.FIGHTER), "Native fixture awakening failed");
        var variables = variables(player);
        variables.HunterRank = 1; variables.prevRank = 1; variables.rankingnum = 1;
        variables.ranking = net.solocraft.util.HunterEvaluationRules.rankName(1);
        variables.Player = false; variables.combatmode = false; variables.syncPlayerVariables(player);
        require(NativeHunterAccess.isAwakened(player), "Native class assignment must actually awaken the owner");
        String registrationResult = CivicService.registerPlayer(player);
        var registration = services.civic().registration(playerId);
        require(registration != null && registration.player() && !registration.concealed()
                        && registration.status() == CivicState.LicenseStatus.ACTIVE,
                "Actual Association registration failed: " + registrationResult);
        country = registration.country();
        var bounds = CountryServer.data(player.server).state().country(country).bounds();
        BlockPos pad = new BlockPos(bounds.minX() + 96, 81, bounds.minZ() + 96);
        require(bounds.containsFootprint(pad.getX(), pad.getZ(), 20), "Fixture must remain in the licensed country");
        var level = player.serverLevel();
        // Refuse to replace even ordinary existing blocks: cleanup can therefore restore only known air.
        for (int x = -PAD_RADIUS; x <= PAD_RADIUS; x++) for (int z = -PAD_RADIUS; z <= PAD_RADIUS; z++)
            for (int y = -1; y <= 3; y++) {
                BlockPos block = pad.offset(x, y, z); level.getChunkAt(block);
                require(level.getBlockState(block).isAir() && level.getBlockEntity(block) == null,
                        "Recognition pad requires untouched air in this disposable flat world");
            }
        position = Vec3.atBottomCenterOf(pad);
        for (int x = -PAD_RADIUS; x <= PAD_RADIUS; x++) for (int z = -PAD_RADIUS; z <= PAD_RADIUS; z++)
            level.setBlockAndUpdate(pad.offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState());
        player.connection.teleport(position.x, position.y, position.z, 0, 0);
        player.setNoGravity(true); player.setDeltaMovement(Vec3.ZERO); player.fallDistance = 0;
    }

    /** Read-only polling of the actual destination; no forced tickets, synthetic ticks, or presence repair. */
    public boolean siteReady(ServerPlayer player) {
        actor(player);
        require(position != null && primary == null && owned.isEmpty(), "Wait for the site before preparing observers");
        if (player.position().distanceToSqr(position) >= 0.01) return false;
        int minX = Math.floorDiv((int) Math.floor(position.x) - 20, 16);
        int maxX = Math.floorDiv((int) Math.floor(position.x) + 20, 16);
        int minZ = Math.floorDiv((int) Math.floor(position.z) - 20, 16);
        int maxZ = Math.floorDiv((int) Math.floor(position.z) + 20, 16);
        for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++)
            if (!player.serverLevel().isPositionEntityTicking(new BlockPos(x * 16, 81, z * 16))) return false;
        return true;
    }

    /** Owns only the disposable fixture. It does not enable recognition or invoke its encounter service. */
    public void prepare(ServerPlayer player) {
        require(siteReady(player), "The real destination entity sections must be ticking before witness creation");
        var services = services(player);
        var registration = services.civic().registration(playerId);
        require(registration != null && registration.player() && registration.country() == country,
                "Prepared owner registration must survive site loading");
        long beforeNative = nativeClears(player), beforeCivic = registration.raids();
        require(beforeNative == 0 && beforeCivic == 0, "Fresh owner must have no seeded clear history");
        for (int i = 0; i < 25; i++) RankerCareerManager.recordGateClear(player, UUID.randomUUID(), 1, false, true);
        require(nativeClears(player) == beforeNative + 25 && civicClears(player) == beforeCivic + 25,
                "Twenty-five actual native clear callbacks must each publish exactly one civic clear");
        require(services.civic().publicProfile(playerId).flatMap(PublicRecognitionRules::reason)
                        .orElseThrow() == PublicRecognitionRules.Reason.RAIDS,
                "Disclosed native clear history must produce the real Veteran Hunter eligibility");
        observerPosition = position.add(0, 0, 14);
        primary = spawnObserver(player, WITNESS_NAME, observerPosition, true);
        initialBodyId = primary.entityId();
        baseline = rewards(player);
        Snapshot prepared = snapshot(player);
        require(prepared.memoryCount() == 0 && prepared.observerTick() == -1 && prepared.observerConcealed()
                        && prepared.observerDistance() > 8 && prepared.observerPresent(),
                "Primary witness must remain concealed and outside the recognition volume before arming");
        mark("actual_owner", "native_registration", "native_clear_callbacks", "canonical_observer");
        update(Map.of("player_id", playerId.toString(), "observer_profile_id", primary.profileId().toString(),
                "observer_entity_id", primary.entityId().toString(), "country", country,
                "fixture_provenance", PROVENANCE, "native_clear_callbacks", 25, "baseline", baseline,
                "prepared", prepared.toMap(), "initial_body_id", initialBodyId.toString()));
        SocietyServices.changed(player.server);
    }

    /** Shared with the separate crowd probe. Only owned native profiles and canonical bodies are created. */
    public Observer spawnObserver(ServerPlayer player, String name, Vec3 at, boolean concealed) {
        actor(player);
        require(owned.size() < MAX_OWNED_OBSERVERS && name != null && !name.isBlank() && name.length() <= 80
                        && at != null && finite(at), "Invalid or excessive disposable recognition observers");
        var data = SocietyServices.nativeData(player.server); var services = services(player);
        long cycle = Math.max(0, data.getSimulationCycle());
        var profile = new SocietyHunterProfile(UUID.randomUUID(), null, name, "E", "Fighter");
        profile.level = 1; profile.potential = 50; profile.awakeningPower = 100; profile.powerCeiling = 200;
        profile.status = HunterLifeStatus.ACTIVE; profile.operationalState = HunterOperationalState.IDLE;
        profile.injuryDaysRemaining = 0; profile.combatFatigue = 0; profile.retirementRequested = false;
        profile.markIndependent(); HunterProgressionRules.recalculatePower(profile); data.putHunterProfile(profile);
        var hunter = (HunterEntity) SololevelingModEntities.HUNTER.get().create(player.serverLevel());
        require(hunter != null, "Native Hunter entity factory failed");
        Observer observer = new Observer(profile.hunterId, hunter.getUUID());
        owned.put(observer.profileId(), observer);
        try {
            var countries = CountryServer.data(player.server);
            var citizen = countries.state().enroll(profile.hunterId, false, profile.country,
                    at.x, at.z, true, null, cycle);
            require(citizen.residence() == country, "Recognition observers must belong to the actual local country");
            // Noncombat Association work keeps this explicitly prepared witness out of native raid selection.
            require(services.life().enroll(profile.hunterId, LifeState.Career.ASSOCIATION,
                    LifeState.Specialty.GENERAL, "Witness public achievements", false, 25, false,
                    cycle, profile.trainingSessions, profile.raids) != null, "Native biography enrollment failed");
            services.life().observe(profile.hunterId, cycle, profile.trainingSessions, profile.raids,
                    true, false, country, LifeState.Routine.AVAILABLE);
            require(services.civic().observe(profile.hunterId, false, name, country, "E",
                    CivicState.LicenseStatus.ACTIVE, cycle) != null, "Native witness civic registration failed");
            services.civic().conceal(profile.hunterId, concealed);
            profile.presenceAnchored = true; profile.presenceAmbient = false;
            profile.presenceX = at.x; profile.presenceY = at.y; profile.presenceZ = at.z;
            profile.presenceEntityId = hunter.getUUID(); profile.presenceLastSeenTick = player.serverLevel().getGameTime();
            hunter.setPos(at.x, at.y, at.z); hunter.setYRot(180); hunter.setYHeadRot(180);
            hunter.setNoAi(true); hunter.setNoGravity(true); hunter.setPersistenceRequired();
            hunter.setDeltaMovement(Vec3.ZERO);
            HunterPresenceManager.syncIdentity(profile, hunter, player.serverLevel().getGameTime());
            require(player.serverLevel().addFreshEntity(hunter), "Native witness could not enter the real level");
            require(canonical(player, observer) != null,
                    "Witness must be a real loaded canonical native presence: loaded="
                            + (player.serverLevel().getEntity(observer.entityId()) == hunter)
                            + ", alive=" + hunter.isAlive() + ", removed=" + hunter.isRemoved()
                            + ", profile_matches=" + (HunterPresenceManager.profileFor(data, hunter) == profile)
                            + ", presence_matches=" + observer.entityId().equals(profile.presenceEntityId)
                            + ", managed=" + HunterPresenceManager.isSocietyCombatant(hunter));
            require(services.life().person(profile.hunterId).career() == LifeState.Career.ASSOCIATION,
                    "Witness biography must retain its actual noncombat Association career");
            require(!profile.isAvailable(), "Native combat scheduling must exclude the noncombat Association witness");
            countries.setDirty(); SocietyServices.changed(player.server);
            return observer;
        } catch (RuntimeException failure) {
            hunter.discard(); removeObserver(player, observer); throw failure;
        }
    }

    public void setConcealed(ServerPlayer player, Observer observer, boolean concealed) {
        actor(player); owned(observer);
        services(player).civic().conceal(observer.profileId(), concealed);
        SocietyServices.changed(player.server);
    }

    /** History has no deletion API: retain concealed inactive audit rows while removing owned native objects. */
    public void removeObserver(ServerPlayer player, Observer observer) {
        actor(player); owned(observer);
        var data = SocietyServices.nativeData(player.server); var services = services(player);
        var body = player.serverLevel().getEntity(observer.entityId()); if (body != null) body.discard();
        var profile = data.getHunterProfile(observer.profileId());
        long cycle = Math.max(0, data.getSimulationCycle());
        var biography = services.life().person(observer.profileId());
        if (biography != null) services.life().observe(observer.profileId(), Math.max(cycle, biography.lastCycle()),
                biography.observedTraining(), biography.observedRaids(), false, false, country, LifeState.Routine.RETIRED);
        var registration = services.civic().registration(observer.profileId());
        if (registration != null) {
            services.civic().conceal(observer.profileId(), true);
            services.civic().observe(observer.profileId(), false, registration.name(), registration.country(),
                    registration.rank(), CivicState.LicenseStatus.SUSPENDED, Math.max(cycle, registration.lastObservedCycle()));
            services.civic().removeStaff(observer.profileId());
        }
        var countries = CountryServer.data(player.server);
        countries.state().observe(observer.profileId(), null, false, false, 0, country); countries.setDirty();
        if (profile != null) data.allHunterProfiles().remove(profile);
        owned.remove(observer.profileId()); SocietyServices.changed(player.server);
    }

    public Snapshot snapshot(ServerPlayer player) {
        actor(player); require(primary != null, "Primary recognition witness is absent");
        var services = services(player); var person = services.life().person(primary.profileId());
        var registration = services.civic().registration(primary.profileId());
        var body = canonical(player, primary);
        require(person != null && registration != null, "Recognition witness records are unavailable");
        return new Snapshot(playerId, primary.profileId(), primary.entityId(), CountryServer.canEdit(player),
                services.life().publicRecognitionEnabled(), services.policyRevision(), player.server.overworld().getGameTime(),
                services.life().lastPublicRecognitionTick(), person.lastPublicRecognitionTick(), memories(player).size(),
                nativeClears(player), civicClears(player), PlayerGuildFunds.balance(player), variables(player).Xp,
                NativeHunterAccess.rank(player), NativeHunterAccess.learned(player), body != null, registration.concealed(),
                body == null ? -1 : Math.sqrt(player.distanceToSqr(body)));
    }

    /** Asserts a mutation already submitted through the connected client command or native GUI packet. */
    public void assertSetting(ServerPlayer player, boolean enabled, long previousRevision) {
        Snapshot actual = snapshot(player);
        require(actual.canEdit() && actual.enabled() == enabled && actual.policyRevision() == previousRevision + 1,
                "Actual owner control must make exactly one policy transition");
        unchangedRewards(player);
        require(controls.size() < 16, "Unexpected repeated control operations in bounded acceptance");
        controls.add(Map.of("enabled", enabled, "previous_revision", previousRevision,
                "revision", actual.policyRevision(), "game_tick", actual.gameTick()));
        if (!armed) require(actual.memoryCount() == 0 && actual.observerTick() == -1,
                "Concealed remote witness must not greet during policy controls");
        update(Map.of("controls", List.copyOf(controls)));
    }

    /** Reveal and approach only; the real server scheduler must decide and deliver the greeting. */
    public void armGreeting(ServerPlayer player) {
        actor(player); require(!armed && !restored && owned.size() == 1,
                "Arm only after all crowd fixtures were removed");
        Snapshot before = snapshot(player);
        require(before.enabled() && before.memoryCount() == 0 && before.observerTick() == -1,
                "Witness must be unrecognized when the owner enables the encounter");
        unchangedRewards(player);
        require(player.position().distanceToSqr(position) < 0.01, "Owner moved away from the isolated encounter pad");
        var hunter = canonical(player, primary); require(hunter != null, "Armed witness lost its canonical body");
        var profile = SocietyServices.nativeData(player.server).getHunterProfile(primary.profileId());
        observerPosition = position.add(0, 0, 3);
        profile.presenceX = observerPosition.x; profile.presenceY = observerPosition.y; profile.presenceZ = observerPosition.z;
        hunter.setPos(observerPosition.x, observerPosition.y, observerPosition.z); hunter.setDeltaMovement(Vec3.ZERO);
        setConcealed(player, primary, false);
        HunterPresenceManager.syncIdentity(profile, hunter, player.serverLevel().getGameTime());
        require(hunter.hasLineOfSight(player) && player.hasLineOfSight(hunter) && hunter.getTarget() == null
                        && hunter.distanceToSqr(player) <= 64, "Primary witness must be visibly idle within range");
        armed = true; SocietyServices.changed(player.server);
        update(Map.of("armed", snapshot(player).toMap()));
    }

    public void assertRecognized(ServerPlayer player) {
        Snapshot actual = snapshot(player); var memory = memories(player);
        require(armed && actual.enabled() && actual.observerPresent() && !actual.observerConcealed()
                        && actual.memoryCount() == 1 && actual.globalTick() >= 0
                        && actual.globalTick() == actual.observerTick()
                        && actual.observerTick() <= actual.gameTick(),
                "One real automatic encounter must persist exactly one observer and global cooldown");
        require(memory.size() == 1 && playerId.equals(memory.getFirst().other()) && !memory.getFirst().publicRecord(),
                "Recognition must produce one private memory about the actual owner");
        require(services(player).life().relationship(primary.profileId(), playerId) == null,
                "Recognition must not manufacture a relationship");
        unchangedRewards(player); mark("exactly_one_private_memory", "no_rewards");
        update(Map.of("recognized", actual.toMap(), "recognition_memory", memoryMap(memory.getFirst())));
    }

    public void beforeSave(ServerPlayer player) {
        require(!restored && saved.isEmpty(), "Recognition expectation was already checkpointed");
        assertRecognized(player);
        require(controls.size() == 5 && owned.size() == 1, "Initial acceptance must complete five owner transitions and crowd cleanup");
        saved = snapshot(player).toMap(); savedMemory = memoryMap(memories(player).getFirst());
        SocietyServices.changed(player.server); mark("saved_checkpoint"); update(Map.of("saved", saved));
    }

    /** JSON-safe expectations only; no live entities, native records, codec data or reflective owner state. */
    public Map<String, Object> checkpoint() {
        require(!saved.isEmpty() && !savedMemory.isEmpty(), "No verified native checkpoint exists");
        var result = new LinkedHashMap<String, Object>();
        result.put("schema", 1); result.put("player_id", playerId.toString());
        result.put("observer_profile_id", primary.profileId().toString());
        result.put("observer_entity_id", initialBodyId.toString()); result.put("initial_body_id", initialBodyId.toString());
        result.put("observer_name", WITNESS_NAME);
        result.put("country", country); result.put("position", vector(position));
        result.put("observer_position", vector(observerPosition)); result.put("return_position", vector(previous));
        result.put("return_yaw", previousYaw); result.put("return_pitch", previousPitch);
        result.put("return_no_gravity", previousNoGravity); result.put("baseline", baseline);
        result.put("saved", saved); result.put("recognition_memory", savedMemory);
        return Map.copyOf(result);
    }

    /** Called before any server exists in the second JVM. Deliberately cannot mutate a world. */
    public void restoreCheckpoint(Map<String, Object> checkpoint) {
        require(playerId == null && checkpoint != null && checkpoint.size() <= 24
                        && number(checkpoint, "schema") == 1 && WITNESS_NAME.equals(string(checkpoint, "observer_name")),
                "Invalid or repeated cross-process recognition checkpoint");
        playerId = UUID.fromString(string(checkpoint, "player_id"));
        primary = new Observer(UUID.fromString(string(checkpoint, "observer_profile_id")),
                UUID.fromString(string(checkpoint, "observer_entity_id")));
        initialBodyId = UUID.fromString(string(checkpoint, "initial_body_id"));
        require(initialBodyId.equals(primary.entityId()), "Saved initial native body metadata is inconsistent");
        country = Math.toIntExact(number(checkpoint, "country")); require(country >= 0 && country < 64, "Invalid saved country");
        position = vector(checkpoint.get("position")); observerPosition = vector(checkpoint.get("observer_position"));
        previous = vector(checkpoint.get("return_position")); previousYaw = (float) decimal(checkpoint, "return_yaw");
        previousPitch = (float) decimal(checkpoint, "return_pitch");
        previousNoGravity = bool(checkpoint, "return_no_gravity");
        baseline = object(checkpoint.get("baseline")); saved = object(checkpoint.get("saved"));
        savedMemory = object(checkpoint.get("recognition_memory"));
        require(playerId.toString().equals(string(saved, "player_id"))
                        && primary.profileId().toString().equals(string(saved, "observer_profile_id"))
                        && primary.entityId().toString().equals(string(saved, "observer_entity_id"))
                        && number(saved, "memory_count") == 1 && bool(saved, "enabled")
                        && number(saved, "global_tick") >= 0 && number(saved, "global_tick") == number(saved, "observer_tick"),
                "Checkpoint identities or accepted cooldowns are inconsistent");
        owned.put(primary.profileId(), primary); armed = true; restored = true;
        update(Map.of("player_id", playerId.toString(), "observer_profile_id", primary.profileId().toString(),
                "observer_entity_id", primary.entityId().toString(), "country", country, "fixture_provenance", PROVENANCE,
                "native_clear_callbacks", 25, "baseline", baseline, "saved", saved, "initial_body_id", initialBodyId.toString()));
    }

    /** Reads the actual saved native body, biography and owner; never recreates a missing fixture. */
    public void afterReconnect(ServerPlayer player) {
        actor(player); require(restored && reopenedAt < 0 && ready(player), "No restored native expectation is ready");
        Snapshot actual = snapshot(player);
        require(actual.canEdit() && actual.observerPresent(), "Saved integrated owner and canonical witness body must really reload");
        var profile = SocietyServices.nativeData(player.server).getHunterProfile(primary.profileId());
        require(profile != null && WITNESS_NAME.equals(profile.name) && profile.status == HunterLifeStatus.ACTIVE
                        && primary.entityId().equals(profile.presenceEntityId), "Native witness identity changed across process restart");
        require(actual.enabled() == bool(saved, "enabled"), "Recognition policy did not survive the real save");
        require(actual.policyRevision() == number(saved, "policy_revision"), "Policy revision changed during real world reopen");
        require(actual.globalTick() == number(saved, "global_tick") && actual.observerTick() == number(saved, "observer_tick"),
                "Global or observer cooldown failed to persist");
        require(actual.gameTick() >= number(saved, "game_tick") && actual.observerDistance() <= 8 && !actual.observerConcealed(),
                "Loaded witness must remain in the visible encounter volume on the saved natural clock");
        require(memories(player).size() == 1 && equivalentMemory(memoryMap(memories(player).getFirst()), savedMemory),
                "Private recognition memory changed or replayed across process restart");
        unchangedRewards(player);
        require(services(player).life().relationship(primary.profileId(), playerId) == null,
                "Real save/reopen must not create a recognition relationship");
        reopenedAt = actual.gameTick();
        mark("actual_owner", "persisted_setting", "persisted_revision", "persisted_cooldowns", "persisted_memory",
                "persisted_counters_rewards", "persisted_native_identity", "no_rewards");
        update(Map.of("reopened", actual.toMap(), "recognition_memory", memoryMap(memories(player).getFirst()),
                "observer_entity_id", primary.entityId().toString(), "reopened_body_id", primary.entityId().toString(),
                "body_identity_preserved", initialBodyId.equals(primary.entityId()), "current_canonical_verified", true));
    }

    /** Requires real elapsed server ticks so an unchanged snapshot alone cannot pass the no-replay check. */
    public void assertNoReplay(ServerPlayer player) {
        Snapshot actual = snapshot(player);
        require(restored && reopenedAt >= 0 && actual.gameTick() - reopenedAt >= 40,
                "No-replay acceptance requires at least two natural scan intervals after reopen");
        require(actual.gameTick() - actual.observerTick() < LifeState.OBSERVER_RECOGNITION_COOLDOWN_TICKS,
                "Fixture exceeded the genuine observer cooldown before no-replay observation");
        require(actual.enabled() && actual.observerPresent() && actual.observerDistance() <= 8 && !actual.observerConcealed()
                        && actual.memoryCount() == 1 && actual.globalTick() == number(saved, "global_tick")
                        && actual.observerTick() == number(saved, "observer_tick")
                        && actual.policyRevision() == number(saved, "policy_revision")
                        && equivalentMemory(memoryMap(memories(player).getFirst()), savedMemory),
                "A continuously eligible reloaded witness must not replay its saved encounter");
        require(!services(player).life().canRecognize(primary.profileId(), playerId, actual.gameTick()),
                "Actual saved cooldown must still reject the otherwise eligible observer");
        unchangedRewards(player); mark("cooldown_no_replay"); update(Map.of("no_replay", actual.toMap()));
    }

    public void cleanup(ServerPlayer player) {
        actor(player); require(!cleaned && Boolean.TRUE.equals(checks.get("cooldown_no_replay")),
                "Keep persisted fixture intact until reopened no-replay proof finishes");
        for (Observer observer : List.copyOf(owned.values())) removeObserver(player, observer);
        player.connection.teleport(previous.x, previous.y, previous.z, previousYaw, previousPitch);
        player.setNoGravity(previousNoGravity); player.setDeltaMovement(Vec3.ZERO); player.fallDistance = 0;
        BlockPos pad = BlockPos.containing(position);
        for (int x = -PAD_RADIUS; x <= PAD_RADIUS; x++) for (int z = -PAD_RADIUS; z <= PAD_RADIUS; z++) {
            BlockPos block = pad.offset(x, -1, z);
            require(player.serverLevel().getBlockState(block).is(Blocks.SMOOTH_STONE)
                            && player.serverLevel().getBlockEntity(block) == null,
                    "Owned pad changed unexpectedly before fixture cleanup");
            player.serverLevel().setBlockAndUpdate(block, Blocks.AIR.defaultBlockState());
        }
        cleaned = true; update(Map.of("owned_entities_removed", true, "position_restored", true,
                "cleanup_history", "Native fixture profiles and bodies removed; concealed inactive civic/life/country audit records retained through their public APIs."));
    }

    private HunterEntity canonical(ServerPlayer player, Observer observer) {
        var entity = player.serverLevel().getEntity(observer.entityId());
        if (!(entity instanceof HunterEntity hunter) || !hunter.isAlive() || hunter.isRemoved()) return null;
        var profile = SocietyServices.nativeData(player.server).getHunterProfile(observer.profileId());
        return profile != null && observer.entityId().equals(profile.presenceEntityId)
                && HunterPresenceManager.profileFor(SocietyServices.nativeData(player.server), hunter) == profile
                && HunterPresenceManager.isSocietyCombatant(hunter) ? hunter : null;
    }
    private List<LifeState.Memory> memories(ServerPlayer player) {
        var person = services(player).life().person(primary.profileId());
        require(person != null, "Recognition biography missing");
        return person.memories().stream().filter(memory -> "PUBLIC_RECOGNITION".equals(memory.kind())).toList();
    }
    private Map<String, Object> rewards(ServerPlayer player) {
        var nativeProfile = SocietyServices.nativeData(player.server).getPlayerProfile(playerId);
        require(nativeProfile != null, "Actual native player profile missing");
        return Map.of("native_clears", nativeClears(player), "civic_clears", civicClears(player),
                "wallet", PlayerGuildFunds.balance(player), "xp", variables(player).Xp,
                "rank", NativeHunterAccess.rank(player), "learned_skills", List.copyOf(NativeHunterAccess.learned(player)),
                "ranker_fame", nativeProfile.rankerFame, "fame_from_gate_clears", nativeProfile.fameFromGateClears,
                "public_reputation", nativeProfile.publicReputation);
    }
    private void unchangedRewards(ServerPlayer player) {
        var actual = rewards(player);
        for (String key : List.of("native_clears", "civic_clears", "wallet", "ranker_fame", "fame_from_gate_clears", "public_reputation"))
            require(number(actual, key) == number(baseline, key), "Recognition changed native/civic reward counter " + key);
        require(Double.compare(decimal(actual, "xp"), decimal(baseline, "xp")) == 0
                        && Objects.equals(actual.get("rank"), baseline.get("rank"))
                        && Objects.equals(actual.get("learned_skills"), baseline.get("learned_skills")),
                "Recognition changed native XP, rank or learned abilities");
    }
    private static long nativeClears(ServerPlayer player) {
        var profile = SocietyServices.nativeData(player.server).getPlayerProfile(player.getUUID());
        return profile == null ? 0 : Math.addExact(profile.soloGateClears, profile.partyGateClears);
    }
    private static long civicClears(ServerPlayer player) {
        var registration = services(player).civic().registration(player.getUUID());
        require(registration != null, "Actual public Hunter registration missing"); return registration.raids();
    }
    private static SocietyServicesState services(ServerPlayer player) {
        var state = SocietyServices.state(player.server); require(state != null, "Preserved Society data is unavailable"); return state;
    }
    private void actor(ServerPlayer player) {
        require(player != null && player.server.isSameThread() && playerId != null && playerId.equals(player.getUUID())
                        && player.level().dimension().equals(Level.OVERWORLD) && CountryServer.canEdit(player),
                "Recognition probe requires its actual owner on the integrated server thread");
    }
    private void owned(Observer observer) {
        require(observer != null && observer.equals(owned.get(observer.profileId())), "Cannot mutate an unowned recognition observer");
    }
    private static SololevelingModVariables.PlayerVariables variables(ServerPlayer player) {
        return player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null).orElseThrow();
    }
    private void mark(String... names) { for (String name : names) checks.put(name, true); }
    private void update(Map<String, Object> values) {
        var merged = new LinkedHashMap<>(evidence); merged.putAll(values);
        merged.put("checks", Map.copyOf(checks)); merged.put("controls", List.copyOf(controls)); evidence = Map.copyOf(merged);
    }
    private static Map<String, Object> memoryMap(LifeState.Memory memory) {
        require(memory.other() != null, "Recognition memory has no subject");
        return Map.of("cycle", memory.cycle(), "kind", memory.kind(), "other", memory.other().toString(),
                "text", memory.text(), "public_record", memory.publicRecord());
    }
    private static boolean equivalentMemory(Map<String, Object> first, Map<String, Object> second) {
        return number(first, "cycle") == number(second, "cycle") && bool(first, "public_record") == bool(second, "public_record")
                && Objects.equals(first.get("kind"), second.get("kind")) && Objects.equals(first.get("other"), second.get("other"))
                && Objects.equals(first.get("text"), second.get("text"));
    }
    private static Map<String, Object> object(Object value) {
        require(value instanceof Map<?, ?> && ((Map<?, ?>) value).size() <= 32, "Invalid bounded checkpoint object");
        var result = new LinkedHashMap<String, Object>();
        ((Map<?, ?>) value).forEach((key, entry) -> {
            require(key instanceof String && entry != null, "Invalid checkpoint property"); result.put((String) key, entry);
        });
        return Map.copyOf(result);
    }
    private static String string(Map<String, Object> value, String key) {
        Object entry = value.get(key); require(entry instanceof String && ((String) entry).length() <= 240,
                "Invalid checkpoint string " + key); return (String) entry;
    }
    private static long number(Map<String, Object> value, String key) {
        Object entry = value.get(key); require(entry instanceof Number, "Invalid checkpoint integer " + key);
        return new BigDecimal(entry.toString()).longValueExact();
    }
    private static double decimal(Map<String, Object> value, String key) {
        Object entry = value.get(key); require(entry instanceof Number, "Invalid checkpoint number " + key);
        double result = ((Number) entry).doubleValue(); require(Double.isFinite(result), "Nonfinite checkpoint number"); return result;
    }
    private static boolean bool(Map<String, Object> value, String key) {
        Object entry = value.get(key); require(entry instanceof Boolean, "Invalid checkpoint boolean " + key); return (Boolean) entry;
    }
    private static List<Double> vector(Vec3 value) { return List.of(value.x, value.y, value.z); }
    private static Vec3 vector(Object value) {
        require(value instanceof List<?> && ((List<?>) value).size() == 3, "Invalid checkpoint position");
        var list = (List<?>) value; for (Object entry : list) require(entry instanceof Number, "Invalid position component");
        var result = new Vec3(((Number) list.get(0)).doubleValue(), ((Number) list.get(1)).doubleValue(), ((Number) list.get(2)).doubleValue());
        require(finite(result), "Nonfinite checkpoint position"); return result;
    }
    private static boolean finite(Vec3 value) { return Double.isFinite(value.x) && Double.isFinite(value.y) && Double.isFinite(value.z); }
    private static void require(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }
}
