package com.huntersandgates.society.civic;

import com.google.gson.JsonParser;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.society.civic.CivicState.*;
import com.huntersandgates.society.life.LifeState;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.civic.CivicState.MAX_BYTES;
import static com.huntersandgates.society.civic.CivicState.MAX_PEOPLE;
import static com.huntersandgates.society.civic.CivicState.maximumValidJsonBytes;
import static org.junit.jupiter.api.Assertions.*;

final class CivicStateTest {
    private static final UUID HUNTER = new UUID(30,1), WITNESS = new UUID(30,2), OFFICER = new UUID(30,3), SECOND = new UUID(30,4);
    @Test void authorityDisclosureIsOptInBoundedPrivateAndPermanentlyReplaySafe() {
        var state = new CivicState();
        UUID discovery = new UUID(31, 901);
        state.observe(WITNESS,true,"Player",0,"S",LicenseStatus.ACTIVE,0);
        state.observe(HUNTER,false,"NPC",0,"A",LicenseStatus.ACTIVE,0);
        assertEquals(3, JsonParser.parseString(state.toJson()).getAsJsonObject().get("schema").getAsInt());
        assertFalse(state.discloseAuthorityDiscovery(discovery,PowerHolder.player(HUNTER),0,1));
        assertFalse(state.discloseAuthorityDiscovery(discovery,PowerHolder.player(WITNESS),1,1));
        state.conceal(WITNESS,true);
        assertFalse(state.discloseAuthorityDiscovery(discovery,PowerHolder.player(WITNESS),0,1));
        state.conceal(WITNESS,false);
        assertTrue(state.discloseAuthorityDiscovery(discovery,PowerHolder.player(WITNESS),0,1));
        assertEquals(1,state.registration(WITNESS).discoveries());
        assertEquals(1,state.news().size());
        var headline = state.news().getFirst();
        assertEquals(Topic.DISCOVERY, headline.topic());
        assertEquals("Disclosed a verified Authority Fragment discovery.",headline.detail());
        assertTrue(headline.verified()); assertFalse(headline.anonymous());
        assertFalse(state.toJson().contains(discovery.toString()),"Private discovery ID is not published or stored by civic");
        assertFalse(state.discloseAuthorityDiscovery(discovery,PowerHolder.player(WITNESS),0,2));

        var saved = JsonParser.parseString(state.toJson()).getAsJsonObject();
        assertEquals(4,saved.get("schema").getAsInt());
        assertEquals(state.toJson(),CivicState.fromJson(state.toJson()).toJson());
        // Model ordinary expiration of the bounded civic receipt and headline queues.
        saved.addProperty("eventFloor",1);
        saved.add("events",new com.google.gson.JsonArray());
        saved.add("news",new com.google.gson.JsonArray());
        var restored = CivicState.fromJson(saved.toString());
        assertTrue(restored.authorityDisclosed(discovery));
        assertFalse(restored.discloseAuthorityDiscovery(discovery,PowerHolder.player(WITNESS),0,200));
        assertEquals(1,restored.registration(WITNESS).discoveries());
        assertTrue(restored.news().isEmpty());

        var duplicate = saved.deepCopy();
        var disclosures = duplicate.getAsJsonArray("authorityDisclosures");
        disclosures.add(disclosures.get(0).deepCopy());
        assertThrows(IllegalArgumentException.class,() -> CivicState.fromJson(duplicate.toString()));
        var unknown = saved.deepCopy();
        unknown.getAsJsonArray("authorityDisclosures").get(0).getAsJsonObject()
                .addProperty("subject",new UUID(31,902).toString());
        assertThrows(IllegalArgumentException.class,() -> CivicState.fromJson(unknown.toString()));
        var missing = saved.deepCopy(); missing.remove("authorityDisclosures");
        assertThrows(IllegalArgumentException.class,() -> CivicState.fromJson(missing.toString()));
    }

    @Test void nativeNpcDisclosureUsesTypedIdentityAndOneReportPerDayAcrossReload() {
        var state = new CivicState();
        state.observe(HUNTER,false,"NPC",0,"A",LicenseStatus.ACTIVE,0);
        state.observe(WITNESS,true,"Player",0,"S",LicenseStatus.ACTIVE,0);
        var holder = PowerHolder.nativeHunter(HUNTER);
        UUID first = new UUID(31, 910), second = new UUID(31, 911);
        assertFalse(state.discloseAuthorityDiscovery(first, PowerHolder.player(HUNTER), 0, 1));
        assertFalse(state.discloseAuthorityDiscovery(first, PowerHolder.nativeHunter(WITNESS), 0, 1));
        assertFalse(state.discloseAuthorityDiscovery(first, PowerHolder.entityHunter(HUNTER), 0, 1));
        state.conceal(HUNTER,true);
        assertFalse(state.discloseAuthorityDiscovery(first, holder, 0, 1));
        state.conceal(HUNTER,false);
        assertTrue(state.discloseAuthorityDiscovery(first, holder, 0, 1));
        assertFalse(state.discloseAuthorityDiscovery(second, holder, 0, 1));
        var restored = CivicState.fromJson(state.toJson());
        assertFalse(restored.discloseAuthorityDiscovery(first, holder, 0, 2));
        assertFalse(restored.discloseAuthorityDiscovery(second, holder, 0, 1));
        assertTrue(restored.discloseAuthorityDiscovery(second, holder, 0, 2));
        assertEquals(2, restored.registration(HUNTER).discoveries());
        assertEquals(2, restored.news().size());
        assertEquals(restored.toJson(), CivicState.fromJson(restored.toJson()).toJson());
        var duplicateDay = JsonParser.parseString(restored.toJson()).getAsJsonObject();
        duplicateDay.getAsJsonArray("authorityDisclosures").get(1).getAsJsonObject().addProperty("cycle",1);
        duplicateDay.getAsJsonArray("events").get(1).getAsJsonObject().addProperty("cycle",1);
        duplicateDay.getAsJsonArray("news").get(1).getAsJsonObject().addProperty("cycle",1);
        assertThrows(IllegalArgumentException.class, () -> CivicState.fromJson(duplicateDay.toString()));
    }

    @Test void onlyUnambiguousActualPublicStaffReceiveDepartmentNameplates() {
        var state = new CivicState();
        state.observe(OFFICER,false,"Officer",0,"B",LicenseStatus.ACTIVE,0);
        state.observe(HUNTER,false,"Independent",0,"A",LicenseStatus.ACTIVE,0);
        state.observe(WITNESS,true,"Player",0,"C",LicenseStatus.ACTIVE,0);
        assertNull(state.publicStaffDepartment(OFFICER));
        assertFalse(state.assignStaff(0,Department.GATES,WITNESS));
        assertTrue(state.assignStaff(0,Department.GATES,OFFICER));
        String before = state.toJson();
        assertEquals(Department.GATES,state.publicStaffDepartment(OFFICER));
        assertNull(state.publicStaffDepartment(HUNTER));
        assertEquals(before,state.toJson(),"Presentation cannot mutate the authoritative office");
        state = CivicState.fromJson(before);
        assertEquals(Department.GATES,state.publicStaffDepartment(OFFICER));
        state.conceal(OFFICER,true);
        assertNull(state.publicStaffDepartment(OFFICER));
        state.conceal(OFFICER,false);
        assertTrue(state.assignStaff(0,Department.INVESTIGATIONS,OFFICER));
        assertNull(state.publicStaffDepartment(OFFICER),"Multiple assignments are ambiguous");
        state.removeStaff(OFFICER);
        assertTrue(state.assignStaff(0,Department.MEDICAL,OFFICER));
        state.observe(OFFICER,false,"Officer",1,"B",LicenseStatus.ACTIVE,1);
        assertNull(state.publicStaffDepartment(OFFICER),"Migration clears stale assignment");
    }

