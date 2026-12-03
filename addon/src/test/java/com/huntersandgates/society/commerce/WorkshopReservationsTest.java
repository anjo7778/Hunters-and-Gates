package com.huntersandgates.society.commerce;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.commerce.CommerceState.*;

class WorkshopReservationsTest {
    private static Lot stock(CommerceState state,UUID hunter,String item,int count){
        var tag=new CompoundTag();tag.putString("id",item);tag.putInt("count",count);
        var lot=new Lot(UUID.randomUUID(),Owner.hunter(hunter),tag,item,1);
        lot.stockCountry=0;state.lots.put(lot.id,lot);return lot;
    }
    private static WorkshopReservations.Debit debit(Lot lot,int count,boolean pattern){
        return new WorkshopReservations.Debit(lot.id,count,pattern,lot.stack);
    }
    private static WorkshopReservations.Job job(UUID hunter,String facility,BlockPos station,BlockPos pylon,
                                                  WorkshopReservations.Debit... debits){
        return new WorkshopReservations.Job(UUID.randomUUID(),hunter,UUID.randomUUID(),facility,"fixture-plan",
            UUID.randomUUID(),2,0,station,pylon,
            new IndustrialKnowledge.Key(42,0,"huntersgates:forgeworks/shaping/argentite_sword_blade",
                "huntersgates:argentite_sword_blade"),55,List.of(debits));
    }
    @Test void reciprocalOriginalsSurviveReloadAndCancelWithoutManufacturing(){
        var state=new CommerceState();var hunter=UUID.randomUUID();
        var material=stock(state,hunter,"huntersgates:argentite_ingot",5);
        var pattern=stock(state,hunter,"huntersgates:sword_pattern",1);
        var job=job(hunter,"workshop-a",new BlockPos(1,64,1),new BlockPos(2,64,1),
            debit(material,2,false),debit(pattern,1,true));
        assertTrue(WorkshopReservations.reserve(state,job));
        assertFalse(WorkshopReservations.reserve(state,job));
        assertEquals(LotStatus.WORKSHOP_RESERVED,material.status);
        assertEquals(job.id(),pattern.workshopFor);
        assertEquals(5,material.stack.getInt("count"));
        assertTrue(state.productionEvidence(job.production()).isEmpty());
        var reloaded=CommerceState.fromTag(state.toTag());
        assertEquals(job,reloaded.workshopJobs.get(job.id()));
        assertTrue(WorkshopReservations.working(reloaded,hunter));
        assertTrue(WorkshopReservations.release(reloaded,job.id()));
        assertFalse(WorkshopReservations.release(reloaded,job.id()));
        assertFalse(WorkshopReservations.working(reloaded,hunter));
        assertEquals(LotStatus.STORED,reloaded.lot(material.id).status);
        assertNull(reloaded.lot(pattern.id).workshopFor);
        assertEquals(material.stack,reloaded.lot(material.id).stack);
        assertEquals(pattern.stack,reloaded.lot(pattern.id).stack);
        assertEquals(2,reloaded.lots().size());
        assertTrue(reloaded.productionEvidence(job.production()).isEmpty());
        assertEquals(2,CommerceState.fromTag(reloaded.toTag()).lots().size());
    }
    @Test void overlappingSitesAndForeignOrChangedLotsAreRejectedAtomically(){
        var state=new CommerceState();var first=UUID.randomUUID();var second=UUID.randomUUID();
        var a=stock(state,first,"huntersgates:argentite_ingot",5);
        var b=stock(state,second,"huntersgates:argentite_ingot",4);
        var c=stock(state,second,"huntersgates:sword_pattern",1);
        var primary=job(first,"a",new BlockPos(1,64,1),new BlockPos(2,64,1),debit(a,2,false));
        assertTrue(WorkshopReservations.reserve(state,primary));
        assertFalse(WorkshopReservations.reserve(state,job(second,"b",new BlockPos(3,64,1),new BlockPos(2,64,1),debit(b,2,false))));
        assertFalse(WorkshopReservations.reserve(state,job(second,"a",new BlockPos(8,64,1),new BlockPos(9,64,1),debit(b,2,false))));
        var changed=debit(c,1,true);c.stack.putString("id","huntersgates:another_pattern");
        assertFalse(WorkshopReservations.reserve(state,job(second,"b",new BlockPos(8,64,1),new BlockPos(9,64,1),debit(b,2,false),changed)));
        assertFalse(WorkshopReservations.reserve(state,job(second,"b",new BlockPos(8,64,1),new BlockPos(9,64,1),debit(b,2,false),debit(a,1,false))));
        assertEquals(LotStatus.STORED,b.status);assertNull(b.workshopFor);
        assertEquals(1,state.workshopJobs.size());
        assertTrue(WorkshopReservations.reserve(state,job(second,"b",new BlockPos(8,64,1),new BlockPos(9,64,1),debit(b,2,false))));
    }
    @Test void protectedCellsFollowPersistedOriginalsNotLoadedActor(){
        var state=new CommerceState();var hunter=UUID.randomUUID();
        var lot=stock(state,hunter,"huntersgates:argentite_ingot",5);
        var station=new BlockPos(1,64,1);var pylon=new BlockPos(2,64,1);
        var job=job(hunter,"workshop-a",station,pylon,debit(lot,2,false));
        assertFalse(WorkshopReservations.protects(state,station,true));
        assertTrue(WorkshopReservations.reserve(state,job));
        assertTrue(WorkshopReservations.currentOriginals(state,job));
        var saved=CommerceState.fromTag(state.toTag());
        var loaded=saved.workshopJobs.get(job.id());
        assertTrue(WorkshopReservations.currentOriginals(saved,loaded));
        assertTrue(WorkshopReservations.protects(saved,station,false));
        assertTrue(WorkshopReservations.protects(saved,pylon,false));
        assertTrue(WorkshopReservations.protects(saved,pylon.above(),false));
        assertTrue(WorkshopReservations.protects(saved,pylon.above().above(),true));
        assertFalse(WorkshopReservations.protects(saved,pylon.above().above(),false));
        for(var direction:net.minecraft.core.Direction.values()){
            var neighbor=station.relative(direction);
            assertTrue(WorkshopReservations.protects(saved,neighbor,true));
            if(!neighbor.equals(pylon))assertFalse(WorkshopReservations.protects(saved,neighbor,false));
        }
        assertFalse(WorkshopReservations.protects(saved,new BlockPos(0,63,1),true));
        assertFalse(WorkshopReservations.protects(saved,new BlockPos(3,64,2),true));
        assertFalse(WorkshopReservations.protects(saved,new BlockPos(Integer.MIN_VALUE,64,1),true));
        assertTrue(WorkshopReservations.release(saved,job.id()));
        assertFalse(WorkshopReservations.currentOriginals(saved,loaded));
        assertFalse(WorkshopReservations.protects(saved,station,true));
        assertFalse(WorkshopReservations.protects(saved,pylon,true));
        assertFalse(WorkshopReservations.protects(saved,pylon.above(),true));
        assertTrue(saved.productionEvidence(job.production()).isEmpty());
    }

    @Test void invalidAndOrphanedLocksFailClosed(){
        var state=new CommerceState();var hunter=UUID.randomUUID();
        var a=stock(state,hunter,"huntersgates:argentite_ingot",5);
        var d=debit(a,2,false);
        assertThrows(IllegalArgumentException.class,()->job(hunter,"a",new BlockPos(1,64,1),new BlockPos(2,64,1),d,d));
        assertThrows(IllegalArgumentException.class,()->debit(a,6,false));
        var valid=job(hunter,"a",new BlockPos(1,64,1),new BlockPos(2,64,1),d);
        assertTrue(WorkshopReservations.reserve(state,valid));
        var orphan=state.toTag();orphan.remove("workshop_jobs");
        assertThrows(IllegalArgumentException.class,()->CommerceState.fromTag(orphan));
        a.stack.putInt("count",4);
        assertFalse(WorkshopReservations.currentOriginals(state,valid));
        assertTrue(WorkshopReservations.protects(state,valid.station(),true));
        assertFalse(WorkshopReservations.release(state,valid.id()));
        assertThrows(IllegalArgumentException.class,()->CommerceState.fromTag(state.toTag()));
    }
}
