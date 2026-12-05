package com.huntersandgates.test.client;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.history.ChronicleCarrier;
import com.huntersandgates.history.ChronicleStorage;
import com.huntersandgates.history.WorldChronicle;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesStorage;
import com.huntersandgates.society.civic.EraInstitutionAvailability;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.society.generation.*;
import com.huntersandgates.story.NativeStoryBridge;
import com.huntersandgates.transport.RoadNetworkServer;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.huntersandgates.transport.service.RailInfrastructureServer;
import com.huntersandgates.worldgen.WorldCityServer;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.guild.NpcGuildRegistry;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.solocraft.guild.GuildSavedData;

/** Read-only observations of real creation, native bootstrap, disk save and ordinary reopen. */
final class EraNativeWorldProbe {
    static final int POPULATION = 1000;
    private final SocietyGenerationPlan.Era era;
    private final CountryConfig countries;
    volatile Throwable failure;
    volatile boolean reopening;
    volatile Map<String, Object> freshLoad = Map.of(), initial = Map.of(), ready = Map.of(),
            disk = Map.of(), reloaded = Map.of(), liveReload = Map.of(), institutions = Map.of();
    private volatile MinecraftServer current;
    private HunterSocietySavedData originalOwner;
    private Map<String, String> initialPlans = Map.of();
    private String initialIdentity;
    private String frozenSettings;

    EraNativeWorldProbe(SocietyGenerationPlan.Era era, CountryConfig countries) {
        this.era = era; this.countries = countries;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void loaded(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.dimension().equals(Level.OVERWORLD)) return;
        try {
            current = level.getServer();
            var data = HunterSocietySavedData.get(level);
            var saved = generation(data);
            check(saved.settings().plan().era() == era && saved.settings().eraPolicy().equals(EraFoundingPolicy.forEra(era)),
                    "Actual native level load did not retain the selected frozen era");
            var history = ((ChronicleCarrier) (Object) data).hg$getChronicleSnapshot();
            check(history.status() == ChronicleStorage.Status.CONFIGURED && !history.chronicle().migrated()
                    && history.chronicle().initialEra().name().equals(era.name()), "Fresh original chronology was not installed atomically");
            if (!reopening) {
                check(originalOwner == null && data.allHunterProfiles().isEmpty() && data.allProfiles().isEmpty(),
                        "Fresh world must receive metadata before native roster creation");
                originalOwner = data;
                frozenSettings = sha(saved.settings().encode());
                freshLoad = Map.of("metadata_before_population", true, "hunter_count", 0,
                        "settings_sha256", frozenSettings, "era", era.name(), "migrated_history", false);
            } else {
                check(data != originalOwner, "Reopen reused the earlier in-memory native owner");
                var actual = domains(data.save(new CompoundTag(), level.registryAccess()),
                        GuildSavedData.get(level).save(new CompoundTag(), level.registryAccess()));
                check(!disk.isEmpty() && actual.equals(disk.get("domains")),
                        "Actual pre-tick loaded native resources/history differ from the world saved on disk: " + actual + " / " + disk.get("domains"));
                reloaded = Map.of("new_native_owner", true, "before_server_ticks", true,
                        "domains", actual, "era", era.name(), "hunter_count", data.allHunterProfiles().size());
            }
        } catch (Throwable error) { failure = error; }
    }

    // Native bootstrap/age initialization runs at NORMAL. Observe before the
    // addon LOWEST service work can earn an actual paid lesson on this same tick.
    @SubscribeEvent(priority = EventPriority.LOW)
    public void afterNativeTick(ServerTickEvent.Post event) {
        if (reopening || !initial.isEmpty() || failure != null || event.getServer() != current) return;
        try {
            var server = event.getServer();
            var data = HunterSocietySavedData.get(server.overworld());
            if (!NpcGuildBootstrap.isComplete(server) || !data.isWorldAgeInitialized()) return;
            initial = initialSnapshot(server, data);
        } catch (Throwable error) { failure = error; }
    }

