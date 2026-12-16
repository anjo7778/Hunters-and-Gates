package com.huntersandgates.society.commerce;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import static com.huntersandgates.society.commerce.CommerceState.*;

/**
 * Captured stacks are the actual native extraction receipt, not the recipe
 * preview. Originals remain unavailable until an explicit settlement.
 * The completed site receipt preserves protection until a later durable
 * checkpoint/reconciliation can safely clear the machine markers.
 */
final class WorkshopCollection {
    static final int MAX_CLOSED=128;
    record Capture(UUID job,CompoundTag output,CompoundTag pattern,long collectedAt){
        Capture{
            Objects.requireNonNull(job);output=output.copy();pattern=pattern.copy();
            if(collectedAt<0||output.isEmpty())throw new IllegalArgumentException("Invalid capture");
        }
        @Override public CompoundTag output(){return output.copy();}
        @Override public CompoundTag pattern(){return pattern.copy();}
    }
    record Closed(UUID job,UUID hunter,UUID outputLot,BlockPos station,BlockPos pylon,long cycle,
                  int country,int remainingMana,Map<UUID,CompoundTag> held){
        Closed{
            Objects.requireNonNull(job);Objects.requireNonNull(hunter);Objects.requireNonNull(outputLot);
            station=Objects.requireNonNull(station).immutable();pylon=Objects.requireNonNull(pylon).immutable();
            var snapshots=new LinkedHashMap<UUID,CompoundTag>();
            held.forEach((id,stack)->snapshots.put(Objects.requireNonNull(id),stack.copy()));
            held=Collections.unmodifiableMap(snapshots);
            if(!held.containsKey(outputLot)||held.isEmpty()||held.size()>WorkshopReservations.MAX_DEBITS+1
                ||held.values().stream().anyMatch(CompoundTag::isEmpty)||country<0||country>31
                ||remainingMana<0||remainingMana>10000||!outputLot.equals(job)||cycle<0||station.getY()!=pylon.getY()
                ||Math.abs((long)station.getX()-pylon.getX())+Math.abs((long)station.getZ()-pylon.getZ())!=1)
                throw new IllegalArgumentException("Invalid closed workshop receipt");
        }
        @Override public Map<UUID,CompoundTag> held(){
            var result=new LinkedHashMap<UUID,CompoundTag>();
            held.forEach((id,stack)->result.put(id,stack.copy()));
            return Collections.unmodifiableMap(result);
        }
    }
    private static boolean within(BlockPos a,BlockPos b,int radius){
        return Math.abs((long)a.getX()-b.getX())+Math.abs((long)a.getY()-b.getY())
            +Math.abs((long)a.getZ()-b.getZ())<=radius;
    }
    static boolean protects(CommerceState state,BlockPos pos,boolean perimeter){
        if(pos==null)return false;
        int radius=perimeter?1:0;
        for(var closed:state.workshopClosed.values())
            if(within(pos,closed.station(),radius)||within(pos,closed.pylon(),radius)
                ||within(pos,closed.pylon().above(),radius))return true;
        return false;
    }
    static boolean matches(WorkshopTransfers.Transfer transfer,Capture capture){
        return transfer!=null&&capture!=null&&capture.job().equals(transfer.job())
            &&capture.collectedAt()>=transfer.started()&&capture.collectedAt()-transfer.started()>=transfer.duration()-1L
            &&capture.output().equals(transfer.expectedOutput())&&capture.pattern().equals(transfer.pattern());
    }
    static boolean capacity(CommerceState state,WorkshopReservations.Job job){
        if(job==null||state.workshopClosed.size()>=MAX_CLOSED||state.workshopClosed.containsKey(job.id())
                ||state.lots.containsKey(job.id()))return false;
        long exhausted=job.debits().stream().filter(d->!d.pattern()
            &&WorkshopTransfers.count(d.snapshot())==d.count()).count();
        return (long)state.lots.size()-exhausted<MAX_LOTS;
    }
    static boolean begin(CommerceState state,WorkshopReservations.Job job){
        var transfer=state.workshopTransfers.get(job.id());
        if(transfer==null||transfer.phase()!=WorkshopTransfers.Phase.LOADED
                ||!WorkshopReservations.currentOriginals(state,job)||!capacity(state,job)
                ||state.workshopCaptures.containsKey(job.id()))return false;
        state.workshopTransfers.put(job.id(),transfer.phase(WorkshopTransfers.Phase.COLLECTING));
        state.changed();return true;
    }
    static boolean capture(CommerceState state,WorkshopReservations.Job job,Capture capture){
        var transfer=state.workshopTransfers.get(job.id());
        if(transfer==null||transfer.phase()!=WorkshopTransfers.Phase.COLLECTING
                ||!WorkshopReservations.currentOriginals(state,job)||!matches(transfer,capture)
                ||state.workshopCaptures.containsKey(job.id()))return false;
        state.workshopCaptures.put(job.id(),capture);
        state.workshopTransfers.put(job.id(),transfer.phase(WorkshopTransfers.Phase.CAPTURED));
        state.changed();return true;
    }
    /**
     * In-memory society transaction only. A native caller must first observe
     * the marked machine empty and prove the actual captured stacks. No
     * scheduler may call this until ordered persistence is verified.
     */
    static boolean settle(CommerceState state,WorkshopReservations.Job job,long cycle){
        var transfer=state.workshopTransfers.get(job.id());var capture=state.workshopCaptures.get(job.id());
        if(transfer==null||transfer.phase()!=WorkshopTransfers.Phase.CAPTURED||!matches(transfer,capture)
                ||!WorkshopReservations.currentOriginals(state,job)||!capacity(state,job)||cycle<0
                ||job.debits().stream().anyMatch(d->state.lots.get(d.lot()).lastActionCycle>cycle
                    ||state.lots.get(d.lot()).ownedSinceCycle>cycle))return false;
        var remaining=new LinkedHashMap<UUID,CompoundTag>();
        for(var debit:job.debits()){
            var original=debit.snapshot();
            if(!debit.pattern()){
                int left=WorkshopTransfers.count(original)-debit.count();
                if(left==0)original=new CompoundTag();else original.putInt("count",left);
            }
            remaining.put(debit.lot(),original);
        }
        // Build every value before changing any stock or production evidence.
        // The output uses the actual extracted tag, never a constructed result.
        var title=capture.output().getString("id");
        var product=new Lot(job.id(),Owner.hunter(job.hunter()),capture.output(),
            title.substring(0,Math.min(160,title.length())),cycle);
        product.stockCountry=job.country();product.lastActionCycle=cycle;
        product.bindWorkshopOutput(job);
        var held=new LinkedHashMap<UUID,CompoundTag>();
        remaining.forEach((id,stack)->{if(!stack.isEmpty())held.put(id,stack);});
        held.put(product.id,product.stack);
        var receipt=new Closed(job.id(),job.hunter(),product.id,job.station(),job.pylon(),cycle,job.country(),
            transfer.initialMana()-transfer.manaCost(),held);
        if(!state.recordProduction(job.production(),cycle))return false;
        for(var entry:remaining.entrySet()){
            var lot=state.lots.get(entry.getKey());
            if(entry.getValue().isEmpty()){state.lots.remove(lot.id);continue;}
            lot.stack=entry.getValue();lot.status=LotStatus.WORKSHOP_SETTLED;lot.workshopFor=job.id();lot.lastActionCycle=cycle;
        }
        product.status=LotStatus.WORKSHOP_SETTLED;product.workshopFor=job.id();
        state.lots.put(product.id,product);
        state.workshopCaptures.remove(job.id());state.workshopTransfers.remove(job.id());state.workshopJobs.remove(job.id());
        state.workshopClosed.put(job.id(),receipt);state.changed();return true;
    }
    static ListTag saveCaptures(CommerceState state){
        var list=new ListTag();
        for(var capture:state.workshopCaptures.values()){
            var row=new CompoundTag();row.putUUID("job",capture.job());row.put("output",capture.output());
            row.put("pattern",capture.pattern());row.putLong("collected",capture.collectedAt());list.add(row);
        }
        return list;
    }
    static ListTag saveClosed(CommerceState state){
        var list=new ListTag();
        for(var receipt:state.workshopClosed.values()){
            var row=new CompoundTag();row.putUUID("job",receipt.job());row.putUUID("hunter",receipt.hunter());
            row.putUUID("output_lot",receipt.outputLot());row.putLong("station",receipt.station().asLong());
            row.putLong("pylon",receipt.pylon().asLong());row.putLong("cycle",receipt.cycle());
            row.putInt("country",receipt.country());row.putInt("remaining_mana",receipt.remainingMana());
            var held=new ListTag();
            receipt.held().forEach((id,stack)->{
                var slot=new CompoundTag();slot.putUUID("lot",id);slot.put("stack",stack);held.add(slot);
            });
            row.put("held",held);list.add(row);
        }
        return list;
    }
    private static ListTag rows(CompoundTag root,String key,int max){
        if(!root.contains(key))return new ListTag();
        if(!(root.get(key) instanceof ListTag list)||list.size()>max
                ||!list.isEmpty()&&list.getElementType()!=Tag.TAG_COMPOUND)
            throw new IllegalArgumentException("Invalid workshop "+key);
        return list;
    }
    private static void require(CompoundTag tag,String key,int type){
        if(!tag.contains(key,type))throw new IllegalArgumentException("Missing workshop collection field "+key);
    }
    static void load(CommerceState state,CompoundTag root){
        for(var entry:rows(root,"workshop_captures",WorkshopReservations.MAX_JOBS)){
            var row=(CompoundTag)entry;
            require(row,"output",Tag.TAG_COMPOUND);require(row,"pattern",Tag.TAG_COMPOUND);require(row,"collected",Tag.TAG_LONG);
            var capture=new Capture(row.getUUID("job"),row.getCompound("output"),row.getCompound("pattern"),row.getLong("collected"));
            var transfer=state.workshopTransfers.get(capture.job());
            if(!matches(transfer,capture)||transfer.phase()!=WorkshopTransfers.Phase.CAPTURED
                ||state.workshopCaptures.putIfAbsent(capture.job(),capture)!=null)
                throw new IllegalArgumentException("Unmatched workshop capture");
        }
        for(var transfer:state.workshopTransfers.values())
            if((transfer.phase()==WorkshopTransfers.Phase.CAPTURED)!=state.workshopCaptures.containsKey(transfer.job()))
                throw new IllegalArgumentException("Missing workshop capture receipt");
        for(var entry:rows(root,"workshop_closed",MAX_CLOSED)){
            var row=(CompoundTag)entry;
            for(var key:List.of("station","pylon","cycle"))require(row,key,Tag.TAG_LONG);
            require(row,"country",Tag.TAG_INT);require(row,"remaining_mana",Tag.TAG_INT);
            var held=new LinkedHashMap<UUID,CompoundTag>();
            for(var value:rows(row,"held",WorkshopReservations.MAX_DEBITS+1)){
                var slot=(CompoundTag)value;require(slot,"stack",Tag.TAG_COMPOUND);
                if(held.putIfAbsent(slot.getUUID("lot"),slot.getCompound("stack"))!=null)
                    throw new IllegalArgumentException("Repeated settled workshop lot");
            }
            var receipt=new Closed(row.getUUID("job"),row.getUUID("hunter"),row.getUUID("output_lot"),
                BlockPos.of(row.getLong("station")),BlockPos.of(row.getLong("pylon")),row.getLong("cycle"),
                row.getInt("country"),row.getInt("remaining_mana"),held);
            if(state.workshopJobs.containsKey(receipt.job())||state.workshopClosed.containsKey(receipt.job())
                    ||state.workshopJobs.values().stream().anyMatch(job->job.hunter().equals(receipt.hunter())||overlaps(receipt,job))
                    ||state.workshopClosed.values().stream().anyMatch(old->old.hunter().equals(receipt.hunter()))
                    ||protects(state,receipt.station(),false)||protects(state,receipt.pylon(),false)
                    ||protects(state,receipt.pylon().above(),false))
                throw new IllegalArgumentException("Conflicting closed workshop receipt");
            state.workshopClosed.put(receipt.job(),receipt);
            if(!currentHeld(state,receipt))throw new IllegalArgumentException("Unmatched settled workshop stock");
        }
        for(var lot:state.lots.values())if(lot.status==LotStatus.WORKSHOP_SETTLED){
            var receipt=state.workshopClosed.get(lot.workshopFor);
            if(receipt==null||!receipt.held().containsKey(lot.id))
                throw new IllegalArgumentException("Orphan settled workshop stock");
        }
    }
    /** The exact closed receipt is the only authority for releasing held lots. */
    static boolean currentHeld(CommerceState state,Closed receipt){
        if(receipt==null||!receipt.equals(state.workshopClosed.get(receipt.job())))return false;
        for(var entry:receipt.held().entrySet()){
            var lot=state.lots.get(entry.getKey());
            if(lot==null||lot.status!=LotStatus.WORKSHOP_SETTLED||!receipt.job().equals(lot.workshopFor)
                    ||!lot.owner.equals(Owner.hunter(receipt.hunter()))||lot.stockCountry!=receipt.country()
                    ||lot.uniqueAegis||lot.equipped||!lot.armorSlot.isEmpty()||lot.armorViewEntity!=null
                    ||!lot.accessorySlot.isEmpty()||lot.bidder!=null||lot.regionalBid||lot.freight!=null
                    ||lot.refining!=null||lot.refiningFor!=null||!lot.stack.equals(entry.getValue()))return false;
        }
        return true;
    }
    /** Call only after verifying the settled save and empty, unmarked native machines on disk. */
    static boolean releaseSettled(CommerceState state,Closed receipt){
        if(!currentHeld(state,receipt))return false;
        for(var id:receipt.held().keySet()){
            var lot=state.lots.get(id);lot.status=LotStatus.STORED;lot.workshopFor=null;
        }
        state.workshopClosed.remove(receipt.job());state.changed();return true;
    }
    /** Undo an unconfirmed in-memory release before returning to the
     * server tick. No physical output is recreated or consumed again. */
    static boolean restoreHold(CommerceState state,Closed receipt){
        if(state.workshopClosed.containsKey(receipt.job())||state.workshopJobs.containsKey(receipt.job()))return false;
        for(var entry:receipt.held().entrySet()){
            var lot=state.lots.get(entry.getKey());
            if(lot==null||lot.status!=LotStatus.STORED||lot.workshopFor!=null
                    ||!lot.owner.equals(Owner.hunter(receipt.hunter()))||lot.stockCountry!=receipt.country()
                    ||!lot.stack.equals(entry.getValue())||lot.equipped||lot.bidder!=null
                    ||!lot.armorSlot.isEmpty()||lot.armorViewEntity!=null||!lot.accessorySlot.isEmpty()
                    ||lot.uniqueAegis||lot.freight!=null||lot.regionalBid||lot.refining!=null||lot.refiningFor!=null)return false;
        }
        for(var id:receipt.held().keySet()){
            var lot=state.lots.get(id);lot.status=LotStatus.WORKSHOP_SETTLED;lot.workshopFor=receipt.job();
        }
        state.workshopClosed.put(receipt.job(),receipt);state.changed();return true;
    }
    private static boolean overlaps(Closed closed,WorkshopReservations.Job job){
        var a=Set.of(closed.station(),closed.pylon(),closed.pylon().above());
        return a.contains(job.station())||a.contains(job.pylon())||a.contains(job.pylon().above());
    }
    private WorkshopCollection(){}
}
