package com.huntersandgates.citylife;

import com.google.gson.JsonParser;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.citylife.DistrictSurveyCapture.*;
import com.huntersandgates.citylife.ImportedPremises.Site;
import com.huntersandgates.citylife.PremisesProof.Column;
import com.huntersandgates.citylife.PremisesProof.Counter;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DistrictSurveyCaptureTest implements DistrictSurveyCapture.Source {
    private static final String PLAN="a".repeat(64);
    private static Position p(int x,int z){return new Position(x,70,z);}
    private static Site site(String name,FacilityKind kind,int x,int z) {
        return new Site(name,"1",kind,"Central",p(x,z),List.of(p(0,0),p(x,z),p(2*x,2*z)));
    }
    final Site office=site("office",FacilityKind.ASSOCIATION,1,0);
    final Site cafe=site("cafe",FacilityKind.RESTAURANT,0,-1);
    final Site clinic=site("clinic",FacilityKind.HOSPITAL,0,1);
    final Site hotel=new Site("hotel","1",FacilityKind.HOTEL,"Central",p(-1,0),
            List.of(p(0,0),p(-1,0),p(-2,0),p(-3,0),p(-4,0)));
    final ImportedRoom room=new ImportedRoom(p(-6,0),new Position(-4,72,2),p(-3,0),p(-5,0),p(-6,0));
    final ImportedPremises index=make(List.of(office,cafe,clinic,hotel));
    final Map<Position,Mark> marks=new HashMap<>();
    final TreeMap<String,Target> targets=new TreeMap<>();
    final Set<Position> reads=new HashSet<>();
    boolean replaced,changed,badOffice,missingLectern;
    Position unloaded;
    private ImportedPremises make(List<Site> list){return new ImportedPremises(PLAN,"hg:fixture","block",0,0,list);}
    DistrictSurveyCaptureTest(){
        index.sites().forEach((id,s)->{
            for (var pos:s.route()) marks.put(pos,new Mark(pos.equals(p(0,0)),false));
            targets.put(id,s==hotel ? new Target(null,room,null) : new Target(
                    s==office?p(3,0):s==clinic?p(0,3):p(0,-3),null,s==office?"f/0/0/association/1":null));
        });
    }
    Request request(ImportedPremises i) {
        try {
            String hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(i.encode().getBytes(StandardCharsets.UTF_8)));
            return new Request(i.districtId(),i.encode(),hash,marks,targets);
        } catch (NoSuchAlgorithmException e) {throw new AssertionError(e);}
    }
    public boolean current(){return !changed || reads.isEmpty();}
    public Office office(String site,String key){
        return new Office(site,key,office.kind(),0,badOffice?1:0,office.entrance(),p(3,0));
    }
    public Column column(String site,Position pos,Mark mark){
        assertTrue(reads.add(pos),"A shared sidewalk must be read once");
        if (pos.equals(unloaded))return null;
        boolean door=pos.equals(room.door())||index.sites().values().stream().anyMatch(s->s.entrance().equals(pos));
        return new Column(replaced && pos.equals(p(0,0))?"changed":"stone",door?"door":"air",mark.sidewalk(),mark.reviewedUpperFloor());
    }
    public Counter counter(String id,Position pos){
        return new Counter(pos,"stone",pos.equals(p(3,0))?(missingLectern?"air":"minecraft:lectern[]"):pos.equals(p(0,3))?"glass":"wood","air");
    }
    Observations runCapture(){return DistrictSurveyCapture.capture(request(index),PLAN,PLAN,this);}
    @Test void stableOrderedRowsWithOneReadPerSharedCell() {
        var result=runCapture();
        assertEquals(marks.keySet(),reads);
        assertEquals(1,result.offices().size());
        var rows=JsonParser.parseString(result.rowsJson()).getAsJsonArray();
        assertEquals(4,rows.size());
        for (var element:rows){
            var row=element.getAsJsonObject();
            var id=row.get("id").getAsString();
            assertEquals(index.singleSite(id).encode(),row.get("json").getAsString());
            assertEquals(index.sites().get(id).route().size(),row.getAsJsonArray("columns").size());
        }
        reads.clear();
        assertEquals(result,runCapture());
    }
    @Test void rejectSavedGenerationMismatchAndMissingOfficeBeforeReadingCells(){
        assertThrows(IllegalArgumentException.class,()->DistrictSurveyCapture.capture(request(index),PLAN,"b".repeat(64),this));
        var message=assertThrows(IllegalArgumentException.class,()->DistrictSurveyCapture.capture(
                request(make(List.of(cafe,clinic,hotel))),PLAN,PLAN,this)).getMessage();
        assertTrue(message.contains("ASSOCIATION"));
        assertTrue(reads.isEmpty());
    }
    @Test void wrongCityOrMissingPublicStartCannotSupplyTheOffice(){
        badOffice=true;
        assertTrue(assertThrows(IllegalArgumentException.class,this::runCapture).getMessage().contains("f/0/0/association/1"));
        badOffice=false;
        marks.remove(p(0,0));
        assertThrows(IllegalArgumentException.class,this::runCapture);
        assertTrue(reads.isEmpty());
    }
    @Test void unloadedRouteOrAbsentLecternCannotProducePartialRows(){
        unloaded=p(0,-2);
        assertTrue(assertThrows(IllegalStateException.class,this::runCapture).getMessage().contains("cafe"));
        unloaded=null;
        reads.clear();
        missingLectern=true;
        assertTrue(assertThrows(IllegalStateException.class,this::runCapture).getMessage().contains("lectern"));
    }
    @Test void generationChangedDuringCaptureDiscardsTheResult(){
        changed=true;
        assertTrue(assertThrows(IllegalStateException.class,this::runCapture).getMessage().contains("Generation changed"));
    }

    @Test void visitsInDifferentChunksCanResumeAfterAnUnavailableCell() {
        var visits=new DistrictSurveyCapture(request(index),PLAN,PLAN,this);
        var ids=new ArrayList<>(targets.keySet());
        Collections.reverse(ids);
        for (var id:ids) {
            reads.clear();
            unloaded=index.sites().get(id).destination();
            assertThrows(IllegalStateException.class,()->visits.visit(id));
            assertThrows(IllegalStateException.class,visits::finish);
            reads.clear();
            unloaded=null;
            visits.visit(id);
            assertEquals(new HashSet<>(index.sites().get(id).route()),reads);
            assertThrows(IllegalArgumentException.class,()->visits.visit(id));
        }
        var captured=visits.finish();
        reads.clear();
        assertEquals(runCapture(),captured);
    }

    @Test void conflictBetweenVisitsInvalidatesTheEntireBatchEvenIfTheBlockIsRestored() {
        var visits=new DistrictSurveyCapture(request(index),PLAN,PLAN,this);
        visits.visit(targets.firstKey());
        reads.clear();replaced=true;
        var failure=assertThrows(IllegalStateException.class,()->visits.visit(targets.lastKey()));
        assertTrue(failure.getMessage().contains("Shared route changed"));
        replaced=false;
        assertThrows(IllegalStateException.class,()->visits.visit(targets.lastKey()));
        assertThrows(IllegalStateException.class,visits::finish);
    }

    @Test void sameFingerprintDoesNotAuthorizeContinuingOnAnotherGeneration() {
        var visits=new DistrictSurveyCapture(request(index),PLAN,PLAN,this);
        visits.visit(targets.firstKey());
        changed=true;
        assertThrows(IllegalStateException.class,()->visits.visit(targets.lastKey()));
        changed=false;
        assertThrows(IllegalStateException.class,visits::finish);
    }

    private static final String REVIEW="b".repeat(64);
    private static final String ORIGINAL="f/0/0/association/1";

    private DistrictSurveyCapture complete(ImportedPremises district) {
        var visits=new DistrictSurveyCapture(request(district),PLAN,PLAN,this);
        for (var id:targets.keySet()) {
            reads.clear();
            visits.visit(id);
        }
        return visits;
    }
    // Synthetic identities test only manifest matching. They cannot pass the physical installer.
    private InstalledCounters.Pin pin(ImportedPremises district) {
        var sites=new HashMap<String,String>();
        for (var id:district.sites().keySet()) sites.put(id,"c".repeat(64));
        return new InstalledCounters.Pin(request(district).indexSha256(),REVIEW,sites);
    }
    private InstalledInstitutions.Binding binding(String name,FacilityKind kind,String digest) {
        return new InstalledInstitutions.Binding(name,ORIGINAL,kind,digest);
    }
    @Test void onlyTheReservedOfficeWithSameKindAndReviewCanAdvance(){
        var captured=complete(index);
        var id=captured.originalOffices().getFirst().site();
        var pins=Map.of(index.districtId(),pin(index));
        var rows=Map.of(index.districtId(),captured);
        var original=binding(id,FacilityKind.ASSOCIATION,REVIEW);
        var manifest=InstalledInstitutions.index(List.of(original));
        assertDoesNotThrow(()->InstalledInstitutions.verifyReservations(PLAN,manifest,pins,rows));
        for (var wrong:List.of(binding(id,FacilityKind.GUILD_HQ,REVIEW),binding(id+"-wrong",FacilityKind.ASSOCIATION,REVIEW),
                binding(id,FacilityKind.ASSOCIATION,PLAN),new InstalledInstitutions.Binding(id,"other",FacilityKind.ASSOCIATION,REVIEW))) {
            var swapped=InstalledInstitutions.index(List.of(wrong));
            assertThrows(IllegalArgumentException.class,()->InstalledInstitutions.verifyReservations(PLAN,swapped,pins,rows));
        }
        var extra=new InstalledInstitutions.Binding("another","second",FacilityKind.WORKSHOP,REVIEW);
        var over=InstalledInstitutions.index(List.of(original,extra));
        var refusal=assertThrows(IllegalArgumentException.class,()->InstalledInstitutions.verifyReservations(PLAN,over,pins,rows));
        assertTrue(refusal.getMessage().contains("second"));
        assertEquals(Map.of(ORIGINAL,original),manifest);
    }
    @Test void rejectMissingDistrictSiteAndSubstitutedIndex(){
        var captured=complete(index);
        var id=captured.originalOffices().getFirst().site();
        var manifest=Map.of(ORIGINAL,binding(id,FacilityKind.ASSOCIATION,REVIEW));
        var rows=Map.of(index.districtId(),captured);
        var proof=pin(index);
        var pins=Map.of(index.districtId(),proof);
        assertThrows(IllegalArgumentException.class,()->InstalledInstitutions.verifyReservations(PLAN,manifest,pins,Map.of()));
        assertThrows(IllegalArgumentException.class,()->InstalledInstitutions.verifyReservations(REVIEW,manifest,pins,rows));
        assertThrows(IllegalArgumentException.class,()->InstalledInstitutions.verifyReservations(PLAN,manifest,
                Map.of("renamed",proof),Map.of("renamed",captured)));
        for (var wrong:List.of(new InstalledCounters.Pin(PLAN,REVIEW,proof.siteDigests()),
                new InstalledCounters.Pin(proof.indexSha256(),REVIEW,Map.of(id,REVIEW))))
            assertThrows(IllegalArgumentException.class,()->InstalledInstitutions.verifyReservations(PLAN,manifest,
                    Map.of(index.districtId(),wrong),rows));
    }
    @Test void requireEntireVisitOnCurrentWorldEvenWithCorrectReservation(){
        var captured=new DistrictSurveyCapture(request(index),PLAN,PLAN,this);
        var id=captured.originalOffices().getFirst().site();
        var manifest=Map.of(ORIGINAL,binding(id,FacilityKind.ASSOCIATION,REVIEW));
        var rows=Map.of(index.districtId(),captured);
        var pins=Map.of(index.districtId(),pin(index));
        captured.visit(id);
        assertThrows(IllegalStateException.class,()->InstalledInstitutions.verifyReservations(PLAN,manifest,pins,rows));
        for (var key:targets.keySet()) if (!id.equals(key)) { reads.clear();captured.visit(key); }
        InstalledInstitutions.verifyReservations(PLAN,manifest,pins,rows);
        changed=true;
        assertThrows(IllegalStateException.class,()->InstalledInstitutions.verifyReservations(PLAN,manifest,pins,rows));
        changed=false;
        assertThrows(IllegalStateException.class,()->InstalledInstitutions.verifyReservations(PLAN,manifest,pins,rows));
    }
}
