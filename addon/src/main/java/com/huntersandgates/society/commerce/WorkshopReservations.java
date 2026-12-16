package com.huntersandgates.society.commerce;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import static com.huntersandgates.society.commerce.CommerceState.*;

/**
 * Pre-transfer reservation of original commerce stock and a physical worksite.
 * No station IO is authorized by this ledger alone. Never release or reuse this
 * protocol after physical transfer: the next lifecycle must have distinct
 * durable in-machine custody and recovery.
 */
final class WorkshopReservations {
    static final int MAX_JOBS=128, MAX_DEBITS=65;
    record Debit(UUID lot,int count,boolean pattern,CompoundTag snapshot){
        Debit{
            Objects.requireNonNull(lot); Objects.requireNonNull(snapshot);
            snapshot=snapshot.copy();
            if(snapshot.isEmpty()||!snapshot.contains("id",Tag.TAG_STRING)
                    ||snapshot.getString("id").isBlank()||count<1||count>64
                    ||snapshot.contains("count")&&(!snapshot.contains("count",Tag.TAG_INT)||snapshot.getInt("count")>64)
                    ||count>(snapshot.contains("count")?snapshot.getInt("count"):1)
                    ||pattern&&(count!=1||(snapshot.contains("count")?snapshot.getInt("count"):1)!=1))
                throw new IllegalArgumentException("Invalid original workshop debit");
        }
        @Override public CompoundTag snapshot(){return snapshot.copy();}
    }
    record Job(UUID id,UUID hunter,UUID presence,String facility,String infrastructure,UUID deedOwner,long version,
               int country,BlockPos station,BlockPos pylon,IndustrialKnowledge.Key production,
               long observedAt,List<Debit> debits){
        Job{
            Objects.requireNonNull(id);Objects.requireNonNull(hunter);Objects.requireNonNull(presence);
            Objects.requireNonNull(deedOwner);Objects.requireNonNull(production);
            station=Objects.requireNonNull(station).immutable();pylon=Objects.requireNonNull(pylon).immutable();
            debits=List.copyOf(debits);
            if(facility==null||facility.isBlank()||facility.length()>256||infrastructure==null||infrastructure.isBlank()
                ||infrastructure.length()>256||version<0||country<0||country>31||observedAt<0
                ||production.country()!=country||!production.recipe().startsWith("huntersgates:forgeworks/")
                ||station.getY()!=pylon.getY()||Math.abs((long)station.getX()-pylon.getX())
                    +Math.abs((long)station.getZ()-pylon.getZ())!=1
                ||debits.isEmpty()||debits.size()>MAX_DEBITS)
                throw new IllegalArgumentException("Invalid workshop reservation");
            var ids=new HashSet<UUID>();int patterns=0,inputs=0;
            for(var debit:debits){
                if(!ids.add(debit.lot()))throw new IllegalArgumentException("Repeated workshop lot");
                if(debit.pattern())patterns++;else inputs+=debit.count();
            }
            if(patterns>1||inputs<1||inputs>64)throw new IllegalArgumentException("Invalid workshop materials");
        }
    }
    private static boolean compatible(Job a,Job b){
        // One job per specialist and per facility. Also exclude shared or
        // overlapping physical station/pylon cells across different deeds.
        return !a.hunter().equals(b.hunter())&&!a.presence().equals(b.presence())
            &&!a.facility().equals(b.facility())
            &&Collections.disjoint(Set.of(a.station(),a.pylon(),a.pylon().above()),
                Set.of(b.station(),b.pylon(),b.pylon().above()));
    }
    private static boolean unencumbered(Lot lot,Job job,Debit debit,boolean locked){
        return lot!=null&&lot.owner.equals(Owner.hunter(job.hunter()))&&lot.stockCountry==job.country()
            &&lot.stockedAt(job.country(),job.infrastructure(),job.facility(),job.deedOwner(),job.version())
            &&lot.status==(locked?LotStatus.WORKSHOP_RESERVED:LotStatus.STORED)
            &&Objects.equals(lot.workshopFor,locked?job.id():null)
            &&!lot.uniqueAegis&&!lot.equipped&&lot.armorSlot.isEmpty()&&lot.armorViewEntity==null
            &&lot.accessorySlot.isEmpty()&&lot.bidder==null&&!lot.regionalBid&&lot.freight==null
            &&lot.refining==null&&lot.refiningFor==null&&lot.stack.equals(debit.snapshot());
    }
    static boolean working(CommerceState state,UUID hunter){
        return state.workshopJobs.values().stream().anyMatch(job->job.hunter().equals(hunter))
            ||state.workshopClosed.values().stream().anyMatch(receipt->receipt.hunter().equals(hunter))
            ||WorkshopFuel.working(state,hunter);
    }
    /** Site claims are tied to the saved reservation, not a transient actor.
     * The immediate six-sided perimeter is protected against adjacent
     * placement and removal; this is not a native mana-network boundary.
     */
    static boolean protects(CommerceState state,BlockPos position,boolean perimeter){
        if(position==null)return false;
        if(WorkshopCollection.protects(state,position,perimeter)||WorkshopFuel.protects(state,position,perimeter))return true;
        int radius=perimeter?1:0;
        for(var job:state.workshopJobs.values())
            if(within(position,job.station(),radius)||within(position,job.pylon(),radius)
                    ||within(position,job.pylon().above(),radius))return true;
        return false;
    }
    private static boolean within(BlockPos a,BlockPos b,int radius){
        return Math.abs((long)a.getX()-b.getX())+Math.abs((long)a.getY()-b.getY())
            +Math.abs((long)a.getZ()-b.getZ())<=radius;
    }
    static boolean currentOriginals(CommerceState state,Job job){
        if(job==null||!job.equals(state.workshopJobs.get(job.id()))||otherWork(state,job.hunter()))return false;
        for(var debit:job.debits())
            if(!unencumbered(state.lots.get(debit.lot()),job,debit,true))return false;
        return true;
    }
    private static boolean otherWork(CommerceState state,UUID hunter){
        return state.orders.values().stream().anyMatch(order->order.specialist.equals(hunter)&&order.status==OrderStatus.WORKING)
            ||state.lots.values().stream().anyMatch(lot->lot.owner.equals(Owner.hunter(hunter))&&lot.status==LotStatus.REFINING);
    }
    /**
     * Atomic in-memory pre-transfer transaction. Call only on the native
     * server thread from a fresh authenticated admission, once physical
     * access protection exists. This method is deliberately not scheduled.
     */
    static boolean reserve(CommerceState state,Job job){
        if(state.workshopJobs.size()>=MAX_JOBS||state.workshopJobs.containsKey(job.id())
                ||state.workshopClosed.containsKey(job.id())||state.workshopClosed.values().stream().anyMatch(receipt->receipt.hunter().equals(job.hunter()))
                ||WorkshopCollection.protects(state,job.station(),false)
                ||WorkshopCollection.protects(state,job.pylon(),false)||WorkshopCollection.protects(state,job.pylon().above(),false)
                ||WorkshopFuel.working(state,job.hunter())||WorkshopFuel.protects(state,job.station(),false)
                ||WorkshopFuel.protects(state,job.pylon(),false)||WorkshopFuel.protects(state,job.pylon().above(),false)
                ||otherWork(state,job.hunter())||!state.canReserveProduction(job.production())
                ||state.workshopJobs.values().stream().anyMatch(old->!compatible(old,job)))return false;
        for(var debit:job.debits())if(!unencumbered(state.lots.get(debit.lot()),job,debit,false))return false;
        for(var debit:job.debits()){
            var lot=state.lots.get(debit.lot());lot.status=LotStatus.WORKSHOP_RESERVED;lot.workshopFor=job.id();
        }
        state.workshopJobs.put(job.id(),job);state.changed();return true;
    }
    /** Only a pre-transfer reservation may use this exact, no-refund release. */
    static boolean release(CommerceState state,UUID id){
        var job=state.workshopJobs.get(id);if(job==null||state.workshopTransfers.containsKey(id))return false;
        for(var debit:job.debits())if(!unencumbered(state.lots.get(debit.lot()),job,debit,true))return false;
        for(var debit:job.debits()){
            var lot=state.lots.get(debit.lot());lot.status=LotStatus.STORED;lot.workshopFor=null;
        }
        state.workshopJobs.remove(id);state.changed();return true;
    }
    static ListTag save(CommerceState state){
        var rows=new ListTag();
        for(var job:state.workshopJobs.values()){
            var tag=new CompoundTag();
            tag.putUUID("id",job.id());tag.putUUID("hunter",job.hunter());tag.putUUID("presence",job.presence());
            tag.putString("facility",job.facility());tag.putString("infrastructure",job.infrastructure());
            tag.putUUID("deed_owner",job.deedOwner());tag.putLong("version",job.version());
            tag.putInt("country",job.country());tag.putLong("station",job.station().asLong());tag.putLong("pylon",job.pylon().asLong());
            tag.putLong("seed",job.production().countrySeed());tag.putString("recipe",job.production().recipe());
            tag.putString("item",job.production().item());tag.putLong("observed",job.observedAt());
            var debits=new ListTag();
            for(var debit:job.debits()){
                var row=new CompoundTag();row.putUUID("lot",debit.lot());row.putInt("count",debit.count());
                row.putBoolean("pattern",debit.pattern());row.put("snapshot",debit.snapshot());debits.add(row);
            }
            tag.put("debits",debits);rows.add(tag);
        }
        return rows;
    }
    private static void require(CompoundTag tag,String key,int type){
        if(!tag.contains(key,type))throw new IllegalArgumentException("Missing workshop field: "+key);
    }
    static void load(CommerceState state,CompoundTag root){
        if(root.contains("workshop_jobs")){
            require(root,"workshop_jobs",Tag.TAG_LIST);
            var rows=(ListTag)root.get("workshop_jobs");
            if(rows.size()>MAX_JOBS||!rows.isEmpty()&&rows.getElementType()!=Tag.TAG_COMPOUND)
                throw new IllegalArgumentException("Invalid workshop reservation list");
            for(var element:rows){
                var row=(CompoundTag)element;
                for(var key:List.of("facility","infrastructure","recipe","item"))require(row,key,Tag.TAG_STRING);
                for(var key:List.of("version","station","pylon","seed","observed"))require(row,key,Tag.TAG_LONG);
                require(row,"country",Tag.TAG_INT);require(row,"debits",Tag.TAG_LIST);
                var debitRows=(ListTag)row.get("debits");
                if(debitRows.size()>MAX_DEBITS||!debitRows.isEmpty()&&debitRows.getElementType()!=Tag.TAG_COMPOUND)
                    throw new IllegalArgumentException("Invalid workshop debit list");
                var debits=new ArrayList<Debit>();
                for(var elementDebit:debitRows){
                    var d=(CompoundTag)elementDebit;
                    require(d,"count",Tag.TAG_INT);require(d,"pattern",Tag.TAG_BYTE);require(d,"snapshot",Tag.TAG_COMPOUND);
                    if(d.getByte("pattern")!=0&&d.getByte("pattern")!=1)
                        throw new IllegalArgumentException("Invalid reusable pattern flag");
                    debits.add(new Debit(d.getUUID("lot"),d.getInt("count"),d.getBoolean("pattern"),d.getCompound("snapshot")));
                }
                int country=row.getInt("country");
                var key=new IndustrialKnowledge.Key(row.getLong("seed"),country,row.getString("recipe"),row.getString("item"));
                var job=new Job(row.getUUID("id"),row.getUUID("hunter"),row.getUUID("presence"),row.getString("facility"),
                    row.getString("infrastructure"),row.getUUID("deed_owner"),row.getLong("version"),country,
                    BlockPos.of(row.getLong("station")),BlockPos.of(row.getLong("pylon")),key,row.getLong("observed"),debits);
                if(state.workshopJobs.containsKey(job.id())||otherWork(state,job.hunter())
                    ||!state.canReserveProduction(job.production())
                    ||state.workshopJobs.values().stream().anyMatch(old->!compatible(old,job)))
                    throw new IllegalArgumentException("Conflicting workshop reservation");
                for(var debit:job.debits())if(!unencumbered(state.lots.get(debit.lot()),job,debit,true))
                    throw new IllegalArgumentException("Unmatched original workshop stock");
                state.workshopJobs.put(job.id(),job);
            }
        }
        for(var lot:state.lots.values()){
            if(lot.status==LotStatus.WORKSHOP_RESERVED){
                var job=state.workshopJobs.get(lot.workshopFor);
                if(job==null||job.debits().stream().noneMatch(d->d.lot().equals(lot.id)))
                    throw new IllegalArgumentException("Orphan workshop stock lock");
            }else if(lot.status!=LotStatus.WORKSHOP_SETTLED&&lot.status!=LotStatus.WORKSHOP_FUEL&&lot.workshopFor!=null)
                throw new IllegalArgumentException("Unlocked lot retains workshop reservation");
        }
    }
    private WorkshopReservations(){}
}
