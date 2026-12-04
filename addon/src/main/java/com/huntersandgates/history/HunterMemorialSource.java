package com.huntersandgates.history;

import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.huntersandgates.history.WorldChronicle.*;

/** Persisted individual memorial receipts. No death or disclosure is inferred by this model. */
public final class HunterMemorialSource {
    public static final int SLOTS_PER_PARK=3, SCAN_BUDGET=128, CANDIDATE_BUDGET=8;
    private static final Map<WorldChronicle,Index> INDEX=new WeakHashMap<>();
    private static final class Index {
        int cursor;
        final Map<UUID,ArrayList<UUID>> deaths=new HashMap<>();
        final Set<UUID> archivedDeaths=new HashSet<>();
        final Map<UUID,Integer> next=new HashMap<>();
        final Map<UUID,UUID> slots=new HashMap<>();
    }
    private HunterMemorialSource(){}
    public static UUID receiptId(UUID hunter){
        return UUID.nameUUIDFromBytes(("huntersgates:history:hunter-memorial:v1:"+hunter).getBytes(StandardCharsets.UTF_8));
    }
    public static UUID slotId(UUID park,int slot){
        if(slot<0||slot>=SLOTS_PER_PARK)throw new IllegalArgumentException("Invalid memorial slot");
        return UUID.nameUUIDFromBytes(("huntersgates:history:park-memorial:v1:"+park+":"+slot).getBytes(StandardCharsets.UTF_8));
    }
    private static boolean publicDeath(Event e){
        return e.kind()==Kind.HUNTER_DECEASED&&e.origin()==Origin.COMMITTED&&e.visibility()==Visibility.PUBLIC&&
                e.subjects().size()==1&&e.causes().isEmpty();
    }
    private static synchronized Index advance(WorldChronicle h){
        var index=INDEX.computeIfAbsent(h,ignored->new Index());
        int end=Math.min(h.archivedCount(),index.cursor+SCAN_BUDGET);
        while(index.cursor<end){
            var e=h.archivedAt(index.cursor++);
            if(publicDeath(e)){
                index.archivedDeaths.add(e.id());
                index.deaths.computeIfAbsent(e.region(),ignored->new ArrayList<>()).add(e.id());
            }
            else if(e.kind()==Kind.HUNTER_MEMORIAL_INSTALLED&&e.origin()==Origin.COMMITTED&&
                    e.visibility()==Visibility.PUBLIC&&e.subjects().size()==2&&
                    receiptId(e.subjects().getFirst()).equals(e.id()))
                index.slots.putIfAbsent(e.subjects().get(1),e.id());
        }
        return index;
    }
    /** A bounded rotating read of actual archived deaths. No candidate can reserve a slot merely by being returned. */
    public static synchronized List<Event> candidates(WorldChronicle h,UUID region){
        var index=advance(h);
        // Do not propose a new placement until all prior receipts are known.
        if(index.cursor!=h.archivedCount())return List.of();
        var list=index.deaths.get(region);
        if(list==null||list.isEmpty())return List.of();
        int start=Math.floorMod(index.next.getOrDefault(region,0),list.size());
        int n=Math.min(CANDIDATE_BUDGET,list.size());
        var result=new ArrayList<Event>(n);
        for(int i=0;i<n;i++){
            var e=h.retainedEvent(list.get((start+i)%list.size())).orElseThrow();
            if(h.retainedEvent(receiptId(e.subjects().getFirst())).isEmpty())result.add(e);
        }
        index.next.put(region,(start+n)%list.size());
        return List.copyOf(result);
    }
    public static synchronized boolean canPlace(WorldChronicle h,UUID hunter,UUID slot,UUID region,UUID death,long cycle){
        if(hunter.equals(slot)||cycle<h.startCycle()||!h.containsRegion(region)||h.archivedCount()>=MAX_EVENTS||
                h.retainedEvent(receiptId(hunter)).isPresent())return false;
        var index=advance(h);
        if(index.cursor!=h.archivedCount()||index.slots.containsKey(slot))return false;
        var e=h.retainedEvent(death).orElse(null);
        // Death must already be archived, not merely queued.
        if(e==null||!publicDeath(e)||!e.region().equals(region)||e.cycle()>cycle||
                !e.subjects().equals(List.of(hunter)))return false;
        return index.archivedDeaths.contains(death);
    }
    /** Called after the real, protected plaque placement and inscription readback. */
    public static synchronized CityChronicleSource.Update installed(WorldChronicle h,UUID hunter,UUID slot,
            UUID region,UUID death,long cycle){
        UUID id=receiptId(hunter);
        var prior=h.retainedEvent(id);
        if(prior.isPresent()){
            var e=prior.get();
            boolean same=e.kind()==Kind.HUNTER_MEMORIAL_INSTALLED&&e.origin()==Origin.COMMITTED&&
                    e.visibility()==Visibility.PUBLIC&&e.region().equals(region)&&e.cycle()<=cycle&&
                    e.subjects().equals(List.of(hunter,slot))&&e.causes().equals(List.of(death));
            return new CityChronicleSource.Update(false,same?null:id);
        }
        if(!canPlace(h,hunter,slot,region,death,cycle))return new CityChronicleSource.Update(false,id);
        var result=h.observe(new Event(id,cycle,region,Kind.HUNTER_MEMORIAL_INSTALLED,Origin.COMMITTED,
                Visibility.PUBLIC,List.of(hunter,slot),List.of(death)));
        return new CityChronicleSource.Update(result==Result.ADDED,
                result==Result.ADDED||result==Result.DUPLICATE?null:id);
    }
    /** Names are public, literal inscriptions only; reject unrepresentable names rather than rename people. */
    public static Optional<List<String>> inscription(String name){
        if(name==null||name.isBlank()||name.equalsIgnoreCase("Anonymous Hunter")||
                !name.matches("[A-Za-z0-9 .'-]{1,28}")||!name.equals(name.strip()))return Optional.empty();
        int split=name.length()<=14?name.length():name.lastIndexOf(' ',14);
        if(split<0||name.length()-split>15)split=14;
        String a=name.substring(0,split).stripTrailing(),b=name.substring(split).stripLeading();
        if(a.isEmpty()||a.length()>14||b.length()>14)return Optional.empty();
        return Optional.of(List.of("In memory of",a,b,"Recorded death"));
    }
}