    @Test void defaultPoliciesKeepIndependentEntryPermissiveAndGenerateNoCrime() {
        var state = population(); String before = state.toJson();
        assertEquals(0,state.crimeIntensity());
        assertTrue(state.authorize(UUID.randomUUID(),0,null,false,1).allowed());
        assertTrue(state.publicUseAllowed(HUNTER,0,false));
        assertFalse(state.report(new UUID(30,100),HUNTER,0,Offense.ASSAULT,WITNESS,Source.VERIFIED,1));
        assertEquals(before,state.toJson()); assertTrue(state.news().isEmpty());
    }
    @Test void adoptionDoesNotInventHistoryAndOnlyRealTransitionsCreatePublicFacts() {
        var state = population();
        assertEquals(0,state.registration(HUNTER).raids()); assertTrue(state.news().isEmpty());
        state.observe(HUNTER,false,"A Hunter",0,"C",LicenseStatus.ACTIVE,2);
        assertEquals(1,state.news().size()); assertEquals(Topic.REASSESSMENT,state.news().getFirst().topic());
        state = CivicState.fromJson(state.toJson());
        state.observe(HUNTER,false,"A Hunter",0,"C",LicenseStatus.ACTIVE,2);
        assertEquals(1,state.news().size());
        state.observe(HUNTER,false,"A Hunter",0,"C",LicenseStatus.DECEASED,3);
        assertEquals(1,state.memorials().size()); assertEquals(2,state.news().size());
        state.observe(HUNTER,false,"A Hunter",0,"C",LicenseStatus.DECEASED,4);
        assertEquals(1,state.memorials().size()); assertEquals(2,state.news().size());
    }
    @Test void anonymousAchievementsDoNotExposeNamesAndUndisclosedAchievementsDoNotBecomePublicStats() {
        var state = population(); state.conceal(HUNTER,true);
        assertTrue(state.achievement(new UUID(30,10),HUNTER,0,Topic.RESCUE,1,false));
        assertEquals(0,state.registration(HUNTER).rescues()); assertTrue(state.news().isEmpty());
        assertTrue(state.achievement(new UUID(30,11),HUNTER,0,Topic.RESCUE,1,true));
        assertEquals(1,state.registration(HUNTER).rescues());
        assertEquals("Anonymous Hunter",state.news().getFirst().name()); assertTrue(state.news().getFirst().anonymous());
        assertTrue(state.publicProfiles(0,128).stream().noneMatch(p -> p.id().equals(HUNTER)));
        assertFalse(state.achievement(new UUID(30,11),HUNTER,0,Topic.RESCUE,1,true));
    }
    @Test void aReportOrDuplicateWitnessCanNeverIssueAWarrant() {
        var state = enabled(); UUID event = new UUID(31,1);
        assertTrue(state.report(event,HUNTER,0,Offense.ASSAULT,WITNESS,Source.REPORT,1));
        assertFalse(state.report(event,HUNTER,0,Offense.ASSAULT,WITNESS,Source.REPORT,1));
        assertTrue(state.report(event,HUNTER,0,Offense.ASSAULT,WITNESS,Source.WITNESS,1));
        assertEquals(1,state.investigate(2,Set.of(OFFICER),1));
        assertEquals(CaseStatus.INVESTIGATING,state.investigation(event).status());
        assertEquals(0,state.investigate(2,Set.of(OFFICER),1));
        assertEquals(1,state.investigate(8,Set.of(OFFICER),1));
        assertEquals(CaseStatus.DISMISSED,state.investigation(event).status());
    }
    @Test void twoDistinctWitnessesRequireActualAvailableInvestigatorAndOneReviewPerDay() {
        var state = enabled(); UUID event = new UUID(31,2);
        state.report(event,HUNTER,0,Offense.THEFT,WITNESS,Source.WITNESS,1);
        state.report(event,HUNTER,0,Offense.THEFT,SECOND,Source.WITNESS,1);
        assertEquals(0,state.investigate(2,Set.of(),8)); assertEquals(CaseStatus.REPORTED,state.investigation(event).status());
        assertEquals(1,state.investigate(2,Set.of(OFFICER),8)); assertEquals(CaseStatus.WARRANT,state.investigation(event).status());
        assertFalse(state.authorize(HUNTER,0,null,false,2).allowed());
        assertTrue(state.resolve(event,true,3)); assertTrue(state.authorize(HUNTER,0,null,false,3).allowed());
        assertFalse(state.resolve(event,false,3));
    }
    @Test void nativeVerifiedIncidentCanBeInvestigatedAndExpiredWarrantsStopBlocking() {
        var state = enabled(); UUID event = new UUID(31,3);
        assertFalse(state.report(event,HUNTER,0,Offense.ASSAULT,HUNTER,Source.VERIFIED,1));
        assertTrue(state.report(event,HUNTER,0,Offense.ASSAULT,WITNESS,Source.VERIFIED,1));
        state.investigate(2,Set.of(OFFICER),1);
        assertEquals(CaseStatus.WARRANT,state.investigation(event).status());
        assertTrue(state.authorize(HUNTER,0,null,false,33).allowed());
        state.investigate(33,Set.of(),1); assertEquals(CaseStatus.EXPIRED,state.investigation(event).status());
    }
    @Test void disablingCrimeStopsEnforcementWithoutErasingEvidenceOrHistory() {
        var state = enabled(); UUID event = new UUID(31,4);
        state.report(event,HUNTER,0,Offense.ASSAULT,WITNESS,Source.VERIFIED,1); state.investigate(2,Set.of(OFFICER),1);
        state.configure(state.revision(),0,state.law(0));
        assertTrue(state.authorize(HUNTER,0,null,false,3).allowed());
        assertEquals(CaseStatus.WARRANT,state.investigation(event).status());
        assertEquals(0,state.investigate(3,Set.of(OFFICER),1));
    }
    @Test void sameCycleSnapshotsCannotLiftSuspensionAfterReload() {
        var state = new CivicState();
        state.observe(HUNTER, true, "Independent", 0, "D", LicenseStatus.ACTIVE, 3);
        state = CivicState.fromJson(state.toJson());
        assertTrue(state.authorize(HUNTER, 0, null, false, 3).allowed());
        state.observe(HUNTER, true, "Independent", 0, "B", LicenseStatus.ACTIVE, 4);
        state.observe(HUNTER, true, "Independent", 0, "B", LicenseStatus.SUSPENDED, 4);
        state = CivicState.fromJson(state.toJson());
        var suspended = state.registration(HUNTER);
        assertEquals("B", suspended.rank());
        assertEquals(LicenseStatus.SUSPENDED, state.publicProfile(HUNTER).orElseThrow().license());
        String snapshot = state.toJson();
        long changes = state.changes();
        state.observe(HUNTER, true, "Independent", 0, "B", LicenseStatus.ACTIVE, 4);
        assertFalse(state.authorize(HUNTER, 0, null, false, 4).allowed());
        assertSame(suspended, state.observe(HUNTER, true, "Stale", 1, "D", LicenseStatus.ACTIVE, 4));
        assertSame(suspended, state.observe(HUNTER, true, "Older", 0, "D", LicenseStatus.ACTIVE, 3));
        assertEquals(snapshot, state.toJson());
        assertEquals(changes, state.changes());
        state = CivicState.fromJson(state.toJson());
        state.observe(HUNTER, true, "Independent", 0, "C", LicenseStatus.ACTIVE, 5);
        state = CivicState.fromJson(state.toJson());
        assertEquals("C", state.publicProfile(HUNTER).orElseThrow().rank());
        assertTrue(state.authorize(HUNTER, 0, null, false, 5).allowed());
        assertEquals(2, state.news().stream().filter(n -> n.topic() == Topic.REASSESSMENT).count());
    }

    @Test void sameCycleUnregisteredSnapshotCannotEraseSuspension() {
        var state = new CivicState();
        state.observe(HUNTER, true, "Hunter", 0, "E", LicenseStatus.UNREGISTERED, 1);
        state.observe(HUNTER, true, "Hunter", 0, "D", LicenseStatus.ACTIVE, 1);
        assertEquals(LicenseStatus.ACTIVE, state.registration(HUNTER).status());
        state.observe(HUNTER, true, "Hunter", 0, "D", LicenseStatus.SUSPENDED, 1);
        state.observe(HUNTER, true, "Hunter", 0, "E", LicenseStatus.UNREGISTERED, 1);
        assertFalse(state.authorize(HUNTER, 0, null, false, 1).allowed());
        assertEquals(LicenseStatus.SUSPENDED, state.registration(HUNTER).status());
    }

