package com.huntersandgates.test;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicCrimeState;
import com.huntersandgates.society.civic.CivicCompetitionState;
import com.huntersandgates.society.civic.CivicRaidObservation;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.civic.CivicUndergroundService;
import com.huntersandgates.society.commerce.GuildOrganizationService;
import com.huntersandgates.society.life.LifeService;
import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.GuildStrategy;
import com.nexshey.huntersociety.data.SocietyGuildProfile;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.hunter.HunterLifeSimulation;
import com.nexshey.huntersociety.ranker.RankerCareerManager;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.nexshey.huntersociety.reputation.HunterReputationManager;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;
import net.solocraft.guild.GuildSavedData;
import net.solocraft.guild.GuildHunter;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual native entry, reports, identities, wallets and one atomic native save owner. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyCivicGameTests {
    private static final String BATCH = "huntersgates_society_civic";
    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void licenseBlocksRealNativeEntryBeforePaymentAndPreservesIndependentReturn(GameTestHelper helper) {
        try (Fixture f = new Fixture(helper); var visitor = TestHunters.awakened(helper)) {
            visitor.state().HunterRank = visitor.state().prevRank = visitor.state().rankingnum = 1;
            visitor.state().ranking = net.solocraft.util.HunterEvaluationRules.rankName(1);
            var gate = SololevelingModEntities.PORTAL.get().create(helper.getLevel());
            var capital = f.countries.country(0).cities().getFirst(); gate.setPos(capital.x(),80,capital.z());
            visitor.state().golds = 1000;
            f.state.configure(0,0,new CivicState.Law(0,true,true,CivicState.PublicUse.ALLOWED,true,true));
            helper.assertTrue(Boolean.TRUE.equals(GateEntryManager.beforeGateEntry(helper.getLevel(),gate,visitor.player)),
                    "The transformed native entry method handles an unlicensed new entry before its native permit path");
            helper.assertTrue(PlayerGuildFunds.balance(visitor.player)==1000 && !visitor.player.getPersistentData().hasUUID("hs_active_gate"),
                    "A denied legal permit cannot spend money or start a native raid");
            f.enrollPlayer(visitor);
            CivicService.registerPlayer(visitor.player);
            helper.assertTrue(CivicService.authorizePlayerGate(visitor.player,gate).allowed(),
                    "Explicit registered independent Hunters pass legal entry without joining any guild");
            f.state.observe(visitor.player.getUUID(),true,"HG_Test",0,"E",CivicState.LicenseStatus.SUSPENDED,f.cycle);
            CivicService.registerPlayer(visitor.player);
            helper.assertTrue(f.state.registration(visitor.player.getUUID()).status()==CivicState.LicenseStatus.SUSPENDED
                            &&!CivicService.authorizePlayerGate(visitor.player,gate).allowed(),
                    "Repeated registration cannot clear an existing suspension or reopen native gate authorization");
            visitor.player.getPersistentData().putUUID("hs_active_gate",gate.getUUID());
            helper.assertTrue(CivicService.authorizePlayerGate(visitor.player,gate).allowed(),
                    "A later suspension cannot strand a player who already committed to the actual gate");
            gate.discard();
        }
        helper.succeed();
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void wardrobeUsesActualPublicCareerWithoutChangingEquipment(GameTestHelper helper){
        try(Fixture f=new Fixture(helper)){
            var worker=f.hunter("Wardrobe worker",10,false);
            var body=f.body(worker,1,1);
            var none=com.huntersandgates.immersion.WardrobeLook.NONE;
            helper.assertTrue(com.huntersandgates.immersion.NativeWardrobeProjection.look(body).equals(none),
                    "An independent ordinary Hunter has no invented uniform");
            helper.assertTrue(LifeService.changeCareer(f.server,worker.hunterId,LifeState.Career.POLICE_OFFICER),
                    "Use the existing career owner");
            body.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,
                    new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_CHESTPLATE));
            var original=body.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).copy();
            var look=com.huntersandgates.immersion.NativeWardrobeProjection.look(body);
            helper.assertTrue(look.role()==com.huntersandgates.immersion.WardrobeLook.Role.POLICE,
                    "Recorded available officer projects a public wardrobe");
            helper.assertTrue(net.minecraft.world.item.ItemStack.matches(original,
                    body.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST)),
                    "Wardrobe projection does not modify actual owned armor");
            f.state.conceal(worker.hunterId,true);
            helper.assertTrue(com.huntersandgates.immersion.NativeWardrobeProjection.look(body).equals(none),
                    "Concealment removes role presentation");
            f.state.conceal(worker.hunterId,false);
            worker.operationalState=com.nexshey.huntersociety.data.HunterOperationalState.RAIDING;
            helper.assertTrue(com.huntersandgates.immersion.NativeWardrobeProjection.look(body).equals(none),
                    "Committed operations keep native combat appearance");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void resourceCareersProjectOnlyTheirActualService(GameTestHelper helper) {
        try (Fixture f = new Fixture(helper)) {
            var worker = f.hunter("Resource worker",10,false);
            var services = SocietyServices.state(f.server);
            var roles = List.of(LifeState.Career.GATE_MINER,LifeState.Career.MATERIAL_COLLECTOR,LifeState.Career.PORTER);
            var expected = List.of(com.huntersandgates.immersion.ProfessionDutyService.Duty.GATE_RESOURCES,
                    com.huntersandgates.immersion.ProfessionDutyService.Duty.GATE_RESOURCES,
                    com.huntersandgates.immersion.ProfessionDutyService.Duty.PORTER);
            for (int i=0;i<roles.size();i++) {
                helper.assertTrue(LifeService.changeCareer(f.server,worker.hunterId,roles.get(i)),"Current role updates on original identity");
                helper.assertTrue(com.huntersandgates.immersion.ProfessionDutyService.publicDuty(services,worker.hunterId)==expected.get(i),
                        "Only the recorded career determines its public service");
            }
            f.state.conceal(worker.hunterId,true);
            helper.assertTrue(com.huntersandgates.immersion.ProfessionDutyService.publicDuty(services,worker.hunterId)
                    ==com.huntersandgates.immersion.ProfessionDutyService.Duty.NONE,"Concealed work identity is not public");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void localPatrolEligibilityFollowsTheCurrentNativePublicCareer(GameTestHelper helper) {
        try(Fixture f=new Fixture(helper)){
            var officer=f.hunter("Patrol fixture",10,false);
            var services=SocietyServices.state(f.server);
            helper.assertTrue(!com.huntersandgates.immersion.NativeLocalPatrol.publicPatroller(services,officer.hunterId),
                    "An ordinary Hunter has no police duty");
            for(var career:List.of(LifeState.Career.POLICE_OFFICER,LifeState.Career.SOLDIER)){
                helper.assertTrue(LifeService.changeCareer(f.server,officer.hunterId,career),"Existing native identity changes career");
                helper.assertTrue(com.huntersandgates.immersion.NativeLocalPatrol.publicPatroller(services,officer.hunterId),
                        "Eligible professional role can request local walking");
            }
            helper.assertTrue(LifeService.changeCareer(f.server,officer.hunterId,LifeState.Career.ASSOCIATION),
                    "Association still needs a real duty assignment");
            helper.assertTrue(!com.huntersandgates.immersion.NativeLocalPatrol.publicPatroller(services,officer.hunterId),
                    "Unassigned Association member is not a responder");
            helper.assertTrue(f.state.assignStaff(0,CivicState.Department.EMERGENCY_RESPONSE,officer.hunterId),
                    "Existing civic office owns the real assignment");
            helper.assertTrue(com.huntersandgates.immersion.NativeLocalPatrol.publicPatroller(services,officer.hunterId),
                    "Assigned responder has local walking duty");
            f.state.conceal(officer.hunterId,true);
            helper.assertTrue(!com.huntersandgates.immersion.NativeLocalPatrol.publicPatroller(services,officer.hunterId),
                    "Concealed personnel do not acquire a public patrol");
            helper.assertTrue(services.life().person(officer.hunterId).workDays()==0,
                    "Eligibility and role changes do not fabricate completed work");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void securityAdvisoriesRequireTheExistingPublicProfession(GameTestHelper helper) {
        try (Fixture f = new Fixture(helper)) {
            var officer = f.hunter("Local security officer", 10, false);
            var services = SocietyServices.state(f.server);
            var no = com.huntersandgates.immersion.ProfessionDutyService.Duty.NONE;
            var yes = com.huntersandgates.immersion.ProfessionDutyService.Duty.SECURITY_ADVISORY;
            helper.assertTrue(com.huntersandgates.immersion.ProfessionDutyService.publicDuty(services,officer.hunterId)==no,
                    "An ordinary independent Hunter has no extra security authority");
            for (var career : List.of(LifeState.Career.POLICE_OFFICER,LifeState.Career.SOLDIER,LifeState.Career.ASSOCIATION)) {
                helper.assertTrue(LifeService.changeCareer(f.server,officer.hunterId,career),"Existing identity changes job");
                if (career==LifeState.Career.ASSOCIATION)
                    helper.assertTrue(f.state.assignStaff(0,CivicState.Department.EMERGENCY_RESPONSE,officer.hunterId),"Actual response office");
                helper.assertTrue(com.huntersandgates.immersion.ProfessionDutyService.publicDuty(services,officer.hunterId)==yes,
                        "Publicly recorded eligible role can provide safety information");
            }
            f.state.removeStaff(officer.hunterId);
            helper.assertTrue(com.huntersandgates.immersion.ProfessionDutyService.publicDuty(services,officer.hunterId)==no,
                    "Unassigned staff do not claim response authority");
            LifeService.changeCareer(f.server,officer.hunterId,LifeState.Career.POLICE_OFFICER);
            f.state.conceal(officer.hunterId,true);
            helper.assertTrue(com.huntersandgates.immersion.ProfessionDutyService.publicDuty(services,officer.hunterId)==no,
                    "Concealed identity is not exposed as a public security worker");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void professionNewsUsesOnlyVerifiedLocalRecordsAndCurrentPublicIdentity(GameTestHelper helper) {
        try (Fixture f = new Fixture(helper)) {
            var reporter = f.hunter("Local reporter", 10, false);
            var subject = f.hunter("Public subject", 20, false);
            var services = SocietyServices.state(f.server);
            helper.assertTrue(LifeService.changeCareer(f.server, reporter.hunterId, LifeState.Career.REPORTER),
                    "A real existing profile chooses reporting");
            helper.assertTrue(com.huntersandgates.immersion.ProfessionDutyService.publicDuty(services, reporter.hunterId)
                    == com.huntersandgates.immersion.ProfessionDutyService.Duty.PUBLIC_NEWS, "Public reporter is eligible");
            helper.assertTrue(com.huntersandgates.immersion.ProfessionDutyService.verifiedLocalHeadline(f.state,0,f.cycle)==null,
                    "Empty history is not a news event");
            f.state.publish(UUID.randomUUID(), CivicState.Topic.DISCOVERY, subject.hunterId, 0, f.cycle, "Unverified report", false);
            helper.assertTrue(com.huntersandgates.immersion.ProfessionDutyService.verifiedLocalHeadline(f.state,0,f.cycle)==null,
                    "Unverified news is not relayed as fact");
            f.state.publish(UUID.randomUUID(), CivicState.Topic.RESCUE, subject.hunterId, 0, f.cycle, "Public rescue", true);
            String report = com.huntersandgates.immersion.ProfessionDutyService.verifiedLocalHeadline(f.state,0,f.cycle);
            helper.assertTrue(report != null && report.contains("Public subject") && report.contains("rescue")
                    && !report.contains(subject.hunterId.toString()), "Verified report is limited to public display fields");
            f.state.conceal(subject.hunterId,true);
            report = com.huntersandgates.immersion.ProfessionDutyService.verifiedLocalHeadline(f.state,0,f.cycle);
            helper.assertTrue(report.contains("Anonymous Hunter") && !report.contains("Public subject"),
                    "Current concealment redacts the identity");
            f.state.conceal(reporter.hunterId,true);
            helper.assertTrue(com.huntersandgates.immersion.ProfessionDutyService.publicDuty(services,reporter.hunterId)
                    == com.huntersandgates.immersion.ProfessionDutyService.Duty.NONE,
                    "Concealed personnel do not expose an extra public service");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void physicalLicenseReadsCurrentRegistrationAndNeverGrantsRights(GameTestHelper helper) {
        try (Fixture f = new Fixture(helper); var actor = TestHunters.awakened(helper);
             var other = TestHunters.awakened(helper)) {
            var player = actor.player;
            helper.assertTrue(!com.huntersandgates.immersion.HunterLicenseService.issue(player).ok(),
                    "An awakened but unregistered character cannot collect a card");
            actor.state().ranking = net.solocraft.util.HunterEvaluationRules.rankName(1);
            f.enrollPlayer(actor);
            CivicService.registerPlayer(player);
            var id = player.getUUID();
            helper.assertTrue(com.huntersandgates.immersion.HunterLicenseService.issue(player).ok(), "Active license issues a physical item");
            var card = player.getInventory().items.stream()
                    .filter(stack -> id.equals(com.huntersandgates.immersion.HunterLicenseCard.holder(stack)))
                    .findFirst().orElseThrow();
            helper.assertTrue(!com.huntersandgates.immersion.HunterLicenseService.issue(player).ok(), "Duplicate carried card is refused");
            helper.assertTrue(com.huntersandgates.immersion.HunterLicenseService.inspect(player, card).contains("Registered E"), "Card reads the current registered rank");
            helper.assertTrue(com.huntersandgates.immersion.HunterLicenseService.inspect(other.player, card).equals("This card is not issued to you."), "Another holder cannot use the card to inspect the owner");
            f.state.observe(id,true,"HG_Test",0,"E",CivicState.LicenseStatus.SUSPENDED,f.cycle);
            helper.assertTrue(com.huntersandgates.immersion.HunterLicenseService.inspect(player, card).contains("SUSPENDED")
                            && !com.huntersandgates.immersion.HunterLicenseService.issue(player).ok(),
                    "A stored card neither overrides suspension nor grants a replacement");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void unawakenedRegistrationCannotCreateOrUpgradeANativeHunterLicense(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var actor=TestHunters.unawakened(helper)){
            CivicService.registerPlayer(actor.player);
            helper.assertTrue(f.state.registration(actor.player.getUUID())==null,"Native awakening is required before any license enrollment");
            f.enrollPlayer(actor);f.state.observe(actor.player.getUUID(),true,"Known incident subject",0,"E",CivicState.LicenseStatus.UNREGISTERED,f.cycle);
            CivicService.registerPlayer(actor.player);
            helper.assertTrue(f.state.registration(actor.player.getUUID()).status()==CivicState.LicenseStatus.UNREGISTERED
                            &&f.state.publicProfiles(-1,128).stream().noneMatch(p->p.id().equals(actor.player.getUUID())),
                    "A known unawakened incident identity cannot become an active public Hunter by repeating the request");
        }helper.succeed();
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void actualNativeReportedIncidentCreatesOneCaseWithoutASecondPenalty(GameTestHelper helper) {
        try (Fixture f = new Fixture(helper); var actor = TestHunters.unawakened(helper)) {
            var victim = f.hunter("Reported victim",100,false); f.enable(); f.enrollPlayer(actor);
            f.state.observe(actor.player.getUUID(),true,"HG_Test",0,"E",CivicState.LicenseStatus.UNREGISTERED,f.cycle);
            int penalty = HunterReputationManager.recordReportedIncident(actor.player.getUUID(),victim,3,0.75,false,f.data);
            var nativePlayer = f.data.getPlayerProfile(actor.player.getUUID());
            helper.assertTrue(penalty>0 && nativePlayer.hunterAssaults==1 && f.state.investigations().size()==1,
                    "The actual native reported-incident RETURN hook records one real reported assault, without incrementing its native count twice");
            var allegation = f.state.investigations().getFirst();
            helper.assertTrue(allegation.subject().equals(actor.player.getUUID()) && allegation.evidence().getFirst().source()==CivicState.Source.VERIFIED
                            && f.state.publicProfiles(-1,128).stream().noneMatch(p -> p.id().equals(actor.player.getUUID())),
                    "Authoritative incident evidence does not auto-publish or license an unregistered player's private profile");
        }
        helper.succeed();
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void actualTheftConservesNativeWalletsAndWitnessesAndSurvivesSave(GameTestHelper helper) throws Exception {
        try (Fixture f = new Fixture(helper)) {
            var thief=f.hunter("Actual thief",10,false); var partner=f.hunter("Existing partner",10,false);
            var victim=f.hunter("Actual victim",500,false); var witness=f.hunter("Encounter witness",100,false); f.enable();
            UUID cell=UUID.randomUUID(); f.state.underground().form(cell,0,0,CivicCrimeState.Purpose.ROGUE,List.of(thief.hunterId,partner.hunterId),f.cycle);
            f.state.underground().attempt(cell,f.cycle);
            helper.assertTrue(CivicUndergroundService.steal(f.server,f.data,f.state,f.countries,cell,thief.hunterId,victim.hunterId,witness.hunterId,25,f.cycle,true),
                    "A configured actual native encounter transfers existing funds");
            helper.assertTrue(thief.marketGold==35 && victim.marketGold==475 && thief.marketGold+victim.marketGold==510
                            && f.state.investigations().getFirst().evidence().size()==2,
                    "Only the actual theft creates distinct victim and encounter-witness evidence; gold is conserved exactly");
            helper.assertTrue(SocietyServices.state(f.server).life().relationship(thief.hunterId,victim.hunterId)!=null,
                    "The actually noticed betrayal changes the victim's relationship memory");
            var restored=load(f.data.save(new CompoundTag(),helper.getLevel().registryAccess()),helper.getLevel().registryAccess());
            var saved=((SocietyServicesCarrier)(Object)restored).hg$getServices().civic();
            helper.assertTrue(restored.getHunterProfile(thief.hunterId).marketGold==35 && restored.getHunterProfile(victim.hunterId).marketGold==475
                            && saved.underground().transfers().size()==1 && !saved.underground().attempt(cell,f.cycle),
                    "Both native wallets and the exact encounter receipt persist atomically, preventing replay after native reload");
            helper.assertTrue(!CivicUndergroundService.steal(f.server,f.data,f.state,f.countries,cell,thief.hunterId,victim.hunterId,witness.hunterId,25,f.cycle,true),
                    "A repeated encounter cannot take the victim's money twice");
            f.state.configure(f.state.revision(),0,f.state.law(0)); f.state.underground().attempt(cell,f.cycle+1);
            helper.assertTrue(!CivicUndergroundService.steal(f.server,f.data,f.state,f.countries,cell,thief.hunterId,victim.hunterId,null,25,f.cycle+1,false)
                            && victim.marketGold==475,"Disabling optional crime stops actual wallet changes while retaining evidence");
        }
        helper.succeed();
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void paidIntelligenceUsesNativeMoneyAndNeverDisclosesHiddenRecords(GameTestHelper helper) {
        try (Fixture f=new Fixture(helper);var customer=TestHunters.unawakened(helper)) {
            var broker=f.hunter("Actual researcher",10,false); var subject=f.hunter("Disclosed subject",100,false);
            LifeService.changeCareer(f.server,broker.hunterId,LifeState.Career.RESEARCHER); f.enrollPlayer(customer); customer.state().golds=100;
            var result=CivicService.buyIntelligence(customer.player,broker.hunterId,subject.hunterId);
            helper.assertTrue(result.ok() && broker.marketGold==35 && PlayerGuildFunds.balance(customer.player)==75
                            && result.message().contains("registered E") && !result.message().contains("potential"),
                    "A real researcher earns exactly the player's 25 gold for a bounded report of disclosed native rank");
            helper.assertTrue(CivicService.buyIntelligence(customer.player,broker.hunterId,subject.hunterId).ok()
                            && broker.marketGold==35 && PlayerGuildFunds.balance(customer.player)==75,
                    "Repeated delivery of today's purchased report never charges twice");
            f.state.conceal(subject.hunterId,true);
            helper.assertTrue(!CivicService.buyIntelligence(customer.player,broker.hunterId,subject.hunterId).ok()
                            && broker.marketGold==35,"Payment cannot override concealment or grant private System knowledge");
            f.state.observe(subject.hunterId,false,subject.name,0,"E",CivicState.LicenseStatus.DECEASED,f.cycle+1);
            helper.assertTrue(f.state.memorials().stream().anyMatch(m->m.subject().equals(subject.hunterId))
                            &&CivicService.snapshot(customer.player,f.state).memorials().stream().noneMatch(m->m.subject().equals(subject.hunterId)),
                    "Internal memorials retain canonical identity while every public projection omits concealed memorial UUIDs");
        }
        helper.succeed();
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void investigationBountyPaysActualOfficerWorkAndUnusedEscrowRefundsOnce(GameTestHelper helper) {
        try (Fixture f=new Fixture(helper);var sponsor=TestHunters.unawakened(helper)) {
            f.enable(); var accused=f.hunter("Accused Hunter",100,false); var officer=f.hunter("Actual investigator",10,true);
            LifeService.changeCareer(f.server,officer.hunterId,LifeState.Career.ASSOCIATION); f.enrollPlayer(sponsor); sponsor.state().golds=1000;
            UUID allegation=UUID.randomUUID();f.state.report(allegation,accused.hunterId,0,CivicState.Offense.ASSAULT,sponsor.player.getUUID(),CivicState.Source.REPORT,f.cycle);
            var funded=CivicService.fundInvestigation(sponsor.player,allegation,75);
            helper.assertTrue(funded.ok() && PlayerGuildFunds.balance(sponsor.player)==925 && officer.marketGold==10,
                    "The player's funded bounty enters escrow before any investigation payment");
            f.advance(f.cycle+1);
            helper.assertTrue(officer.marketGold==85 && f.state.contracts().bounty(funded.id()).status().name().equals("PAID")
                            && f.state.investigation(allegation).status()==CivicState.CaseStatus.INVESTIGATING,
                    "One real available officer earns the exact escrow for work, while one unsupported report does not become a warrant");
            helper.assertTrue(!CivicService.refundInvestigation(sponsor.player,funded.id()).ok(),"A paid bounty cannot also be refunded");
            UUID second=UUID.randomUUID(); f.state.report(second,accused.hunterId,0,CivicState.Offense.THEFT,sponsor.player.getUUID(),CivicState.Source.REPORT,f.cycle);
            var unused=CivicService.fundInvestigation(sponsor.player,second,25);
            helper.assertTrue(unused.ok() && CivicService.refundInvestigation(sponsor.player,unused.id()).ok()
                            && !CivicService.refundInvestigation(sponsor.player,unused.id()).ok()
                            && PlayerGuildFunds.balance(sponsor.player)+officer.marketGold==1010,
                    "Cancellation returns only unused escrow exactly once; all actual native gold is conserved");
        }
        helper.succeed();
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void sameCycleFundedWorkCannotBeRefundedAndPaysTheActualInvestigator(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var sponsor=TestHunters.unawakened(helper)){
            f.enable();var accused=f.hunter("Older reported case",100,false);var officer=f.hunter("Same-cycle investigator",10,true);
            LifeService.changeCareer(f.server,officer.hunterId,LifeState.Career.ASSOCIATION);f.enrollPlayer(sponsor);sponsor.state().golds=1000;
            UUID allegation=UUID.randomUUID();f.state.report(allegation,accused.hunterId,0,CivicState.Offense.ASSAULT,sponsor.player.getUUID(),CivicState.Source.REPORT,f.cycle);
            long current=f.data.nextSimulationCycle();
            var funded=CivicService.fundInvestigation(sponsor.player,allegation,75);
            helper.assertTrue(funded.ok()&&f.state.contracts().bounty(funded.id()).createdCycle()==current,"The real current day funds an older unreviewed report");
            f.state.assignStaff(0,CivicState.Department.INVESTIGATIONS,officer.hunterId);
            f.state.investigate(current,java.util.Set.of(officer.hunterId),1);
            helper.assertTrue(f.state.investigation(allegation).reviewedCycle()==current
                            &&!CivicService.refundInvestigation(sponsor.player,funded.id()).ok(),
                    "Actual same-day case work makes its funded escrow nonrefundable before settlement");
            f.advance(current);
            helper.assertTrue(officer.marketGold==85&&PlayerGuildFunds.balance(sponsor.player)==925
                            &&f.state.contracts().bounty(funded.id()).status().name().equals("PAID")
                            &&!CivicService.refundInvestigation(sponsor.player,funded.id()).ok(),
                    "The same committed day pays actual completed investigator work once and cannot refund the earned payment");
        }helper.succeed();
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void realNearbyOfficialCanAcceptBribeAndActualWitnessesExposeIt(GameTestHelper helper) {
        try(Fixture f=new Fixture(helper);var accused=TestHunters.unawakened(helper)) {
            f.enable();f.enrollPlayer(accused);
            f.state.observe(accused.player.getUUID(),true,"Known accused",0,"E",CivicState.LicenseStatus.UNREGISTERED,f.cycle);accused.state().golds=500;
            var official=f.hunter("Corrupt investigator",10,true);official.morality=10;official.greed=90;
            var witness=f.hunter("First real witness",100,false);var second=f.hunter("Second real witness",100,false);
            LifeService.changeCareer(f.server,official.hunterId,LifeState.Career.ASSOCIATION);
            f.state.assignStaff(0,CivicState.Department.INVESTIGATIONS,official.hunterId);
            f.body(official,2,1);f.body(witness,1,2);f.body(second,2,2);
            UUID original=UUID.randomUUID();f.state.report(original,accused.player.getUUID(),0,CivicState.Offense.ASSAULT,witness.hunterId,CivicState.Source.VERIFIED,f.cycle);
            var result=CivicService.offerBribe(accused.player,original,official.hunterId);
            helper.assertTrue(result.ok() && PlayerGuildFunds.balance(accused.player)==300 && official.marketGold==210
                            && f.state.investigation(original).status()==CivicState.CaseStatus.DISMISSED,
                    "An actual close-range corrupt payment moves 200 native gold and changes the actual case");
            helper.assertTrue(f.state.contracts().bribes().getFirst().witnesses().size()>=2
                            && f.state.investigations().stream().filter(c -> c.offense()==CivicState.Offense.BRIBERY).count()==2,
                    "Only the actual line-of-sight encounter witnesses report the paid official and payer");
            var honest=f.hunter("Independent investigator",10,true);LifeService.changeCareer(f.server,honest.hunterId,LifeState.Career.ASSOCIATION);
            f.advance(f.cycle+1);
            helper.assertTrue(f.state.contracts().bribes().getFirst().exposed()
                            && f.state.investigation(original).status()==CivicState.CaseStatus.REPORTED,
                    "A different real investigator can support the witnessed corruption case, remove the paid official, and reopen the tainted case");
        }
        helper.succeed();
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void repeatedSupportedCrimesSanctionActualGuildWithoutReplacingItsOwner(GameTestHelper helper){
        try(Fixture f=new Fixture(helper)){
            f.enable();var leader=f.hunter("Actual guild leader",100,false);var accomplice=f.hunter("Guild accomplice",100,false);
            var innocent=f.hunter("Unaffiliated guild member",100,false);var witness=f.hunter("Verified victim",100,false);var officer=f.hunter("Lawful investigator",10,true);
            var guilds=GuildSavedData.get(f.server.overworld());var guild=guilds.createGuild("Disposable civic guild",UUID.randomUUID(),leader.name);
            try{
                f.data.putProfile(new SocietyGuildProfile(guild.id,"hg_civic_test_"+guild.id,GuildStrategy.BALANCED,1000,90));f.countries.registerGuild(guild.id,0);
                for(var p:List.of(leader,accomplice,innocent)){p.joinGuild(guild.id,0);guild.hunters.add(new GuildHunter(p.hunterId,p.name,p.rank,p.hunterClass));}
                GuildOrganizationService.reconcileGuild(f.server,f.data,SocietyServices.state(f.server).commerce(),guild.id,f.cycle);
                UUID nativeOwner=guild.ownerUUID;f.state.assignStaff(0,CivicState.Department.INVESTIGATIONS,officer.hunterId);
                List<UUID> cases=new ArrayList<>();
                for(int i=0;i<3;i++){UUID id=UUID.randomUUID();cases.add(id);f.state.report(id,i==0?leader.hunterId:accomplice.hunterId,0,CivicState.Offense.THEFT,witness.hunterId,CivicState.Source.VERIFIED,f.cycle);}
                f.state.investigate(f.cycle+1,java.util.Set.of(officer.hunterId),8);
                helper.assertTrue(CivicService.guildSanctions(f.server,f.state).isEmpty(),"One member warrant cannot condemn a native guild");
                f.state.investigate(f.cycle+2,java.util.Set.of(officer.hunterId),8);f.state.investigate(f.cycle+3,java.util.Set.of(officer.hunterId),8);
                helper.assertTrue(CivicService.guildSanctions(f.server,f.state).size()==1&&!innocent.isAvailable()
                                &&guild.ownerUUID.equals(nativeOwner)&&guild.hunters.size()==3,
                        "Three supported active cases involving actual leader and members suspend native new raid selection without a second guild owner");
                f.state.resolve(cases.getFirst(),true,f.cycle+4);
                helper.assertTrue(CivicService.guildSanctions(f.server,f.state).isEmpty()&&innocent.isAvailable(),
                        "Resolving supporting evidence immediately lifts the collective restriction for an innocent member");
            }finally{f.data.removeProfile(guild.id);guilds.deleteGuild(guild.id);guilds.markDirty();}
        }helper.succeed();
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void independentRaidReportsCannotRepeatSavedAwardsOrInjury(GameTestHelper helper) throws Exception {
        for (boolean success : new boolean[]{false, true}) {
            try (Fixture f = new Fixture(helper, true)) {
                var hunter = f.hunter("Independent raider", 317, false);
                UUID id = hunter.hunterId;
                int threat = success ? 1 : 9;
                long gold = hunter.marketGold;
                long mastery = totalRaidMastery(hunter);
                long reward = Math.max(1L, Math.round(HunterProgressionRules.adjustedRaidXp(hunter, threat, success)
                        * (.85 + hunter.potential / 250.0)));
                var before = CivicRaidObservation.capture(id, f.data.getSimulationCycle(),
                        hunter.raids, hunter.wins, hunter.losses);
                var random = success ? new java.util.Random(7) : new java.util.Random(0) {
                    @Override public double nextDouble() { return 0; }
                    @Override public int nextInt(int bound) { return 0; }
                };
                HunterLifeSimulation.recordRaidProfiles(List.of(id), f.data, threat, success, random, false);
                helper.assertTrue(hunter.raids == 1 && hunter.wins == (success ? 1 : 0)
                                && hunter.losses == (success ? 0 : 1) && totalRaidMastery(hunter) == mastery + reward
                                && hunter.marketGold == gold,
                        "Profile resolution awards native mastery once without a second travel charge");
                int injury = hunter.injuryDaysRemaining;
                helper.assertTrue(success || injury > 0 && !hunter.isAvailable(),
                        "The native failed raid leaves the injured Hunter unavailable");
                var registries = helper.getLevel().registryAccess();
                var loaded = load(f.data.save(new CompoundTag(), registries), registries);
                var restored = loaded.getHunterProfile(id);
                var services = ((SocietyServicesCarrier)(Object) loaded).hg$getServices();
                UUID event = CivicState.derived(id, "native_raid", 1);
                var topic = success ? CivicState.Topic.RAID_SUCCESS : CivicState.Topic.RAID_FAILURE;
                helper.assertTrue(restored != null && restored.marketGold == gold && restored.raids == 1
                                && restored.wins == hunter.wins && restored.losses == hunter.losses
                                && restored.injuryDaysRemaining == injury && restored.status == hunter.status
                                && (success || !restored.isAvailable()) && totalRaidMastery(restored) == mastery + reward
                                && services.civic().registration(id).raids() == (success ? 1 : 0)
                                && services.civic().news().stream().filter(n -> n.id().equals(event) && n.topic() == topic).count() == 1,
                        "One result, its native costs and the correct public report survive the same checkpoint");

                // The observer requires the server's real data identity. Rebind the restored service
                // snapshot to the fixture, keeping the matching live profile and its native wallet.
                f.carrier.hg$setServices(services);
                String civic = services.civic().toJson();
                var profile = hunter.save();
                CivicService.nativeRaidRecorded(f.server, f.data, java.util.Map.of(id, 0L), success);
                CivicService.nativeRaidRecorded(f.server, f.data, java.util.Map.of(id, before), !success);
                CivicService.nativeRaidRecorded(f.server, f.data, java.util.Map.of(id, before), success);
                helper.assertTrue(civic.equals(services.civic().toJson()) && profile.equals(hunter.save()),
                        "Conflicting and duplicate reports cannot rewrite reputation, wallet, XP or injury");
            }
        }
        helper.succeed();
    }

    private static long totalRaidMastery(SocietyHunterProfile hunter) {
        long total = hunter.xp;
        for (int level = 1; level < hunter.level; level++) total += HunterProgressionRules.xpForNextLevel(level);
        return total;
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void genuineNativeRaidAndSoloCountersFeedPublicNewsAndLeaderboards(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var player=TestHunters.awakened(helper)){
            player.state().HunterRank = player.state().prevRank = player.state().rankingnum = 1;
            player.state().ranking = net.solocraft.util.HunterEvaluationRules.rankName(1);
            var hunter=f.hunter("Recorded raider",100,false);f.enrollPlayer(player);CivicService.registerPlayer(player.player);
            HunterLifeSimulation.recordRaidProfiles(List.of(hunter.hunterId),f.data,1,true,new java.util.Random(7),false);
            helper.assertTrue(hunter.raids==1&&hunter.wins==1&&f.state.registration(hunter.hunterId).raids()==1,
                    "The real native raid counter change publishes exactly one civic achievement without a second native raid");
            RankerCareerManager.recordGateClear(player.player,UUID.randomUUID(),1,false,true);
            var nativePlayer=f.data.getPlayerProfile(player.player.getUUID());
            helper.assertTrue(nativePlayer.soloGateClears==1&&f.state.registration(player.player.getUUID()).raids()==1,
                    "The native solo-clear owner publishes only the actual changed recorded outcome");
            var board=CivicService.leaderboards(f.server,f.state,-1,10);
            helper.assertTrue(board.stream().anyMatch(e->e.category().equals("SOLO_CLEARS")&&e.id().equals(player.player.getUUID())&&e.score()==1)
                            &&board.stream().anyMatch(e->e.category().equals("RAID_CLEARS")&&e.id().equals(hunter.hunterId)&&e.score()==1),
                    "International rankings read authoritative counters for disclosed players and actual native NPCs");
            f.state.conceal(player.player.getUUID(),true);
            helper.assertTrue(CivicService.leaderboards(f.server,f.state,0,10).stream().noneMatch(e->e.id().equals(player.player.getUUID())),
                    "Concealment excludes a player from national and international standings");
        }helper.succeed();
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void personalAcademyCoursesRequireActualNewNativeClearsAndRetainCertificates(GameTestHelper helper) throws Exception{
        try(Fixture f=new Fixture(helper,true);var student=TestHunters.awakened(helper);var stranger=TestHunters.unawakened(helper)){
            student.state().HunterRank=student.state().prevRank=student.state().rankingnum=1;
            student.state().ranking=net.solocraft.util.HunterEvaluationRules.rankName(1);
            var city=f.countries.country(0).cities().getFirst();
            student.player.setPos(city.x()+.5,80,city.z()+.5);
            f.enrollPlayer(student);
            String registrationReceipt=CivicService.registerPlayer(student.player);
            var registration=f.state.registration(student.player.getUUID());
            var citizen=f.countries.citizen(student.player.getUUID());
            helper.assertTrue(registration!=null&&registration.status()==CivicState.LicenseStatus.ACTIVE
                    &&registration.player()&&!registration.concealed()&&registration.country()==0,
                    "Native student registration must be active, disclosed and local: "+registrationReceipt+" / "+registration);
            helper.assertTrue(citizen!=null&&citizen.active()&&citizen.residence()==0
                    &&f.countries.countryAt(student.player.getX(),student.player.getZ())==0
                    &&student.player.level().dimension().equals(net.minecraft.world.level.Level.OVERWORLD)
                    &&student.player.isAlive()&&!student.player.isRemoved()&&!student.player.isSpectator(),
                    "Native student's active residence and physical country must both be 0: "+citizen
                            +" at "+student.player.position());
            var teacher=f.hunter("Available academy examiner",100,false);
            teacher.level=90;teacher.injuryDaysRemaining=0;teacher.status=com.nexshey.huntersociety.data.HunterLifeStatus.ACTIVE;
            teacher.operationalState=com.nexshey.huntersociety.data.HunterOperationalState.IDLE;
            helper.assertTrue(LifeService.changeCareer(f.server,teacher.hunterId,LifeState.Career.INSTRUCTOR),"Native examiner becomes a real instructor");
            var services=SocietyServices.state(f.server);services.life().registerInstructor(teacher.hunterId);
            helper.assertTrue(!teacher.isAvailable(), "An instructor must remain excluded from native combat availability");
            teacher.operationalState=com.nexshey.huntersociety.data.HunterOperationalState.RAIDING;
            helper.assertTrue(!LifeService.hasAvailablePlayerInstructor(f.server,0), "A busy instructor cannot accept an examination");
            teacher.operationalState=com.nexshey.huntersociety.data.HunterOperationalState.IDLE;
            teacher.injuryDaysRemaining=1;
            helper.assertTrue(!LifeService.hasAvailablePlayerInstructor(f.server,0), "An injured instructor cannot accept an examination");
            teacher.injuryDaysRemaining=0;
            teacher.combatFatigue=86;
            helper.assertTrue(!LifeService.hasAvailablePlayerInstructor(f.server,0), "An exhausted instructor cannot accept an examination");
            teacher.combatFatigue=0;
            f.state.conceal(teacher.hunterId,true);
            helper.assertTrue(!LifeService.hasAvailablePlayerInstructor(f.server,0), "A concealed instructor cannot accept a public examination");
            f.state.conceal(teacher.hunterId,false);
            helper.assertTrue(LifeService.hasAvailablePlayerInstructor(f.server,0),
                    "Actual local instructor must be registered and available: life="+services.life().person(teacher.hunterId).career()
                            +" region="+services.life().person(teacher.hunterId).country()
                            +" citizenship="+f.countries.citizen(teacher.hunterId)
                            +" registration="+f.state.registration(teacher.hunterId)
                            +" native availability="+teacher.isAvailable());
            var svc=com.huntersandgates.society.life.PlayerAcademyService.view(student.player,services);
            helper.assertTrue(svc.canEnroll()&&!svc.card().enrolled()&&svc.card().certificates().isEmpty(),
                    "Actual awake registered local player receives a genuine first practical course: "+svc.notice()+" / "+svc.card());
            // Earlier achievements cannot be reused in the course.
            RankerCareerManager.recordGateClear(student.player,UUID.randomUUID(),1,false,true);
            for(var course:com.huntersandgates.society.life.PlayerAcademyProgress.Course.values()){
                var snapshot=com.huntersandgates.society.SocietyPortal.handle(student.player,
                        new com.huntersandgates.society.network.SocietyNetwork.Request(1,0,
                                com.huntersandgates.society.network.SocietyView.Page.ACADEMY,0,"browse","player_training",""));
                var record=snapshot.rows().getFirst();
                helper.assertTrue(record.card() instanceof com.huntersandgates.society.network.SocietyView.PlayerAcademy card
                        &&card.required()==course.clears()&&record.actions().stream().anyMatch(a->a.verb().equals("academy_enroll")),
                        "Academy directory offers only the next actual course");
                var enroll=new com.huntersandgates.society.network.SocietyNetwork.Request(2,snapshot.revision(),snapshot.page(),0,"academy_enroll",record.id(),"");
                helper.assertTrue(com.huntersandgates.society.SocietyPortal.handle(student.player,enroll).status().equals("applied")
                        &&!com.huntersandgates.society.SocietyPortal.handle(student.player,enroll).status().equals("applied"),
                        "One authenticated enrollment succeeds; replaying its old identity cannot restart a course");
                var started=com.huntersandgates.society.life.PlayerAcademyService.view(student.player,services);
                helper.assertTrue(started.card().enrolled()&&started.card().progress()==0&&!started.canExam()
                        &&!com.huntersandgates.society.life.PlayerAcademyService.act(stranger.player,services,"academy_exam",started.target(),"").ok(),
                        "Historical clears and a different player cannot satisfy this personal exam");
                var premature=new com.huntersandgates.society.network.SocietyNetwork.Request(3,snapshot.revision(),snapshot.page(),0,"academy_exam",started.target(),"");
                helper.assertTrue(!com.huntersandgates.society.SocietyPortal.handle(student.player,premature).status().equals("applied"),
                        "Client cannot declare an examination passed");
                long clearBefore=f.state.registration(student.player.getUUID()).raids();
                for(int i=0;i<course.clears();i++)RankerCareerManager.recordGateClear(student.player,UUID.randomUUID(),1,false,true);
                helper.assertTrue(f.state.registration(student.player.getUUID()).raids()==clearBefore+course.clears(),
                        "Only actual native clear recorder supplies the newly earned civic evidence");
                var ready=com.huntersandgates.society.life.PlayerAcademyService.view(student.player,services);
                helper.assertTrue(ready.canExam()&&ready.card().ready(),"Real new clear counters unlock the practical examination");
                long gold=PlayerGuildFunds.balance(student.player);
                var nativeRank=net.solocraft.api.HunterProgress.rank(student.player);
                long actualClears=f.data.getPlayerProfile(student.player.getUUID()).soloGateClears;
                var current=com.huntersandgates.society.SocietyPortal.handle(student.player,
                        new com.huntersandgates.society.network.SocietyNetwork.Request(4,0,snapshot.page(),0,"browse","player_training",""));
                var exam=new com.huntersandgates.society.network.SocietyNetwork.Request(5,current.revision(),current.page(),0,"academy_exam",ready.target(),"");
                helper.assertTrue(com.huntersandgates.society.SocietyPortal.handle(student.player,exam).status().equals("applied")
                        &&!com.huntersandgates.society.SocietyPortal.handle(student.player,exam).status().equals("applied")
                        &&PlayerGuildFunds.balance(student.player)==gold
                        &&java.util.Objects.equals(nativeRank,net.solocraft.api.HunterProgress.rank(student.player))
                        &&f.data.getPlayerProfile(student.player.getUUID()).soloGateClears==actualClears,
                        "Exactly one earned certificate and no extra native rank, clear or wallet mutation");
            }
            var earned=services.life().playerAcademy(student.player.getUUID());
            var restored=load(f.data.save(new CompoundTag(),f.server.overworld().registryAccess()),f.server.overworld().registryAccess());
            var restoredServices=((SocietyServicesCarrier)(Object)restored).hg$getServices();
            helper.assertTrue(earned.certificates().size()==3&&earned.enrollment()==null&&restoredServices!=null
                    &&restoredServices.life().playerAcademy(student.player.getUUID()).equals(earned)
                    &&services.life().playerAcademy(stranger.player.getUUID()).certificates().isEmpty(),
                    "Actual native save/load retains only the student's three earned certificates");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void articleArchivePreservesActualPublicationAndAnonymousName(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var viewer=TestHunters.unawakened(helper)){
            var hunter=f.hunter("Unpublished private subject",100,false);
            f.state.conceal(hunter.hunterId,true);
            UUID first=UUID.randomUUID(),second=UUID.randomUUID();
            helper.assertTrue(f.state.publish(first,CivicState.Topic.RAID_FAILURE,hunter.hunterId,0,f.cycle+1,"Original unverified report.",false),
                    "Actual anonymous report is recorded");
            helper.assertTrue(f.state.publish(second,CivicState.Topic.RESCUE,hunter.hunterId,0,f.cycle+2,"Original verified rescue report.",true),
                    "Actual verified report is recorded");
            var query=new com.huntersandgates.society.network.SocietyNetwork.Request(1,0,
                    com.huntersandgates.society.network.SocietyView.Page.NEWS,0,"browse","reports","");
            var rows=com.huntersandgates.society.SocietyPortal.handle(viewer.player,query).rows();
            var published=rows.stream().filter(row->row.id().equals(second.toString())).findFirst().orElseThrow();
            var old=rows.stream().filter(row->row.id().equals(first.toString())).findFirst().orElseThrow();
            helper.assertTrue(rows.indexOf(published)<rows.indexOf(old)
                    &&published.card() instanceof com.huntersandgates.society.network.SocietyView.NewsArticle a
                    &&a.verified()&&a.anonymous()&&a.body().equals("Original verified rescue report.")&&a.day()==f.cycle+2,
                    "Archive retains report day, verification, anonymity and exact published wording in chronological order");
            helper.assertTrue(old.card() instanceof com.huntersandgates.society.network.SocietyView.NewsArticle a
                    &&!a.verified()&&a.body().equals("Original unverified report.")
                    &&!rows.toString().contains(hunter.name)&&!rows.toString().contains(hunter.hunterId.toString()),
                    "Unverified reports stay unverified and carry no private subject identifier");
        }helper.succeed();
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void voluntaryRaidCompetitionUsesActualNativeActivitiesWithoutAddingRewards(GameTestHelper helper){
        try(Fixture f=new Fixture(helper)){
            var first=f.hunter("First real competitor",100,false);var second=f.hunter("Second real competitor",100,false);
            f.state.competitions(0,true);UUID id=UUID.randomUUID();
            f.state.competitions().start(new CivicCompetitionState.Challenge(id,first.hunterId,second.hunterId,0,f.cycle,f.cycle+7,
                    first.raids,first.wins,second.raids,second.wins,CivicCompetitionState.Status.OPEN,0,0,null,-1));
            HunterLifeSimulation.recordRaidProfiles(List.of(first.hunterId,second.hunterId),f.data,1,true,new java.util.Random(4),false);
            HunterLifeSimulation.recordRaidProfiles(List.of(first.hunterId),f.data,1,true,new java.util.Random(5),false);
            long xp=first.xp,secondXp=second.xp,gold=first.marketGold+second.marketGold;
            f.advance(f.cycle+7);
            var challenge=f.state.competitions().challenges().stream().filter(c->c.id().equals(id)).findFirst().orElseThrow();
            helper.assertTrue(challenge.winner().equals(first.hunterId)&&challenge.firstClears()==2&&challenge.secondClears()==1
                            &&f.state.competitions().wins(first.hunterId)==1&&first.xp==xp&&second.xp==secondXp&&first.marketGold+second.marketGold==gold,
                    "Only genuine future native raids decide the challenge; its title adds no XP, gold or duplicate raid");
            helper.assertTrue(CivicService.leaderboards(f.server,f.state,-1,10).stream().anyMatch(e->e.category().equals("COMPETITION_WINS")
                            &&e.id().equals(first.hunterId)&&e.score()==1),"Only the actually completed competition enters the public standings");
        }helper.succeed();
    }
    private static HunterSocietySavedData load(CompoundTag tag,HolderLookup.Provider registries)throws Exception {
        var method=HunterSocietySavedData.class.getDeclaredMethod("load",CompoundTag.class,HolderLookup.Provider.class);method.setAccessible(true);
        return (HunterSocietySavedData)method.invoke(null,tag,registries);
    }
    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;final MinecraftServer server;final HunterSocietySavedData data;final SocietyServicesCarrier carrier;
        final SocietyServicesState prior;final Tag quarantine;final CivicState state;final CountryState countries;final long cycle;
        final List<SocietyHunterProfile> profiles=new ArrayList<>();final List<HunterEntity> bodies=new ArrayList<>();
        final java.util.Map<MinecraftServer,com.huntersandgates.country.CountrySavedData> countryCache;
        final com.huntersandgates.country.CountrySavedData priorCountry;
        Fixture(GameTestHelper helper){this(helper,false);}
        @SuppressWarnings("unchecked") Fixture(GameTestHelper helper,boolean isolateCountries) {
            this.helper=helper;server=helper.getLevel().getServer();data=HunterSocietySavedData.get(server.overworld());
            if(isolateCountries){
                priorCountry=CountryServer.data(server);
                try{
                    var field=CountryServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
                    countryCache=(java.util.Map<MinecraftServer,com.huntersandgates.country.CountrySavedData>)field.get(null);
                }catch(ReflectiveOperationException failure){throw new AssertionError("Pinned country fixture seam changed",failure);}
                countryCache.put(server,new com.huntersandgates.country.CountrySavedData(new CountryState(56,
                        new com.huntersandgates.country.CountryConfig(2,4096,1))));
            }else{countryCache=null;priorCountry=null;}
            carrier=(SocietyServicesCarrier)(Object)data;prior=carrier.hg$getServices();quarantine=carrier.hg$getQuarantinedServices();
            carrier.hg$setServices(new SocietyServicesState());carrier.hg$setQuarantinedServices(null);
            state=SocietyServices.state(server).civic();countries=CountryServer.data(server).state();cycle=Math.max(0,data.getSimulationCycle());
            SocietyServices.state(server).life().settings(false,true);
        }
        void enable(){state.configure(state.revision(),1,state.law(0));}
        void enrollPlayer(TestHunters fixture){var city=countries.country(0).cities().getFirst();countries.enroll(fixture.player.getUUID(),true,"",city.x(),city.z(),true,null,cycle);}
        SocietyHunterProfile hunter(String name,long gold,boolean investigator) {
            UUID id;do{id=UUID.randomUUID();}while(investigator&&Math.floorMod(id.hashCode(),5)!=3);
            var p=new SocietyHunterProfile(id,null,name,"E","Fighter");p.level=1;p.potential=50;p.awakeningPower=100;p.powerCeiling=500;
            p.marketGold=gold;p.combatFatigue=0;p.markIndependent();HunterProgressionRules.recalculatePower(p);data.putHunterProfile(p);profiles.add(p);
            var city=countries.country(0).cities().getFirst();countries.enroll(id,false,"",city.x(),city.z(),true,null,cycle);
            state.observe(id,false,name,0,"E",CivicState.LicenseStatus.ACTIVE,cycle);
            var life=SocietyServices.state(server).life();life.enroll(id,LifeState.Career.HUNTER,LifeState.Specialty.FRONTLINE,"Learn",false,25,false,cycle,0,0);
            life.observe(id,cycle,0,0,true,false,0,LifeState.Routine.AVAILABLE);return p;
        }
        HunterEntity body(SocietyHunterProfile profile,int x,int z){
            var body=(HunterEntity)SololevelingModEntities.HUNTER.get().create(helper.getLevel());BlockPos position=helper.absolutePos(new BlockPos(x,1,z));
            body.setPos(position.getX()+0.5,position.getY(),position.getZ()+0.5);body.setNoGravity(true);body.setNoAi(true);
            HunterPresenceManager.syncIdentity(profile,body,helper.getLevel().getGameTime());helper.getLevel().addFreshEntity(body);profile.presenceEntityId=body.getUUID();bodies.add(body);return body;
        }
        void advance(long nextCycle){state.beginCycle(nextCycle,profiles.stream().map(p -> p.hunterId).toList());CivicService.advance(server,data,state,nextCycle,64);}
        @Override public void close(){
            try{for(var body:bodies)body.discard();for(var p:profiles)data.allHunterProfiles().remove(p);
                carrier.hg$setServices(prior);carrier.hg$setQuarantinedServices(quarantine);data.setDirty();
            }finally{if(countryCache!=null)countryCache.put(server,priorCountry);}
        }
    }
}
