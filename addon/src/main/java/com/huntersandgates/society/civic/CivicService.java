package com.huntersandgates.society.civic;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.society.NativeSocietyCountryBridge;
import com.huntersandgates.society.NativeSocietyPresentationBridge;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.civic.CivicState.*;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.society.commerce.GuildOrganizationService;
import com.nexshey.huntersociety.data.GuildOperationRecord;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.gate.GateRaidPartyManager;
import com.huntersandgates.currency.WorldCredits;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.solocraft.api.HunterProgress;
import net.solocraft.guild.GuildSavedData;

/** Native-facing Association service. Every mutation occurs on the owning Minecraft server thread. */
public final class CivicService {
    public record PublicNews(UUID id, Topic topic, UUID subject, int country, long cycle, String name,
                             String detail, boolean anonymous, boolean verified) {}
    public record PublicWarrant(UUID id, UUID subject, String name, int country, Offense offense, long until) {}
    public record DepartmentView(int country, Department department, List<String> staff, long completedCases) {}
    public record CouncilView(int country, List<String> members, long electedCycle) {}
    public record BrokerView(UUID id, String name, int country, long fee) {}
    public record IntelligenceResult(boolean ok, String message) {}
    public record DiscoveryDisclosureResult(boolean ok, String message) {}
    public record ContractResult(boolean ok, String message, UUID id) {}
    public record CaseView(UUID id,String subject,int country,Offense offense,CaseStatus status,boolean canFund,boolean canBribe) {}
    public record BountyView(UUID id,UUID caseId,long amount,String status,boolean canRefund,String recipient) {}
    public record OfficialView(UUID id,String name,long fee) {}
    public record CouncilDecisionView(int country,long cycle,int voters,String decision) {}
    public record GuildSanction(UUID guild,String name,int country,int cases,int members,String reason) {}
    public record LeaderboardEntry(String category,UUID id,String name,int country,long score,String title,String source) {}
    public record CompetitionView(UUID id,int country,String first,String second,String status,long endsCycle,long firstClears,long secondClears,String winner) {}
    public record Snapshot(long revision, int crimeIntensity, boolean canEdit, Registration ownLicense,
                           List<Law> laws, List<Recognition> recognition, List<PublicProfile> hunters,
                           List<PublicNews> news, List<PublicWarrant> warrants, List<DepartmentView> departments,
                           List<CouncilView> councils, List<Memorial> memorials, long completedCycle, int pending) {}
    private CivicService() {}