    @Test void returningNpcCanBeObservedNextCycleWithoutReopeningADeadRegistration() {
        var state = new CivicState();
        state.observe(HUNTER, false, "Ranker", 0, "A", LicenseStatus.ACTIVE, 4);
        state.observe(HUNTER, false, "Ranker", 0, "A", LicenseStatus.SUSPENDED, 4);
        state = CivicState.fromJson(state.toJson());
        state.observe(HUNTER, false, "Ranker", 0, "A", LicenseStatus.ACTIVE, 4);
        assertFalse(state.authorize(HUNTER, 0, null, false, 4).allowed());
        state.observe(HUNTER, false, "Ranker", 0, "A", LicenseStatus.ACTIVE, 5);
        assertTrue(state.authorize(HUNTER, 0, null, false, 5).allowed());
        state.observe(HUNTER, false, "Ranker", 0, "A", LicenseStatus.SUSPENDED, 6);
        state.observe(HUNTER, false, "Ranker", 0, "A", LicenseStatus.DECEASED, 6);
        state = CivicState.fromJson(state.toJson());
        state.observe(HUNTER, false, "Ranker", 0, "A", LicenseStatus.ACTIVE, 7);
        assertEquals(LicenseStatus.DECEASED, state.registration(HUNTER).status());
        assertFalse(state.authorize(HUNTER, 0, null, false, 7).allowed());
    }

    @Test void reviewRequiresExactCurrentSuspensionAndPreservesRankAndConcealment() {
        var state = new CivicState();
        state.observe(HUNTER, true, "Ranker", 0, "A", LicenseStatus.ACTIVE, 3);
        assertTrue(state.conceal(HUNTER, true));
        var raid = new UUID(30, 301);
        assertTrue(state.achievement(raid, HUNTER, 0, Topic.RAID_SUCCESS, 3, true));
        var original = state.observe(HUNTER, true, "Ranker", 0, "A", LicenseStatus.SUSPENDED, 4);
        state = CivicState.fromJson(state.toJson());
        assertEquals(original, state.registration(HUNTER));
        assertFalse(state.reinstateReviewed(original, 4), "A review cannot cross a reload");
        var earlier = state.registration(HUNTER);
        var reviewed = state.observe(HUNTER, true, "Ranker", 0, "S", LicenseStatus.SUSPENDED, 4);
        assertEquals("S", reviewed.rank());
        assertFalse(state.reinstateReviewed(earlier, 4));
        assertFalse(state.reinstateReviewed(reviewed, 3));
        assertFalse(state.reinstateReviewed(reviewed, 5));
        assertSame(reviewed, state.observe(HUNTER, true, "Ranker", 0, "A", LicenseStatus.ACTIVE, 4));
        assertFalse(state.authorize(HUNTER, 0, null, false, 4).allowed());
        assertTrue(state.publicProfile(HUNTER).isEmpty());
        long changes = state.changes();
        assertTrue(state.reinstateReviewed(reviewed, 4));
        assertFalse(state.reinstateReviewed(reviewed, 4));
        assertEquals(changes + 1, state.changes());
        assertTrue(state.authorize(HUNTER, 0, null, false, 4).allowed());
        assertTrue(state.publicProfile(HUNTER).isEmpty());
        var again = state.observe(HUNTER, true, "Ranker", 0, "S", LicenseStatus.SUSPENDED, 4);
        assertEquals(reviewed, again);
        assertFalse(state.reinstateReviewed(reviewed, 4), "Even identical later suspensions require new review");
        assertTrue(state.reinstateReviewed(again, 4));
        state = CivicState.fromJson(state.toJson());
        assertTrue(state.authorize(HUNTER, 0, null, false, 4).allowed());
        assertTrue(state.publicProfile(HUNTER).isEmpty());
        assertTrue(state.conceal(HUNTER, false));
        assertEquals("S", state.publicProfile(HUNTER).orElseThrow().rank());
        assertFalse(state.achievement(raid, HUNTER, 0, Topic.RAID_SUCCESS, 3, true));
        assertEquals(1, state.publicProfile(HUNTER).orElseThrow().raids());
        assertEquals(4, state.registration(HUNTER).evaluatedCycle());
        assertEquals(3, state.registration(HUNTER).registeredCycle());
    }