    private Map<String, Object> initialSnapshot(MinecraftServer server, HunterSocietySavedData data) {
        var saved = generation(data);
        check(saved.independents() != null && saved.independents().remaining() == 0 && saved.guildMembers() != null,
                "Native bootstrap finished before the reserved independent roster committed");
        var people = data.allHunterProfiles();
        check(people.size() == POPULATION && people.stream().allMatch(p -> NativeEraFoundingHistory.isFounder(data, p)),
                "Actual original roster differs from the complete reserved population");
        check(people.stream().noneMatch(p -> p.canonical), "Original roster contains a canonical person");
        var forbidden = new HashSet<String>();
        NativeCanonicalExclusions.read().people().forEach(name -> forbidden.add(name.toLowerCase(Locale.ROOT)));
        check(people.stream().noneMatch(p -> forbidden.contains(p.name.toLowerCase(Locale.ROOT))), "Canonical name leaked into original founding");
        long training = people.stream().mapToLong(p -> p.trainingSessions).sum();
        long raids = people.stream().mapToLong(p -> p.raids).sum();
        long wins = people.stream().mapToLong(p -> p.wins).sum();
        check(training == 0 && raids == 0 && wins == 0, "Fresh native founding minted played-out training or raid counters");
        var guilds = GuildSavedData.get(server.overworld()).allGuilds();
        check(guilds.size() == saved.guilds().names().size() && data.allProfiles().size() == guilds.size(),
                "Actual guild count differs from its saved active manifest");
        check(guilds.stream().allMatch(g -> saved.guilds().names().values().stream().anyMatch(n -> n.guild().equals(g.name))),
                "Native guild name is absent from its original manifest");
        check(guilds.stream().mapToLong(g -> g.totalClears).sum() == 0
                && data.allProfiles().stream().mapToLong(g -> g.successfulRaids).sum() == 0,
                "Original guild founding invented native clears");
        var definitions = NpcGuildRegistry.definitionsFor(server.overworld().getSeed()).stream()
                .collect(java.util.stream.Collectors.toMap(d -> d.id(), d -> d));
        for (var guild : guilds) {
            var profile = data.getProfile(guild.id);
            check(profile != null && definitions.containsKey(profile.definitionId), "Actual native guild lost its definition identity");
            var expected = NativeOriginalGuildDefinitions.projectSaved(data, definitions.get(profile.definitionId));
            check(guild.level == expected.initialLevel() && guild.xp == expected.initialXp()
                    && profile.treasury == expected.initialTreasury() && profile.reputation == expected.initialReputation(),
                    "Native startup replaced frozen era starting resources: " + profile.definitionId);
        }
        check(people.stream().allMatch(p -> p.level >= Math.max(1, HunterProgressionRules.naturalMinLevel(p.rank))),
                "Era starting mastery fell below intrinsic native rank competence");
        if (era == SocietyGenerationPlan.Era.FIRST_AWAKENING) {
            check(people.stream().allMatch(p -> p.xp == 0 && p.publicReputation == 0
                    && p.level == Math.max(1, HunterProgressionRules.naturalMinLevel(p.rank))),
                    "First Awakening starts with mastery or reputation beyond its actual innate rank");
        }
        if (era == SocietyGenerationPlan.Era.FIRST_AWAKENING) check(guilds.isEmpty(), "First Awakening unexpectedly starts with mature guilds");
        else check(!guilds.isEmpty(), "Later era has no actual generated guilds");
        initialIdentity = identity(data);
        Map<String, Object> facts = new LinkedHashMap<>();
        facts.put("era", era.name()); facts.put("population", people.size()); facts.put("all_saved_founders", true);
        facts.put("guilds", guilds.size()); facts.put("independents", saved.independents().cursor());
        facts.put("guild_members", saved.guildMembers().total()); facts.put("native_cycle", data.getSimulationCycle());
        facts.put("native_world_age_initialized", true); facts.put("native_bootstrap_complete", true);
        facts.put("frozen_policy", saved.settings().eraPolicy()); facts.put("native_guild_resources_match_policy", true);
        facts.put("native_innate_level_floors_preserved", true);
        var history = ((ChronicleCarrier) (Object) data).hg$getChronicleSnapshot().chronicle();
        var availability = new ArrayList<Map<String, Object>>();
        for (int country = 0; country < countries.countryCount(); country++)
            availability.add(Map.of("country", country, "availability", EraInstitutionAvailability.project(
                    saved.settings().eraPolicy(), history, country)));
        facts.put("initial_institution_availability", List.copyOf(availability));
        facts.put("training", training); facts.put("raids", raids); facts.put("wins", wins); facts.put("canonical_count", 0);
        facts.put("identity_sha256", initialIdentity); facts.put("settings_sha256", sha(saved.settings().encode()));
        facts.put("native_hunter_levels", people.stream().mapToInt(p -> p.level).summaryStatistics().toString());
        facts.put("native_hunter_xp", people.stream().mapToLong(p -> p.xp).sum());
        facts.put("native_hunter_reputation", people.stream().mapToLong(p -> p.publicReputation).sum());
        facts.put("native_guild_xp", guilds.stream().mapToLong(g -> g.xp).sum());
        facts.put("native_guild_levels", guilds.stream().mapToLong(g -> g.level).sum());
        facts.put("native_guild_treasury", data.allProfiles().stream().mapToLong(g -> g.treasury).sum());
        facts.put("native_guild_reputation", data.allProfiles().stream().mapToLong(g -> g.reputation).sum());
        return Map.copyOf(facts);
    }

