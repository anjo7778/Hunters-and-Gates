package com.huntersandgates.history;

import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.huntersandgates.history.WorldChronicle.*;

/** Private optional objectives anchored to existing public incidents or authorized native cases. */
public final class StoryObjectives {
    public enum Type {
        SCOUT(Kind.STORY_SCOUT_ACCEPTED, Kind.STORY_SCOUT_COMPLETED, Kind.STORY_SCOUT_ABANDONED),
        RECOVERY(Kind.STORY_RECOVERY_ACCEPTED, Kind.STORY_RECOVERY_COMPLETED, Kind.STORY_RECOVERY_ABANDONED),
        INVESTIGATION(Kind.STORY_CASE_ACCEPTED, Kind.STORY_CASE_COMPLETED, Kind.STORY_CASE_ABANDONED),
        CIVILIAN_AID(Kind.STORY_CITY_AID_ACCEPTED, Kind.STORY_CITY_AID_COMPLETED, Kind.STORY_CITY_AID_ABANDONED),
        RECONSTRUCTION(Kind.STORY_CITY_REPAIR_ACCEPTED, Kind.STORY_CITY_REPAIR_COMPLETED, Kind.STORY_CITY_REPAIR_ABANDONED),
        CIVILIAN_RESCUE(Kind.STORY_CITY_RESCUE_ACCEPTED, Kind.STORY_CITY_RESCUE_COMPLETED, Kind.STORY_CITY_RESCUE_ABANDONED);
        final Kind accept, complete, abandon;
        Type(Kind accept, Kind complete, Kind abandon) { this.accept = accept; this.complete = complete; this.abandon = abandon; }
    }
    public enum Status { NOT_STARTED, ACCEPTED, FUNDED, COMPLETED, ABANDONED, INCONSISTENT, DISPATCHED }
    public record Entry(Type type, UUID root, long cycle, Status status) {}
    public record RescueTicket(UUID civilian, UUID trip, UUID destination) {}
    private StoryObjectives() {}