    @Test void registrationIsVoluntaryAndGuildMembershipIsNotAnEntryRequirement() {
        var countries = new CountryState(30,new CountryConfig(2,4096,1));
        var city = countries.country(0).cities().getFirst(); countries.enroll(HUNTER,true,"",city.x(),city.z(),true,null,0);
        var state = new CivicState(); state.ensureCountry(0); state.ensureCountry(1);
        state.configure(0,0,new Law(1,true,false,PublicUse.LICENSED,true,true));
        state.observe(HUNTER,true,"Independent",0,"E",LicenseStatus.UNREGISTERED,0);
        assertTrue(state.publicProfiles(-1,128).isEmpty()); assertFalse(state.authorize(HUNTER,1,countries,false,1).allowed());
        state.observe(HUNTER,true,"Independent",0,"E",LicenseStatus.ACTIVE,1);
        state.recognize(state.revision(),0,1,true);
        assertTrue(state.authorize(HUNTER,1,countries,false,1).allowed()); assertNull(countries.citizen(HUNTER).guild());
        countries.diplomacy(0,1,CountryModel.Relation.CLOSED);
        assertFalse(state.authorize(HUNTER,1,countries,false,1).allowed());
    }
    @Test void nativeDayCursorSurvivesRestartAndNeverReplaysOrCatchesUpWallTime() {
        var state = population(); assertTrue(state.beginCycle(400,List.of(HUNTER,WITNESS,OFFICER)));
        UUID first = state.nextPending(); state.consumed();
        state = CivicState.fromJson(state.toJson()); assertNotEquals(first,state.nextPending());
        assertEquals(2,state.pendingCount()); assertFalse(state.beginCycle(500,List.of(HUNTER)));
        state.consumed(); state.consumed(); assertTrue(state.finishCycle());
        assertEquals(400,state.completedCycle()); assertFalse(state.beginCycle(400,List.of(HUNTER)));
        assertTrue(state.beginCycle(900,List.of(HUNTER))); assertEquals(900,state.workCycle());
        assertTrue(state.news().isEmpty());
    }
    @Test void registrySaturationPreservesKnownPeopleAndCountsLateCapacityLossAcrossRestart() {
        var state = new CivicState(); var nativeIds = new ArrayList<UUID>();
        for (int i=0;i<MAX_PEOPLE-1;i++) {
            UUID id=new UUID(80,i);nativeIds.add(id);state.observe(id,false,"Retained Hunter",0,"E",LicenseStatus.ACTIVE,0);
        }
        UUID omitted=new UUID(0,1),scheduled=new UUID(0,0),player=new UUID(81,1);
        nativeIds.add(omitted);nativeIds.add(scheduled);
        assertTrue(state.beginCycle(1,nativeIds));assertEquals(MAX_PEOPLE,state.pendingCount());assertEquals(1,state.untrackedPopulation());
        assertEquals(nativeIds.getFirst(),state.nextPending(),"Known records take precedence even when unknown UUIDs sort first");
        assertNotNull(state.observe(player,true,"Actual later registration",0,"E",LicenseStatus.ACTIVE,1));
        while(state.nextPending()!=null){
            UUID id=state.nextPending();
            if(id.equals(scheduled))assertNull(state.observe(id,false,"Capacity deferred",0,"E",LicenseStatus.ACTIVE,1));
            state.consumed();
        }
        assertTrue(state.finishCycle());assertEquals(2,state.untrackedPopulation());assertEquals(MAX_PEOPLE,state.registrations().size());
        state=CivicState.fromJson(state.toJson());assertEquals(2,state.untrackedPopulation());
        assertNull(state.observe(omitted,false,"Still deferred",0,"E",LicenseStatus.ACTIVE,2));
        UUID retained=nativeIds.getFirst();assertEquals("D",state.observe(retained,false,"Retained Hunter",0,"D",LicenseStatus.ACTIVE,2).rank());
        assertTrue(state.beginCycle(2,nativeIds));assertEquals(MAX_PEOPLE-1,state.pendingCount());assertEquals(2,state.untrackedPopulation());
        assertEquals(retained,state.nextPending());assertNotNull(state.registration(player));
    }
    @Test void allLogicalRecordCapsFitTheCodecIncludingWorstCaseJsonEscaping() {
        assertEquals(57_391_840L,maximumValidJsonBytes());
        assertTrue(maximumValidJsonBytes()<MAX_BYTES,"All full records and retained tombstones fit together without a huge-world allocation");
        String name="\u2028".repeat(79)+"漢",detail="\u2029".repeat(159)+"漢";long max=Long.MAX_VALUE;
        List<UUID> ids=java.util.stream.IntStream.range(0,16).mapToObj(i->new UUID(82,i)).toList();
        recordFits(new Law(31,false,false,PublicUse.EMERGENCY_ONLY,false,false),140);
        recordFits(new Registration(HUNTER,false,name,31,"SSS",LicenseStatus.UNREGISTERED,false,max,max,max,max,max,max),826);
        recordFits(new Recognition(30,31,false),50);
        recordFits(new Investigation(HUNTER,SECOND,31,Offense.UNLICENSED_POWER,max,max,CaseStatus.INVESTIGATING,OFFICER,
                ids.stream().map(id->new Evidence(id,Source.VERIFIED,max)).toList(),max),1918);
        recordFits(new News(HUNTER,Topic.GUILD_LEADERSHIP,SECOND,31,max,name,detail,false,false),1660);
        recordFits(new Office(31,Department.EMERGENCY_RESPONSE,ids.subList(0,4),max,max),290);
        recordFits(new Memorial(HUNTER,name,31,max,max,max),640);
        recordFits(new Council(31,ids.subList(0,5),max),257);
        recordFits(new SoloSClearance.Proof(HUNTER,ids.subList(0,3)),192);
        recordFits(new SMonsterDefeat(HUNTER,SECOND,OFFICER,Integer.MAX_VALUE),192);
        recordFits(new EventReceipt(HUNTER,max),74);recordFits(HUNTER,39);
        recordFits(new AuthorityDisclosure(HUNTER,WITNESS,max),144);
        recordFits(new CivicCrimeState.Cell(HUNTER,31,Integer.MAX_VALUE,CivicCrimeState.Purpose.SECRET_RESEARCH,ids.subList(0,4),max,max,max,max,max),434);
        recordFits(new CivicCrimeState.Transfer(HUNTER,SECOND,CivicCrimeState.Trade.PRIVATE_ITEM,OFFICER,WITNESS,ids.get(0),ids.get(1),1_000_000_000_000L,max),350);
        recordFits(new CivicCrimeState.Dossier(HUNTER,SECOND,OFFICER,WITNESS,max,1000,detail),1202);
        recordFits(new CivicContractsState.Bounty(HUNTER,SECOND,OFFICER,1_000_000,max,CivicContractsState.Status.PAID,WITNESS,max),303);
        recordFits(new CivicContractsState.Bribe(HUNTER,SECOND,OFFICER,WITNESS,200,max,ids.subList(0,8),false),574);
        recordFits(new CouncilDirective(31,max,HUNTER,ids.subList(0,5)),297);
        recordFits(new CivicCompetitionState.Challenge(HUNTER,SECOND,OFFICER,31,max-1,max,max,max,max,max,
                CivicCompetitionState.Status.FINISHED,max,max,SECOND,max),524);
        recordFits(new CivicCompetitionState.Winner(HUNTER,max),73);
        var state=population();state.observe(HUNTER,false,name,0,"E",LicenseStatus.ACTIVE,1);
        assertTrue(state.toJson().contains("\\u2028"),"The proof includes Gson's six-byte escaping of allowed Unicode separators");
        assertEquals(state.toJson(),CivicState.fromJson(state.toJson()).toJson());
    }
    private static void recordFits(Object record,int ceiling){
        assertTrue(CivicState.JSON.toJson(record).getBytes(StandardCharsets.UTF_8).length+1<=ceiling,
                record.getClass().getSimpleName()+" must fit its field-width allowance including a separating comma");
    }
    @Test void strictCodecRejectsMalformedTypesMissingFieldsFutureSchemaAndDuplicateKeys() {
        String json = enabled().toJson();
        for (String number : new String[]{"1.5","\"8\"","9223372036854775808","1e-9999"}) {
            var raw = JsonParser.parseString(json).getAsJsonObject(); raw.add("revision",JsonParser.parseString(number));
            assertThrows(IllegalArgumentException.class,() -> CivicState.fromJson(raw.toString()));
        }
        var future = JsonParser.parseString(json).getAsJsonObject(); future.addProperty("schema",6);
        assertThrows(IllegalArgumentException.class,() -> CivicState.fromJson(future.toString()));
        var missing = JsonParser.parseString(json).getAsJsonObject(); missing.remove("underground");
        assertThrows(IllegalArgumentException.class,() -> CivicState.fromJson(missing.toString()));
        var flag = JsonParser.parseString(json).getAsJsonObject(); flag.getAsJsonArray("people").get(0).getAsJsonObject().addProperty("player","false");
        assertThrows(IllegalArgumentException.class,() -> CivicState.fromJson(flag.toString()));
        assertThrows(IllegalArgumentException.class,() -> CivicState.fromJson(json.replaceFirst("\\{","{\"schema\":1,")));
        assertThrows(IllegalArgumentException.class,() -> CivicState.fromJson(json + " {}"));
    }
    @Test void strictCodecRejectsDuplicatePeopleUnknownCaseSubjectsAndCorruptCursor() {
        var state = enabled(); state.report(new UUID(31,5),HUNTER,0,Offense.ASSAULT,WITNESS,Source.REPORT,1);
        var duplicate = JsonParser.parseString(state.toJson()).getAsJsonObject();
        duplicate.getAsJsonArray("people").add(duplicate.getAsJsonArray("people").get(0).deepCopy());
        assertThrows(IllegalArgumentException.class,() -> CivicState.fromJson(duplicate.toString()));
        var unknown = JsonParser.parseString(state.toJson()).getAsJsonObject();
        unknown.getAsJsonArray("cases").get(0).getAsJsonObject().addProperty("subject",UUID.randomUUID().toString());
        assertThrows(IllegalArgumentException.class,() -> CivicState.fromJson(unknown.toString()));
        var cursor = JsonParser.parseString(state.toJson()).getAsJsonObject(); cursor.addProperty("cursor",1);
        assertThrows(IllegalArgumentException.class,() -> CivicState.fromJson(cursor.toString()));
    }
    @Test void overflowAndInvalidNewsAreRejectedBeforeConsumingEventReceipt() {
        var state = population(); var raw = JsonParser.parseString(state.toJson()).getAsJsonObject();
        raw.getAsJsonArray("people").get(0).getAsJsonObject().addProperty("rescues",Long.MAX_VALUE);
        var saturated = CivicState.fromJson(raw.toString()); String before = saturated.toJson();
        assertThrows(ArithmeticException.class,() -> saturated.achievement(new UUID(32,1),HUNTER,0,Topic.RESCUE,1,true));
        assertEquals(before,saturated.toJson());
        assertThrows(IllegalArgumentException.class,() -> saturated.publish(new UUID(32,2),Topic.DISCOVERY,HUNTER,0,1,"bad\ntext",true));
        assertEquals(before,saturated.toJson());
    }
    @Test void undergroundReceiptsAreBoundedPrivateAndCannotBeReplayedAfterLoad() {
        var state = enabled(); var book = state.underground(); UUID cell = new UUID(33,1), transfer = new UUID(33,2);
        assertTrue(book.form(cell,0,0,CivicCrimeState.Purpose.ROGUE,List.of(HUNTER,SECOND),1));
        assertFalse(book.form(new UUID(33,3),0,0,CivicCrimeState.Purpose.ROGUE,List.of(HUNTER,OFFICER),1));
        assertTrue(book.attempt(cell,1)); assertTrue(book.canTransfer(transfer,cell,CivicCrimeState.Trade.THEFT,1));
        book.transferred(new CivicCrimeState.Transfer(transfer,cell,CivicCrimeState.Trade.THEFT,WITNESS,HUNTER,null,OFFICER,10,1));
        assertTrue(state.news().isEmpty()); assertTrue(state.investigations().isEmpty());
        state = CivicState.fromJson(state.toJson());
        assertFalse(state.underground().attempt(cell,1)); assertFalse(state.underground().canTransfer(transfer,cell,CivicCrimeState.Trade.THEFT,1));
        assertEquals(1,state.underground().cell(cell).thefts()); assertEquals(10,state.underground().transfers().getFirst().amount());
    }
    private static LifeState groupLives() {
        var life = new LifeState();
        for (UUID id : List.of(HUNTER, SECOND, WITNESS))
            life.enroll(id, LifeState.Career.HUNTER, LifeState.Specialty.GENERAL, "Hunter", false, 25, false, 0, 0, 0);
        return life;
    }

