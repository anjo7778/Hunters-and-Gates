import com.huntersandgates.history.*;
import java.util.*;
import static com.huntersandgates.history.WorldChronicle.*;
import static com.huntersandgates.history.StoryObjectives.*;

public final class CityWorkSmoke {
    static UUID id(int n){return new UUID(3179,n);}
    static void check(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
    public static void main(String[] args){
        UUID region=id(1),player=id(2),other=id(3),incident=id(4),job=id(5),proof=id(6);
        var h=WorldChronicle.existingWorld(42,10,Era.ESTABLISHED,List.of(region));
        UUID root=CityChronicleSource.rootId(incident,CityChronicleSource.IncidentType.FIRE);
        CityChronicleSource.incident(h,incident,region,CityChronicleSource.IncidentType.FIRE,
                CityChronicleSource.Stage.EVACUATING,false,11);
        check(StoryObjectives.cityWorkReceipt(h,player,root,Type.CIVILIAN_AID,proof,11).isEmpty(),"Cannot credit before acceptance");
        check(StoryObjectives.accept(h,player,root,Type.RECONSTRUCTION,11)==Result.MISSING_CAUSE,"Wrong source kind");
        check(StoryObjectives.accept(h,player,root,Type.CIVILIAN_AID,11)==Result.ADDED,"Actual city context");
        check(StoryObjectives.surveyed(h,player,root,Type.CIVILIAN_AID,proof,12)==Result.CONFLICT,"Monster survey cannot complete city work");
        check(StoryObjectives.cityWorkReceipt(h,other,root,Type.CIVILIAN_AID,proof,12).isEmpty(),"Private actor isolation");
        check(StoryObjectives.cityWorkReceipt(h,player,root,Type.CIVILIAN_AID,proof,10).isEmpty(),"No pre-acceptance work");
        var receipt=StoryObjectives.cityWorkReceipt(h,player,root,Type.CIVILIAN_AID,proof,12).orElseThrow();
        check(StoryObjectives.status(h,player,root,Type.CIVILIAN_AID)==Status.ACCEPTED,"Preflight is not actual work");
        check(h.observe(receipt)==Result.ADDED&&StoryObjectives.cityWorked(h,player,root,Type.CIVILIAN_AID,proof,12)==Result.CONFLICT,"One committed contribution");
        UUID repair=CityChronicleSource.identity(job,Kind.CITY_REPAIR_NEEDED);
        check(StoryObjectives.accept(h,player,repair,Type.RECONSTRUCTION,12)==Result.MISSING_CAUSE,"No fabricated repair");
        check(CityChronicleSource.repairNeeded(h,job,region,12).changed(),"Verified actual damage");
        check(StoryObjectives.accept(h,player,repair,Type.RECONSTRUCTION,12)==Result.ADDED,"Accept exact repair");
        check(StoryObjectives.abandon(h,player,repair,Type.RECONSTRUCTION,13)==Result.ADDED,"Can abandon");
        check(StoryObjectives.cityWorkReceipt(h,player,repair,Type.RECONSTRUCTION,proof,13).isEmpty(),"Abandoned cannot complete");
        check(StoryObjectives.accept(h,other,repair,Type.RECONSTRUCTION,13)==Result.ADDED,"Other independent actor");
        check(StoryObjectives.cityWorked(h,other,repair,Type.RECONSTRUCTION,id(7),14)==Result.ADDED,"Verified reconstruction contribution");
        h=ChronicleCodec.decode(ChronicleCodec.encode(h));
        check(StoryObjectives.status(h,player,root,Type.CIVILIAN_AID)==Status.COMPLETED&&
                StoryObjectives.status(h,other,repair,Type.RECONSTRUCTION)==Status.COMPLETED&&
                StoryObjectives.status(h,player,repair,Type.RECONSTRUCTION)==Status.ABANDONED,"Private states persist");
        check(h.publicPage(0,128).stream().noneMatch(e->e.kind().name().startsWith("STORY_")),"Private work not public");
        check(StoryObjectives.journal(h,other,8).size()==1&&StoryObjectives.journal(h,player,8).size()==2,"Personal journal isolation");
        // Exactly two free records suffice for acceptance and one completion.
        var capacity=WorldChronicle.existingWorld(42,10,Era.ESTABLISHED,List.of(region));
        CityChronicleSource.incident(capacity,incident,region,CityChronicleSource.IncidentType.FIRE,
                CityChronicleSource.Stage.EVACUATING,false,11);
        for(int i=0;capacity.archivedCount()<MAX_EVENTS-2;i++){
            check(capacity.observe(new Event(new UUID(31790,i),12,region,Kind.MONSTER_CONTAINMENT_OBSERVED,
                    Origin.COMMITTED,Visibility.PUBLIC,List.of(),List.of()))==Result.ADDED,"Fill remaining archive");
        }
        check(hasArchiveSpace(capacity,2)&&!hasArchiveSpace(capacity,3),"Exact two-record budget");
        check(StoryObjectives.accept(capacity,player,root,Type.CIVILIAN_AID,12)==Result.ADDED,"Last viable aid acceptance");
        check(hasArchiveSpace(capacity,1)&&!hasArchiveSpace(capacity,2),"One completion slot");
        check(StoryObjectives.cityWorked(capacity,player,root,Type.CIVILIAN_AID,proof,12)==Result.ADDED,"Last viable contribution");
        check(!hasArchiveSpace(capacity,1),"No more records");
        check(StoryObjectives.cityWorkReceipt(capacity,player,root,Type.CIVILIAN_AID,proof,12).isEmpty(),"Full archive denies work preflight");
        System.out.println("City work smoke passed: actual source kinds, explicit acceptance, no early credit, private replay and reload");
    }
}