    boolean ready(ServerPlayer player) {
        checkFailure();
        if (initial.isEmpty()) return false;
        var data = HunterSocietySavedData.get(player.serverLevel());
        var services = (SocietyServicesCarrier) (Object) data;
        check(services.hg$getQuarantinedServices() == null, "Fresh civic/Life records were quarantined");
        if (services.hg$getServices() == null) return false;
        var life = services.hg$getServices().life();
        var civic = services.hg$getServices().civic();
        var countriesSaved = CountryServer.data(player.server);
        check(countriesSaved.healthy() && countriesSaved.state().config().equals(countries), "Civilian geography differs from selected creation settings");
        if (data.allHunterProfiles().stream().anyMatch(p -> life.person(p.hunterId) == null
                || countriesSaved.state().citizen(p.hunterId) == null)) return false;
        if (life.nextWork() != null || civic.nextPending() != null || civic.completedCycle() < 0) return false;
        var policy = generation(data).settings().eraPolicy();
        int min = Integer.MAX_VALUE, max = 0;
        for (var person : data.allHunterProfiles()) {
            int age = life.ageYears(person.hunterId, 0);
            check(age == EraInstitutionAvailability.founderAge(policy, person.hunterId), "Actual persisted Life founder age differs from frozen cohort");
            min = Math.min(min, age); max = Math.max(max, age);
        }
        check(min >= policy.founderMinimumAge() && max <= policy.founderMaximumAge(), "Founder age escaped the frozen era range");
        var nativeStory = NativeStoryBridge.observe(player);
        check(nativeStory.eraId().orElseThrow().equals(era.name()) && !nativeStory.systemPlayer(), "Story adapter changed starting era or granted System status");
        var history = ((ChronicleCarrier) (Object) data).hg$getChronicleSnapshot().chronicle();
        long linked = history.snapshot().events().stream().filter(e -> e.origin() == WorldChronicle.Origin.BACKSTORY
                && WorldChronicle.generatedFoundingKind(e.kind())).count();
        if (era == SocietyGenerationPlan.Era.FIRST_AWAKENING) check(linked == 0, "First Awakening fabricated pre-world Hunter biographies");
        else if (linked == 0) return false;
        institutions = institutions(player.server, data, life, civic, policy, history);
        if (policy.academyAvailable() && ((Number) institutions.get("available_instructors")).intValue() == 0) return false;
        if (policy.licensingAvailable() && ((Number) institutions.get("qualified_association_staff")).intValue() == 0) return false;
        initialPlans = plans(player.serverLevel());
        ready = Map.of("life_people", life.people().size(), "age_min", min, "age_max", max,
                "age_policy_matches", true, "linked_backstory", linked, "modern_plans", initialPlans,
                "country_config", countries, "story_era", nativeStory.eraId().orElseThrow(), "system", false,
                "readiness_cycle", data.getSimulationCycle());
        return true;
    }

