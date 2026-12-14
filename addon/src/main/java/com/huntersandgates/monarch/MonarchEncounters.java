package com.huntersandgates.monarch;

import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.MonarchAuthorityJourney.Kind;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** A bounded subset of distinct native encounters. This record cannot
 * confer a claim, mastery, trial completion, or God status. */
public record MonarchEncounters(UUID owner,String monarch,UUID registration,
                                List<UUID> gates,List<UUID> elites,List<UUID> apex) {
    public enum Event { GATE, ELITE, APEX }
    private static final UUID ZERO=new UUID(0,0);
    private static final int GATES=5,VICTORIES=8;
    // Same difficult Gate, total victory and apex thresholds as Judgment Divine.
    // Extra outcomes live in a separate bounded suffix. Old saved prefixes
    // keep the exact original shape and their original validation limits.
    private static final int DIVINE_GATES=18,DIVINE_VICTORIES=24,DIVINE_APEX=6;
    private static final String MORE="continuation_v1";
    public MonarchEncounters {
        gates=List.copyOf(gates);elites=List.copyOf(elites);apex=List.copyOf(apex);
        var unique=new HashSet<UUID>();
        unique.add(ZERO);
        if(!MonarchAuthorityRules.IDENTITIES.contains(monarch)||!unique.add(Objects.requireNonNull(owner))
                ||!unique.add(Objects.requireNonNull(registration))||gates.size()>DIVINE_GATES||elites.size()>DIVINE_VICTORIES
                ||apex.size()>DIVINE_VICTORIES)throw new IllegalArgumentException("Invalid independent path");
        for(var row:List.of(gates,elites,apex))for(var key:row)
            if(!unique.add(key))throw new IllegalArgumentException("Repeated native encounter");
    }
    public MonarchEncounters record(Event type,UUID body){
        if(body==null||type==null||ZERO.equals(body)||owner.equals(body)||registration.equals(body)
                ||gates.contains(body)||elites.contains(body)||apex.contains(body))return this;
        var before=switch(type){case GATE->gates;case ELITE->elites;case APEX->apex;};
        if(before.size()>=(type==Event.GATE?DIVINE_GATES:DIVINE_VICTORIES))return this;
        var next=new ArrayList<>(before);next.add(body);
        return new MonarchEncounters(owner,monarch,registration,type==Event.GATE?next:gates,
                type==Event.ELITE?next:elites,type==Event.APEX?next:apex);
    }
    // Same Gate and victory counts as the first two Judgment milestones.
    // Independent holders need the complete earned core challenge chain in
    // place of Judgment's private Karma marks. Divine is separate from Authority.
    public Optional<AuthorityLedger.Stage> stage(boolean completedCore){
        int victories=elites.size()+apex.size();
        if(!completedCore||gates.size()<2||victories<3)return Optional.empty();
        return Optional.of(gates.size()>=GATES&&victories>=VICTORIES&&!apex.isEmpty()
                ?AuthorityLedger.Stage.COMPLETE:AuthorityLedger.Stage.PARTIAL);
    }
    boolean divine(){
        return gates.size()>=DIVINE_GATES && elites.size()+apex.size()>=DIVINE_VICTORIES && apex.size()>=DIVINE_APEX;
    }
    String divineObjective(){
        if(divine())return "Divine counterplay earned. God status is separate.";
        return "Next · Divine · Gates "+gates.size()+"/"+DIVINE_GATES+" · Elite or stronger victories "
                +(elites.size()+apex.size())+"/"+DIVINE_VICTORIES+" · Apex victories "+apex.size()+"/"+DIVINE_APEX;
    }
    String objective(boolean core){
        var earned=stage(core).orElse(null);
        if(earned==AuthorityLedger.Stage.COMPLETE)return "Complete Authority earned.";
        boolean partial=earned==AuthorityLedger.Stage.PARTIAL;
        return (partial?"Partial Authority earned. Next · Complete Authority":"Next · Partial Authority")
                +(core?"":" · Finish your core challenges through Transcendent mastery")
                +" · Gates "+gates.size()+"/"+(partial?GATES:2)
                +" · Elite or stronger victories "+(elites.size()+apex.size())+"/"+(partial?VICTORIES:3)
                +(partial?" · Apex victories "+apex.size()+"/1":"");
    }
    public CompoundTag save(){
        var tag=new CompoundTag();
        tag.putUUID("owner",owner);tag.putString("monarch",monarch);tag.putUUID("registration",registration);
        var more=new CompoundTag();
        writeSeries(tag,more,"gates",gates,GATES);
        writeSeries(tag,more,"elites",elites,VICTORIES);
        writeSeries(tag,more,"apex",apex,VICTORIES);
        if(!more.isEmpty())tag.put(MORE,more);
        return tag;
    }
    private static void writeSeries(CompoundTag tag, CompoundTag more, String name,List<UUID> items,int limit){
        put(tag,name,items.subList(0,Math.min(limit,items.size())));
        if(items.size()>limit)put(more,name,items.subList(limit,items.size()));
    }
    private static void put(CompoundTag tag,String name,List<UUID> items){
        var row=new CompoundTag();
        for(int i=0;i<items.size();i++)row.putUUID(Integer.toString(i),items.get(i));
        tag.put(name,row);
    }
    private static List<UUID> read(CompoundTag tag,String name,int limit){
        if(!tag.contains(name,Tag.TAG_COMPOUND))throw new IllegalArgumentException("Missing native outcomes");
        var row=tag.getCompound(name);
        if(row.size()>limit)throw new IllegalArgumentException("Unbounded native outcomes");
        var values=new ArrayList<UUID>();
        for(int i=0;i<row.size();i++){
            var key=Integer.toString(i);
            if(!row.hasUUID(key))throw new IllegalArgumentException("Invalid outcome ID");
            values.add(row.getUUID(key));
        }
        return values;
    }
    private static List<UUID> series(CompoundTag tag,String name,int prefixLimit,int totalLimit){
        var result=read(tag,name,prefixLimit);
        var more=tag.getCompound(MORE);
        if(more.contains(name)){
            if(result.size()!=prefixLimit)throw new IllegalArgumentException("Missing native prefix");
            result.addAll(read(more,name,totalLimit-prefixLimit));
        }
        return result;
    }
    public static MonarchEncounters load(CompoundTag tag){
        if(!tag.hasUUID("owner")||!tag.hasUUID("registration"))throw new IllegalArgumentException("Invalid path binding");
        var proof=new MonarchEncounters(tag.getUUID("owner"),tag.getString("monarch"),tag.getUUID("registration"),
                series(tag,"gates",GATES,DIVINE_GATES),series(tag,"elites",VICTORIES,DIVINE_VICTORIES),
                series(tag,"apex",VICTORIES,DIVINE_VICTORIES));
        if(!proof.save().equals(tag))throw new IllegalArgumentException("Unknown path data");
        return proof;
    }
    // Always validate the original frozen prefix. A later victory cannot
    // replace a consumed one and a newly seen apex cannot invalidate it.
    boolean contains(MonarchEncounters old){
        return owner.equals(old.owner)&&monarch.equals(old.monarch)&&registration.equals(old.registration)
                &&prefix(gates,old.gates)&&prefix(elites,old.elites)&&prefix(apex,old.apex);
    }
    private static boolean prefix(List<UUID> now,List<UUID> old){
        return now.size()>=old.size()&&now.subList(0,old.size()).equals(old);
    }
    boolean covers(Kind kind){
        return switch(kind){
            case PARTIAL->stage(true).isPresent();
            case COMPLETE->stage(true).orElse(null)==AuthorityLedger.Stage.COMPLETE;
            case DIVINE->divine();
            default->false;
        };
    }
}