    @Test void temporaryRefusalAndExitAreDifferentPrivateDecisionsOnTheSameMembership() {
        var state = enabled();
        var life = groupLives();
        var group = new UUID(46, 91);
        var prior = new UUID(46, 92);
        var event = new UUID(46, 93);
        var contract = new UUID(46, 94);
        assertTrue(state.underground().form(group, 0, 0, CivicCrimeState.Purpose.ROGUE, List.of(HUNTER, SECOND), 1));
        assertTrue(state.underground().attempt(group, 1));
        state.underground().transferred(new CivicCrimeState.Transfer(prior, group, CivicCrimeState.Trade.THEFT,
                WITNESS, HUNTER, null, null, 10, 1));
        assertTrue(state.report(event, HUNTER, 0, Offense.THEFT, SECOND, Source.REPORT, 1));
        var obligation = new CivicContractsState.Bounty(contract, SECOND, event, 75, 1,
                CivicContractsState.Status.OPEN, null, -1);
        state.contracts().funded(obligation);
        assertTrue(life.relationshipEvent(HUNTER, SECOND, LifeState.Activity.RESCUE, 1, "rescue", 1));
        var relationship = life.relationship(HUNTER, SECOND);
        var history = state.toJson();
        var biography = life.toJson();

        // External decision history. Rebind after load. The civic archive does not store choices.
        CivicCrimeState.Decisions decisions = (cell, actor, cycle) -> cycle < 4
                ? new CivicCrimeState.Decision(group, 1, SECOND, CivicCrimeState.Choice.DECLINE_ASSIGNMENT, 2, cycle)
                : new CivicCrimeState.Decision(group, 1, SECOND, CivicCrimeState.Choice.LEAVE, 4, cycle);
        state.underground().bindDecisions(decisions);
        assertEquals(CivicCrimeState.Standing.DECLINED, state.underground().standing(group, SECOND, 2));
        state = CivicState.fromJson(history);
        state.underground().bindDecisions(decisions);
        assertEquals(CivicCrimeState.Standing.MEMBER, state.underground().standing(group, SECOND, 3));
        assertEquals(CivicCrimeState.Standing.LEFT, state.underground().standing(group, SECOND, 4));
        state = CivicState.fromJson(state.toJson());
        life = LifeState.fromJson(biography);
        var book = state.underground();
        assertEquals(CivicCrimeState.Standing.ORIGINAL_ROSTER, book.standing(group, SECOND, 5));
        book.bindDecisions(decisions);
        assertThrows(IllegalStateException.class, () -> book.bindDecisions((c, h, n) -> null));
        assertEquals(CivicCrimeState.Standing.LEFT, book.standing(group, SECOND, 5));
        assertTrue(book.member(SECOND), "Historical roster protects against automatic re-enrollment");
        assertFalse(book.form(contract, 0, 0, CivicCrimeState.Purpose.ROGUE, List.of(SECOND, WITNESS), 5));
        assertEquals(obligation, state.contracts().bounty(contract));
        assertEquals(prior, book.transfers().getFirst().id());
        assertFalse(book.canTransfer(prior, group, CivicCrimeState.Trade.THEFT, 1));
        assertEquals(relationship, life.relationship(HUNTER, SECOND));
        assertEquals(biography, life.toJson());
        assertEquals(history, state.toJson());
        assertTrue(state.news().isEmpty());
        // Only the original contract owner can subsequently resolve this outstanding obligation.
        state.contracts().settled(contract, CivicContractsState.Status.PAID, OFFICER, 6);
        var restored = CivicState.fromJson(state.toJson());
        assertEquals(OFFICER, restored.contracts().bounty(contract).recipient());
        assertThrows(IllegalStateException.class, () -> restored.contracts().settled(contract,
                CivicContractsState.Status.REFUNDED, null, 7));
        restored.underground().bindDecisions(decisions);
        assertEquals(CivicCrimeState.Standing.LEFT, restored.underground().standing(group, SECOND, 7));
    }

    @Test void staleOrUnrelatedEvidenceCannotConfirmParticipationAfterRestart() {
        var state = enabled();
        var group = new UUID(46, 95);
        assertTrue(state.underground().form(group, 0, 0, CivicCrimeState.Purpose.ROGUE, List.of(HUNTER, SECOND), 2));
        var book = CivicState.fromJson(state.toJson()).underground();
        var stay = CivicCrimeState.Choice.STAY;
        var unavailable = CivicCrimeState.Standing.UNVERIFIED;
        book.bindDecisions((c, h, now) -> null);
        assertEquals(unavailable, book.standing(group, SECOND, 4));
        for (var wrong : List.of(
                new CivicCrimeState.Decision(group, 2, SECOND, stay, 2, 3),
                new CivicCrimeState.Decision(group, 2, SECOND, stay, 5, 4),
                new CivicCrimeState.Decision(group, 2, SECOND, stay, 1, 4),
                new CivicCrimeState.Decision(group, 1, SECOND, stay, 2, 4),
                new CivicCrimeState.Decision(group, 2, HUNTER, stay, 2, 4),
                new CivicCrimeState.Decision(WITNESS, 2, SECOND, stay, 2, 4))) {
            var restored = CivicState.fromJson(state.toJson()).underground();
            restored.bindDecisions((c, h, now) -> wrong);
            assertEquals(unavailable, restored.standing(group, SECOND, 4));
        }
        assertEquals(unavailable, book.standing(group, WITNESS, 4));
    }

    @Test void confirmedCivicDeathOverridesStaleWillingnessWithoutFakingAnExit() {
        var state = enabled();
        var life = groupLives();
        state.observe(SECOND, false, "Hunter", 0, "E", LicenseStatus.DECEASED, 3);
        state = CivicState.fromJson(state.toJson());
        assertFalse(CivicCrimeState.willing(state, life, SECOND, 30, 65, 4));
        assertTrue(CivicCrimeState.willing(state, life, HUNTER, 30, 65, 4));
    }

    @Test void membersCanDeclineWithoutLosingTheirIdentityOrChangingTheGroup() {
        var civic = enabled();
        var life = groupLives();
        var cell = new UUID(46, 41);
        var roster = List.of(HUNTER, SECOND);
        assertTrue(civic.underground().form(cell, 0, 0, CivicCrimeState.Purpose.ROGUE, roster, 1));
        assertTrue(CivicCrimeState.willing(civic, life, HUNTER, 30, 65, 1));
        assertFalse(CivicCrimeState.willing(civic, life, SECOND, 31, 65, 1));
        assertFalse(CivicCrimeState.willing(civic, life, SECOND, 30, 64, 1));
        assertTrue(life.changeCareer(SECOND, LifeState.Career.ASSOCIATION, 2));
        civic = CivicState.fromJson(civic.toJson());
        life = LifeState.fromJson(life.toJson());
        assertFalse(CivicCrimeState.willing(civic, life, SECOND, 30, 65, 3));
        assertTrue(life.changeCareer(SECOND, LifeState.Career.HUNTER, 4));
        assertTrue(CivicCrimeState.willing(civic, life, SECOND, 30, 65, 4));
        assertTrue(civic.configure(civic.revision(), 0, civic.law(0)));
        assertFalse(CivicCrimeState.willing(CivicState.fromJson(civic.toJson()), life, SECOND, 30, 65, 5));
        assertEquals(roster, civic.underground().cell(cell).members());
        assertEquals(-1, civic.underground().cell(cell).lastAttemptCycle());
        assertNull(life.relationship(HUNTER, SECOND));
        assertTrue(civic.news().isEmpty());
    }

