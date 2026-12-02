import com.huntersandgates.history.*;
import java.util.*;
import static com.huntersandgates.history.WorldChronicle.*;

public final class CityChronicleSmoke {
    static UUID id(int n){return new UUID(3174,n);}
    static void check(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
    public static void main(String[] args) {
        UUID region=id(1),other=id(2),incident=id(3),job=id(4),park=id(5);
        var h=WorldChronicle.existingWorld(42,10,Era.ESTABLISHED,List.of(region,other));
        var type=CityChronicleSource.IncidentType.FIRE;
        var root=CityChronicleSource.rootId(incident,type);
        var closure=CityChronicleSource.closureId(incident);
        check(CityChronicleSource.incident(h,incident,region,type,CityChronicleSource.Stage.REPORTED,false,9).blocked()!=null,"Reject before baseline");
        check(CityChronicleSource.incident(h,incident,region,type,CityChronicleSource.Stage.REPORTED,false,10).changed(),"Recorded report");
        check(!CityChronicleSource.incident(h,incident,region,type,CityChronicleSource.Stage.REPORTED,false,11).changed(),"Stable first observation");
        check(h.retainedEvent(root).orElseThrow().cycle()==10,"Do not rewrite dates");
        check(!CityChronicleSource.incident(h,incident,region,type,CityChronicleSource.Stage.CLOSED,false,12).changed(),"Unverified closure not recorded");
        check(!CityChronicleSource.canCommemorate(h,park,region,closure,12),"No memorial for unverified closure");
        check(CityChronicleSource.incident(h,incident,region,type,CityChronicleSource.Stage.CLOSED,true,13).changed(),"Committed closure");
        check(h.archivedCount()==2,"No fictional evacuation/response/recovery inserted");
        var arcs=HistoricalArcs.crises(h,region,0,8,x->false);
        check(arcs.size()==1&&arcs.getFirst().stage()==HistoricalArcs.Stage.RESOLVED&&arcs.getFirst().chapterCount()==2,"Causal civil arc");
        check(!CityChronicleSource.canCommemorate(h,park,other,closure,14),"Wrong region cannot commemorate");
        check(CityChronicleSource.canCommemorate(h,park,region,closure,14),"Verified closure may be commemorated");
        check(CityChronicleSource.memorial(h,park,region,closure,14).changed(),"Physical-placement receipt");
        check(!CityChronicleSource.canCommemorate(h,park,region,closure,15),"One receipt per park");
        check(!CityChronicleSource.memorial(h,park,region,closure,15).changed(),"Replay does not duplicate");
        check(!CityChronicleSource.repair(h,job,region,0,4,4,15).changed(),"Exhausted cursor is not reconstruction");
        check(CityChronicleSource.repair(h,job,region,1,1,4,16).changed(),"Actual paid repair starts");
        check(CityChronicleSource.repair(h,job,region,2,4,4,17).changed(),"Partial reconstruction");
        check(h.retainedEvent(CityChronicleSource.identity(job,Kind.CITY_REPAIR_COMPLETED)).isEmpty(),"Skipped blocks never count as full restoration");
        check(CityChronicleSource.repair(h,id(6),region,4,4,4,18).changed(),"All paid blocks restored");
        h=ChronicleCodec.decode(ChronicleCodec.encode(h));
        check(h.retainedEvent(CityChronicleSource.identity(job,Kind.CITY_REPAIR_PARTIAL)).isPresent(),"Partial outcome persisted");
        check(h.retainedEvent(CityChronicleSource.identity(id(6),Kind.CITY_REPAIR_COMPLETED)).isPresent(),"Full outcome persisted");
        check(!CityChronicleSource.canCommemorate(h,park,region,closure,19),"Memorial receipt survives reload");
        check(h.publicPage(0,128).stream().allMatch(e->e.subjects().isEmpty()),"No citizen or property owner identity disclosed");
        // A retained pending source is not a usable physical-placement cause.
        var pending=WorldChronicle.existingWorld(42,10,Era.ESTABLISHED,List.of(region));
        check(pending.enqueue(new Event(root,10,region,Kind.CITY_FIRE_REPORTED,Origin.COMMITTED,
                Visibility.PUBLIC,List.of(),List.of()))==Offer.QUEUED,"Queue city report");
        check(pending.enqueue(new Event(closure,11,region,Kind.CITY_CLOSED_OBSERVED,Origin.COMMITTED,
                Visibility.PUBLIC,List.of(),List.of(root)))==Offer.QUEUED,"Queue actual closure");
        check(pending.retainedEvent(closure).isPresent()&&pending.archivedEvent(closure).isEmpty(),"Distinguish pending and archived source");
        check(!CityChronicleSource.canCommemorate(pending,park,region,closure,12),"Do not authorize placement before either cause is archived");
        pending.drain(1);
        check(!CityChronicleSource.canCommemorate(pending,park,region,closure,12),"Archived report alone is insufficient");
        pending=ChronicleCodec.decode(ChronicleCodec.encode(pending));
        check(!CityChronicleSource.canCommemorate(pending,park,region,closure,12),"Reload does not promote pending evidence");
        pending.drain(1);
        check(CityChronicleSource.canCommemorate(pending,park,region,closure,12),"Both causal parents actually archived");
        System.out.println("City chronology smoke passed: native stage evidence, partial/full repairs, causal memorials and replay");
    }
}
