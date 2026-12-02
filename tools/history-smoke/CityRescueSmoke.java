import com.huntersandgates.history.*;
import java.util.*;
import static com.huntersandgates.history.WorldChronicle.*;
import static com.huntersandgates.history.StoryObjectives.*;

public final class CityRescueSmoke {
    static UUID id(int n){return new UUID(3180,n);}
    static void check(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
    public static void main(String[] args){
        var h=WorldChronicle.existingWorld(42,10,Era.ESTABLISHED,List.of(id(1)));
        UUID region=id(1),player=id(2),other=id(3),incident=id(4),civilian=id(5),trip=id(6);
        UUID root=CityChronicleSource.rootId(incident,CityChronicleSource.IncidentType.GATE_BREAK);
        CityChronicleSource.incident(h,incident,region,CityChronicleSource.IncidentType.GATE_BREAK,
                CityChronicleSource.Stage.EVACUATING,false,11);
        Type type=Type.CIVILIAN_RESCUE;
        var claim=new RescueTicket(civilian,trip,StoryObjectives.rescueDestination("f/0/0/hospital/0"));
        check(StoryObjectives.rescueDispatched(h,player,root,claim,11)==Result.CONFLICT,"No booking claim before acceptance");
        check(StoryObjectives.accept(h,player,root,type,11)==Result.ADDED,"Accept actual city emergency context");
        check(StoryObjectives.rescueArrived(h,player,root,claim,12)==Result.CONFLICT,"No arrival without booked journey");
        check(StoryObjectives.cityWorked(h,player,root,type,trip,12)==Result.CONFLICT,"Ordinary contribution cannot complete rescue");
        check(StoryObjectives.rescueDispatched(h,player,root,claim,12)==Result.ADDED,"Bind actual trip, civilian and destination");
        check(StoryObjectives.status(h,player,root,type)==Status.DISPATCHED,"Booking is not successful evacuation");
        check(StoryObjectives.rescueDispatched(h,player,root,claim,12)==Result.CONFLICT,"Duplicate dispatch");
        check(StoryObjectives.rescueArrived(h,other,root,claim,13)==Result.CONFLICT,"Cannot claim another actor's booking");
        check(StoryObjectives.rescueArrived(h,player,root,new RescueTicket(civilian,id(7),claim.destination()),13)==Result.CONFLICT,"Wrong ticket");
        check(StoryObjectives.rescueArrived(h,player,root,new RescueTicket(id(8),trip,claim.destination()),13)==Result.CONFLICT,"Wrong civilian");
        check(StoryObjectives.rescueArrived(h,player,root,new RescueTicket(civilian,trip,StoryObjectives.rescueDestination("other")),13)==Result.CONFLICT,"Wrong destination");
        h=ChronicleCodec.decode(ChronicleCodec.encode(h));
        check(StoryObjectives.rescueTicket(h,player,root).orElseThrow().equals(claim),"Private dispatch persisted");
        check(StoryObjectives.rescueArrived(h,player,root,claim,11)==Result.CONFLICT,"No earlier arrival");
        check(StoryObjectives.rescueArrived(h,player,root,claim,13)==Result.ADDED,"Authenticated exact native arrival receipt");
        check(StoryObjectives.rescueArrived(h,player,root,claim,14)==Result.CONFLICT,"No repeat credit");
        check(StoryObjectives.accept(h,other,root,type,14)==Result.ADDED,"Independent player");
        var abandoned=new RescueTicket(id(9),id(10),claim.destination());
        check(StoryObjectives.rescueDispatched(h,other,root,abandoned,14)==Result.ADDED,"Second actual booking");
        check(StoryObjectives.abandon(h,other,root,type,15)==Result.ADDED,"Abandon without affecting native transport");
        check(StoryObjectives.rescueArrived(h,other,root,abandoned,16)==Result.CONFLICT,"Abandoned tracking cannot complete");
        h=ChronicleCodec.decode(ChronicleCodec.encode(h));
        check(StoryObjectives.status(h,player,root,type)==Status.COMPLETED&&StoryObjectives.status(h,other,root,type)==Status.ABANDONED,
                "Final journal states survive reload");
        check(h.publicPage(0,128).stream().noneMatch(e->e.kind().name().startsWith("STORY_")),"Private trip identities are not public");
        System.out.println("City rescue smoke passed: acceptance, exact ticket binding, arrival, abandonment and replay");
    }
}