    public static int advance(MinecraftServer server, HunterSocietySavedData nativeData, CivicState state,
                              long cycle, int budget) {
        requireThread(server);
        if (nativeData == null || state == null || budget < 1 || cycle < 0) return 0;
        var countries = countries(server); if (countries == null) return 0;
        for (var country : countries.countries()) state.ensureCountry(country.id());
        if (state.workCycle() < 0) {
            if (cycle <= state.completedCycle()) return 0;
            var ids = new LinkedHashSet<UUID>();
            for (SocietyHunterProfile profile : nativeData.allHunterProfiles()) if (profile != null && profile.hunterId != null) ids.add(profile.hunterId);
            for (Registration person : state.registrations()) if (!person.player()) ids.add(person.id());
            state.beginCycle(cycle, List.copyOf(ids));
        }
        int processed = 0;
        long workCycle = state.workCycle();
        while (processed < Math.min(64, budget)) {
            UUID id = state.nextPending(); if (id == null) break;
            SocietyHunterProfile profile = nativeData.getHunterProfile(id);
            if (profile != null && id.equals(profile.hunterId)) {
                observeHunter(server, nativeData, state, countries, profile, workCycle);
                reconcileStaff(server, state, profile);
                reportNpcAuthorityDiscovery(server, nativeData, state, countries, profile, workCycle);
            } else {
                Registration removed = state.registration(id);
                if (removed != null) {
                    // Removal is not proof of death. Keep the identity, suspend its service access, remove staff slots.
                    state.observe(id, false, removed.name(), removed.country(), removed.rank(), LicenseStatus.SUSPENDED, workCycle);
                    state.removeStaff(id);
                }
            }
            state.consumed(); processed++;
        }
        if (state.nextPending() == null && state.workCycle() >= 0) {
            Set<UUID> workers = new LinkedHashSet<>();
            for (Office office : state.offices()) for (UUID id : office.staff()) {
                SocietyHunterProfile profile = nativeData.getHunterProfile(id);
                if (profile != null && profile.status == HunterLifeStatus.ACTIVE && profile.isOperationallyIdle()
                        && profile.injuryDaysRemaining <= 0 && !profile.retirementRequested) workers.add(id);
            }
            var services = SocietyServices.state(server);
            for (var country : countries.countries()) {
                var candidates = state.registrations().stream().filter(p -> p.country() == country.id()).map(Registration::id)
                        .filter(id -> { var profile = nativeData.getHunterProfile(id); return profile != null && profile.publicReputation >= 0 && profile.morality >= 50; })
                        .sorted(Comparator.<UUID>comparingInt(id -> nativeData.getHunterProfile(id).publicReputation).reversed().thenComparing(Comparator.naturalOrder())).toList();
                state.electCouncil(country.id(), candidates, workCycle);
                Set<UUID> present = new LinkedHashSet<>();
                for (UUID candidate : candidates) {
                    var person = nativeData.getHunterProfile(candidate);
                    if (person.status == HunterLifeStatus.ACTIVE && person.isOperationallyIdle() && person.injuryDaysRemaining <= 0) present.add(candidate);
                }
                state.deliberate(country.id(),present,workers,workCycle);
                if (services != null && services.civic() == state && workCycle >= NationalRecognitionRules.MIN_SERVICE_DAYS
                        && workCycle % NationalRecognitionRules.REVIEW_PERIOD == 0) {
                    Set<UUID> eligible = new LinkedHashSet<>();
                    for (UUID id : candidates) {
                        var person = nativeData.getHunterProfile(id);
                        if (person != null && person.status == HunterLifeStatus.ACTIVE && !person.canonical
                                && !person.nationalLevel && !person.retirementRequested && person.publicReputation >= 50)
                            eligible.add(id);
                    }
                    if (nativeData == SocietyServices.nativeData(server)) {
                        com.huntersandgates.history.WorldProgressionDirector.reviewCouncil(
                                com.huntersandgates.history.NativeChronicleRuntime.snapshot(server),
                                countries, state, country.id(), eligible, present, nativeData.getSimulationCycle());
                    }
                }
            }
            if (services != null && services.civic() == state && services.autonomousSummits()
                    && workCycle > 0 && workCycle % RecognitionSummitRules.PERIOD == 0
                    && services.policyRevision() < Long.MAX_VALUE - state.revision()) {
                Set<UUID> delegates = new LinkedHashSet<>();
                for (Council council : state.councils()) for (UUID id : council.members()) {
                    var person = nativeData.getHunterProfile(id);
                    if (person != null && person.status == HunterLifeStatus.ACTIVE && !person.retirementRequested
                            && person.isOperationallyIdle() && person.injuryDaysRemaining <= 0) delegates.add(id);
                }
                state.holdRecognitionSummit(countries, delegates, workCycle);
            }
            state.investigate(workCycle, workers, Math.min(32, budget));
            if (services != null) for (Investigation reviewed : state.investigations())
                if (reviewed.reviewedCycle() == workCycle && reviewed.investigator() != null)
                    services.life().recordProfessionalWork(reviewed.investigator(),workCycle);
            CivicContractsService.advance(server,nativeData,state,workCycle);
            CivicUndergroundService.advance(server,nativeData,state,countries,workCycle,Math.min(2,budget));
            CivicCompetitionService.advance(server,nativeData,state,workCycle);
            state.finishCycle();
        }
        return processed;
    }
    private static void observeHunter(MinecraftServer server, HunterSocietySavedData nativeData, CivicState state,
                                      CountryState countries, SocietyHunterProfile profile, long cycle) {
        if (countries.citizen(profile.hunterId) == null) {
            long before = countries.changes(); NativeSocietyCountryBridge.reconcile(server, countries, profile, cycle);
            if (countries.changes() != before) CountryServer.data(server).setDirty();
        }
        var citizen = countries.citizen(profile.hunterId); if (citizen == null) return;
        String rank;
        try {
            rank = canonicalRank(NativeSocietyPresentationBridge.publicStatus(server, profile.hunterId)
                    .map(value -> value.registeredRank().name()).orElse(profile.rank));
        } catch (IllegalArgumentException unassessed) { return; }
        if ("GOD".equals(rank)) return; // Extended GOD ranks belong only to players.
        LicenseStatus status = profile.status == HunterLifeStatus.DEAD ? LicenseStatus.DECEASED
                : profile.status == HunterLifeStatus.RETIRED || profile.retirementRequested ? LicenseStatus.RETIRED : LicenseStatus.ACTIVE;
        state.observe(profile.hunterId, false, safeName(profile.name), citizen.residence(), rank, status, cycle);
        if (status != LicenseStatus.ACTIVE) state.removeStaff(profile.hunterId);
    }
    private static void reconcileStaff(MinecraftServer server, CivicState state, SocietyHunterProfile profile) {
        var services = SocietyServices.state(server); if (services == null) return;
        var life = services.life().person(profile.hunterId); if (life == null) return;
        var person = state.registration(profile.hunterId); if (person == null) return;
        if (state.crimeIntensity() > 0 && state.wanted(profile.hunterId,person.country(),countries(server),Math.max(0,state.workCycle()))) {
            state.removeStaff(profile.hunterId); return;
        }
        Department target = switch (life.career()) {
            case ASSOCIATION -> switch (Math.floorMod(profile.hunterId.hashCode(), 5)) {
                case 0 -> Department.REGISTRATION; case 1 -> Department.EVALUATION;
                case 2 -> Department.GATES; case 3 -> Department.INVESTIGATIONS; default -> Department.EMERGENCY_RESPONSE;
            };
            case INSTRUCTOR -> Department.TRAINING;
            case RESEARCHER -> profile.discipline >= 70 ? Department.INTELLIGENCE : Department.RESEARCH;
            case ALCHEMIST -> life.specialty() == LifeState.Specialty.MEDIC ? Department.MEDICAL : null;
            default -> null;
        };
        for (Office office : state.offices()) if (office.staff().contains(profile.hunterId)
                && (target != office.department() || office.country() != person.country())) { state.removeStaff(profile.hunterId); break; }
        if (target != null && person.status() == LicenseStatus.ACTIVE) {
            if (state.assignStaff(person.country(), target, profile.hunterId))
                com.huntersandgates.history.NativeChronicleRuntime.observeInstitution(server, SocietyServices.nativeData(server),
                        person.country(), Math.max(0, state.workCycle()),
                        com.huntersandgates.history.WorldChronicle.Kind.ASSOCIATION_STAFFED_OBSERVED);
        }
    }
    public static String registerPlayer(ServerPlayer player) {
        MinecraftServer server = player.getServer(); requireThread(server);
        if (!player.isAlive() || player.isRemoved()) return "Return to active play before registering a Hunter license.";
        if (!NativeHunterAccess.isAwakened(player)) return "Only a natively awakened Hunter can register a Hunter license.";
        String rank;
        try { rank = canonicalRank(HunterProgress.rank(player)); }
        catch (IllegalArgumentException unassessed) { return unassessed.getMessage(); }
        var services = SocietyServices.state(server); var countries = countries(server);
        if (services == null || countries == null) return "Association records are unavailable; preserved save data has not been changed.";
        Registration current = services.civic().registration(player.getUUID());
        if (current != null && current.status() != LicenseStatus.UNREGISTERED && current.status() != LicenseStatus.ACTIVE)
            return "This Hunter's license requires authorized review; registration cannot clear its current status.";
        if (!services.civic().canObserve(player.getUUID())) return "The Association registry is full. Existing licenses and records are preserved.";
        var saved = CountryServer.data(server); long before = countries.changes();
        CountryState.Citizen citizen = countries.enroll(player.getUUID(), true, "", player.getX(), player.getZ(),
                player.level().dimension().equals(Level.OVERWORLD), null, SocietyServices.nativeData(server).getSimulationCycle());
        if (countries.changes() != before) saved.setDirty();
        long cycle = Math.max(0, SocietyServices.nativeData(server).getSimulationCycle());
        services.civic().observe(player.getUUID(), true, safeName(player.getGameProfile().getName()), citizen.residence(),
                rank, LicenseStatus.ACTIVE, cycle);
        SocietyServices.changed(server);
        com.huntersandgates.history.NativeChronicleRuntime.registeredAwakening(player, services.civic());
        return "Hunter license registered. Your native rank and independent career are preserved.";
    }
    public static Permit authorizePlayerGate(ServerPlayer player, Entity gate) {
        if (player == null || gate == null || player.getServer() == null) return Permit.allow();
        MinecraftServer server = player.getServer(); requireThread(server);
        // Never block a player leaving an instance or resuming an already committed raid.
        if (!gate.level().dimension().equals(Level.OVERWORLD) || !player.level().dimension().equals(Level.OVERWORLD)) return Permit.allow();
        var tag = player.getPersistentData();
        if (tag.hasUUID("hs_active_gate") && gate.getUUID().equals(tag.getUUID("hs_active_gate"))) return Permit.allow();
        var services = SocietyServices.state(server); var countries = countries(server);
        if (services == null || countries == null) return Permit.deny("Association records could not be read. New Gate authorization is paused.");
        int destination = countries.countryAt(gate.getX(), gate.getZ()); if (destination < 0) return Permit.allow();
        return services.civic().authorize(player.getUUID(), destination, countries, false,
                Math.max(0, SocietyServices.nativeData(server).getSimulationCycle()));
    }
    public static Permit authorizeParty(ServerPlayer leader, Entity gate) {
        Permit lead = authorizePlayerGate(leader, gate); if (!lead.allowed()) return lead;
        for (UUID id : GateRaidPartyManager.lobbyMemberIds(gate)) {
            ServerPlayer member = leader.getServer().getPlayerList().getPlayer(id); if (member == null) continue;
            Permit allowed = authorizePlayerGate(member, gate);
            if (!allowed.allowed()) return Permit.deny(safeName(member.getGameProfile().getName()) + ": " + allowed.reason());
        }
        return Permit.allow();
    }
    public static boolean authorizeHunter(MinecraftServer server,SocietyHunterProfile profile) {
        requireThread(server);
        if (profile == null || profile.hunterId == null || !profile.isOperationallyIdle()) return true;
        var services=SocietyServices.state(server);var countries=countries(server);
        if (services == null || countries == null || services.civic().crimeIntensity() == 0) return true;
        var citizen=countries.citizen(profile.hunterId);if(citizen==null)return true;
        long cycle=Math.max(0,SocietyServices.nativeData(server).getSimulationCycle());
        if(services.civic().law(citizen.residence()).enforceWarrants()
                && services.civic().wanted(profile.hunterId,citizen.residence(),countries,cycle))return false;
        return profile.slrGuildId==null || guildSanctions(server,services.civic()).stream().noneMatch(g -> g.guild().equals(profile.slrGuildId));
    }
    public static List<GuildSanction> guildSanctions(MinecraftServer server,CivicState state) {
        requireThread(server);var countries=countries(server);var data=SocietyServices.nativeData(server);
        if(state.crimeIntensity()==0 || countries==null || data==null)return List.of();
        long cycle=Math.max(0,data.getSimulationCycle());
        var grouped=new java.util.LinkedHashMap<UUID,List<Investigation>>();
        for(Investigation allegation:state.investigations()) {
            if (!allegation.activeWarrant(cycle)) continue;
            var profile = data.getHunterProfile(allegation.subject());
            if (profile == null || !allegation.subject().equals(profile.hunterId) || profile.slrGuildId == null) continue;
            var guild=GuildSavedData.get(server.overworld()).getGuild(profile.slrGuildId);
            if(guild==null || guild.hunters.stream().noneMatch(h -> h != null && profile.hunterId.equals(h.id)))continue;
            grouped.computeIfAbsent(profile.slrGuildId,ignored -> new ArrayList<>()).add(allegation);
        }
        var result=new ArrayList<GuildSanction>();
        for(var entry:grouped.entrySet()) {
            Integer country=countries.guildCountry(entry.getKey());if(country==null || !state.law(country).enforceWarrants())continue;
            UUID leader=GuildOrganizationService.leaderId(server,entry.getKey());
            var members=entry.getValue().stream().map(Investigation::subject).distinct().toList();
            if(entry.getValue().size()<3 || members.size()<2 || leader==null || !members.contains(leader))continue;
            var guild=GuildSavedData.get(server.overworld()).getGuild(entry.getKey());
            result.add(new GuildSanction(entry.getKey(),safeName(guild.name),country,entry.getValue().size(),members.size(),
                    "New Association contracts suspended after repeated supported crimes involving the native leader and members."));
        }
        return List.copyOf(result);
    }
    /** Only actual server-observed damage/property/cast events call this method. Never accept witness claims from an untrusted client. */
    public static boolean observedOffense(MinecraftServer server, UUID event, UUID subject, UUID witness,
                                          int country, Offense offense, Source source) {
        requireThread(server); var services = SocietyServices.state(server); var countries = countries(server);
        if (services == null || countries == null || country < 0 || country >= countries.config().countryCount()
                || services.civic().crimeIntensity() == 0) return false;
        HunterSocietySavedData nativeData = SocietyServices.nativeData(server);
        long cycle = Math.max(0, nativeData.getSimulationCycle());
        long before = services.civic().changes();
        if (!knownIdentity(server, nativeData, witness)) return false;
        ensureIdentity(server, nativeData, services.civic(), countries, subject, cycle);
        boolean changed = services.civic().report(event, subject, country, offense, witness, source, cycle);
        if (services.civic().changes() != before) SocietyServices.changed(server); return changed;
    }
    public static boolean observedPublicPower(MinecraftServer server, UUID event, UUID subject, UUID witness, int country, boolean emergency) {
        var services = SocietyServices.state(server);
        if (services == null || country < 0 || services.civic().publicUseAllowed(subject, country, emergency)) return false;
        return observedOffense(server, event, subject, witness, country, Offense.UNLICENSED_POWER, Source.WITNESS);
    }
    public static void operationRecorded(MinecraftServer server, GuildOperationRecord operation) {
        requireThread(server); var services = SocietyServices.state(server); var countries = countries(server);
        if (services == null || countries == null || operation == null || operation.id == null || operation.guildId == null || operation.cycle < 0) return;
        Integer country = countries.guildCountry(operation.guildId); if (country == null) return;
        // recordOperation calls this synchronously on return. Do not recreate older or uncommitted news.
        var data = SocietyServices.nativeData(server);
        var recent = data.recentOperations(operation.guildId, 20).stream()
                .filter(row -> operation.id.equals(row.id))
                .map(CivicService::publicOperation).toList();
        if (publicOperation(operation).publish(services.civic(), country, data.getSimulationCycle(), recent)) {
            SocietyServices.changed(server);
        }
    }
    private static GuildOperationReport publicOperation(GuildOperationRecord operation) {
        return new GuildOperationReport(operation.id, operation.guildId, operation.gateId, operation.gateRank,
                operation.cycle, operation.type, operation.outcome, safeName(operation.guildName));
    }
    public static boolean recordAchievement(MinecraftServer server, UUID event, UUID hunter, int country, Topic topic, boolean disclosed) {
        requireThread(server); var services = SocietyServices.state(server); var countries = countries(server);
        if (services == null || countries == null) return false;
        long cycle = Math.max(0, SocietyServices.nativeData(server).getSimulationCycle());
        long before = services.civic().changes();
        ensureIdentity(server, SocietyServices.nativeData(server), services.civic(), countries, hunter, cycle);
        boolean changed = services.civic().achievement(event, hunter, country, topic, cycle, disclosed);
        if (services.civic().changes() != before) SocietyServices.changed(server); return changed;
    }
    /** A bounded administrative choice during the existing native civic cursor, not a new job or raid. */
    private static void reportNpcAuthorityDiscovery(MinecraftServer server, HunterSocietySavedData data,
                                                     CivicState state, CountryState countries,
                                                     SocietyHunterProfile profile, long cycle) {
        if (cycle < 0 || cycle != data.getSimulationCycle()
                || profile.canonical || profile.status != HunterLifeStatus.ACTIVE || profile.retirementRequested
                || profile.injuryDaysRemaining > 0 || !profile.isOperationallyIdle()
                || profile.hasIndependentWorldActivity()
                || profile.hasActivePublicContractReservation(server.overworld().getGameTime())
                || profile.operatorAffiliationOverride || profile.careerAffiliationOverride
                || profile.publicReputation < 0 || profile.morality < 50 || profile.greed >= 50) return;
        var person = state.registration(profile.hunterId);
        var citizen = countries.citizen(profile.hunterId);
        if (person == null || person.player() || person.concealed() || person.status() != LicenseStatus.ACTIVE
                || citizen == null || !citizen.active() || citizen.residence() != person.country()
                || state.crimeIntensity() > 0 && state.wanted(profile.hunterId, person.country(), countries, cycle)
                || !PowerPolicyServer.authorityHealthy(server)) return;
        var holder = PowerHolder.nativeHunter(profile.hunterId);
        var known = PowerPolicyServer.authorityLedger(server).knownDiscoveries(holder);
        var next = known.stream().filter(discovery -> !state.authorityDisclosed(discovery.event()))
                .min(Comparator.comparingLong(com.huntersandgates.policy.AuthorityLedger.KnownDiscovery::discoveredAt)
                        .thenComparing(com.huntersandgates.policy.AuthorityLedger.KnownDiscovery::event)).orElse(null);
        if (next == null) return;
        var services = SocietyServices.state(server);
        if (services == null || services.civic() != state || SocietyServices.nativeData(server) != data
                || com.huntersandgates.society.commerce.CommerceService.securityReserved(profile.hunterId)) return;
        var journey = services.cityLife().hunterJourney(profile.hunterId);
        if (journey != null && !journey.terminal()) return;
        if (state.discloseAuthorityDiscovery(next.event(), holder, person.country(), cycle))
            SocietyServices.changed(server);
    }