    /** Inspect committed owner rows only; never assign staff, create schools or advance services. */
    private Map<String, Object> institutions(MinecraftServer server, HunterSocietySavedData data, LifeState life,
            CivicState civic, EraFoundingPolicy policy, WorldChronicle history) {
        var result = new ArrayList<Map<String, Object>>();
        int totalTeachers = 0, totalQualified = 0;
        var geography = CountryServer.data(server).state();
        for (int country = 0; country < countries.countryCount(); country++) {
            int region = country;
            var availability = EraInstitutionAvailability.forCountry(server, country);
            check(availability.equals(EraInstitutionAvailability.project(policy, history, country)),
                    "Live regional service lookup differs from the actual history/policy owner");
            var offices = civic.offices().stream().filter(o -> o.country() == region).toList();
            var staff = new HashSet<UUID>();
            for (var office : offices) for (var id : office.staff()) {
                var nativeProfile = data.getHunterProfile(id); var biography = life.person(id);
                var license = civic.registration(id); var citizen = geography.citizen(id);
                check(nativeProfile != null && biography != null && license != null && citizen != null
                        && citizen.residence() == country && license.country() == country
                        && biography.active() && license.status() == CivicState.LicenseStatus.ACTIVE,
                        "Actual regional Association staff row points to a missing or stale native person");
                if (nativeProfile.status != HunterLifeStatus.ACTIVE || nativeProfile.retirementRequested
                        || nativeProfile.injuryDaysRemaining > 0) continue;
                boolean qualified = switch (biography.career()) {
                    case ASSOCIATION -> nativeProfile.morality >= 75 && nativeProfile.reliability >= 65;
                    case INSTRUCTOR -> nativeProfile.level >= 15 && nativeProfile.discipline >= 65 && nativeProfile.reliability >= 65;
                    case RESEARCHER -> nativeProfile.discipline >= 70 && nativeProfile.reliability >= 65;
                    case ALCHEMIST -> nativeProfile.level >= 15 && nativeProfile.reliability >= 65;
                    default -> false;
                };
                if (qualified) staff.add(id);
            }
            var academies = life.academies().stream().filter(a -> a.country() == region).toList();
            var teachers = new HashSet<UUID>(); var available = new HashSet<UUID>();
            for (var academy : academies) for (var id : academy.instructors()) {
                var nativeProfile = data.getHunterProfile(id); var biography = life.person(id);
                var license = civic.registration(id); var citizen = geography.citizen(id);
                check(nativeProfile != null && biography != null && citizen != null,
                        "Actual academy instructor row points to a missing native identity");
                teachers.add(id);
                if (availability.academy() && biography.active() && biography.country() == country
                        && biography.career() == LifeState.Career.INSTRUCTOR && citizen.residence() == country
                        && license != null && !license.concealed() && license.status() == CivicState.LicenseStatus.ACTIVE
                        && nativeProfile.status == HunterLifeStatus.ACTIVE && !nativeProfile.retirementRequested
                        && nativeProfile.injuryDaysRemaining <= 0 && nativeProfile.combatFatigue <= 85
                        && (nativeProfile.operationalState == null || nativeProfile.operationalState == HunterOperationalState.IDLE)
                        && !nativeProfile.hasIndependentWorldActivity()
                        && !nativeProfile.hasActivePublicContractReservation(server.overworld().getGameTime())) available.add(id);
            }
            check(availability.academy() || teachers.isEmpty(), "Closed regional academy acquired an unauthorised instructor roster");
            totalTeachers += available.size(); totalQualified += staff.size();
            result.add(Map.of("country", country, "availability", availability,
                    "office_records", offices.size(), "qualified_association_staff", staff.size(),
                    "association_staff_sha256", identities(staff), "academy_records", academies.size(),
                    "actual_instructors", teachers.size(), "available_instructors", available.size(),
                    "instructor_sha256", identities(teachers), "active_registrations", civic.registrations().stream()
                            .filter(p -> p.country() == region && p.status() == CivicState.LicenseStatus.ACTIVE).count()));
        }
        return Map.of("countries", List.copyOf(result), "qualified_association_staff", totalQualified,
                "available_instructors", totalTeachers, "civic_completed_cycle", civic.completedCycle(),
                "life_pass_complete", life.nextWork() == null, "civic_pass_complete", civic.nextPending() == null);
    }

