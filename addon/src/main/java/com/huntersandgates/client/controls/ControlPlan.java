package com.huntersandgates.client.controls;

import java.util.*;

/** Immutable native-binding review. No Minecraft state or files are changed here. */
public final class ControlPlan {
    public record Chord(String key, String modifier) {
        public boolean bound() { return !key.equals("key.keyboard.unknown"); }
    }
    public record Binding(String id, String label, Chord chord, String context) {}
    public record ContextPair(String first, String second) {
        public static ContextPair of(String a, String b) { return a.compareTo(b)<=0?new ContextPair(a,b):new ContextPair(b,a); }
    }
    public record Snapshot(List<Binding> bindings, Set<ContextPair> overlaps,
                           Set<String> inGame, Map<String,Set<String>> modifierKeys) {
        public Snapshot {
            bindings=List.copyOf(bindings);overlaps=Set.copyOf(overlaps);inGame=Set.copyOf(inGame);
            var keys=new HashMap<String,Set<String>>();modifierKeys.forEach((k,v)->keys.put(k,Set.copyOf(v)));modifierKeys=Map.copyOf(keys);
            if(bindings.stream().map(Binding::id).distinct().count()!=bindings.size())
                throw new IllegalArgumentException("Duplicate native mapping names; use native Key Binds.");
        }
        public Binding get(String id) { return bindings.stream().filter(b->b.id.equals(id)).findFirst().orElseThrow(); }
    }
    public record Change(List<String> ids, String label, Chord before, Chord after, String reason) {
        public Change { ids=List.copyOf(ids); }
    }
    public record Review(Snapshot source,List<Change> changes,int unresolved) {
        public Review { changes=List.copyOf(changes); }
    }
    public record Receipt(Snapshot before,List<Change> changes) {
        public Receipt { changes=List.copyOf(changes); }
    }
    public record Undo(List<Change> changes,int skipped) {
        public Undo { changes=List.copyOf(changes); }
    }
    public record Conflict(Binding first, Binding second) {}
    public record Conflicts(List<Conflict> pairs, boolean truncated) {
        public Conflicts { pairs=List.copyOf(pairs); }
    }

    /** The same native context/modifier rules as review, without proposing or applying edits. */
    public static Conflicts inspect(Snapshot snapshot, int maximum) {
        if (maximum < 1 || maximum > 128 || snapshot.bindings.size() > 2048)
            throw new IllegalArgumentException("Control inspection exceeds its observation bound");
        var result=new ArrayList<Conflict>();
        for(int a=0;a<snapshot.bindings.size();a++)for(int b=a+1;b<snapshot.bindings.size();b++) {
            var first=snapshot.bindings.get(a);var second=snapshot.bindings.get(b);
            if(!conflict(snapshot,first,first.chord,second,second.chord))continue;
            if(result.size()==maximum)return new Conflicts(result,true);
            result.add(new Conflict(first,second));
        }
        return new Conflicts(result,false);
    }

    private static final Set<String> ATTACK=Set.of("key.attack","key.sololeveling.ddd","key.epicfight.attack","key.epicfight.weapon_innate_skill");
    private static final Set<String> USE=Set.of("key.use","key.sololeveling.d","key.epicfight.guard");
    private static final Set<String> JUMP=Set.of("key.jump","key.sololeveling.triple_jump","key.epicfight.mover_skill","key.parcool.WallJump");
    private static final Set<String> RUN=Set.of("key.sprint","key.parcool.FastRun");
    private static final Set<String> MIDDLE=Set.of("key.pickItem","key.epicfight.lock_on_shift_freely");
    private static final Set<String> EVADE=Set.of("key.parcool.Breakfall","key.parcool.Dodge","key.parcool.HorizontalWallRun");
    private static final Set<String> TRAVERSE=Set.of("key.parcool.ClingToCliff","key.parcool.RideZipline","key.parcool.WallSlide","key.parcool.Vault","key.parcool.HangDown");
    private static final List<Set<String>> SHARED=List.of(ATTACK,USE,JUMP,RUN,MIDDLE,EVADE,TRAVERSE,
            Set.of("key.saveToolbarActivator","key.sololeveling.ability_2"),
            Set.of("key.loadToolbarActivator","key.sololeveling.ability_1"));
    /** These native keys have hardcoded game/UI actions or are reserved for the owner's mouse wheel. */
    public static final Set<String> RESERVED=Set.of("key.keyboard.escape","key.keyboard.enter","key.keyboard.tab",
            "key.keyboard.f1","key.keyboard.f2","key.keyboard.f3","key.keyboard.f4","key.keyboard.f5",
            "key.keyboard.f10","key.keyboard.f11","key.keyboard.f12",
            "key.keyboard.left.shift","key.keyboard.right.shift","key.keyboard.left.control","key.keyboard.right.control",
            "key.keyboard.left.alt","key.keyboard.right.alt","key.keyboard.left.win","key.keyboard.right.win",
            "key.keyboard.caps.lock","key.keyboard.num.lock","key.keyboard.scroll.lock","key.keyboard.unknown");
    private ControlPlan() {}