    /** Opt-in report from the original finder, never the buyer, a private Monarch claim or a client-supplied proof. */
    public static DiscoveryDisclosureResult discloseAuthorityDiscovery(ServerPlayer player, UUID discovery) {
        MinecraftServer server = player.getServer(); requireThread(server);
        var holder = com.huntersandgates.monarch.AuthorityFragmentCustody.holder(player);
        if (holder == null || discovery == null || !com.huntersandgates.policy.PowerPolicyServer.authorityHealthy(server)
                || com.huntersandgates.policy.PowerPolicyServer.authorityLedger(server).knownDiscoveries(holder).stream()
                    .noneMatch(known -> known.event().equals(discovery)))
            return new DiscoveryDisclosureResult(false, "Only your own verified original discovery may be disclosed.");
        var services = SocietyServices.state(server); var countries = countries(server);
        if (services == null || countries == null)
            return new DiscoveryDisclosureResult(false, "Association records are unavailable.");
        var state = services.civic(); var person = state.registration(player.getUUID());
        var citizen = countries.citizen(player.getUUID());
        if (person == null || !person.player() || person.status() != LicenseStatus.ACTIVE || person.concealed()
                || citizen == null || !citizen.active() || citizen.residence() != person.country())
            return new DiscoveryDisclosureResult(false, "An active, publicly disclosed Association license in your registered country is required.");
        if (state.authorityDisclosed(discovery))
            return new DiscoveryDisclosureResult(false, "This original discovery was already disclosed.");
        var data = SocietyServices.nativeData(server); long cycle = data.getSimulationCycle();
        if (cycle < 0 || !state.discloseAuthorityDiscovery(discovery, holder, person.country(), cycle))
            return new DiscoveryDisclosureResult(false, "The civic report cannot be accepted at the current cycle or capacity.");
        SocietyServices.changed(server);
        return new DiscoveryDisclosureResult(true, "Your verified discovery was recorded in public Association news and research. Fragment type, current owner and private powers remain undisclosed.");
    }