    @Test void onlyRecordedSevereDistrustPreventsCooperationAndLaterHelpCanRestoreIt() {
        var life = groupLives();
        var pair = List.of(HUNTER, SECOND);
        assertEquals(pair, CivicCrimeState.compatible(pair, life, 0));
        for (int i = 1; i <= 3; i++) {
            assertTrue(life.relationshipEvent(HUNTER, SECOND, LifeState.Activity.BETRAYAL, i, "witnessed_betrayal", i));
            if (i == 1) {
                assertEquals(LifeState.Bond.RIVAL, life.relationship(HUNTER, SECOND).bond());
                assertEquals(pair, CivicCrimeState.compatible(pair, life, i));
            }
        }
        life = LifeState.fromJson(life.toJson());
        var before = life.toJson();
        assertTrue(CivicCrimeState.compatible(pair, life, 3).isEmpty());
        assertEquals(List.of(HUNTER, WITNESS), CivicCrimeState.compatible(List.of(HUNTER, SECOND, WITNESS), life, 3));
        assertEquals(before, life.toJson());
        assertNull(life.relationship(WITNESS, SECOND));
        for (int i = 4; i <= 6; i++)
            assertTrue(life.relationshipEvent(SECOND, HUNTER, LifeState.Activity.RESCUE, i, "rescue", i));
        life = LifeState.fromJson(life.toJson());
        assertTrue(CivicCrimeState.compatible(pair, life, 3).isEmpty());
        assertEquals(pair, CivicCrimeState.compatible(pair, life, 6));
        assertEquals(6, life.relationship(HUNTER, SECOND).interactions());
        assertEquals(LifeState.Bond.RIVAL, life.relationship(HUNTER, SECOND).bond());
    }

    @Test void playerAndDeadMembersAreNeverVolunteersEvenWithQualifyingPriorities() {
        var civic = new CivicState();
        civic.configure(0, 1, civic.law(0));
        civic.observe(HUNTER, true, "Player", 0, "E", LicenseStatus.ACTIVE, 0);
        civic.observe(SECOND, false, "Hunter", 0, "E", LicenseStatus.ACTIVE, 0);
        var life = groupLives();
        assertTrue(life.observe(SECOND, 1, 0, 0, false, true, 0, LifeState.Routine.DECEASED));
        life = LifeState.fromJson(life.toJson());
        assertFalse(CivicCrimeState.willing(civic, life, HUNTER, 30, 65, 2));
        assertFalse(CivicCrimeState.willing(civic, life, SECOND, 30, 65, 2));
        assertFalse(CivicCrimeState.willing(civic, life, WITNESS, 30, 65, 2));
    }

    @Test void aDeclinedStudyOrTradeCannotBecomeAnOffensiveFallback() {
        var life = groupLives();
        var pair = List.of(HUNTER, SECOND);
        for (var purpose : List.of(CivicCrimeState.Purpose.SECRET_RESEARCH, CivicCrimeState.Purpose.BLACK_MARKET)) {
            var cell = new CivicCrimeState.Cell(new UUID(46, 50), 0, 0, purpose,
                    List.of(HUNTER, SECOND, WITNESS), 1, 2, 0, 0, 0);
            var declined = CivicCrimeState.proposal(pair, 3, life, 2);
            assertEquals(pair, declined.members());
            assertFalse(declined.allowsTheft(cell));
            // A missing profile alone does not prove refusal.
            assertTrue(CivicCrimeState.proposal(pair, 2, life, 2).allowsTheft(cell));
            assertFalse(CivicCrimeState.proposal(List.of(HUNTER), 1, life, 2).allowsTheft(cell));
        }
    }

    @Test void aResolvedGroupOpportunityCannotBeRecastAsAnotherActionAfterRestart() {
        var civic = enabled();
        var book = civic.underground();
        UUID cell = new UUID(46, 31), receipt = new UUID(46, 32), other = new UUID(46, 33);
        assertTrue(book.form(cell, 0, 0, CivicCrimeState.Purpose.SECRET_RESEARCH, List.of(HUNTER, SECOND), 1));
        assertTrue(book.attempt(cell, 2));
        book.transferred(new CivicCrimeState.Transfer(receipt, cell, CivicCrimeState.Trade.RESEARCH,
                HUNTER, WITNESS, null, null, 25, 2));
        book = CivicState.fromJson(civic.toJson()).underground();
        assertFalse(book.attempt(cell, 2));
        assertFalse(book.canTransfer(other, cell, CivicCrimeState.Trade.THEFT, 2));
        assertFalse(book.canTransfer(other, cell, CivicCrimeState.Trade.RESEARCH, 2));
        assertEquals(1, book.transfers().size());
        assertEquals(1, book.cell(cell).studies());
        assertEquals(0, book.cell(cell).thefts());
        assertTrue(book.attempt(cell, 3));
        assertTrue(book.canTransfer(other, cell, CivicCrimeState.Trade.RESEARCH, 3));
    }

    @Test void informationContractsAreIdempotentAndHaveNoPersonalBalanceField() {
        var state = population(); UUID id = new UUID(34,1);
        var dossier = new CivicCrimeState.Dossier(id,SECOND,OFFICER,HUNTER,1,25,"Verified public E rank.");
        assertTrue(state.underground().canDossier(id,1)); state.underground().commissioned(dossier);
        state = CivicState.fromJson(state.toJson()); assertEquals(dossier,state.underground().dossier(id));
        assertFalse(state.underground().canDossier(id,1));
        assertFalse(state.toJson().contains("marketGold")); assertFalse(state.toJson().contains("potential"));
    }
    @Test void councilsUseOnlyAvailablePublicQualifiedCandidatesAndNeverCreateLeaders() {
        var state = population(); state.observe(HUNTER,false,"Candidate",0,"S",LicenseStatus.ACTIVE,1);
        state.observe(WITNESS,false,"Hidden",0,"X",LicenseStatus.ACTIVE,1); state.conceal(WITNESS,true);
        assertTrue(state.electCouncil(0,List.of(HUNTER,WITNESS,OFFICER),1));
        assertEquals(List.of(HUNTER),state.councils().getFirst().members());
        assertFalse(state.electCouncil(0,List.of(HUNTER),2)); assertEquals(4,state.registrations().size());
    }
    @Test void actualCouncilQuorumRedirectsOneExistingInvestigatorWithoutChangingLawOrCreatingCapacity() {
        var state=enabled();UUID elder=new UUID(35,1),secondElder=new UUID(35,2),lesser=new UUID(35,3),severe=new UUID(35,4);
        state.observe(elder,false,"Council one",0,"S",LicenseStatus.ACTIVE,0);state.observe(secondElder,false,"Council two",0,"SS",LicenseStatus.ACTIVE,0);
        state.electCouncil(0,List.of(elder,secondElder),1);Law policy=state.law(0);
        state.report(lesser,HUNTER,0,Offense.UNLICENSED_POWER,WITNESS,Source.VERIFIED,1);
        state.report(severe,SECOND,0,Offense.KILLING,WITNESS,Source.VERIFIED,1);
        assertFalse(state.deliberate(0,Set.of(elder),Set.of(OFFICER),2));
        assertFalse(state.deliberate(0,Set.of(elder,secondElder),Set.of(),2));
        assertTrue(state.deliberate(0,Set.of(elder,secondElder),Set.of(OFFICER),2));
        assertEquals(1,state.investigate(2,Set.of(OFFICER),1));
        assertEquals(CaseStatus.WARRANT,state.investigation(severe).status());assertEquals(CaseStatus.REPORTED,state.investigation(lesser).status());
        assertEquals(policy,state.law(0));assertEquals(1,state.directives().size());
        var reports=state.news().stream().filter(n->n.topic()==Topic.COUNCIL).toList();
        assertEquals(1,reports.size());assertTrue(reports.getFirst().verified());
        assertFalse(reports.getFirst().detail().contains(severe.toString()));
        state=CivicState.fromJson(state.toJson());assertFalse(state.deliberate(0,Set.of(elder,secondElder),Set.of(OFFICER),2));
        assertEquals(1,state.news().stream().filter(n->n.topic()==Topic.COUNCIL).count());
    }
    @Test void nationalServiceAwardRequiresDisclosedOutcomesAndAvailableCouncilQuorum() {
        var state=new CivicState();var countries=new CountryState(316,new CountryConfig(2,4096,1));
        var city=countries.country(0).cities().getFirst();
        UUID hunter=new UUID(800,1),first=new UUID(800,2),second=new UUID(800,3);
        for(UUID id:List.of(hunter,first,second)){
            state.observe(id,false,"Hunter "+id.getLeastSignificantBits(),0,"S",LicenseStatus.ACTIVE,0);
            countries.enroll(id,false,"Test",city.x(),city.z(),true,null,0);
        }
        state.electCouncil(0,List.of(first,second),1);
        for(int i=0;i<40;i++)assertTrue(state.achievement(new UUID(801,i),hunter,0,Topic.RAID_SUCCESS,2,true));
        for(int i=0;i<8;i++)assertTrue(state.achievement(new UUID(802,i),hunter,0,Topic.RESCUE,3,true));
        assertFalse(state.recognizeNationalService(countries,0,Set.of(hunter),Set.of(first,second),14));
        assertFalse(state.recognizeNationalService(countries,0,Set.of(hunter),Set.of(first),28));
        state.conceal(hunter,true);
        assertFalse(state.recognizeNationalService(countries,0,Set.of(hunter),Set.of(first,second),28));
        state.conceal(hunter,false);
        assertTrue(state.recognizeNationalService(countries,0,Set.of(hunter),Set.of(first,second),28));
        assertEquals("S",state.registration(hunter).rank());
        assertEquals("National-level recognized Hunter",state.title(state.registration(hunter)));
        var restored=CivicState.fromJson(state.toJson());
        assertEquals(state.nationalAward(hunter),restored.nationalAward(hunter));
        assertFalse(restored.recognizeNationalService(countries,0,Set.of(hunter),Set.of(first,second),42));
        restored.conceal(hunter,true);
        assertNotEquals("National-level recognized Hunter",restored.title(restored.registration(hunter)));
        assertFalse(restored.publicProfiles(0,128).stream().anyMatch(p->p.id().equals(hunter)));
        var corrupted=JsonParser.parseString(state.toJson()).getAsJsonObject();
        corrupted.getAsJsonArray("nationalAwards").get(0).getAsJsonObject().addProperty("clears",41);
        assertThrows(IllegalArgumentException.class,()->CivicState.fromJson(corrupted.toString()));
    }

