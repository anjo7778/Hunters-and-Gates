import com.huntersandgates.history.*;
import java.util.*;
import static com.huntersandgates.history.WorldChronicle.*;

public final class HunterMemorialSmoke {
    static UUID id(int n){return new UUID(3178,n);}
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static Event death(UUID id,UUID hunter,UUID region,long cycle,Origin origin,Visibility visibility){
        return new Event(id,cycle,region,Kind.HUNTER_DECEASED,origin,visibility,List.of(hunter),List.of());
    }
    public static void main(String[] args){
        UUID region=id(1),other=id(2),park=id(3),a=id(4),b=id(5),first=id(6),second=id(7);
        var h=WorldChronicle.existingWorld(42,10,Era.VETERAN,List.of(region,other));
        UUID slot=HunterMemorialSource.slotId(park,0),next=HunterMemorialSource.slotId(park,1);
        check(!slot.equals(next),"Distinct reserved locations");
        check(!HunterMemorialSource.canPlace(h,a,slot,region,first,11),"Missing death");
        h.enqueue(death(first,a,region,11,Origin.COMMITTED,Visibility.PUBLIC));
        check(!HunterMemorialSource.canPlace(h,a,slot,region,first,12),"Pending evidence is not archived");
        h.drain(1);
        check(!HunterMemorialSource.canPlace(h,b,slot,region,first,12),"Wrong Hunter");
        check(!HunterMemorialSource.canPlace(h,a,slot,other,first,12),"Wrong country");
        h.observe(death(id(8),id(9),region,11,Origin.RUMOR,Visibility.PUBLIC));
        h.observe(death(id(10),id(11),region,11,Origin.COMMITTED,Visibility.PRIVATE));
        h.observe(death(second,b,region,12,Origin.COMMITTED,Visibility.PUBLIC));
        check(HunterMemorialSource.candidates(h,region).size()==2,"Only public committed deaths offered");
        check(HunterMemorialSource.canPlace(h,a,slot,region,first,12),"Valid memorial");
        check(HunterMemorialSource.installed(h,a,slot,region,first,12).changed(),"Verified placement recorded");
        check(!HunterMemorialSource.installed(h,a,slot,region,first,13).changed(),"Idempotent receipt");
        check(!HunterMemorialSource.canPlace(h,a,next,region,first,13),"No second monument for same Hunter");
        check(!HunterMemorialSource.canPlace(h,b,slot,region,second,13),"No slot reuse");
        check(HunterMemorialSource.installed(h,b,next,region,second,13).changed(),"Separate Hunter and slot");
        h=ChronicleCodec.decode(ChronicleCodec.encode(h));
        check(!HunterMemorialSource.canPlace(h,a,slot,region,first,14),"Permanent receipt after reload");
        check(HunterMemorialSource.candidates(h,region).isEmpty(),"No duplicate candidates after reload");
        check(HunterMemorialSource.inscription("Mira Vale").orElseThrow().equals(
                List.of("In memory of","Mira Vale","","Recorded death")),"Exact public name");
        check(HunterMemorialSource.inscription("Alexandra Stone").orElseThrow().equals(
                List.of("In memory of","Alexandra","Stone","Recorded death")),"Split name without truncation");
        check(HunterMemorialSource.inscription("Anonymous Hunter").isEmpty()&&
                HunterMemorialSource.inscription("Hidden\nName").isEmpty()&&
                HunterMemorialSource.inscription("12345678901234567890123456789").isEmpty(),
                "No misleading anonymous, injected or truncated names");
        var big=WorldChronicle.existingWorld(42,10,Era.VETERAN,List.of(region));
        for(int i=0;i<300;i++)big.observe(new Event(id(1000+i),10+i,region,Kind.HUNTER_DISCOVERY,
                Origin.COMMITTED,Visibility.PUBLIC,List.of(id(9000)),List.of()));
        big.observe(death(first,a,region,311,Origin.COMMITTED,Visibility.PUBLIC));
        check(HunterMemorialSource.candidates(big,region).isEmpty(),"Initial index work is bounded");
        check(HunterMemorialSource.candidates(big,region).isEmpty(),"Second batch cannot skip unindexed receipts");
        check(HunterMemorialSource.candidates(big,region).size()==1,"Complete index supplies eligible death");
        System.out.println("Hunter memorial smoke passed: archived death, regional/slot identity, private exclusions, replay and bounded scanning");
    }
}
