package com.huntersandgates.society.commerce;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * A persistent transfer intent keeps every original lot unavailable until
 * actual native custody can be reconciled. Snapshots are evidence, not stock
 * that can be redeemed, refunded or reinserted.
 */
final class WorkshopTransfers {
    enum Phase { INTENT, LOADED, COLLECTING, CAPTURED, QUARANTINED }
    record Transfer(UUID job,Phase phase,long started,int initialMana,int manaCost,int duration,
                    String mode,int patternSlot,int outputSlot,List<CompoundTag> inputs,
                    CompoundTag pattern,CompoundTag expectedOutput){
        Transfer{
            Objects.requireNonNull(job);Objects.requireNonNull(phase);
            inputs=inputs.stream().map(CompoundTag::copy).toList();
            pattern=pattern.copy();expectedOutput=expectedOutput.copy();
            if(started<0||initialMana<1||initialMana>10000||manaCost<1||manaCost>initialMana
                    ||duration<1||duration>72000||!Set.of("ASSEMBLY","SHAPING").contains(mode)
                    ||patternSlot<2||patternSlot>=16||outputSlot<2||outputSlot>=16||patternSlot==outputSlot
                    ||inputs.size()!=2||inputs.stream().allMatch(CompoundTag::isEmpty)
                    ||!validStack(expectedOutput)||count(expectedOutput)!=1
                    ||!validOrEmpty(pattern)||!pattern.isEmpty()&&count(pattern)!=1
                    ||mode.equals("SHAPING")==pattern.isEmpty()
                    ||inputs.stream().anyMatch(x->!validOrEmpty(x)))
                throw new IllegalArgumentException("Invalid workshop transfer snapshot");
        }
        @Override public List<CompoundTag> inputs(){return inputs.stream().map(CompoundTag::copy).toList();}
        @Override public CompoundTag pattern(){return pattern.copy();}
        @Override public CompoundTag expectedOutput(){return expectedOutput.copy();}
        Transfer phase(Phase next){
            return new Transfer(job,next,started,initialMana,manaCost,duration,mode,patternSlot,outputSlot,inputs,pattern,expectedOutput);
        }
        CompoundTag insertion(int slot){
            if(slot>=0&&slot<2)return inputs.get(slot).copy();
            if(slot==patternSlot)return pattern.copy();
            return new CompoundTag();
        }
    }
    static int count(CompoundTag stack){return stack.contains("count")?stack.getInt("count"):1;}
    private static boolean validStack(CompoundTag stack){
        return !stack.isEmpty()&&stack.contains("id",Tag.TAG_STRING)&&!stack.getString("id").isBlank()
            &&(!stack.contains("count")||stack.contains("count",Tag.TAG_INT))&&count(stack)>=1&&count(stack)<=64;
    }
    private static boolean validOrEmpty(CompoundTag stack){return stack.isEmpty()||validStack(stack);}
    private static CompoundTag identity(CompoundTag stack){
        var key=stack.copy();key.remove("count");return key;
    }
    /** Exact component identity and quantity of reserved originals, not a second material source. */
    static boolean matches(WorkshopReservations.Job job,Transfer transfer){
        if(job==null||transfer==null||!job.id().equals(transfer.job())||transfer.started()<job.observedAt()
                ||!job.production().item().equals(transfer.expectedOutput().getString("id")))return false;
        var expected=new HashMap<CompoundTag,Integer>();var actual=new HashMap<CompoundTag,Integer>();
        CompoundTag pattern=new CompoundTag();
        for(var debit:job.debits()){
            var original=debit.snapshot();
            if(debit.pattern())pattern=identity(original);
            else expected.merge(identity(original),debit.count(),Integer::sum);
        }
        for(var stack:transfer.inputs())if(!stack.isEmpty())actual.merge(identity(stack),count(stack),Integer::sum);
        return expected.equals(actual)&&pattern.equals(identity(transfer.pattern()));
    }
    static boolean begin(CommerceState state,WorkshopReservations.Job job,Transfer transfer){
        if(transfer==null||transfer.phase()!=Phase.INTENT||!matches(job,transfer)
                ||!WorkshopReservations.currentOriginals(state,job)||state.workshopTransfers.containsKey(job.id()))return false;
        state.workshopTransfers.put(job.id(),transfer);state.changed();return true;
    }
    static boolean loaded(CommerceState state,UUID id){
        var transfer=state.workshopTransfers.get(id);
        if(transfer==null||transfer.phase()!=Phase.INTENT)return false;
        state.workshopTransfers.put(id,transfer.phase(Phase.LOADED));state.changed();return true;
    }
    static void quarantine(CommerceState state,UUID id){
        var transfer=state.workshopTransfers.get(id);
        if(transfer!=null&&transfer.phase()!=Phase.QUARANTINED&&transfer.phase()!=Phase.CAPTURED){
            state.workshopTransfers.put(id,transfer.phase(Phase.QUARANTINED));state.changed();
        }
    }
    static ListTag save(CommerceState state){
        var rows=new ListTag();
        for(var transfer:state.workshopTransfers.values()){
            var row=new CompoundTag();row.putUUID("job",transfer.job());row.putString("phase",transfer.phase().name());
            row.putLong("started",transfer.started());row.putInt("initial_mana",transfer.initialMana());
            row.putInt("mana_cost",transfer.manaCost());row.putInt("duration",transfer.duration());row.putString("mode",transfer.mode());
            row.putInt("pattern_slot",transfer.patternSlot());row.putInt("output_slot",transfer.outputSlot());
            var inputs=new ListTag();for(var stack:transfer.inputs())inputs.add(stack);
            row.put("inputs",inputs);row.put("pattern",transfer.pattern());row.put("expected_output",transfer.expectedOutput());
            rows.add(row);
        }
        return rows;
    }
    private static void require(CompoundTag tag,String key,int type){
        if(!tag.contains(key,type))throw new IllegalArgumentException("Missing workshop transfer field: "+key);
    }
    static void load(CommerceState state,CompoundTag root){
        if(!root.contains("workshop_transfers"))return;
        require(root,"workshop_transfers",Tag.TAG_LIST);
        var rows=(ListTag)root.get("workshop_transfers");
        if(rows.size()>WorkshopReservations.MAX_JOBS||!rows.isEmpty()&&rows.getElementType()!=Tag.TAG_COMPOUND)
            throw new IllegalArgumentException("Invalid transfer list");
        for(var entry:rows){
            var row=(CompoundTag)entry;
            for(var key:List.of("initial_mana","mana_cost","duration","pattern_slot","output_slot"))require(row,key,Tag.TAG_INT);
            for(var key:List.of("phase","mode"))require(row,key,Tag.TAG_STRING);
            require(row,"started",Tag.TAG_LONG);require(row,"inputs",Tag.TAG_LIST);
            require(row,"pattern",Tag.TAG_COMPOUND);require(row,"expected_output",Tag.TAG_COMPOUND);
            var inputs=(ListTag)row.get("inputs");
            if(inputs.size()!=2||inputs.getElementType()!=Tag.TAG_COMPOUND)throw new IllegalArgumentException("Invalid transfer slots");
            var transfer=new Transfer(row.getUUID("job"),Phase.valueOf(row.getString("phase")),row.getLong("started"),
                row.getInt("initial_mana"),row.getInt("mana_cost"),row.getInt("duration"),row.getString("mode"),
                row.getInt("pattern_slot"),row.getInt("output_slot"),List.of(inputs.getCompound(0),inputs.getCompound(1)),
                row.getCompound("pattern"),row.getCompound("expected_output"));
            if(!matches(state.workshopJobs.get(transfer.job()),transfer)
                    ||state.workshopTransfers.putIfAbsent(transfer.job(),transfer)!=null)
                throw new IllegalArgumentException("Unmatched or duplicate transfer");
        }
    }
    private WorkshopTransfers(){}
}