    private static String identities(Collection<UUID> ids) {
        return sha(ids.stream().map(UUID::toString).sorted().collect(java.util.stream.Collectors.joining("\n"))
                .getBytes(StandardCharsets.UTF_8));
    }

    void readDisk(Path world) throws Exception {
        check(!ready.isEmpty(), "Cannot verify disk before actual founding/Life enrollment");
        Path society = world.resolve("data/hunter_society.dat"), guilds = world.resolve("data/solocraft_guilds.dat");
        check(Files.isRegularFile(society) && Files.size(society) > 0 && Files.size(society) < 64L * 1024 * 1024,
                "Actual native society save is missing or outside fixture bounds");
        var root = NbtIo.readCompressed(society, NbtAccounter.create(128L * 1024 * 1024)).getCompound("data");
        CompoundTag guildRoot;
        if (Files.isRegularFile(guilds)) guildRoot = NbtIo.readCompressed(guilds, NbtAccounter.create(64L * 1024 * 1024)).getCompound("data");
        else {
            check(era == SocietyGenerationPlan.Era.FIRST_AWAKENING, "Later-era guild save is absent");
            guildRoot = new CompoundTag(); guildRoot.put("guilds", new ListTag());
        }
        var saved = SocietyGenerationStorage.read(root);
        check(saved.status() == SocietyGenerationStorage.Status.CONFIGURED
                && sha(saved.settings().encode()).equals(frozenSettings), "Actual disk policy changed or is unreadable");
        var values = new LinkedHashMap<String, Object>();
        values.put("domains", domains(root, guildRoot)); values.put("society_file_bytes", Files.size(society));
        values.put("society_file_sha256", sha(Files.readAllBytes(society))); values.put("ordinary_shutdown", true);
        values.put("level_dat_present", Files.isRegularFile(world.resolve("level.dat"))); values.put("era", era.name());
        disk = Map.copyOf(values);
    }

    void verifyLiveReload(ServerPlayer player) {
        checkFailure();
        check(!reloaded.isEmpty(), "Native loaded-state receipt is missing");
        var data = HunterSocietySavedData.get(player.serverLevel());
        check(data != originalOwner && identity(data).equals(initialIdentity), "Founding identities changed across ordinary save/reopen");
        check(sha(generation(data).settings().encode()).equals(frozenSettings), "Loaded policy was recalculated from defaults");
        var actualPlans = plans(player.serverLevel());
        check(initialPlans.equals(actualPlans), "Civilian city/road/facility/transit plans changed on reopen");
        check(!NativeStoryBridge.observe(player).systemPlayer(), "Fresh-world acceptance awarded Player status");
        liveReload = Map.of("identity_sha256", identity(data), "settings_sha256", frozenSettings,
                "modern_plans", actualPlans, "population", data.allHunterProfiles().size(), "system", false,
                "ordinary_native_reopen", true);
        originalOwner = null;
    }

    private static Map<String, String> plans(ServerLevel level) {
        check(ModernWorldServer.enabled(level), "Era creation removed the ordinary modern civilian world");
        return Map.of("cities", WorldCityServer.planFor(level).orElseThrow().fingerprint(),
                "roads", RoadNetworkServer.planFor(level).orElseThrow().fingerprint(),
                "facilities", InfrastructureServer.planFor(level).orElseThrow().fingerprint(),
                "construction", RoadConstructionServer.planFor(level).orElseThrow().fingerprint(),
                "rail", RailInfrastructureServer.planFor(level).orElseThrow().fingerprint());
    }