    /** Current admission budget, not a durable reservation: later events may consume it. */
    public static boolean hasArchiveSpace(WorldChronicle h, int records) {
        if (records < 1 || records > MAX_EVENTS) throw new IllegalArgumentException("Invalid story admission budget");
        return h.archivedCount() <= MAX_EVENTS - records;
    }
    private static UUID id(UUID player, UUID root, Kind kind) {
        return UUID.nameUUIDFromBytes(("huntersgates:story:context:v1:" + player + ":" + root + ":" + kind)
                .getBytes(StandardCharsets.UTF_8));
    }
    public static UUID caseRoot(UUID player, UUID caseId) { return id(player, caseId, Kind.STORY_CASE_AVAILABLE); }
    /** Only the server after native case-read/eligibility checks may establish private context. */
    public static Result caseContext(WorldChronicle h, UUID player, UUID caseId, UUID region, long cycle) {
        UUID root = caseRoot(player, caseId);
        var old = h.retainedEvent(root);
        if (old.isPresent()) return validRoot(old.get(), player, Type.INVESTIGATION) && old.get().region().equals(region)
                && old.get().subjects().get(1).equals(caseId) ? Result.DUPLICATE : Result.CONFLICT;
        return h.observe(new Event(root, cycle, region, Kind.STORY_CASE_AVAILABLE, Origin.COMMITTED,
                Visibility.PRIVATE, List.of(player, caseId), List.of()));
    }
    private static boolean validRoot(Event e, UUID player, Type type) {
        if (e.origin() != Origin.COMMITTED) return false;
        if(type==Type.INVESTIGATION)return e.kind()==Kind.STORY_CASE_AVAILABLE && e.visibility()==Visibility.PRIVATE &&
                e.subjects().size()==2 && e.subjects().getFirst().equals(player) &&
                e.id().equals(caseRoot(player,e.subjects().get(1)));
        if(e.visibility()!=Visibility.PUBLIC||!e.subjects().isEmpty()||!e.causes().isEmpty())return false;
        return switch(type){
            case SCOUT,RECOVERY -> e.kind()==Kind.MONSTER_INCIDENT_OBSERVED;
            case CIVILIAN_AID,CIVILIAN_RESCUE -> e.kind()==Kind.CITY_GATE_BREAK_REPORTED||e.kind()==Kind.CITY_ESCAPE_REPORTED||
                    e.kind()==Kind.CITY_FIRE_REPORTED||e.kind()==Kind.CITY_ACCIDENT_REPORTED;
            case RECONSTRUCTION -> e.kind()==Kind.CITY_REPAIR_NEEDED;
            default -> false;
        };
    }
    private static Optional<Event> root(WorldChronicle h, UUID player, UUID root, Type type) {
        return h.archivedEvent(root).filter(e -> validRoot(e, player, type));
    }
    private static Optional<Event> record(WorldChronicle h, UUID player, UUID root, Kind kind) {
        return h.retainedEvent(id(player, root, kind));
    }
    private static boolean matches(Event e, Event parent, UUID player, Kind kind, boolean proof) {
        return e.kind() == kind && e.origin() == Origin.COMMITTED && e.visibility() == Visibility.PRIVATE &&
                e.region().equals(parent.region()) && e.cycle() >= parent.cycle() && e.causes().equals(List.of(parent.id())) &&
                e.subjects().size() == (proof ? 2 : 1) && e.subjects().getFirst().equals(player);
    }
    public static Status status(WorldChronicle h, UUID player, UUID root, Type type) {
        var accepted = record(h, player, root, type.accept);
        var complete = record(h, player, root, type.complete);
        var abandoned = record(h, player, root, type.abandon);
        var funded = type == Type.INVESTIGATION ? record(h, player, root, Kind.STORY_CASE_FUNDED) : Optional.<Event>empty();
        var dispatched = type == Type.CIVILIAN_RESCUE ? record(h,player,root,Kind.STORY_CITY_RESCUE_DISPATCHED) : Optional.<Event>empty();
        if (accepted.isEmpty()) return complete.isEmpty() && abandoned.isEmpty() && funded.isEmpty() && dispatched.isEmpty() ? Status.NOT_STARTED : Status.INCONSISTENT;
        var parent = root(h, player, root, type);
        if (parent.isEmpty() || !matches(accepted.get(), parent.get(), player, type.accept, false) ||
                (complete.isPresent() && abandoned.isPresent())) return Status.INCONSISTENT;
        var a = accepted.get();
        if (funded.isPresent() && !matches(funded.get(), a, player, Kind.STORY_CASE_FUNDED, true)) return Status.INCONSISTENT;
        if(dispatched.isPresent()){
            var d=dispatched.get();
            if(d.kind()!=Kind.STORY_CITY_RESCUE_DISPATCHED||d.origin()!=Origin.COMMITTED||d.visibility()!=Visibility.PRIVATE||
                    !d.region().equals(a.region())||d.cycle()<a.cycle()||!d.causes().equals(List.of(a.id()))||
                    d.subjects().size()!=4||!d.subjects().getFirst().equals(player))return Status.INCONSISTENT;
        }
        if (complete.isPresent()) {
            var c = complete.get();
            if (type == Type.INVESTIGATION && (funded.isEmpty() || !c.subjects().equals(funded.get().subjects()))) return Status.INCONSISTENT;
            if(type==Type.CIVILIAN_RESCUE)
                return dispatched.isPresent()&&matches(c,dispatched.get(),player,type.complete,true)&&
                        c.subjects().get(1).equals(dispatched.get().subjects().get(2))?Status.COMPLETED:Status.INCONSISTENT;
            if (type == Type.RECOVERY) {
                return c.kind() == type.complete && c.origin() == Origin.COMMITTED && c.visibility() == Visibility.PRIVATE &&
                        c.region().equals(a.region()) && c.cycle() >= a.cycle() && c.subjects().size() == 2 &&
                        c.subjects().getFirst().equals(player) && c.causes().equals(List.of(a.id(), c.subjects().get(1))) &&
                        validRecovery(h, a, root, c.subjects().get(1), c.cycle()) ? Status.COMPLETED : Status.INCONSISTENT;
            }
            return matches(c, funded.orElse(a), player, type.complete, true) ? Status.COMPLETED : Status.INCONSISTENT;
        }
        if (abandoned.isPresent()) return matches(abandoned.get(), a, player, type.abandon, false) ? Status.ABANDONED : Status.INCONSISTENT;
        return dispatched.isPresent()?Status.DISPATCHED:funded.isPresent()?Status.FUNDED:Status.ACCEPTED;
    }
    public static Result accept(WorldChronicle h, UUID player, UUID root, Type type, long cycle) {
        var parent = root(h, player, root, type);
        if (parent.isEmpty()) return Result.MISSING_CAUSE;
        if (status(h, player, root, type) != Status.NOT_STARTED || cycle < parent.get().cycle()) return Result.CONFLICT;
        return h.observe(new Event(id(player, root, type.accept), cycle, parent.get().region(), type.accept,
                Origin.COMMITTED, Visibility.PRIVATE, List.of(player), List.of(root)));
    }
    private static Result action(WorldChronicle h, UUID player, UUID root, Event parent, Kind kind, UUID proof, long cycle) {
        if (cycle < parent.cycle() || player.equals(proof)) return Result.CONFLICT;
        return h.observe(new Event(id(player, root, kind), cycle, parent.region(), kind, Origin.COMMITTED,
                Visibility.PRIVATE, proof == null ? List.of(player) : List.of(player, proof), List.of(parent.id())));
    }
    /** Native server verifies the physical field observation, never a client-supplied achievement. */
    public static Result surveyed(WorldChronicle h, UUID player, UUID root, Type type, UUID proof, long cycle) {
        Objects.requireNonNull(proof);
        if ((type != Type.SCOUT && type != Type.RECOVERY) || status(h, player, root, type) != Status.ACCEPTED) return Result.CONFLICT;
        var a = record(h, player, root, type.accept).orElseThrow();
        if (type == Type.RECOVERY) {
            if (h.archivedEvent(proof).isEmpty()) return Result.MISSING_CAUSE;
            if (!validRecovery(h, a, root, proof, cycle) || cycle < a.cycle() || player.equals(proof) || a.id().equals(proof))
                return Result.CONFLICT;
            return h.observe(new Event(id(player, root, type.complete), cycle, a.region(), type.complete,
                    Origin.COMMITTED, Visibility.PRIVATE, List.of(player, proof), List.of(a.id(), proof)));
        }
        return action(h, player, root, a, type.complete, proof, cycle);
    }
    private static boolean validRecovery(WorldChronicle h, Event accepted, UUID root, UUID proof, long cycle) {
        return h.archivedEvent(proof).filter(e -> (e.kind() == Kind.MONSTER_RECOVERY_OBSERVED || e.kind() == Kind.MONSTER_RESOLUTION_OBSERVED) &&
                e.origin() == Origin.COMMITTED && e.visibility() == Visibility.PUBLIC && e.region().equals(accepted.region()) &&
                e.subjects().isEmpty() && e.causes().equals(List.of(root)) && e.cycle() <= cycle).isPresent();
    }
    /**
     * Preflight the exact completion event before the city owner attempts real work.
     * A client can never supply this proof or invoke completion directly.
     */
    public static Optional<Event> cityWorkReceipt(WorldChronicle h,UUID player,UUID root,Type type,UUID proof,long cycle) {
        Objects.requireNonNull(proof);
        if((type!=Type.CIVILIAN_AID&&type!=Type.RECONSTRUCTION)||player.equals(proof)||
                !hasArchiveSpace(h,1)||status(h,player,root,type)!=Status.ACCEPTED)return Optional.empty();
        var a=record(h,player,root,type.accept).orElseThrow();
        if(cycle<a.cycle())return Optional.empty();
        return Optional.of(new Event(id(player,root,type.complete),cycle,a.region(),type.complete,
                Origin.COMMITTED,Visibility.PRIVATE,List.of(player,proof),List.of(a.id())));
    }