    @Test void bilateralRecognitionNeedsReciprocalAidQuorumsAndNeverOverwritesExplicitDecisions() {
        var state = new CivicState();
        var countries = new CountryState(316, new CountryConfig(2,4096,1));
        var delegates = new java.util.LinkedHashSet<UUID>();
        for (int country = 0; country < 2; country++) {
            var voters = new ArrayList<UUID>();
            var capital = countries.country(country).cities().getFirst();
            for (int i = 0; i < 2; i++) {
                UUID id = new UUID(316 + country, i + 1);
                state.observe(id,false,"Council delegate " + country + "-" + i,country,"S",LicenseStatus.ACTIVE,1);
                countries.enroll(id,false,"Test",capital.x(),capital.z(),true,null,1);
                voters.add(id); delegates.add(id);
            }
            assertTrue(state.electCouncil(country,voters,1));
        }
        assertTrue(countries.recordResponse(new UUID(317,1),0,1,2,true));
        assertTrue(countries.recordResponse(new UUID(317,2),0,1,3,true));
        assertTrue(countries.recordResponse(new UUID(317,3),0,1,4,true));
        assertEquals(CountryModel.Relation.COOPERATIVE,countries.relation(0,1));
        assertFalse(state.holdRecognitionSummit(countries,delegates,14),"One-sided aid is not reciprocal consent");
        assertTrue(countries.recordResponse(new UUID(317,4),1,0,5,true));
        assertFalse(state.holdRecognitionSummit(countries,Set.of(delegates.getFirst()),14));
        assertFalse(state.holdRecognitionSummit(countries,delegates,13));
        var explicit=CivicState.fromJson(state.toJson());explicit.recognize(explicit.revision(),0,1,false);
        assertFalse(explicit.holdRecognitionSummit(countries,delegates,14));
        assertFalse(explicit.licenseRecognized(0,1,countries));
        assertTrue(state.holdRecognitionSummit(countries,delegates,14));
        assertEquals(2,state.recognitions().size());assertEquals(1,state.revision());
        assertEquals(1,state.news().stream().filter(n->n.topic()==Topic.COUNCIL).count());
        var restored=CivicState.fromJson(state.toJson());
        assertFalse(restored.holdRecognitionSummit(countries,delegates,14));
        assertEquals(state.toJson(),restored.toJson());
        countries.diplomacy(0,1,CountryModel.Relation.CLOSED);
        assertFalse(restored.licenseRecognized(0,1,countries),"An agreement cannot open a closed border");
    }

    @Test void fundedInvestigationEscrowCannotSettleOrRefundTwiceAfterReload() {
        var state=enabled();UUID event=new UUID(36,1),contract=new UUID(36,2);
        state.report(event,HUNTER,0,Offense.THEFT,WITNESS,Source.REPORT,1);
        assertTrue(state.contracts().canFund(contract,1));
        state.contracts().funded(new CivicContractsState.Bounty(contract,WITNESS,event,75,1,CivicContractsState.Status.OPEN,null,-1));
        state.contracts().settled(contract,CivicContractsState.Status.PAID,OFFICER,2);
        var restored=CivicState.fromJson(state.toJson());
        assertFalse(restored.contracts().canFund(contract,2));assertEquals(75,restored.contracts().bounty(contract).amount());
        assertThrows(IllegalStateException.class,() -> restored.contracts().settled(contract,CivicContractsState.Status.REFUNDED,null,3));
        assertTrue(restored.news().isEmpty());
    }
    @Test void reopenedDismissalRejectsStaleRulingsAndEvidenceAfterRestart() {
        var state = enabled();
        UUID event = new UUID(37, 2);
        assertTrue(state.report(event, HUNTER, 0, Offense.THEFT, WITNESS, Source.WITNESS, 1));
        assertTrue(state.resolve(event, true, 3));
        assertTrue(state.reopen(event, 8));
        state = CivicState.fromJson(state.toJson());
        var saved = state.toJson();
        assertFalse(state.resolve(event, true, 3));
        assertFalse(state.report(event, HUNTER, 0, Offense.THEFT, SECOND, Source.WITNESS, 4));
        assertEquals(0, state.investigate(5, Set.of(OFFICER), 1));
        assertEquals(saved, state.toJson());
        assertTrue(state.report(event, HUNTER, 0, Offense.THEFT, SECOND, Source.WITNESS, 8));
        assertEquals(1, state.investigate(9, Set.of(OFFICER), 1));
        assertTrue(state.wanted(HUNTER, 0, null, 9));
    }

    @Test void aClosedTheftDisputeCannotReinstateSanctionsOrEarnAnotherReward() {
        var state = enabled();
        UUID event = new UUID(37, 3), contract = new UUID(37, 4);
        assertTrue(state.achievement(new UUID(37, 5), HUNTER, 0, Topic.RESCUE, 1, true));
        var publicRecord = state.publicProfile(HUNTER).orElseThrow();
        assertTrue(state.conceal(HUNTER, true));
        assertTrue(state.report(event, HUNTER, 0, Offense.THEFT, WITNESS, Source.WITNESS, 2));
        state.contracts().funded(new CivicContractsState.Bounty(contract, WITNESS, event, 75, 2,
                CivicContractsState.Status.OPEN, null, -1));
        assertEquals(1, state.investigate(3, Set.of(OFFICER), 1));
        assertFalse(state.wanted(HUNTER, 0, null, 3));
        assertEquals(OFFICER, state.investigation(event).investigator());
        state.contracts().settled(contract, CivicContractsState.Status.PAID, OFFICER, 3);
        assertTrue(state.report(event, HUNTER, 0, Offense.THEFT, SECOND, Source.WITNESS, 4));
        assertEquals(1, state.investigate(5, Set.of(OFFICER), 1));
        state = CivicState.fromJson(state.toJson());
        assertFalse(state.authorize(HUNTER, 0, null, false, 5).allowed());
        assertTrue(state.resolve(event, true, 6));
        var restored = CivicState.fromJson(state.toJson());
        var saved = restored.toJson();
        assertTrue(restored.authorize(HUNTER, 0, null, false, 7).allowed());
        assertFalse(restored.resolve(event, false, 7));
        assertFalse(restored.report(event, HUNTER, 0, Offense.THEFT, SECOND, Source.VERIFIED, 4));
        assertEquals(0, restored.investigate(7, Set.of(OFFICER), 1));
        assertThrows(IllegalStateException.class, () -> restored.contracts().settled(contract,
                CivicContractsState.Status.PAID, SECOND, 7));
        assertEquals(OFFICER, restored.contracts().bounty(contract).recipient());
        for (var topic : List.of(Topic.WARRANT, Topic.CASE_RESOLVED)) {
            var notices = restored.news().stream().filter(n -> n.topic() == topic).toList();
            assertEquals(1, notices.size());
            assertTrue(notices.getFirst().anonymous());
            assertEquals("Anonymous Hunter", notices.getFirst().name());
        }
        assertEquals(saved, restored.toJson());
        assertTrue(restored.conceal(HUNTER, false));
        assertEquals(publicRecord, restored.publicProfile(HUNTER).orElseThrow());
    }