    private static int priority(String id) {
        if(Set.of("key.epicfight.switch_mode","key.epicfight.dodge").contains(id))return 0;
        if(id.startsWith("key.sololeveling.")||id.startsWith("key.slrdungeons.")||id.startsWith("key.hunter_society."))return 1;
        if(id.startsWith("key.epicfight."))return 2;
        if(id.startsWith("key.sls."))return 3;
        if(id.startsWith("key.parcool."))return 4;
        return 0; // Unknown mods and vanilla are never reassigned automatically.
    }
    private static boolean intentional(String a,String b) { return SHARED.stream().anyMatch(s->s.contains(a)&&s.contains(b)); }
    private static boolean sharedRun(Snapshot s,Chord chord) {
        return chord.bound()&&RUN.stream().allMatch(id->s.bindings.stream()
                .anyMatch(b->b.id.equals(id)&&b.chord.equals(chord)));
    }
    private static int priority(Snapshot s,Binding b) {
        // Vanilla sprint is retained, so never split its intentionally shared Fast Run key.
        return RUN.contains(b.id)&&sharedRun(s,b.chord)?0:priority(b.id);
    }
    public static boolean collides(Snapshot s,Binding a,Chord ak,Binding b,Chord bk) {
        if(!ak.bound()||!bk.bound()||!s.overlaps.contains(ContextPair.of(a.context,b.context)))return false;
        if(s.modifierKeys.getOrDefault(ak.modifier,Set.of()).contains(bk.key)
                ||s.modifierKeys.getOrDefault(bk.modifier,Set.of()).contains(ak.key))return true;
        return ak.key.equals(bk.key)&&(ak.modifier.equals(bk.modifier)
                ||((s.inGame.contains(a.context)||s.inGame.contains(b.context))&&(ak.modifier.equals("NONE")||bk.modifier.equals("NONE"))));
    }
    private static boolean conflict(Snapshot s,Binding a,Chord ak,Binding b,Chord bk) {
        return !intentional(a.id,b.id)&&actionableCollision(s,a,ak,b,bk);
    }
    private static boolean retainedRunCarrier(Snapshot s,Binding run,Chord carrier,Binding shortcut,Chord chord) {
        // NeoForge reports modifier-carrier warnings separately from primary-key
        // activation. ParCool deliberately uses Ctrl for Fast Run and Ctrl+P for
        // Enable. Retain that shared sprint carrier, including if Enable's primary
        // key is reassigned. This does not exempt Ctrl+P versus plain P, custom
        // split sprint keys, or any other action/modifier relationship.
        return RUN.contains(run.id)&&shortcut.id.equals("key.parcool.Enable")
                &&carrier.modifier.equals("NONE")&&chord.modifier.equals("CONTROL")
                &&!carrier.key.equals(chord.key)&&sharedRun(s,carrier)
                &&s.modifierKeys.getOrDefault("CONTROL",Set.of()).contains(carrier.key);
    }
    private static boolean actionableCollision(Snapshot s,Binding a,Chord ak,Binding b,Chord bk) {
        return collides(s,a,ak,b,bk)&&!retainedRunCarrier(s,a,ak,b,bk)&&!retainedRunCarrier(s,b,bk,a,ak);
    }
    private static List<Binding> group(Snapshot s,Binding b) {
        var shared=EVADE.contains(b.id)?EVADE:TRAVERSE.contains(b.id)?TRAVERSE:Set.of(b.id);
        return s.bindings.stream().filter(x->shared.contains(x.id)&&x.chord.equals(b.chord)).toList();
    }
    public static Review suggest(Snapshot s,List<String> candidateKeys) {
        var ordered=new ArrayList<>(s.bindings);
        ordered.sort(Comparator.comparingInt((Binding b)->priority(s,b)).thenComparing(Binding::id));
        var visited=new HashSet<String>();var fixed=new ArrayList<Binding>();var changes=new ArrayList<Change>();
        int unresolved=0;
        for(var binding:ordered){
            if(!visited.add(binding.id))continue;
            var group=group(s,binding);group.forEach(b->visited.add(b.id));
            var blockers=fixed.stream().filter(other->group.stream().anyMatch(b->conflict(s,b,b.chord,other,other.chord))).toList();
            if(!binding.chord.bound()||blockers.isEmpty()){fixed.addAll(group);continue;}
            if(priority(s,binding)==0){unresolved++;fixed.addAll(group);continue;}
            Chord target=null;
            for(String key:candidateKeys){
                if(RESERVED.contains(key))continue;
                var proposed=new Chord(key,binding.chord.modifier);
                // Block even occupied keys with disjoint contexts: recommendations remain
                // safe if another screen/mod later changes the active input context.
                if(s.bindings.stream().anyMatch(b->b.chord.key.equals(key)))continue;
                if(changes.stream().anyMatch(c->c.after.key.equals(key)))continue;
                if(group.stream().anyMatch(b->s.bindings.stream().anyMatch(other->!group.contains(other)&&actionableCollision(s,b,proposed,other,other.chord))))continue;
                target=proposed;break;
            }
            if(target==null){unresolved++;fixed.addAll(group);continue;}
            String label=group.size()==1?binding.label:EVADE.contains(binding.id)?"Parkour evade / breakfall / wall run":"Parkour climb / vault / zipline";
            String reason="Shares input with "+String.join(", ",blockers.stream().map(Binding::label).distinct().toList());
            var change=new Change(group.stream().map(Binding::id).toList(),label,binding.chord,target,reason);
            changes.add(change);
            for(var b:group)fixed.add(new Binding(b.id,b.label,target,b.context));
        }
        return new Review(s,changes,unresolved);
    }
    public static void validate(Review review,List<Change> selected,Snapshot now) {
        if(!review.source.equals(now))throw new IllegalStateException("Bindings changed. Refresh the review before applying.");
        if(selected.isEmpty())throw new IllegalStateException("Select at least one suggestion.");
        if(!review.changes.containsAll(selected)||new HashSet<>(selected).size()!=selected.size())throw new IllegalArgumentException("Unknown suggestion.");
        var targets=new HashMap<String,Chord>();
        for(var change:selected){
            if(RESERVED.contains(change.after.key))throw new IllegalArgumentException("Reserved input.");
            for(String id:change.ids){
                if(RUN.contains(id)&&sharedRun(now,now.get(id).chord))throw new IllegalArgumentException("Keep shared Sprint / Fast Run input.");
                if(targets.put(id,change.after)!=null||!now.get(id).chord.equals(change.before))throw new IllegalStateException("Binding changed.");
            }
        }
        for(var a:now.bindings)if(targets.containsKey(a.id))for(var b:now.bindings){
            if(a.id.equals(b.id))continue;
            if(conflict(now,a,targets.get(a.id),b,targets.getOrDefault(b.id,b.chord)))throw new IllegalStateException("Suggestion now conflicts. Refresh the review.");
        }
    }
    /** Undo only unchanged applied groups; never replace later personal edits or new occupants. */
    public static Undo safeUndo(Receipt receipt,Snapshot now) {
        var undo=new ArrayList<Change>();var targets=new HashMap<String,Chord>();int skipped=0;
        for(var change:receipt.changes){
            boolean unchanged=change.ids.stream().allMatch(id->now.bindings.stream().anyMatch(b->b.id.equals(id)
                    &&b.chord.equals(change.after)&&b.context.equals(receipt.before.get(id).context)));
            if(!unchanged){skipped++;continue;}
            boolean unsafe=false;
            for(String id:change.ids){
                var a=now.get(id);
                for(var b:now.bindings){
                    if(change.ids.contains(b.id))continue;
                    Chord other=targets.getOrDefault(b.id,b.chord);
                    if(!conflict(now,a,change.before,b,other))continue;
                    var oldOther=receipt.before.bindings.stream().filter(v->v.id.equals(b.id)).findFirst().orElse(null);
                    if(oldOther==null||!oldOther.chord.equals(other)
                            ||!conflict(receipt.before,receipt.before.get(id),change.before,oldOther,oldOther.chord)){unsafe=true;break;}
                }
                if(unsafe)break;
            }
            if(unsafe){skipped++;continue;}
            undo.add(new Change(change.ids,change.label,change.after,change.before,"Undo last review"));
            for(String id:change.ids)targets.put(id,change.before);
        }
        return new Undo(undo,skipped);
    }
}
