package com.huntersandgates.society.commerce;

import com.huntersandgates.equipment.WorkshopSupplyCatalog;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import static com.huntersandgates.society.commerce.CommerceState.*;

/** One actual original S crystal, held across native absorption and ordered save
 * checkpoints. The snapshot is evidence, not a spendable replacement stack. */
final class WorkshopFuel {
    static final int MAX_ACTIVE=128;
    enum Phase { INTENT, INSERTED, SETTLED, QUARANTINED }
    record Charge(UUID id,UUID hunter,UUID lot,String facility,String infrastructure,int country,
                  BlockPos station,BlockPos pylon,CompoundTag original,int initial,int required,
                  long started,long cycle,Phase phase,int charged){
        Charge{
            Objects.requireNonNull(id);Objects.requireNonNull(hunter);Objects.requireNonNull(lot);
            Objects.requireNonNull(phase);station=Objects.requireNonNull(station).immutable();
            pylon=Objects.requireNonNull(pylon).immutable();original=Objects.requireNonNull(original).copy();
            if(id.equals(lot)||facility==null||facility.isBlank()||facility.length()>256
                ||infrastructure==null||!infrastructure.matches("[a-f0-9]{64}")||country<0||country>31
                ||station.getY()!=pylon.getY()||Math.abs((long)station.getX()-pylon.getX())+Math.abs((long)station.getZ()-pylon.getZ())!=1
                ||!original.contains("id",Tag.TAG_STRING)||!WorkshopSupplyCatalog.FUEL.equals(original.getString("id"))
                ||original.contains("count")&&!original.contains("count",Tag.TAG_INT)
                ||WorkshopTransfers.count(original)<1||WorkshopTransfers.count(original)>64
                ||initial<0||required<=initial||required>10000||started<0||cycle<0
                ||(phase==Phase.SETTLED?(charged<=initial||charged>10000):charged!=-1))
                throw new IllegalArgumentException("Invalid native fuel custody");
        }
        @Override public CompoundTag original(){return original.copy();}
        CompoundTag unit(){var tag=original();tag.putInt("count",1);return tag;}
        CompoundTag remainder(){
            var tag=original();int left=WorkshopTransfers.count(tag)-1;
            if(left==0)return new CompoundTag();
            tag.putInt("count",left);return tag;
        }
        Charge phase(Phase next,int amount){
            return new Charge(id,hunter,lot,facility,infrastructure,country,station,pylon,original,initial,required,started,cycle,next,amount);
        }
    }
    private static boolean within(BlockPos a,BlockPos b,int r){
        return Math.abs((long)a.getX()-b.getX())+Math.abs((long)a.getY()-b.getY())+Math.abs((long)a.getZ()-b.getZ())<=r;
    }
    static boolean protects(CommerceState state,BlockPos pos,boolean perimeter){
        if(pos==null)return false;int r=perimeter?1:0;
        return state.workshopFuel.values().stream().anyMatch(f->within(pos,f.station(),r)||within(pos,f.pylon(),r)||within(pos,f.pylon().above(),r));
    }
    static boolean working(CommerceState state,UUID hunter){
        return state.workshopFuel.values().stream().anyMatch(f->f.hunter().equals(hunter));
    }
    private static boolean conflict(CommerceState state,Charge f){
        if(state.workshopJobs.containsKey(f.id())||state.workshopClosed.containsKey(f.id())
            ||state.workshopJobs.values().stream().anyMatch(j->j.hunter().equals(f.hunter())||j.facility().equals(f.facility())
                ||overlap(f,j.station(),j.pylon()))
            ||state.workshopClosed.values().stream().anyMatch(j->j.hunter().equals(f.hunter())||overlap(f,j.station(),j.pylon()))
            ||state.orders.values().stream().anyMatch(o->o.specialist.equals(f.hunter())&&o.status==OrderStatus.WORKING)
            ||state.lots.values().stream().anyMatch(l->l.owner.equals(Owner.hunter(f.hunter()))&&l.status==LotStatus.REFINING))
            return true;
        return state.workshopFuel.values().stream().anyMatch(old->!old.id().equals(f.id())
            &&(old.hunter().equals(f.hunter())||old.lot().equals(f.lot())||old.facility().equals(f.facility())||overlap(f,old.station(),old.pylon())));
    }
    private static boolean overlap(Charge f,BlockPos a,BlockPos b){
        return !Collections.disjoint(Set.of(f.station(),f.pylon(),f.pylon().above()),Set.of(a,b,b.above()));
    }
    private static boolean exact(Lot lot,Charge f,LotStatus status,CompoundTag stack){
        return lot!=null&&lot.status==status&&lot.owner.equals(Owner.hunter(f.hunter()))&&lot.stockCountry==f.country()
            &&Objects.equals(lot.workshopFor,status==LotStatus.STORED?null:f.id())
            &&!lot.uniqueAegis&&!lot.equipped&&lot.armorSlot.isEmpty()&&lot.armorViewEntity==null
            &&lot.accessorySlot.isEmpty()&&lot.bidder==null&&!lot.regionalBid&&lot.freight==null
            &&lot.refining==null&&lot.refiningFor==null&&lot.stack.equals(stack);
    }
    static boolean current(CommerceState state,Charge f){
        if(f==null||!f.equals(state.workshopFuel.get(f.id()))||conflict(state,f))return false;
        var lot=state.lots.get(f.lot());
        if(f.phase()==Phase.SETTLED&&f.remainder().isEmpty())return lot==null;
        return exact(lot,f,LotStatus.WORKSHOP_FUEL,f.phase()==Phase.SETTLED?f.remainder():f.original());
    }
    static boolean begin(CommerceState state,Charge f){
        if(f==null||f.phase()!=Phase.INTENT||state.workshopFuel.size()>=MAX_ACTIVE
                ||state.workshopFuel.containsKey(f.id())||conflict(state,f)
                ||!exact(state.lots.get(f.lot()),f,LotStatus.STORED,f.original()))return false;
        var lot=state.lots.get(f.lot());
        if(f.cycle()<lot.lastActionCycle||f.cycle()<lot.ownedSinceCycle)return false;
        lot.status=LotStatus.WORKSHOP_FUEL;lot.workshopFor=f.id();
        state.workshopFuel.put(f.id(),f);state.changed();return true;
    }
    static boolean inserted(CommerceState state,Charge f){
        if(!current(state,f)||f.phase()!=Phase.INTENT)return false;
        state.workshopFuel.put(f.id(),f.phase(Phase.INSERTED,-1));state.changed();return true;
    }
    static void quarantine(CommerceState state,Charge f){
        if(current(state,f)&&f.phase()!=Phase.SETTLED&&f.phase()!=Phase.QUARANTINED){
            state.workshopFuel.put(f.id(),f.phase(Phase.QUARANTINED,-1));state.changed();
        }
    }
    /** Caller proves the witnessed crystal is gone and real native charge rose.
     * Keep any remainder unavailable until the empty unmarked pair is saved. */
    static boolean settle(CommerceState state,Charge f,int actualMana,long now){
        if(!current(state,f)||f.phase()!=Phase.INSERTED||actualMana<=f.initial()||actualMana>10000
                ||now<f.started()||now-f.started()<19)return false;
        var left=f.remainder();var lot=state.lots.get(f.lot());
        if(left.isEmpty())state.lots.remove(f.lot());else lot.stack=left;
        state.workshopFuel.put(f.id(),f.phase(Phase.SETTLED,actualMana));state.changed();return true;
    }
    static boolean release(CommerceState state,Charge f){
        if(!current(state,f)||f.phase()!=Phase.SETTLED)return false;
        var lot=state.lots.get(f.lot());
        if(lot!=null){lot.status=LotStatus.STORED;lot.workshopFor=null;}
        state.workshopFuel.remove(f.id());state.changed();return true;
    }
    static boolean restore(CommerceState state,Charge f){
        if(f.phase()!=Phase.SETTLED||state.workshopFuel.containsKey(f.id())||conflict(state,f))return false;
        var lot=state.lots.get(f.lot());
        if(f.remainder().isEmpty()?lot!=null:!exact(lot,f,LotStatus.STORED,f.remainder()))return false;
        if(lot!=null){lot.status=LotStatus.WORKSHOP_FUEL;lot.workshopFor=f.id();}
        state.workshopFuel.put(f.id(),f);state.changed();return true;
    }
    static ListTag save(CommerceState state){
        var list=new ListTag();
        for(var f:state.workshopFuel.values()){
            var row=new CompoundTag();row.putUUID("id",f.id());row.putUUID("hunter",f.hunter());row.putUUID("lot",f.lot());
            row.putString("facility",f.facility());row.putString("infrastructure",f.infrastructure());row.putInt("country",f.country());
            row.putLong("station",f.station().asLong());row.putLong("pylon",f.pylon().asLong());row.put("original",f.original());
            row.putInt("initial",f.initial());row.putInt("required",f.required());row.putLong("started",f.started());row.putLong("cycle",f.cycle());
            row.putString("phase",f.phase().name());row.putInt("charged",f.charged());list.add(row);
        }
        return list;
    }
    private static void require(CompoundTag row,String key,int type){
        if(!row.contains(key,type))throw new IllegalArgumentException("Missing fuel field "+key);
    }
    static void load(CommerceState state,CompoundTag root){
        if(root.contains("workshop_fuel")){
            require(root,"workshop_fuel",Tag.TAG_LIST);
            var list=(ListTag)root.get("workshop_fuel");
            if(list.size()>MAX_ACTIVE||!list.isEmpty()&&list.getElementType()!=Tag.TAG_COMPOUND)
                throw new IllegalArgumentException("Invalid fuel custody list");
            for(var value:list){
                var row=(CompoundTag)value;
                for(var key:List.of("facility","infrastructure","phase"))require(row,key,Tag.TAG_STRING);
                for(var key:List.of("country","initial","required","charged"))require(row,key,Tag.TAG_INT);
                for(var key:List.of("station","pylon","started","cycle"))require(row,key,Tag.TAG_LONG);
                require(row,"original",Tag.TAG_COMPOUND);
                var f=new Charge(row.getUUID("id"),row.getUUID("hunter"),row.getUUID("lot"),row.getString("facility"),
                    row.getString("infrastructure"),row.getInt("country"),BlockPos.of(row.getLong("station")),
                    BlockPos.of(row.getLong("pylon")),row.getCompound("original"),row.getInt("initial"),row.getInt("required"),
                    row.getLong("started"),row.getLong("cycle"),Phase.valueOf(row.getString("phase")),row.getInt("charged"));
                if(state.workshopFuel.putIfAbsent(f.id(),f)!=null||!current(state,f))
                    throw new IllegalArgumentException("Unmatched or conflicting fuel custody");
            }
        }
        for(var lot:state.lots.values())if(lot.status==LotStatus.WORKSHOP_FUEL){
            var f=state.workshopFuel.get(lot.workshopFor);
            if(f==null||!f.lot().equals(lot.id))throw new IllegalArgumentException("Orphan fuel lock");
        }
    }
    private WorkshopFuel(){}
}
