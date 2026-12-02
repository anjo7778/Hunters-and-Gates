package com.huntersandgates.history;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import static com.huntersandgates.history.WorldChronicle.*;

/** Read-only history projection of city-owner observations, not another response or reconstruction scheduler. */
public final class CityChronicleSource {
    public enum IncidentType { GATE_BREAK, ESCAPED_MONSTER, FIRE, ROAD_ACCIDENT }
    public enum Stage { REPORTED, EVACUATING, RESPONDING, RECOVERY, CLOSED }
    public record Update(boolean changed, UUID blocked) {}
    private CityChronicleSource() {}

    public static UUID identity(UUID source, Kind kind) {
        return UUID.nameUUIDFromBytes(("huntersgates:history:city:v1:" + source + ":" + kind.name())
                .getBytes(StandardCharsets.UTF_8));
    }
    private static Kind rootKind(IncidentType type) {
        return switch (type) {
            case GATE_BREAK -> Kind.CITY_GATE_BREAK_REPORTED;
            case ESCAPED_MONSTER -> Kind.CITY_ESCAPE_REPORTED;
            case FIRE -> Kind.CITY_FIRE_REPORTED;
            case ROAD_ACCIDENT -> Kind.CITY_ACCIDENT_REPORTED;
        };
    }
    private static boolean rootKind(Kind kind) {
        return kind == Kind.CITY_GATE_BREAK_REPORTED || kind == Kind.CITY_ESCAPE_REPORTED ||
                kind == Kind.CITY_FIRE_REPORTED || kind == Kind.CITY_ACCIDENT_REPORTED;
    }
    public static UUID rootId(UUID incident, IncidentType type) { return identity(incident,rootKind(type)); }
    public static UUID closureId(UUID incident) { return identity(incident,Kind.CITY_CLOSED_OBSERVED); }

    private static Update retain(WorldChronicle h, UUID id, UUID region, Kind kind, long cycle, List<UUID> causes) {
        var old=h.retainedEvent(id);
        if(old.isPresent()) {
            var e=old.get();
            return new Update(false, e.kind()==kind && e.region().equals(region) && e.cycle()<=cycle &&
                    e.origin()==Origin.COMMITTED && e.visibility()==Visibility.PUBLIC &&
                    e.subjects().isEmpty() && e.causes().equals(causes) ? null : id);
        }
        var result=h.observe(new Event(id,cycle,region,kind,Origin.COMMITTED,Visibility.PUBLIC,List.of(),causes));
        return new Update(result==Result.ADDED,result==Result.ADDED||result==Result.DUPLICATE?null:id);
    }
    private static Update combined(Update a, Update b) {
        return new Update(a.changed()||b.changed(),a.blocked()!=null?a.blocked():b.blocked());
    }

    /** Record only the current stage actually observed; a late observer never fills intervening stages. */
    public static Update incident(WorldChronicle h, UUID incident, UUID region, IncidentType type,
                                  Stage stage, boolean nativeResolved, long cycle) {
        Objects.requireNonNull(incident); Objects.requireNonNull(region); Objects.requireNonNull(type); Objects.requireNonNull(stage);
        UUID root=rootId(incident,type);
        if(cycle<h.startCycle()||!h.containsRegion(region))return new Update(false,root);
        var first=retain(h,root,region,rootKind(type),cycle,List.of());
        if(first.blocked()!=null||stage==Stage.REPORTED)return first;
        Kind observed=switch(stage) {
            case EVACUATING -> Kind.CITY_EVACUATION_OBSERVED;
            case RESPONDING -> Kind.CITY_RESPONSE_OBSERVED;
            case RECOVERY -> nativeResolved?Kind.CITY_RECOVERY_OBSERVED:null;
            case CLOSED -> nativeResolved?Kind.CITY_CLOSED_OBSERVED:null;
            default -> null;
        };
        if(observed==null)return first;
        return combined(first,retain(h,identity(incident,observed),region,observed,cycle,List.of(root)));
    }

    /** Observed loaded air at a retained original-block job; this is not completion. */
    public static Update repairNeeded(WorldChronicle h,UUID job,UUID region,long cycle) {
        UUID id=identity(job,Kind.CITY_REPAIR_NEEDED);
        if(cycle<h.startCycle()||!h.containsRegion(region))return new Update(false,id);
        return retain(h,id,region,Kind.CITY_REPAIR_NEEDED,cycle,List.of());
    }

    /** A threat list or exhausted cursor is not physical reconstruction; at least one actual paid restoration is required. */
    public static Update repair(WorldChronicle h,UUID job,UUID region,int restored,int cursor,int total,long cycle) {
        Objects.requireNonNull(job); Objects.requireNonNull(region);
        if(total<1||total>128||restored<0||restored>cursor||cursor>total)throw new IllegalArgumentException("Invalid native repair progress");
        UUID root=identity(job,Kind.CITY_REPAIR_STARTED);
        if(restored==0)return new Update(false,null);
        if(cycle<h.startCycle()||!h.containsRegion(region))return new Update(false,root);
        var first=retain(h,root,region,Kind.CITY_REPAIR_STARTED,cycle,List.of());
        if(first.blocked()!=null||cursor<total)return first;
        Kind complete=restored==total?Kind.CITY_REPAIR_COMPLETED:Kind.CITY_REPAIR_PARTIAL;
        Kind other=complete==Kind.CITY_REPAIR_COMPLETED?Kind.CITY_REPAIR_PARTIAL:Kind.CITY_REPAIR_COMPLETED;
        if(h.retainedEvent(identity(job,other)).isPresent())return combined(first,new Update(false,identity(job,complete)));
        return combined(first,retain(h,identity(job,complete),region,complete,cycle,List.of(root)));
    }

    /** One public recovery memorial per reserved park. History must already contain a verified closed incident. */
    public static boolean canCommemorate(WorldChronicle h, UUID park, UUID region, UUID closure, long cycle) {
        if(cycle<h.startCycle()||!h.containsRegion(region)||h.archivedCount()>=MAX_EVENTS||
                h.retainedEvent(identity(park,Kind.CITY_MEMORIAL_INSTALLED)).isPresent())return false;
        var e=h.retainedEvent(closure).orElse(null);
        if(e==null||e.kind()!=Kind.CITY_CLOSED_OBSERVED||e.origin()!=Origin.COMMITTED||
                e.visibility()!=Visibility.PUBLIC||!e.region().equals(region)||e.cycle()>cycle||
                e.causes().size()!=1||!e.subjects().isEmpty())return false;
        var root=h.retainedEvent(e.causes().getFirst()).orElse(null);
        return root!=null&&rootKind(root.kind())&&root.region().equals(region)&&root.cycle()<=e.cycle()&&
                root.origin()==Origin.COMMITTED&&root.visibility()==Visibility.PUBLIC&&root.subjects().isEmpty()&&root.causes().isEmpty();
    }
    /** Caller has verified a real physical placement and text. Never call for a proposed memorial. */
    public static Update memorial(WorldChronicle h, UUID park, UUID region, UUID closure, long cycle) {
        UUID id=identity(park,Kind.CITY_MEMORIAL_INSTALLED);
        var old=h.retainedEvent(id);
        if(old.isPresent())return retain(h,id,region,Kind.CITY_MEMORIAL_INSTALLED,cycle,List.of(closure));
        if(!canCommemorate(h,park,region,closure,cycle))return new Update(false,id);
        return retain(h,id,region,Kind.CITY_MEMORIAL_INSTALLED,cycle,List.of(closure));
    }
}