    /** Available brokers offer organization of public knowledge. Paying never reveals concealed or System data. */
    public static List<BrokerView> brokers(MinecraftServer server, CivicState state) {
        requireThread(server); var services = SocietyServices.state(server); var data = SocietyServices.nativeData(server);
        if (services == null || data == null) return List.of();
        return state.registrations().stream().filter(p -> !p.player() && !p.concealed() && p.status() == LicenseStatus.ACTIVE)
                .filter(p -> {
                    var profile = data.getHunterProfile(p.id()); var life = services.life().person(p.id());
                    return profile != null && profile.status == HunterLifeStatus.ACTIVE && profile.isOperationallyIdle()
                            && profile.injuryDaysRemaining <= 0 && life != null && life.career() == LifeState.Career.RESEARCHER;
                }).limit(128).map(p -> new BrokerView(p.id(),p.name(),p.country(),25)).toList();
    }
    public static IntelligenceResult buyIntelligence(ServerPlayer player, UUID brokerId, UUID subjectId) {
        MinecraftServer server = player.getServer(); requireThread(server);
        var services = SocietyServices.state(server); var countries = countries(server);
        if (services == null || countries == null) return new IntelligenceResult(false,"Association records are unavailable.");
        var state = services.civic(); var subject = state.registration(subjectId);
        if (subject == null || subject.concealed() || subject.status() == LicenseStatus.UNREGISTERED)
            return new IntelligenceResult(false,"This person has not disclosed a public Hunter record.");
        BrokerView broker = brokers(server,state).stream().filter(p -> p.id().equals(brokerId)).findFirst().orElse(null);
        if (broker == null) return new IntelligenceResult(false,"That information broker is unavailable.");
        var customer = countries.citizen(player.getUUID());
        if (customer == null || customer.residence() != broker.country()) return new IntelligenceResult(false,"Choose an available broker in your registered country.");
        long cycle = Math.max(0,SocietyServices.nativeData(server).getSimulationCycle());
        UUID contractId = CivicState.derived(player.getUUID(),"dossier:" + brokerId + ":" + subjectId,cycle);
        var previous = state.underground().dossier(contractId);
        if (previous != null) return new IntelligenceResult(true,previous.text());
        String report = subject.name() + ": registered " + subject.rank() + "; " + subject.status().name().toLowerCase(Locale.ROOT)
                + "; " + subject.raids() + " verified raids, " + subject.rescues() + " rescues, " + subject.discoveries() + " disclosed discoveries.";
        if (report.length() > 160) report = report.substring(0,160);
        var dossier = new CivicCrimeState.Dossier(contractId,player.getUUID(),brokerId,subjectId,cycle,broker.fee(),report);
        var provider = SocietyServices.nativeData(server).getHunterProfile(brokerId);
        if (!state.underground().canDossier(contractId,cycle) || provider.marketGold < 0 || provider.marketGold > Long.MAX_VALUE - broker.fee())
            return new IntelligenceResult(false,"This broker cannot accept another information contract today.");
        if (!WorldCredits.spend(player,broker.fee())) return new IntelligenceResult(false,"This verified report costs " + broker.fee() + " Credits.");
        provider.marketGold += broker.fee(); state.underground().commissioned(dossier);
        services.life().recordProfessionalWork(brokerId,cycle); SocietyServices.changed(server);
        return new IntelligenceResult(true,report);
    }
    public static ContractResult fundInvestigation(ServerPlayer player,UUID caseId,long amount) { return CivicContractsService.fund(player,caseId,amount); }
    public static ContractResult refundInvestigation(ServerPlayer player,UUID bountyId) { return CivicContractsService.refund(player,bountyId); }
    public static ContractResult offerBribe(ServerPlayer player,UUID caseId,UUID officialId) { return CivicContractsService.bribe(player,caseId,officialId); }
    public static List<CaseView> reviewableCases(ServerPlayer viewer,CivicState state) { requireThread(viewer.getServer()); return CivicContractsService.cases(viewer,state); }
    public static List<BountyView> bounties(ServerPlayer viewer,CivicState state) { requireThread(viewer.getServer()); return CivicContractsService.bounties(viewer,state); }
    public static List<OfficialView> corruptOfficials(ServerPlayer player,UUID caseId) { requireThread(player.getServer()); return CivicContractsService.officials(player,caseId); }
    public static List<CouncilDecisionView> councilDecisions(CivicState state) {
        return state.directives().stream().map(d -> new CouncilDecisionView(d.country(),d.cycle(),d.voters().size(),
                "Allocated one existing investigation slot to serious reported harm; national laws and treasury unchanged.")).toList();
    }
    public static ContractResult startChallenge(ServerPlayer player,UUID first,UUID second){return CivicCompetitionService.request(player,first,second);}
    public static List<CompetitionView> competitions(CivicState state){return CivicCompetitionService.views(state);}
    /** National or international public standings from actual native counters, never hidden combat strength. */
    public static List<LeaderboardEntry> leaderboards(MinecraftServer server,CivicState state,int country,int limit) {
        requireThread(server);if(limit<1 || limit>128)throw new IllegalArgumentException("Choose 1–128 leaderboard entries.");
        var data=SocietyServices.nativeData(server);var regions=countries(server);if(data==null || regions==null)return List.of();
        var entries=new ArrayList<LeaderboardEntry>();
        for(Registration person:state.registrations()) {
            if(person.concealed() || person.status()==LicenseStatus.UNREGISTERED || person.country()>=regions.countries().size()
                    || country>=0 && person.country()!=country)continue;
            String title=state.title(person);
            if(person.player()) {
                var player=data.getPlayerProfile(person.id());if(player==null || !person.id().equals(player.playerId))continue;
                long raids=Math.max(0,player.soloGateClears)+Math.max(0,player.partyGateClears);
                if(raids>0)entries.add(new LeaderboardEntry("RAID_CLEARS",person.id(),person.name(),person.country(),raids,title,"Native recorded solo and party Gate clears"));
                if(player.soloGateClears>0)entries.add(new LeaderboardEntry("SOLO_CLEARS",person.id(),person.name(),person.country(),player.soloGateClears,title,"Native recorded solo Gate clears"));
                if(player.rankerEmergencyResponses>0)entries.add(new LeaderboardEntry("EMERGENCY_RESPONSES",person.id(),person.name(),person.country(),player.rankerEmergencyResponses,title,"Native completed Ranker emergency responses"));
            } else {
                var hunter=data.getHunterProfile(person.id());
                if(hunter==null || !person.id().equals(hunter.hunterId))continue;
                if(hunter.wins>0)
                    entries.add(new LeaderboardEntry("RAID_CLEARS",person.id(),person.name(),person.country(),hunter.wins,title,"Native recorded successful raids"));
            }
            if(person.rescues()>0)entries.add(new LeaderboardEntry("RESCUES",person.id(),person.name(),person.country(),person.rescues(),title,"Disclosed successful rescue reports"));
            if(person.discoveries()>0)entries.add(new LeaderboardEntry("DISCOVERIES",person.id(),person.name(),person.country(),person.discoveries(),title,"Disclosed verified discoveries"));
            if(state.competitions().wins(person.id())>0)entries.add(new LeaderboardEntry("COMPETITION_WINS",person.id(),person.name(),person.country(),
                    state.competitions().wins(person.id()),title,"Won a voluntary challenge through actual subsequent native raids"));
        }
        for(var guild:data.allProfiles()) {
            if(guild==null || guild.slrGuildId==null)continue;
            Integer home=regions.guildCountry(guild.slrGuildId);var actual=GuildSavedData.get(server.overworld()).getGuild(guild.slrGuildId);
            if(home==null || home<0 || home>=regions.countries().size() || actual==null
                    || !guild.slrGuildId.equals(actual.id) || country>=0 && home!=country)continue;
            long clears=Math.max(guild.successfulRaids,actual.totalClears);
            if(clears>0)entries.add(new LeaderboardEntry("GUILD_CLEARS",guild.slrGuildId,safeName(actual.name),home,clears,"Hunter Guild","Existing native guild successful raids/clears"));
            if(guild.emergencySuccesses>0)entries.add(new LeaderboardEntry("GUILD_RESCUES",guild.slrGuildId,safeName(actual.name),home,guild.emergencySuccesses,
                    "Emergency Response Guild","Native recorded successful emergency operations"));
        }
        return CivicStandings.select(state,entries,country,limit);
    }
    public static void nativeRaidRecorded(MinecraftServer server,HunterSocietySavedData data,java.util.Map<UUID,?> before,boolean success) {
        requireThread(server);if(data!=SocietyServices.nativeData(server))return;
        var regions=countries(server);if(regions==null)return;
        for(var entry:before.entrySet()) {
            // Older observers supplied only a raid count. It cannot prove the result or its date.
            if (!(entry.getValue() instanceof CivicRaidObservation observation)) continue;
            var profile=data.getHunterProfile(entry.getKey());var citizen=regions.citizen(entry.getKey());
            if (profile == null || citizen == null || !entry.getKey().equals(profile.hunterId)) continue;
            UUID event = observation.verifiedEvent(profile.hunterId, data.getSimulationCycle(),
                    profile.raids, profile.wins, profile.losses, success);
            if (event == null) continue;
            recordAchievement(server,event,profile.hunterId,citizen.residence(),
                    success?Topic.RAID_SUCCESS:Topic.RAID_FAILURE,true);
        }
    }
    public static void nativePlayerClearRecorded(ServerPlayer player,UUID gate,long before,long after) {
        if(after<=before)return;var server=player.getServer();requireThread(server);
        var services=SocietyServices.state(server);if(services==null)return;
        var registration=services.civic().registration(player.getUUID());
        if(registration==null || registration.status()==LicenseStatus.UNREGISTERED)return;
        UUID event=CivicState.derived(player.getUUID(),"native_player_clear:"+(gate==null?"counter":gate),gate==null?after:0);
        recordAchievement(server,event,player.getUUID(),registration.country(),Topic.RAID_SUCCESS,!registration.concealed());
    }
    public static Snapshot snapshot(ServerPlayer viewer, CivicState state) {
        requireThread(viewer.getServer());
        long cycle = Math.max(0, SocietyServices.nativeData(viewer.getServer()).getSimulationCycle());
        // Anonymous reports intentionally omit the subject UUID as well as their name.
        var news = state.news().stream().filter(n -> n.cycle() <= cycle)
                .map(n -> new PublicNews(n.id(), n.topic(), n.anonymous() ? null : n.subject(),
                n.country(), n.cycle(), n.name(), n.detail(), n.anonymous(), n.verified())).toList();
        boolean administrator = CountryServer.canEdit(viewer);
        var warrants = state.investigations().stream().filter(c -> c.activeWarrant(cycle))
                .filter(c -> state.identifiableInCase(c.subject(), viewer.getUUID(), administrator))
                .map(c -> new PublicWarrant(c.id(), c.subject(), safeName(state.registration(c.subject()).name()), c.country(), c.offense(), c.warrantUntil())).toList();
        var offices = state.offices().stream().map(o -> new DepartmentView(o.country(), o.department(), o.staff().stream()
                .map(state::registration).filter(Objects::nonNull).filter(p -> !p.concealed()).map(Registration::name).toList(), o.completedCases())).toList();
        var councils = state.councils().stream().map(c -> new CouncilView(c.country(), c.members().stream().map(state::registration)
                .filter(Objects::nonNull).filter(p -> !p.concealed()).map(Registration::name).toList(), c.electedCycle())).toList();
        return new Snapshot(state.revision(), state.crimeIntensity(), administrator, state.registration(viewer.getUUID()),
                state.laws(), state.recognitions(), state.publicProfiles(-1, 128), news, warrants, offices, councils,
                state.memorials().stream().filter(m -> {
                    Registration person=state.registration(m.subject());return person!=null&&!person.concealed();
                }).sorted(Comparator.comparingLong(Memorial::cycle).reversed()).limit(128).toList(), state.completedCycle(), state.pendingCount());
    }
    public static String action(ServerPlayer player, long expectedRevision, String action, String target, String value) {
        requireThread(player.getServer()); var services = SocietyServices.state(player.getServer());
        if (services == null) return "Society records are unavailable.";
        CivicState state = services.civic(); long before = state.changes();
        try {
            if ("register".equals(action)) return registerPlayer(player);
            if ("conceal".equals(action) || "reveal".equals(action)) {
                if (state.registration(player.getUUID()) == null) return "Register with the Association first.";
                state.conceal(player.getUUID(), "conceal".equals(action)); return "Public disclosure preference saved.";
            }
            if (!CountryServer.canEdit(player)) return "Only this world's owner may change national laws or review cases.";
            if (state.revision() != expectedRevision) return "Society policies changed. Refresh and retry.";
            long cycle = Math.max(0, SocietyServices.nativeData(player.getServer()).getSimulationCycle());
            if ("dismiss".equals(action) || "resolve".equals(action))
                return state.resolve(UUID.fromString(target), "dismiss".equals(action), cycle) ? "Association case reviewed." : "No open case matches that identity.";
            int country = Integer.parseInt(target);
            var countries = countries(player.getServer());
            if (countries == null || country < 0 || country >= countries.config().countryCount()) return "Unknown country.";
            Law previous = state.law(country);
            switch (action) {
                case "crime_intensity" -> state.configure(expectedRevision, Integer.parseInt(value), previous);
                case "license_required" -> state.configure(expectedRevision, state.crimeIntensity(), new Law(country, flag(value), previous.recognizeNeutral(), previous.publicUse(), previous.protectProperty(), previous.enforceWarrants()));
                case "public_power" -> state.configure(expectedRevision, state.crimeIntensity(), new Law(country, previous.requireLicense(), previous.recognizeNeutral(), PublicUse.valueOf(value), previous.protectProperty(), previous.enforceWarrants()));
                case "property_law" -> state.configure(expectedRevision, state.crimeIntensity(), new Law(country, previous.requireLicense(), previous.recognizeNeutral(), previous.publicUse(), flag(value), previous.enforceWarrants()));
                case "recognize_neutral" -> state.configure(expectedRevision, state.crimeIntensity(), new Law(country, previous.requireLicense(), flag(value), previous.publicUse(), previous.protectProperty(), previous.enforceWarrants()));
                case "warrants" -> state.configure(expectedRevision, state.crimeIntensity(), new Law(country, previous.requireLicense(), previous.recognizeNeutral(), previous.publicUse(), previous.protectProperty(), flag(value)));
                default -> { return "Unknown Association action."; }
            }
            return "Association policy saved.";
        } catch (IllegalArgumentException | IllegalStateException invalid) { return invalid.getMessage(); }
        finally { if (state.changes() != before) SocietyServices.changed(player.getServer()); }
    }
    private static boolean flag(String value) { if (!"true".equals(value) && !"false".equals(value)) throw new IllegalArgumentException("Choose true or false."); return Boolean.parseBoolean(value); }
    private static void ensureIdentity(MinecraftServer server, HunterSocietySavedData data, CivicState state, CountryState countries, UUID id, long cycle) {
        SocietyHunterProfile profile = data.getHunterProfile(id);
        if (profile != null) observeHunter(server, data, state, countries, profile, cycle);
        else {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null && state.registration(id) == null) {
                var citizen = countries.citizen(id);
                if (citizen == null) {
                    citizen = countries.enroll(id, true, "", player.getX(), player.getZ(), player.level().dimension().equals(Level.OVERWORLD), null, cycle);
                    CountryServer.data(server).setDirty();
                }
                // A witnessed incident needs an identity; it is not consent to registration, rank publication or a license.
                state.observe(id, true, safeName(player.getGameProfile().getName()), citizen.residence(),
                        incidentRank(HunterProgress.rank(player)), LicenseStatus.UNREGISTERED, cycle);
            }
        }
    }
    private static boolean knownIdentity(MinecraftServer server, HunterSocietySavedData data, UUID id) {
        return id != null && (data.getHunterProfile(id) != null || server.getPlayerList().getPlayer(id) != null);
    }
    private static CountryState countries(MinecraftServer server) { var saved = CountryServer.data(server); return saved.healthy() ? saved.state() : null; }
    /** Canonicalizes an assessed native label; it never invents a rank for an unassessed Hunter. */
    public static String canonicalRank(String rank) {
        String value = rank == null ? "" : rank.strip().toUpperCase(Locale.ROOT);
        if (value.endsWith("-RANK")) value = value.substring(0, value.length() - 5);
        else if (value.endsWith(" RANK")) value = value.substring(0, value.length() - 5);
        try { return CivicState.validRank(value); }
        catch (IllegalArgumentException unassessed) {
            throw new IllegalArgumentException("Complete a native rank assessment before registering a Hunter license or entering a tournament.");
        }
    }
    private static String incidentRank(String rank) {
        try { return canonicalRank(rank); }
        // The legacy private incident row requires a rank slot. Its placeholder
        // never grants a license, publishes an assessment or authorizes entry.
        catch (IllegalArgumentException unassessed) { return "E"; }
    }
    private static String safeName(String name) {
        if (name == null || name.isBlank()) return "Unknown Hunter";
        String plain = name.replaceAll("[\\p{Cntrl}§]", "").strip(); if (plain.isBlank()) return "Unknown Hunter";
        return plain.length() > 80 ? plain.substring(0, 80) : plain;
    }
    private static void requireThread(MinecraftServer server) { if (server == null || !server.isSameThread()) throw new IllegalStateException("Association operation requires the server thread"); }
}
