package com.huntersandgates.society.civic;

import com.google.gson.JsonParser;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.society.civic.CivicState.*;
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