    @Test void exposureCanOnlyReopenTheDismissalForItsOwnPayment() {
        UUID event = new UUID(37, 6), payment = new UUID(37, 7);
        for (boolean superseded : new boolean[]{false, true}) {
            var state = enabled();
            assertTrue(state.assignStaff(0, Department.INVESTIGATIONS, SECOND));
            assertTrue(state.report(event, HUNTER, 0, Offense.THEFT, WITNESS, Source.WITNESS, 1));
            assertTrue(state.resolve(event, true, 2));
            state.contracts().bribed(new CivicContractsState.Bribe(payment, HUNTER, OFFICER, event,
                    200, 2, List.of(WITNESS), false));
            var officialCase = CivicState.derived(payment, "bribed_official", 2);
            assertTrue(state.report(officialCase, OFFICER, 0, Offense.BRIBERY, WITNESS, Source.VERIFIED, 2));
            assertEquals(1, state.investigate(3, Set.of(SECOND), 1));
            if (superseded) {
                assertTrue(state.reopen(event, 4));
                assertTrue(state.resolve(event, true, 5));
            }
            state = CivicState.fromJson(state.toJson());
            state.configure(state.revision(), 0, state.law(0));
            var paused = state.toJson();
            state.reviewCoverUps(6);
            assertEquals(paused, state.toJson());
            state.configure(state.revision(), 1, state.law(0));
            state.reviewCoverUps(7);
            var result = state.investigation(event);
            assertEquals(superseded ? CaseStatus.DISMISSED : CaseStatus.REPORTED, result.status());
            assertEquals(superseded ? 5 : 7, result.reviewedCycle());
            assertEquals(!superseded, result.awaitingWork());
            assertTrue(state.contracts().bribes().getFirst().exposed());
            assertTrue(state.offices().stream().noneMatch(o -> o.staff().contains(OFFICER)));
            state = CivicState.fromJson(state.toJson());
            var saved = state.toJson();
            state.reviewCoverUps(8);
            assertEquals(saved, state.toJson());
        }
    }

    @Test void concealmentProtectsCaseIdentitiesWithoutCancellingEnforcement() {
        var state = enabled();
        UUID event = new UUID(37, 8);
        assertTrue(state.report(event, HUNTER, 0, Offense.THEFT, WITNESS, Source.VERIFIED, 1));
        assertEquals(1, state.investigate(2, Set.of(OFFICER), 1));
        assertTrue(state.identifiableInCase(HUNTER, WITNESS, false));
        assertTrue(state.conceal(HUNTER, true));
        state = CivicState.fromJson(state.toJson());
        assertFalse(state.identifiableInCase(HUNTER, WITNESS, false));
        assertTrue(state.identifiableInCase(HUNTER, HUNTER, false));
        assertTrue(state.identifiableInCase(HUNTER, SECOND, true));
        assertTrue(state.wanted(HUNTER, 0, null, 2));
        assertTrue(state.resolve(event, true, 3));
        assertFalse(state.wanted(HUNTER, 0, null, 3));
        assertFalse(state.identifiableInCase(HUNTER, WITNESS, false));
    }

    @Test void exposedCoverUpReopensExistingEvidenceWithoutCreatingAnotherOriginalCrime() {
        var state=enabled();UUID event=new UUID(37,1);
        state.report(event,HUNTER,0,Offense.THEFT,WITNESS,Source.VERIFIED,1);state.resolve(event,true,2);
        var evidence=state.investigation(event).evidence();assertTrue(state.reopen(event,3));
        assertEquals(1,state.investigations().size());assertEquals(evidence,state.investigation(event).evidence());
        state.investigate(4,Set.of(OFFICER),1);assertEquals(CaseStatus.WARRANT,state.investigation(event).status());
    }
    @Test void raidChallengeUsesOnlyFutureNativeOutcomesAndAwardsOneRecordedTitleAfterRestart(){
        var state=population();state.competitions(0,true);UUID id=new UUID(38,1);
        assertTrue(state.competitions().start(new CivicCompetitionState.Challenge(id,HUNTER,SECOND,0,1,8,
                100,90,200,120,CivicCompetitionState.Status.OPEN,0,0,null,-1)));
        assertNull(state.competitions().finish(id,7,102,92,201,121,true));
        var outcome=state.competitions().finish(id,8,102,92,201,121,true);
        assertEquals(HUNTER,outcome.winner());assertEquals(2,outcome.firstClears());assertEquals(1,outcome.secondClears());
        assertEquals("Raid Circuit Winner",state.title(state.registration(HUNTER)));
        state=CivicState.fromJson(state.toJson());assertEquals(1,state.competitions().wins(HUNTER));
        assertNull(state.competitions().finish(id,9,103,93,201,121,true));assertEquals(1,state.competitions().wins(HUNTER));
    }
    @Test void challengeCannotChooseWinnerFromHistoricalPowerMissingActivityOrChangedCounters(){
        for(int scenario=0;scenario<3;scenario++){
            var state=population();state.competitions(0,true);UUID id=new UUID(39,scenario+1);
            state.competitions().start(new CivicCompetitionState.Challenge(id,HUNTER,SECOND,0,1,8,100,90,200,120,CivicCompetitionState.Status.OPEN,0,0,null,-1));
            var outcome=state.competitions().finish(id,8,scenario==1?90:101,scenario==1?80:91,scenario==0?200:201,scenario==0?120:121,scenario!=2);
            assertEquals(CivicCompetitionState.Status.CANCELLED,outcome.status());assertNull(outcome.winner());assertEquals(0,state.competitions().wins(HUNTER));
        }
    }
    @Test void challengeParticipantsAndPolicyAreBoundedAndNoActivityDrawIsNotACompetition(){
        var state=population();UUID id=new UUID(40,1);
        var challenge=new CivicCompetitionState.Challenge(id,HUNTER,SECOND,0,1,8,0,0,0,0,CivicCompetitionState.Status.OPEN,0,0,null,-1);
        assertFalse(state.competitions().start(challenge));state.competitions(0,true);assertTrue(state.competitions().start(challenge));
        assertFalse(state.competitions().start(new CivicCompetitionState.Challenge(new UUID(40,2),HUNTER,WITNESS,0,1,8,0,0,0,0,CivicCompetitionState.Status.OPEN,0,0,null,-1)));
        assertEquals(CivicCompetitionState.Status.CANCELLED,state.competitions().finish(id,8,0,0,0,0,true).status());
        assertEquals(0,state.competitions().wins(HUNTER));
    }
    private static CivicState population() {
        var state = new CivicState();
        for (UUID id : List.of(HUNTER,WITNESS,OFFICER,SECOND)) state.observe(id,false,"Hunter " + id.getLeastSignificantBits(),0,"E",LicenseStatus.ACTIVE,0);
        return state;
    }
    private static CivicState enabled() {
        var state = population(); state.configure(0,1,state.law(0)); state.assignStaff(0,Department.INVESTIGATIONS,OFFICER); return state;
    }
}