    /** Only a server-authenticated actual paid native contribution can call this after work. */
    public static Result cityWorked(WorldChronicle h,UUID player,UUID root,Type type,UUID proof,long cycle) {
        return cityWorkReceipt(h,player,root,type,proof,cycle).map(h::observe).orElse(Result.CONFLICT);
    }

    public static UUID rescueDestination(String facility){
        if(facility==null||facility.isBlank())throw new IllegalArgumentException("Missing evacuation destination");
        return UUID.nameUUIDFromBytes(("huntersgates:rescue:destination:v1:"+facility).getBytes(StandardCharsets.UTF_8));
    }

    /** A native emergency trip is bound once, only after its actual booking. */
    public static Result rescueDispatched(WorldChronicle h,UUID player,UUID root,RescueTicket ticket,long cycle){
        Objects.requireNonNull(ticket);
        if(status(h,player,root,Type.CIVILIAN_RESCUE)!=Status.ACCEPTED||!hasArchiveSpace(h,2))return Result.CONFLICT;
        var a=record(h,player,root,Type.CIVILIAN_RESCUE.accept).orElseThrow();
        if(cycle<a.cycle())return Result.CONFLICT;
        var subjects=List.of(player,ticket.civilian(),ticket.trip(),ticket.destination());
        if(new HashSet<>(subjects).size()!=4)return Result.CONFLICT;
        return h.observe(new Event(id(player,root,Kind.STORY_CITY_RESCUE_DISPATCHED),cycle,a.region(),
                Kind.STORY_CITY_RESCUE_DISPATCHED,Origin.COMMITTED,Visibility.PRIVATE,subjects,List.of(a.id())));
    }