    private static SocietyGenerationStorage.Snapshot generation(HunterSocietySavedData data) {
        var saved = ((SocietyGenerationCarrier) (Object) data).hg$getGenerationSnapshot();
        check(saved.status() == SocietyGenerationStorage.Status.CONFIGURED && saved.settings().eraPolicy() != null
                && saved.settings().plan().mode() == SocietyGenerationPlan.Mode.ORIGINAL
                && saved.settings().plan().population().target() == POPULATION, "Missing complete new original era policy");
        return saved;
    }

    private static String identity(HunterSocietySavedData data) {
        return sha(data.allHunterProfiles().stream().map(p -> p.hunterId + "|" + p.name + "|" + p.createdCycle)
                .sorted().collect(java.util.stream.Collectors.joining("\n")).getBytes(StandardCharsets.UTF_8));
    }

    private static Map<String, String> domains(CompoundTag society, CompoundTag guilds) {
        var values = new LinkedHashMap<String, String>();
        values.put("generation", tagHash(society.get(SocietyGenerationStorage.TAG_KEY)));
        values.put("history", tagHash(society.get(ChronicleStorage.TAG_KEY)));
        var services = society.getCompound(SocietyServicesStorage.TAG_KEY);
        values.put("life", tagHash(services.get("life"))); values.put("civic", tagHash(services.get("civic")));
        values.put("hunter_identity_and_resources", profileHash(society.getList("hunters", Tag.TAG_COMPOUND),
                List.of("hunterId", "name", "rank", "hunterClass", "level", "xp", "awakeningPower", "powerCeiling",
                        "potential", "marketGold", "trainingSessions", "raids", "wins", "createdCycle", "canonical", "publicReputation")));
        values.put("society_guild_resources", listHash(society.getList("guilds", Tag.TAG_COMPOUND)));
        values.put("native_guilds", listHash(guilds.getList("guilds", Tag.TAG_COMPOUND)));
        return Map.copyOf(values);
    }

    private static String profileHash(ListTag rows, List<String> fields) {
        var hashes = new ArrayList<String>();
        for (Tag tag : rows) {
            var profile = (CompoundTag) tag; var selected = new CompoundTag();
            for (String field : fields) { check(profile.contains(field), "Pinned native profile save field missing: " + field); selected.put(field, profile.get(field)); }
            hashes.add(tagHash(selected));
        }
        return sha(hashes.stream().sorted().collect(java.util.stream.Collectors.joining("\n")).getBytes(StandardCharsets.UTF_8));
    }

    private static String listHash(ListTag rows) {
        var hashes = new ArrayList<String>(); for (Tag tag : rows) hashes.add(tagHash(tag));
        return sha(hashes.stream().sorted().collect(java.util.stream.Collectors.joining("\n")).getBytes(StandardCharsets.UTF_8));
    }

    private static String tagHash(Tag tag) {
        check(tag != null, "Required persisted native domain is missing");
        try { var digest = MessageDigest.getInstance("SHA-256"); digestTag(digest, tag, 0); return HexFormat.of().formatHex(digest.digest()); }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }

    private static void digestTag(MessageDigest digest, Tag tag, int depth) {
        check(depth <= 32, "Native fixture NBT nesting exceeds bounded projection");
        digest.update(tag.getId());
        if (tag instanceof CompoundTag compound) {
            for (String key : new TreeSet<>(compound.getAllKeys())) {
                digest.update((key.length() + ":" + key).getBytes(StandardCharsets.UTF_8)); digestTag(digest, compound.get(key), depth + 1);
            }
        } else if (tag instanceof ListTag list) {
            digest.update(Integer.toString(list.size()).getBytes(StandardCharsets.UTF_8)); for (Tag item : list) digestTag(digest, item, depth + 1);
        } else digest.update(tag.toString().getBytes(StandardCharsets.UTF_8));
    }

    static String sha(byte[] data) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data)); }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }

    void checkFailure() { if (failure != null) throw new IllegalStateException("Actual native founding/reopen observation failed", failure); }
    private static void check(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }
}
