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

    private static CompoundTag stackTag(String item,int count){
        var tag=new CompoundTag();tag.putString("id",item);tag.putInt("count",count);return tag;
    }
    @Test void transferIntentRetainsOriginalsAndNeverReleasesOrReplays(){
        var state=new CommerceState();var hunter=UUID.randomUUID();
        var a=stock(state,hunter,"huntersgates:argentite_ingot",5);
        var b=stock(state,hunter,"huntersgates:argentite_ingot",4);
        var pattern=stock(state,hunter,"huntersgates:sword_pattern",1);
        var job=job(hunter,"workshop-a",new BlockPos(1,64,1),new BlockPos(2,64,1),
            debit(a,2,false),debit(b,1,false),debit(pattern,1,true));
        assertTrue(WorkshopReservations.reserve(state,job));
        var packed=stackTag("huntersgates:argentite_ingot",3);
        var transfer=new WorkshopTransfers.Transfer(job.id(),WorkshopTransfers.Phase.INTENT,56,100,20,40,
            "SHAPING",2,3,List.of(packed,new CompoundTag()),pattern.stack,stackTag(job.production().item(),1));
        var wrong=new WorkshopTransfers.Transfer(job.id(),WorkshopTransfers.Phase.INTENT,56,100,20,40,
            "SHAPING",2,3,List.of(stackTag("huntersgates:argentite_ingot",4),new CompoundTag()),
            pattern.stack,stackTag(job.production().item(),1));
        assertFalse(WorkshopTransfers.begin(state,job,wrong));
        assertTrue(WorkshopTransfers.begin(state,job,transfer));
        assertFalse(WorkshopTransfers.begin(state,job,transfer));
        assertFalse(WorkshopReservations.release(state,job.id()));
        packed.putInt("count",64);
        transfer.inputs().getFirst().putInt("count",64);
        assertEquals(3,transfer.insertion(0).getInt("count"));
        assertTrue(transfer.insertion(transfer.outputSlot()).isEmpty());
        var loaded=CommerceState.fromTag(state.toTag());
        assertEquals(transfer,loaded.workshopTransfers.get(job.id()));
        assertTrue(WorkshopReservations.currentOriginals(loaded,loaded.workshopJobs.get(job.id())));
        assertFalse(WorkshopReservations.release(loaded,job.id()));
        assertTrue(WorkshopTransfers.loaded(loaded,job.id()));
        assertFalse(WorkshopTransfers.loaded(loaded,job.id()));
        var after=CommerceState.fromTag(loaded.toTag());
        assertEquals(WorkshopTransfers.Phase.LOADED,after.workshopTransfers.get(job.id()).phase());
        WorkshopTransfers.quarantine(after,job.id());
        var quarantined=CommerceState.fromTag(after.toTag());
        assertEquals(WorkshopTransfers.Phase.QUARANTINED,quarantined.workshopTransfers.get(job.id()).phase());
        assertFalse(WorkshopReservations.release(quarantined,job.id()));
        assertFalse(WorkshopTransfers.loaded(quarantined,job.id()));
        assertEquals(a.stack,quarantined.lot(a.id).stack);
        assertEquals(b.stack,quarantined.lot(b.id).stack);
        assertEquals(pattern.stack,quarantined.lot(pattern.id).stack);
        assertEquals(3,quarantined.lots().size());
        assertTrue(quarantined.productionEvidence(job.production()).isEmpty());

        var corrupt=quarantined.toTag();
        var row=corrupt.getList("workshop_transfers",net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0);
        row.getList("inputs",net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0).putInt("count",4);
        assertThrows(IllegalArgumentException.class,()->CommerceState.fromTag(corrupt));
        var missing=quarantined.toTag();missing.remove("workshop_jobs");
        assertThrows(IllegalArgumentException.class,()->CommerceState.fromTag(missing));
    }

    @Test void capturedOutputSettlesExactStockAndReturnsOriginalPatternOnce(){
        var state=new CommerceState();var hunter=UUID.randomUUID();
        var a=stock(state,hunter,"huntersgates:argentite_ingot",5);
        var b=stock(state,hunter,"huntersgates:argentite_ingot",1);
        var pattern=stock(state,hunter,"huntersgates:sword_pattern",1);
        var originalPattern=pattern.stack.copy();
        var job=job(hunter,"workshop-a",new BlockPos(1,64,1),new BlockPos(2,64,1),
            debit(a,2,false),debit(b,1,false),debit(pattern,1,true));
        assertTrue(WorkshopReservations.reserve(state,job));
        var result=stackTag(job.production().item(),1);
        var transfer=new WorkshopTransfers.Transfer(job.id(),WorkshopTransfers.Phase.INTENT,56,100,20,40,
            "SHAPING",2,3,List.of(stackTag("huntersgates:argentite_ingot",3),new CompoundTag()),
            originalPattern,result);
        assertTrue(WorkshopTransfers.begin(state,job,transfer));
        assertFalse(WorkshopCollection.begin(state,job));
        assertTrue(WorkshopTransfers.loaded(state,job.id()));
        assertTrue(WorkshopCollection.begin(state,job));
        assertFalse(WorkshopCollection.begin(state,job));
        var interrupted=CommerceState.fromTag(state.toTag());
        assertFalse(WorkshopReservations.release(interrupted,job.id()));
        assertFalse(WorkshopCollection.begin(interrupted,job));
        assertFalse(WorkshopCollection.settle(interrupted,job,2));
        assertTrue(interrupted.productionEvidence(job.production()).isEmpty());
        assertFalse(WorkshopCollection.capture(state,job,new WorkshopCollection.Capture(job.id(),result,originalPattern,80)));
        assertFalse(WorkshopCollection.capture(state,job,new WorkshopCollection.Capture(job.id(),
            stackTag(job.production().item(),2),originalPattern,96)));
        assertFalse(WorkshopCollection.capture(state,job,new WorkshopCollection.Capture(job.id(),
            result,new CompoundTag(),96)));
        var capture=new WorkshopCollection.Capture(job.id(),result,originalPattern,96);
        assertTrue(WorkshopCollection.capture(state,job,capture));
        assertFalse(WorkshopCollection.capture(state,job,capture));
        assertFalse(WorkshopReservations.release(state,job.id()));
        assertEquals(3,state.lots().size());
        assertNull(state.lot(job.id()));
        assertTrue(state.productionEvidence(job.production()).isEmpty());
        var restored=CommerceState.fromTag(state.toTag());
        assertEquals(capture,restored.workshopCaptures.get(job.id()));
        var missing=state.toTag();missing.remove("workshop_captures");
        assertThrows(IllegalArgumentException.class,()->CommerceState.fromTag(missing));
        assertFalse(WorkshopCollection.settle(restored,job,0));
        assertTrue(WorkshopCollection.settle(restored,job,2));
        assertFalse(WorkshopCollection.settle(restored,job,2));
        assertFalse(WorkshopReservations.release(restored,job.id()));
        assertEquals(3,restored.lot(a.id).stack.getInt("count"));
        assertNull(restored.lot(b.id));
        assertEquals(originalPattern,restored.lot(pattern.id).stack);
        assertEquals(LotStatus.WORKSHOP_SETTLED,restored.lot(pattern.id).status);
        assertEquals(job.id(),restored.lot(pattern.id).workshopFor);
        assertEquals(LotStatus.WORKSHOP_SETTLED,restored.lot(a.id).status);
        assertEquals(LotStatus.WORKSHOP_SETTLED,restored.lot(job.id()).status);
        assertEquals(result,restored.lot(job.id()).stack);
        assertEquals(Owner.hunter(hunter),restored.lot(job.id()).owner);
        assertEquals(0,restored.lot(job.id()).stockCountry);
        assertEquals(1,restored.productionEvidence(job.production()).orElseThrow().completedOrders());
        assertTrue(restored.workshopJobs.isEmpty());
        assertTrue(restored.workshopTransfers.isEmpty());
        assertTrue(restored.workshopCaptures.isEmpty());
        assertTrue(WorkshopReservations.protects(restored,job.station(),false));
        assertTrue(WorkshopReservations.protects(restored,job.pylon().above(),false));
        var closed=CommerceState.fromTag(restored.toTag());
        assertEquals(result,closed.lot(job.id()).stack);
        assertEquals(restored.workshopClosed.get(job.id()),closed.workshopClosed.get(job.id()));
        assertFalse(WorkshopReservations.reserve(closed,job(hunter,"new-job",job.station(),job.pylon(),
            debit(closed.lot(a.id),1,false))));
        var receipt=closed.workshopClosed.get(job.id());
        assertTrue(WorkshopCollection.currentHeld(closed,receipt));
        assertEquals(80,receipt.remainingMana());
        var orphan=closed.toTag();orphan.remove("workshop_closed");
        assertThrows(IllegalArgumentException.class,()->CommerceState.fromTag(orphan));
        var wrong=closed.toTag();
        var settledRows=wrong.getList("lots",net.minecraft.nbt.Tag.TAG_COMPOUND);
        for(var entry:settledRows){
            var row=(CompoundTag)entry;
            if(row.getUUID("id").equals(job.id()))row.putString("status","STORED");
        }
        assertThrows(IllegalArgumentException.class,()->CommerceState.fromTag(wrong));
        assertTrue(WorkshopCollection.releaseSettled(closed,receipt));
        assertFalse(WorkshopCollection.releaseSettled(closed,receipt));
        assertEquals(LotStatus.STORED,closed.lot(job.id()).status);
        var releasedTag=closed.toTag().getList("lots",net.minecraft.nbt.Tag.TAG_COMPOUND).stream()
            .map(CompoundTag.class::cast).filter(row->row.getUUID("id").equals(job.id())).findFirst().orElseThrow();
        assertEquals(job.facility(),releasedTag.getCompound("workshop_stock").getString("facility"));
        assertEquals(LotStatus.STORED,closed.lot(pattern.id).status);
        assertNull(closed.lot(a.id).workshopFor);
        assertFalse(WorkshopReservations.protects(closed,job.station(),false));
        assertTrue(WorkshopCollection.restoreHold(closed,receipt));
        assertTrue(WorkshopCollection.currentHeld(closed,receipt));
        assertEquals(LotStatus.WORKSHOP_SETTLED,closed.lot(job.id()).status);
        assertFalse(WorkshopCollection.restoreHold(closed,receipt));
        var interruptedReopen=CommerceState.fromTag(closed.toTag());
        assertTrue(WorkshopCollection.currentHeld(interruptedReopen,receipt));
        assertTrue(WorkshopCollection.releaseSettled(interruptedReopen,receipt));
        assertEquals(result,interruptedReopen.lot(job.id()).stack);
        var output=interruptedReopen.lot(job.id());
        assertTrue(output.stockedAt(0,job.infrastructure(),job.facility(),job.deedOwner(),job.version()));
        assertFalse(output.stockedAt(0,job.infrastructure(),"workshop-b",job.deedOwner(),job.version()));
        assertFalse(output.stockedAt(0,"other-plan",job.facility(),job.deedOwner(),job.version()));
        assertFalse(output.stockedAt(0,job.infrastructure(),job.facility(),UUID.randomUUID(),job.version()));
        assertFalse(output.stockedAt(0,job.infrastructure(),job.facility(),job.deedOwner(),job.version()+1));
        assertFalse(output.stockedAt(1,job.infrastructure(),job.facility(),job.deedOwner(),job.version()));
        assertFalse(WorkshopReservations.reserve(interruptedReopen,job(hunter,"workshop-b",job.station(),job.pylon(),
            debit(output,1,false))));
        assertTrue(interruptedReopen.lot(a.id).stockedAt(0,"other-plan","workshop-b",null,0));
        assertEquals(1,interruptedReopen.productionEvidence(job.production()).orElseThrow().completedOrders());
        assertTrue(WorkshopReservations.reserve(interruptedReopen,job(hunter,"next-job",job.station(),job.pylon(),
            debit(interruptedReopen.lot(a.id),1,false))));

    }

    @Test void workshopStockRejectsMismatchedRecordsAndEndsWithSale(){
        var state=new CommerceState();var hunter=UUID.randomUUID();
        var input=stock(state,hunter,"huntersgates:argentite_ingot",1);
        var job=job(hunter,"workshop-a",new BlockPos(1,64,1),new BlockPos(2,64,1),debit(input,1,false));
        var product=new Lot(job.id(),Owner.hunter(hunter),stackTag(job.production().item(),1),"Output",2);
        product.stockCountry=0;state.lots.put(product.id,product);
        assertThrows(IllegalStateException.class,()->input.bindWorkshopOutput(job));
        product.bindWorkshopOutput(job);
        assertThrows(IllegalStateException.class,()->product.bindWorkshopOutput(job));
        var saved=state.toTag();
        for(String field:List.of("lot","hunter","country","facility","version","deed_owner","infrastructure")){
            var altered=saved.copy();
            var stock=altered.getList("lots",net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(1)
                    .getCompound("workshop_stock");
            stock.remove(field);
            assertThrows(IllegalArgumentException.class,()->CommerceState.fromTag(altered));
        }
        var wrong=saved.copy();
        wrong.getList("lots",net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(1).putInt("stock_country",1);
        assertThrows(IllegalArgumentException.class,()->CommerceState.fromTag(wrong));
        var copied=saved.copy();
        var lots=copied.getList("lots",net.minecraft.nbt.Tag.TAG_COMPOUND);
        lots.getCompound(0).put("workshop_stock",lots.getCompound(1).getCompound("workshop_stock").copy());
        assertThrows(IllegalArgumentException.class,()->CommerceState.fromTag(copied));
        var loaded=CommerceState.fromTag(saved);
        var original=loaded.lot(job.id());
        original.transferTo(original.owner);
        assertFalse(original.stockedAt(0,"other-plan","other",null,0));
        original.transferTo(Owner.hunter(UUID.randomUUID()));
        var buyerLot=CommerceState.fromTag(loaded.toTag()).lot(job.id());
        assertTrue(buyerLot.stockedAt(0,"other-plan","other",null,0));
        assertFalse(buyerLot.stockedAt(1,"other-plan","other",null,0));
        assertEquals(product.stack,buyerLot.stack);
    }

    @Test void unlocatedAndCountryOnlyLotsKeepLegacyScope(){
        var state=new CommerceState();
        var lot=stock(state,UUID.randomUUID(),"huntersgates:argentite_ingot",1);
        var saved=state.toTag();
        assertTrue(lot.stockedAt(0,"plan","a",null,0));
        assertTrue(lot.stockedAt(0,"plan","b",null,0));
        assertFalse(lot.stockedAt(1,"plan","a",null,0));
        assertEquals(saved,CommerceState.fromTag(saved).toTag());
        saved.getList("lots",net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0).remove("stock_country");
        var unknown=CommerceState.fromTag(saved).lot(lot.id);
        assertEquals(-1,unknown.stockCountry);
        assertTrue(unknown.stockedAt(1,"plan","b",null,0));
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
