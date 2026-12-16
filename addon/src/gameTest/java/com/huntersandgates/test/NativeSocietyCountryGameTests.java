package com.huntersandgates.test;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.society.NativeCountryOperationCarrier;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.society.raid.EmergencyResponderPolicy.Reservation;
import com.huntersandgates.society.raid.NativeEmergencyTactics;
import com.huntersandgates.transport.service.TransportState.Actor;
import com.huntersandgates.transport.service.TransportState.ActorKind;
import com.huntersandgates.transport.service.TransportState.Mode;
import com.huntersandgates.transport.service.TransportState.Purpose;
import com.huntersandgates.transport.service.TransportState.Route;
import com.huntersandgates.transport.service.TransportState.ServiceStatus;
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
import net.minecraft.core.HolderLookup;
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

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void activeEmergencyTripDefersStrongerGuildAndSettlesOneBackup(GameTestHelper helper) throws Exception {
        try (var f = new Fixture(helper)) {
            var carrier = (SocietyServicesCarrier)(Object)f.society;
            var prior = carrier.hg$getServices();
            var quarantine = carrier.hg$getQuarantinedServices();
            var services = new SocietyServicesState();
            carrier.hg$setQuarantinedServices(null);
            carrier.hg$setServices(services);
            try {
                f.configureAid(true);
                f.state.diplomacy(0, 1, CountryModel.Relation.COOPERATIVE);
                f.state.diplomacy(0, 2, CountryModel.Relation.COOPERATIVE);
                var incident = f.incident(f.weaker.guild.id);
                var actor = new Actor(ActorKind.HUNTER, f.strong.members.getFirst().hunterId);
                var ticket = UUID.randomUUID();
                var route = new Route("aid/local", "station/hall", "station/hospital", Mode.BUS, 0,
                        128, 0, 10, 1, ServiceStatus.READY, "verified", List.of());
                services.transport().register(route);
                services.transport().book(ticket, actor, Purpose.EMERGENCY, List.of(route), f.cycle, "");
                services.transport().advanceOffscreen(ticket, f.cycle + 4);
                var strongBefore = f.strong.members.stream().map(SocietyHunterProfile::save).toList();
                long received = f.state.aidReceived(0);
                helper.assertTrue(!services.autonomousTactics() && !services.transport().trip(ticket).terminal(),
                        "An earlier assignment stays exclusive with tactical preference disabled");
                EmergencyOperationsManager.resolveDailyEmergencies(f.server, f.cycle, false);
                var response = f.response(incident);
                helper.assertTrue(response.guildId.equals(f.weaker.guild.id) && "SUCCESS".equals(response.outcome)
                                && f.strong.profile.emergencyOperations == 0 && f.weaker.profile.emergencyOperations == 1
                                && f.state.aidReceived(0) == received + 1,
                        "The actual emergency resolver selected and credited only the available backup");

                var access = helper.getLevel().registryAccess();
                var loader = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
                loader.setAccessible(true);
                var saved = (HunterSocietySavedData)loader.invoke(null, f.society.save(new CompoundTag(), access), access);
                var restored = ((SocietyServicesCarrier)(Object)saved).hg$getServices();
                carrier.hg$setServices(restored);
                var record = GuildOperationRecord.load(response.save());
                String civicBefore = restored.civic().toJson();
                CivicService.operationRecorded(f.server, record);
                NativeSocietyCountryBridge.responseRecorded(f.server, record);
                EmergencyOperationsManager.resolveDailyEmergencies(f.server, f.cycle, false);
                helper.assertTrue(f.responses(incident).size() == 1 && f.state.aidReceived(0) == received + 1
                                && civicBefore.equals(restored.civic().toJson())
                                && restored.civic().news().stream().filter(n -> record.id.equals(n.id())
                                    && f.weaker.guild.id.equals(n.subject()) && n.topic() == CivicState.Topic.RESCUE).count() == 1
                                && f.weaker.profile.emergencyOperations == 1 && f.strong.profile.emergencyOperations == 0
                                && strongBefore.equals(f.strong.members.stream().map(SocietyHunterProfile::save).toList())
                                && !restored.transport().canBook(actor, List.of(route), f.cycle + 4),
                        "Replay preserves one recorded response and leaves the original crew and ticket untouched");
            } finally {
                carrier.hg$setServices(prior);
                carrier.hg$setQuarantinedServices(quarantine);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void rescueBooksOnlyFreeTeamInsideSameGuild(GameTestHelper helper) {
        resolveMixedRescue(helper, false);
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void rescueDoesNotBorrowAnyMemberWhenBothTeamsTravelling(GameTestHelper helper) {
        resolveMixedRescue(helper, true);
    }

    private static void resolveMixedRescue(GameTestHelper helper, boolean holdBoth) {
        String flag="huntersgates.alpha3.raidClearance";
        String old=System.getProperty(flag);
        try (var f=new Fixture(helper)) {
            var carrier=(SocietyServicesCarrier)(Object)f.society;
            var prior=carrier.hg$getServices();
            var quarantine=carrier.hg$getQuarantinedServices();
            var services=new SocietyServicesState();
            try {
                carrier.hg$setQuarantinedServices(null);
                carrier.hg$setServices(services);
                f.configureAid(true);
                f.state.diplomacy(0,1,CountryModel.Relation.COOPERATIVE);
                var guild=f.strong.guild;
                var backup=f.weaker.guild.teams.removeFirst();
                guild.teams.add(backup);
                guild.hunters.addAll(f.weaker.guild.hunters);
                f.weaker.guild.hunters.clear();
                for (var row:guild.hunters) {
                    var p=f.society.getHunterProfile(row.id);
                    p.slrGuildId=guild.id;
                    p.operationalState=HunterOperationalState.IDLE;
                    services.life().enroll(row.id,LifeState.Career.HUNTER,LifeState.Specialty.FRONTLINE,
                            "Serve",false,22,false,f.cycle,0,0);
                    services.civic().observe(row.id,false,p.name,1,p.rank,CivicState.LicenseStatus.ACTIVE,f.cycle);
                }
                var route=new Route("aid/local","station/hall","station/hospital",Mode.BUS,0,
                        128,0,10,1,ServiceStatus.READY,"verified",List.of());
                services.transport().register(route);
                var tickets=new ArrayList<UUID>();
                var held=new ArrayList<SocietyHunterProfile>(f.strong.members);
                if (holdBoth) held.addAll(f.weaker.members);
                for (var p:holdBoth ? List.of(f.strong.members.getFirst(),f.weaker.members.getFirst())
                                    : List.of(f.strong.members.getFirst())) {
                    var actor=new Actor(ActorKind.HUNTER,p.hunterId);
                    var ticket=UUID.randomUUID();
                    services.transport().book(ticket,actor,Purpose.EMERGENCY,List.of(route),f.cycle,"");
                    services.transport().advanceOffscreen(ticket,f.cycle+4);
                    helper.assertTrue(!services.transport().trip(ticket).terminal(),"Unfinished departure before rescue");
                    tickets.add(ticket);
                }
                var before=held.stream().map(SocietyHunterProfile::save).toList();
                var incident=f.incident(guild.id);
                long aid=f.state.aidReceived(0);
                System.setProperty(flag,"true");
                EmergencyOperationsManager.resolveDailyEmergencies(f.server,f.cycle,false);
                EmergencyOperationsManager.resolveDailyEmergencies(f.server,f.cycle,false);
                helper.assertTrue(before.equals(held.stream().map(SocietyHunterProfile::save).toList())
                        && tickets.stream().allMatch(t -> !services.transport().trip(t).terminal())
                        && f.weaker.profile.emergencyOperations==0 && guild.deployments.isEmpty(),
                        "Held squads, reservations and the former guild remained untouched");
                if (holdBoth) {
                    helper.assertTrue("EMERGENCY_UNANSWERED".equals(incident.note) && f.responses(incident).isEmpty()
                            && f.strong.profile.emergencyOperations==0 && f.state.aidReceived(0)==aid,
                            "No responder means no booking, result or reward on replay");
                } else {
                    var result=f.response(incident);
                    helper.assertTrue(guild.id.equals(result.guildId) && backup.id.equals(result.teamId)
                            && "SUCCESS".equals(result.outcome) && f.strong.profile.emergencyOperations==1
                            && f.state.aidReceived(0)==aid+1,
                            "A disjoint team in the same guild answered and was credited exactly once");
                    assertAttribution(helper,result,0,1);
                }
            } finally {
                if (old==null) System.clearProperty(flag); else System.setProperty(flag,old);
                carrier.hg$setServices(prior);
                carrier.hg$setQuarantinedServices(quarantine);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void exactEmergencyProposalRechecksTheSelectedSquadBeforeBooking(GameTestHelper helper) {
        try (var f = new Fixture(helper)) {
            var carrier = (SocietyServicesCarrier)(Object)f.society;
            var prior = carrier.hg$getServices();
            var quarantine = carrier.hg$getQuarantinedServices();
            var services = new SocietyServicesState();
            carrier.hg$setQuarantinedServices(null);
            carrier.hg$setServices(services);
            try {
                // Only the disposable fixture shares these six members under a single guild.
                var guild = f.strong.guild;
                var first = guild.teams.getFirst().memberIds;
                var secondTeam = f.weaker.guild.teams.removeFirst();
                guild.teams.add(secondTeam);
                guild.hunters.addAll(f.weaker.guild.hunters);
                f.weaker.guild.hunters.clear();
                var alternate = secondTeam.memberIds;
                var selected = List.copyOf(first);
                var backup = List.copyOf(alternate);
                var reservations = new LinkedHashMap<UUID, Reservation>();
                for (var row : guild.hunters) {
                    var p = f.society.getHunterProfile(row.id);
                    p.slrGuildId = guild.id;
                    p.operationalState = HunterOperationalState.IDLE;
                    services.life().enroll(row.id, LifeState.Career.HUNTER, LifeState.Specialty.FRONTLINE,
                            "Serve", false, 22, false, f.cycle, 0, 0);
                    services.civic().observe(row.id, false, p.name, 1, p.rank, CivicState.LicenseStatus.ACTIVE, f.cycle);
                    reservations.put(row.id, Reservation.FREE);
                }
                helper.assertTrue(NativeEmergencyTactics.currentSquad(f.society, guild, first, selected, reservations::get),
                        "The exact original proposal is initially available");
                var lost = f.society.getHunterProfile(selected.getLast());
                reservations.put(lost.hunterId, Reservation.HELD);
                helper.assertTrue(!NativeEmergencyTactics.currentSquad(f.society, guild, first, selected, reservations::get)
                                && NativeEmergencyTactics.currentSquad(f.society, guild, alternate, backup, reservations::get),
                        "A new assignment blocks only the proposed members at the final check");
                reservations.remove(lost.hunterId);
                helper.assertTrue(!NativeEmergencyTactics.currentSquad(f.society, guild, first, selected, reservations::get),
                        "Missing reservation evidence cannot release an assignment");
                reservations.put(lost.hunterId, Reservation.FREE);
                services.life().observe(lost.hunterId, f.cycle, 0, 0, false, true, 1, LifeState.Routine.DECEASED);
                helper.assertTrue(!NativeEmergencyTactics.currentSquad(f.society, guild, first, selected, reservations::get)
                                && NativeEmergencyTactics.currentSquad(f.society, guild, alternate, backup, reservations::get)
                                && !NativeEmergencyTactics.currentSquad(f.society, guild, alternate, selected, reservations::get)
                                && services.life().person(lost.hunterId).dead() && guild.deployments.isEmpty()
                                && services.civic().news().isEmpty() && f.strong.profile.emergencyOperations == 0,
                        "A saved death vetoes the old team without booking or awarding the alternate");
            } finally {
                carrier.hg$setServices(prior);
                carrier.hg$setQuarantinedServices(quarantine);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void recordedDeathAndInjuredBackupLeaveOneEmergencyUnanswered(GameTestHelper helper) {
        try (var f = new Fixture(helper)) {
            var carrier = (SocietyServicesCarrier)(Object)f.society;
            var prior = carrier.hg$getServices();
            var quarantine = carrier.hg$getQuarantinedServices();
            var services = new SocietyServicesState();
            carrier.hg$setQuarantinedServices(null);
            carrier.hg$setServices(services);
            try {
                f.configureAid(true);
                f.state.diplomacy(0, 1, CountryModel.Relation.COOPERATIVE);
                f.state.diplomacy(0, 2, CountryModel.Relation.COOPERATIVE);
                var incident = f.incident(f.strong.guild.id);
                var lost = f.strong.members.getFirst();
                // Simulate the saved death reaching the biography before the active roster projection.
                services.life().enroll(lost.hunterId, LifeState.Career.HUNTER, LifeState.Specialty.FRONTLINE,
                        "Serve", false, 22, false, f.cycle, 0, 0);
                helper.assertTrue(services.life().observe(lost.hunterId, f.cycle, 0, 0, false, true,
                                1, LifeState.Routine.DECEASED) && lost.status == HunterLifeStatus.ACTIVE,
                        "The saved death must override the stale active responder");
                f.weaker.members.getFirst().injuryDaysRemaining = 1;
                long received = f.state.aidReceived(0);
                EmergencyOperationsManager.resolveDailyEmergencies(f.server, f.cycle, false);
                EmergencyOperationsManager.resolveDailyEmergencies(f.server, f.cycle, false);
                helper.assertTrue("EMERGENCY_UNANSWERED".equals(incident.note) && f.responses(incident).isEmpty()
                                && f.state.aidReceived(0) == received && services.life().person(lost.hunterId).dead()
                                && f.strong.profile.emergencyOperations == 0 && f.weaker.profile.emergencyOperations == 0
                                && services.civic().news().stream().noneMatch(n -> n.topic() == CivicState.Topic.RESCUE),
                        "Neither guild can supply a complete squad or receive credit on replay");
            } finally {
                carrier.hg$setServices(prior);
                carrier.hg$setQuarantinedServices(quarantine);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void actualEmergencyPrefersRestedLawfulNativeSquad(GameTestHelper helper){
        try(var f=new Fixture(helper)){
            var owner=(com.huntersandgates.society.SocietyServicesCarrier)(Object)f.society;
            var prior=owner.hg$getServices();var quarantine=owner.hg$getQuarantinedServices();
            var services=new com.huntersandgates.society.SocietyServicesState();
            owner.hg$setQuarantinedServices(null);owner.hg$setServices(services);
            try{
                f.configureAid(true);
                f.state.diplomacy(0,1,CountryModel.Relation.COOPERATIVE);
                f.state.diplomacy(0,2,CountryModel.Relation.COOPERATIVE);
                services.autonomousTactics(true);
                // Record a real native failed raid on the strongest guild.
                // The disposable fixture then clears native injury/fatigue so
                // the additional tactical rest rule, not a native injury, is
                // what distinguishes these otherwise available responders.
                var ids=f.strong.members.stream().map(p->p.hunterId).toList();
                com.nexshey.huntersociety.hunter.HunterLifeSimulation.recordRaidProfiles(ids,f.society,5,false,new java.util.Random(0){
                    @Override public double nextDouble(){return 0;}
                    @Override public int nextInt(int bound){return 0;}
                },false);
                for(var hunter:f.strong.members){
                    hunter.clearInjury();hunter.status=HunterLifeStatus.ACTIVE;
                    hunter.releaseToIdleIfNotInjured();hunter.combatFatigue=0;
                    helper.assertTrue(hunter.isAvailable()
                                    &&com.huntersandgates.society.raid.NativeRaidDebriefs.resting(f.society,hunter),
                            "Strongest native squad is otherwise available but has an observed recovery preference");
                }
                helper.assertTrue(com.huntersandgates.society.raid.NativeTacticalReadiness.emergencyReadiness(f.strong.guild,f.society,5)
                                ==com.huntersandgates.society.raid.EmergencyResponderPolicy.Readiness.UNAVAILABLE
                                &&com.huntersandgates.society.raid.NativeTacticalReadiness.emergencyReadiness(f.weaker.guild,f.society,5)
                                ==com.huntersandgates.society.raid.EmergencyResponderPolicy.Readiness.READY,
                        "Real native squad snapshots identify the ready lawful alternative");
                var before=f.strong.members.stream().map(SocietyHunterProfile::save).toList();
                long received=f.state.aidReceived(0);
                var incident=f.incident(f.weaker.guild.id);
                EmergencyOperationsManager.resolveDailyEmergencies(f.server,f.cycle,false);
                var response=f.response(incident);
                helper.assertTrue(response.guildId.equals(f.weaker.guild.id)&&"SUCCESS".equals(response.outcome)
                                &&f.strong.profile.emergencyOperations==0&&f.weaker.profile.emergencyOperations==1
                                &&f.state.aidReceived(0)==received+1,
                        "The native emergency chooser dispatches and settles the rested lawful squad");
                helper.assertTrue(f.strong.members.stream().map(SocietyHunterProfile::save).toList().equals(before),
                        "A deferred responder receives no second raid outcome or resource charge");
                var checkpoints=f.weaker.members.stream().map(SocietyHunterProfile::save).toList();
                EmergencyOperationsManager.resolveDailyEmergencies(f.server,f.cycle,false);
                helper.assertTrue(f.responses(incident).size()==1&&f.state.aidReceived(0)==received+1
                                &&checkpoints.equals(f.weaker.members.stream().map(SocietyHunterProfile::save).toList()),
                        "Native operation and debrief observers retain exact-once rescue settlement");
            }finally{owner.hg$setServices(prior);owner.hg$setQuarantinedServices(quarantine);}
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
