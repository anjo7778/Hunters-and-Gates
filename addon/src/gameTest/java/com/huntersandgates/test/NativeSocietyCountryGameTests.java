package com.huntersandgates.test;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.society.NativeCountryOperationCarrier;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeSocietyCountryBridge;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.nexshey.huntersociety.data.GuildHeadquarters;
import com.nexshey.huntersociety.data.GuildOperationRecord;
import com.nexshey.huntersociety.data.GuildStrategy;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyGuildProfile;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.gate.EmergencyOperationsManager;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildHunter;
import net.solocraft.guild.GuildSavedData;

/** Executes the real native emergency chooser/result owner through the country mixin. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyCountryGameTests {
    private static final String BATCH = "huntersgates_native_countries";

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void nativeEmergencyChoosesLawfulAidAndRecordsEachOutcomeOnce(GameTestHelper helper) {
        try (var fixture = new Fixture(helper)) {
            fixture.configureAid(true);
            fixture.state.diplomacy(0, 1, CountryModel.Relation.CLOSED);
            fixture.state.diplomacy(0, 2, CountryModel.Relation.CLOSED);
            var blocked = fixture.incident(fixture.strong.guild.id);
            int historyBefore = fixture.society.operationHistory().size();
            EmergencyOperationsManager.resolveDailyEmergencies(fixture.server, fixture.cycle, false);
            helper.assertTrue(blocked.note.equals("EMERGENCY_UNANSWERED")
                            && fixture.society.operationHistory().size() == historyBefore
                            && fixture.strong.profile.emergencyOperations == 0
                            && fixture.weaker.profile.emergencyOperations == 0,
                    "The real native chooser cannot dispatch either foreign guild across an explicit closed relation");

            fixture.state.diplomacy(0, 2, CountryModel.Relation.COOPERATIVE);
            long weakSent = fixture.state.aidSent(2), received = fixture.state.aidReceived(0);
            var permitted = fixture.incident(fixture.weaker.guild.id);
            EmergencyOperationsManager.resolveDailyEmergencies(fixture.server, fixture.cycle, false);
            var weakResponse = fixture.response(permitted);
            helper.assertTrue(weakResponse.guildId.equals(fixture.weaker.guild.id)
                            && weakResponse.outcome.equals("SUCCESS")
                            && fixture.strong.profile.emergencyOperations == 0
                            && fixture.weaker.profile.emergencyOperations == 1
                            && fixture.origin.profile.assistedRaids == 1,
                    "Native numeric strength selection chooses the weaker lawful squad when the strongest foreign squad is closed");
            assertAttribution(helper, weakResponse, 0, 2);
            helper.assertTrue(fixture.state.aidSent(2) == weakSent + 1 && fixture.state.aidReceived(0) == received + 1,
                    "Country counters observe the actual native response exactly once");
            for (var hunter : fixture.weaker.members) helper.assertTrue(hunter.raids == 1 && hunter.wins == 1
                            && ((NativeGrowthCarrier) (Object) hunter).hg$getGrowth().sequence() == 1,
                    "Native emergency success remains the sole producer of mastery and observed Hunter growth");

            var nativeSnapshots = fixture.allHunters.stream().map(SocietyHunterProfile::save).toList();
            var loadedResponse = GuildOperationRecord.load(weakResponse.save());
            assertAttribution(helper, loadedResponse, 0, 2);
            NativeSocietyCountryBridge.responseRecorded(fixture.server, weakResponse);
            NativeSocietyCountryBridge.responseRecorded(fixture.server, loadedResponse);
            EmergencyOperationsManager.resolveDailyEmergencies(fixture.server, fixture.cycle, false);
            helper.assertTrue(fixture.state.aidSent(2) == weakSent + 1 && fixture.state.aidReceived(0) == received + 1
                            && fixture.allHunters.stream().map(SocietyHunterProfile::save).toList().equals(nativeSnapshots)
                            && fixture.responses(permitted).size() == 1,
                    "Native-history replay and a freshly decoded operation cannot replay aid counts, native XP or growth");
            var saved = CountryServer.data(fixture.server).save(new CompoundTag(), helper.getLevel().registryAccess());
            var restored = CountrySavedData.load(saved, helper.getLevel().registryAccess());
            helper.assertTrue(restored.healthy() && restored.state().aidSent(2) == weakSent + 1
                            && !restored.state().recordResponse(loadedResponse.id, 2, 0, loadedResponse.cycle, true)
                            && restored.state().aidSent(2) == weakSent + 1,
                    "The regional saved checkpoint retains the native operation UUID replay guard");

            fixture.state.diplomacy(0, 1, CountryModel.Relation.COOPERATIVE);
            long strongSent = fixture.state.aidSent(1);
            var strongestPermitted = fixture.incident(fixture.strong.guild.id);
            EmergencyOperationsManager.resolveDailyEmergencies(fixture.server, fixture.cycle, false);
            var strongResponse = fixture.response(strongestPermitted);
            helper.assertTrue(strongResponse.guildId.equals(fixture.strong.guild.id)
                            && strongResponse.outcome.equals("SUCCESS")
                            && fixture.state.aidSent(1) == strongSent + 1
                            && fixture.state.aidReceived(0) == received + 2,
                    "Once permission changes, the original native chooser again selects the strongest available numeric team");
            assertAttribution(helper, strongResponse, 0, 1);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void quarantinedCountriesPreserveAnOpenNativeEmergencyUntilRecovery(GameTestHelper helper) {
        try (var fixture = new Fixture(helper)) {
            fixture.configureAid(true);
            fixture.state.diplomacy(0, 1, CountryModel.Relation.COOPERATIVE);
            fixture.state.diplomacy(0, 2, CountryModel.Relation.CLOSED);
            var incident = fixture.incident(fixture.strong.guild.id);
            var nativeBefore = fixture.allHunters.stream().map(SocietyHunterProfile::save).toList();
            int historyBefore = fixture.society.operationHistory().size();
            try (var quarantine = new QuarantinedServerState(fixture.server, helper)) {
                EmergencyOperationsManager.resolveDailyEmergencies(fixture.server, fixture.cycle, false);
                helper.assertTrue(incident.note.equals("EMERGENCY_OPEN")
                                && fixture.society.operationHistory().size() == historyBefore
                                && fixture.strong.profile.emergencyOperations == 0
                                && fixture.origin.profile.assistedRaids == 0
                                && fixture.allHunters.stream().map(SocietyHunterProfile::save).toList().equals(nativeBefore),
                        "Untrusted country data pauses the actual native dispatch without spending resources or losing the open incident");
            }
            EmergencyOperationsManager.resolveDailyEmergencies(fixture.server, fixture.cycle, false);
            helper.assertTrue(fixture.response(incident).guildId.equals(fixture.strong.guild.id)
                            && !incident.note.equals("EMERGENCY_OPEN"),
                    "After the original healthy state is restored, the same native incident remains eligible and resolves once");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void nativeRegistrationKeepsNationalitySeparateFromGuildAndProgress(GameTestHelper helper) {
        NativeSocietyEncounterGameTests.prepareNativeBridge(helper);
        var server = helper.getLevel().getServer();
        var data = HunterSocietySavedData.get(server.overworld());
        var guilds = GuildSavedData.get(server.overworld());
        var state = new CountryState(741, new CountryConfig(3, 1024, 1));
        var capital = state.country(1).cities().getFirst();
        long cycle = data.getSimulationCycle();
        var guild = guilds.createGuild("HG regional HQ " + UUID.randomUUID(), UUID.randomUUID(), "HG fixture");
        data.putProfile(new SocietyGuildProfile(guild.id, "hg_regional_identity", GuildStrategy.BALANCED, 1000000, 50));
        // The production fallback uses an explicitly dimension-bound native HQ;
        // it does not pretend that a remote unloaded body is physically present.
        var headquarters = new GuildHeadquarters(guild.id, Level.OVERWORLD.location().toString(),
                new BlockPos(capital.x(), 96, capital.z()), 16, true, cycle, guild.ownerUUID);
        data.putHeadquarters(headquarters);
        var profile = new SocietyHunterProfile(UUID.randomUUID(), guild.id, "HG regional identity", "B", "Healer");
        profile.country = "Native country remains unchanged";
        profile.level = 50; profile.potential = 75; profile.awakeningPower = 1000; profile.powerCeiling = 2000;
        HunterProgressionRules.recalculatePower(profile);
        data.putHunterProfile(profile); NativeSocietyGrowthBridge.enroll(profile);
        guild.hunters.add(new GuildHunter(profile.hunterId, profile.name, profile.rank, profile.hunterClass));
        guild.teams.getFirst().memberIds.add(profile.hunterId);
        try {
            helper.assertTrue(data.getHeadquarters(guild.id) == headquarters && guilds.getGuild(guild.id) == guild,
                    "Country enrollment reads an actual registered native guild and Overworld headquarters");
            var nativeBefore = profile.save();
            NativeSocietyCountryBridge.reconcile(server, state, profile, cycle);
            var citizen = state.citizen(profile.hunterId);
            helper.assertTrue(citizen != null && citizen.nationality() == 1 && citizen.residence() == 1
                            && citizen.physicalCountry() == -1,
                    "Native HQ establishes country 1 citizenship without inventing a loaded physical location: " + citizen);
            helper.assertTrue(guild.id.equals(citizen.guild()) && citizen.origin().equals(profile.country),
                    "Country enrollment observes the actual native guild and preserves native origin");
            helper.assertTrue(profile.save().equals(nativeBefore),
                    "Initial country enrollment leaves the complete native country, rank, XP, guild and growth NBT unchanged");

            profile.slrGuildId = null;
            guild.hunters.removeIf(member -> member.id.equals(profile.hunterId));
            guild.teams.getFirst().memberIds.remove(profile.hunterId);
            NativeSocietyCountryBridge.reconcile(server, state, profile, cycle);
            helper.assertTrue(state.citizen(profile.hunterId).guild() == null
                            && state.citizen(profile.hunterId).nationality() == 1 && profile.rank.equals("B")
                            && profile.country.equals("Native country remains unchanged"),
                    "An independent Hunter retains nationality and native rank after leaving its native guild");
            profile.slrGuildId = guild.id;
            guild.hunters.add(new GuildHunter(profile.hunterId, profile.name, profile.rank, profile.hunterClass));
            guild.teams.getFirst().memberIds.add(profile.hunterId);
            NativeSocietyCountryBridge.reconcile(server, state, profile, cycle);
            helper.assertTrue(state.citizen(profile.hunterId).guild().equals(guild.id)
                            && state.citizen(profile.hunterId).nationality() == 1,
                    "Observing native guild membership again does not replace citizenship");
            profile.slrGuildId = null;
            guild.hunters.removeIf(member -> member.id.equals(profile.hunterId));
            guild.teams.getFirst().memberIds.remove(profile.hunterId);
            for (HunterLifeStatus inactive : new HunterLifeStatus[]{HunterLifeStatus.INJURED, HunterLifeStatus.RETIRED, HunterLifeStatus.DEAD}) {
                profile.status = inactive; profile.injuryDaysRemaining = 0;
                profile.operationalState = HunterOperationalState.IDLE;
                NativeSocietyCountryBridge.reconcile(server, state, profile, cycle);
                helper.assertTrue(!state.citizen(profile.hunterId).available(),
                        "Native status prevents offscreen migration even with a zero injury timer: " + inactive);
            }
            profile.status = HunterLifeStatus.ACTIVE; profile.retirementRequested = true;
            NativeSocietyCountryBridge.reconcile(server, state, profile, cycle);
            helper.assertTrue(!state.citizen(profile.hunterId).active() && !state.citizen(profile.hunterId).available(),
                    "A requested native retirement cannot start new regional activity");
            profile.retirementRequested = false; profile.operationalState = HunterOperationalState.RAIDING;
            NativeSocietyCountryBridge.reconcile(server, state, profile, cycle);
            helper.assertTrue(state.citizen(profile.hunterId).active() && !state.citizen(profile.hunterId).available(),
                    "A native active raid retains its character and prevents concurrent offscreen migration");
        } finally {
            data.allHunterProfiles().removeIf(candidate -> candidate.hunterId.equals(profile.hunterId));
            data.removeHeadquarters(guild.id); data.removeProfile(guild.id); data.removeGuildEconomyAccount(guild.id);
            guilds.deleteGuild(guild.id); data.setDirty(); guilds.markDirty();
        }
        helper.succeed();
    }

    private static void assertAttribution(GameTestHelper helper, GuildOperationRecord response, int origin, int responder) {
        var countries = (NativeCountryOperationCarrier) (Object) response;
        helper.assertTrue(countries.hg$originCountry() == origin && countries.hg$responderCountry() == responder,
                "The actual native operation carries its source and responding country through save/load");
    }

    private record Team(GuildData guild, SocietyGuildProfile profile, List<SocietyHunterProfile> members) {}
    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final MinecraftServer server;
        final HunterSocietySavedData society;
        final GuildSavedData guilds;
        final CountryState state;
        final long cycle;
        final List<Team> teams = new ArrayList<>();
        final List<SocietyHunterProfile> allHunters = new ArrayList<>();
        final Map<SocietyGuildProfile, Integer> pausedGuilds = new LinkedHashMap<>();
        final Map<GuildOperationRecord, String> pausedIncidents = new LinkedHashMap<>();
        final List<CountryModel.Policy> originalPolicies = new ArrayList<>();
        final CountryModel.Relation originalStrongRelation, originalWeakRelation;
        final Team origin, strong, weaker;
        Fixture(GameTestHelper helper) {
            this.helper = helper;
            NativeSocietyEncounterGameTests.prepareNativeBridge(helper);
            server = helper.getLevel().getServer(); society = HunterSocietySavedData.get(server.overworld());
            guilds = GuildSavedData.get(server.overworld()); state = CountryServer.data(server).state();
            helper.assertTrue(state.config().countryCount() >= 3, "The native fixture needs three generated countries");
            cycle = Math.max(0, society.getSimulationCycle());
            originalStrongRelation = state.relation(0, 1); originalWeakRelation = state.relation(0, 2);
            for (int id = 0; id < 3; id++) originalPolicies.add(state.country(id).policy());
            // Isolate one real emergency among the already bootstrapped native world.
            // Original unrelated readiness/incident states are restored synchronously.
            for (var profile : society.allProfiles()) {
                pausedGuilds.put(profile, profile.recoveryDaysRemaining); profile.recoveryDaysRemaining = 1;
            }
            for (var incident : society.operationHistory()) if ("EMERGENCY_OPEN".equals(incident.note)) {
                pausedIncidents.put(incident, incident.note); incident.note = "HG_FIXTURE_PAUSED";
            }
            origin = team(0, 3000); strong = team(1, 20000); weaker = team(2, 10000);
        }
        Team team(int country, long power) {
            var guild = guilds.createGuild("HG country " + UUID.randomUUID(), UUID.randomUUID(), "HG fixture");
            var profile = new SocietyGuildProfile(guild.id, "hg_regional_fixture", GuildStrategy.BALANCED, 1000000, 80);
            society.putProfile(profile); state.registerGuild(guild.id, country);
            var members = new ArrayList<SocietyHunterProfile>();
            for (String role : new String[]{"Tanker", "Healer", "Fighter"}) {
                var hunter = new SocietyHunterProfile(UUID.randomUUID(), guild.id, "HG responder", "S", role);
                hunter.level = 65; hunter.potential = 50; hunter.awakeningPower = power; hunter.powerCeiling = power * 2;
                HunterProgressionRules.recalculatePower(hunter); society.putHunterProfile(hunter);
                NativeSocietyGrowthBridge.enroll(hunter);
                members.add(hunter); allHunters.add(hunter);
                var row = new GuildHunter(hunter.hunterId, hunter.name, hunter.rank, hunter.hunterClass); row.status = "idle";
                guild.hunters.add(row); guild.teams.getFirst().memberIds.add(hunter.hunterId);
            }
            var team = new Team(guild, profile, members); teams.add(team); return team;
        }
        void configureAid(boolean allowed) {
            for (int id = 0; id < 3; id++) {
                var country = state.country(id);
                state.edit(id, country.name(), country.cities().getFirst().name(),
                        new CountryModel.Policy(CountryModel.BorderPolicy.OPEN, true, allowed));
            }
        }
        GuildOperationRecord incident(UUID intendedResponder) {
            var incident = new GuildOperationRecord();
            // Native Random(incident.most ^ responder.least ^ cycle) therefore
            // starts at seed 0, whose first roll is below the native success cap.
            // The chooser still has to select the expected eligible native guild.
            incident.id = new UUID(intendedResponder.getLeastSignificantBits() ^ cycle, UUID.randomUUID().getLeastSignificantBits());
            incident.guildId = origin.guild.id; incident.guildName = origin.guild.name;
            incident.gateId = UUID.randomUUID(); incident.gateName = "HG native A emergency";
            incident.type = "RAID"; incident.outcome = "FAILED"; incident.gateRank = 5;
            incident.cycle = cycle; incident.note = "EMERGENCY_OPEN";
            society.recordOperation(incident); return incident;
        }
        List<GuildOperationRecord> responses(GuildOperationRecord incident) {
            return society.operationHistory().stream().filter(row -> row.gateId != null
                    && row.gateId.equals(incident.gateId) && "EMERGENCY".equals(row.type)).toList();
        }
        GuildOperationRecord response(GuildOperationRecord incident) {
            var responses = responses(incident);
            helper.assertTrue(responses.size() == 1, "The actual native emergency creates one response record");
            return responses.getFirst();
        }
        @Override public void close() {
            for (var team : teams) {
                for (var hunter : team.members) society.allHunterProfiles().removeIf(p -> p.hunterId.equals(hunter.hunterId));
                society.removeProfile(team.guild.id); society.removeGuildEconomyAccount(team.guild.id);
                guilds.deleteGuild(team.guild.id);
            }
            pausedGuilds.forEach((profile, days) -> profile.recoveryDaysRemaining = days);
            pausedIncidents.forEach((incident, note) -> incident.note = note);
            for (int id = 0; id < originalPolicies.size(); id++) {
                var country = state.country(id);
                state.edit(id, country.name(), country.cities().getFirst().name(), originalPolicies.get(id));
            }
            state.diplomacy(0, 1, originalStrongRelation); state.diplomacy(0, 2, originalWeakRelation);
            CountryServer.data(server).setDirty(); society.setDirty(); guilds.markDirty();
        }
    }

    /** Fault injection is confined to the ephemeral server cache; no file or real saved record is replaced. */
    private static final class QuarantinedServerState implements AutoCloseable {
        final MinecraftServer server;
        final Map<MinecraftServer, CountrySavedData> cache;
        final CountrySavedData original;
        @SuppressWarnings("unchecked") QuarantinedServerState(MinecraftServer server, GameTestHelper helper) {
            this.server = server;
            try {
                Field field = CountryServer.class.getDeclaredField("ACTIVE"); field.setAccessible(true);
                cache = (Map<MinecraftServer, CountrySavedData>) field.get(null);
                original = cache.get(server);
                var quarantined = CountrySavedData.load(new CompoundTag(), helper.getLevel().registryAccess());
                helper.assertTrue(original != null && !quarantined.healthy(), "The fixture fault is an actual quarantined saved state");
                cache.put(server, quarantined);
            } catch (ReflectiveOperationException error) { throw new AssertionError("Pinned fixture cache seam changed", error); }
        }
        @Override public void close() { cache.put(server, original); }
    }
}