    public static Optional<RescueTicket> rescueTicket(WorldChronicle h,UUID player,UUID root){
        if(status(h,player,root,Type.CIVILIAN_RESCUE)!=Status.DISPATCHED)return Optional.empty();
        var d=record(h,player,root,Kind.STORY_CITY_RESCUE_DISPATCHED).orElseThrow();
        return Optional.of(new RescueTicket(d.subjects().get(1),d.subjects().get(2),d.subjects().get(3)));
    }

    /** Server-only evidence for an authenticated pair and one incident root.
     * The caller still owns live encounter eligibility and current disclosure. */
    public static boolean completedRescueFor(WorldChronicle h, UUID player, UUID root, UUID civilian) {
        if (h == null || player == null || root == null || civilian == null) return false;
        // status also sees queued records. Only an archived completion has archived parents.
        if (h.archivedEvent(id(player,root,Kind.STORY_CITY_RESCUE_COMPLETED)).isEmpty()
                || status(h,player,root,Type.CIVILIAN_RESCUE) != Status.COMPLETED) return false;
        return h.archivedEvent(id(player,root,Kind.STORY_CITY_RESCUE_DISPATCHED))
                .map(dispatch -> civilian.equals(dispatch.subjects().get(1))).orElse(false);
    }

    /** Native caller must authenticate exact ARRIVED ticket and actual living safe-destination body. */
    public static Result rescueArrived(WorldChronicle h,UUID player,UUID root,RescueTicket actual,long cycle){
        if(!rescueTicket(h,player,root).filter(actual::equals).isPresent())return Result.CONFLICT;
        return action(h,player,root,record(h,player,root,Kind.STORY_CITY_RESCUE_DISPATCHED).orElseThrow(),
                Kind.STORY_CITY_RESCUE_COMPLETED,actual.trip(),cycle);
    }

    /** Called after actual native escrow is funded, not merely on clicking a UI offer. */
    public static Result funded(WorldChronicle h, UUID player, UUID caseId, UUID bounty, long cycle) {
        UUID root = caseRoot(player, caseId);
        if (status(h, player, root, Type.INVESTIGATION) != Status.ACCEPTED) return Result.CONFLICT;
        return action(h, player, root, record(h, player, root, Type.INVESTIGATION.accept).orElseThrow(), Kind.STORY_CASE_FUNDED, bounty, cycle);
    }
    public static boolean boundTo(WorldChronicle h, UUID player, UUID caseId, UUID bounty) {
        UUID root = caseRoot(player, caseId);
        return status(h, player, root, Type.INVESTIGATION) == Status.FUNDED &&
                record(h, player, root, Kind.STORY_CASE_FUNDED).orElseThrow().subjects().equals(List.of(player, bounty));
    }
    /** Called only after native investigator work has been paid from that exact escrow. */
    public static Result paid(WorldChronicle h, UUID player, UUID caseId, UUID bounty, long cycle) {
        if (!boundTo(h, player, caseId, bounty)) return Result.CONFLICT;
        UUID root = caseRoot(player, caseId);
        return action(h, player, root, record(h, player, root, Kind.STORY_CASE_FUNDED).orElseThrow(), Type.INVESTIGATION.complete, bounty, cycle);
    }
    public static Result abandon(WorldChronicle h, UUID player, UUID root, Type type, long cycle) {
        var status = status(h, player, root, type);
        if (status != Status.ACCEPTED && status != Status.FUNDED && status != Status.DISPATCHED) return Result.CONFLICT;
        return action(h, player, root, record(h, player, root, type.accept).orElseThrow(), type.abandon, null, cycle);
    }
    public static List<Entry> journal(WorldChronicle h, UUID player, int limit) {
        if (limit < 1 || limit > 32) throw new IllegalArgumentException("Invalid story journal limit");
        var result = new ArrayList<Entry>();
        for (int i = h.archivedCount() - 1; i >= 0 && result.size() < limit; i--) {
            var e = h.archivedAt(i);
            if (e.visibility() != Visibility.PRIVATE || e.origin() != Origin.COMMITTED || !e.subjects().equals(List.of(player)) || e.causes().size() != 1) continue;
            for (Type type : Type.values()) if (e.kind() == type.accept && e.id().equals(id(player, e.causes().getFirst(), type.accept))) {
                UUID root = e.causes().getFirst(); result.add(new Entry(type, root, e.cycle(), status(h, player, root, type)));
            }
        }
        return List.copyOf(result);
    }
}
