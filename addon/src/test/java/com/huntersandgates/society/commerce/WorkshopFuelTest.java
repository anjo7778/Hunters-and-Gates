package com.huntersandgates.society.commerce;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.commerce.CommerceState.*;

class WorkshopFuelTest {
    private static Lot stock(CommerceState state,UUID owner,int count){
        var tag=new CompoundTag();tag.putString("id","sololeveling:mana_crystal_s");tag.putInt("count",count);
        var lot=new Lot(UUID.randomUUID(),Owner.hunter(owner),tag,"Original crystal stock",1);
        lot.stockCountry=0;state.lots.put(lot.id,lot);return lot;
    }
    private static WorkshopFuel.Charge charge(Lot lot){
        var station=new BlockPos(20,65,26);
        return new WorkshopFuel.Charge(UUID.randomUUID(),lot.owner.id(),lot.id,"f/0/0/workshop/0",
            "a".repeat(64),0,station,station.east(),lot.stack,0,50,100,2,WorkshopFuel.Phase.INTENT,-1);
    }
    @Test void exactCrystalCustodySurvivesInterruptionAndConsumesOneUnitOnly(){
        var state=new CommerceState();var lot=stock(state,UUID.randomUUID(),3);var f=charge(lot);
        assertTrue(WorkshopFuel.begin(state,f));
        assertFalse(WorkshopFuel.begin(state,f));
        assertTrue(WorkshopReservations.working(state,f.hunter()));
        assertTrue(WorkshopReservations.protects(state,f.pylon().above(),false));
        assertEquals(LotStatus.WORKSHOP_FUEL,lot.status);
        assertEquals(3,lot.stack.getInt("count"));
        assertFalse(WorkshopFuel.settle(state,f,100,120));
        assertFalse(WorkshopFuel.release(state,f));
        var interrupted=CommerceState.fromTag(state.toTag());
        assertTrue(WorkshopFuel.current(interrupted,f));
        assertTrue(WorkshopFuel.inserted(interrupted,f));
        assertFalse(WorkshopFuel.inserted(interrupted,f));
        var inserted=interrupted.workshopFuel.get(f.id());
        assertFalse(WorkshopFuel.settle(interrupted,inserted,0,120));
        assertFalse(WorkshopFuel.settle(interrupted,inserted,100,118));
        assertTrue(WorkshopFuel.settle(interrupted,inserted,100,120));
        assertFalse(WorkshopFuel.settle(interrupted,inserted,100,120));
        var settled=CommerceState.fromTag(interrupted.toTag());
        var receipt=settled.workshopFuel.get(f.id());
        assertEquals(WorkshopFuel.Phase.SETTLED,receipt.phase());
        assertEquals(2,settled.lot(lot.id).stack.getInt("count"));
        assertEquals(LotStatus.WORKSHOP_FUEL,settled.lot(lot.id).status);
        assertTrue(WorkshopFuel.release(settled,receipt));
        assertFalse(WorkshopFuel.release(settled,receipt));
        assertEquals(LotStatus.STORED,settled.lot(lot.id).status);
        assertTrue(WorkshopFuel.restore(settled,receipt));
        assertTrue(WorkshopFuel.current(settled,receipt));
        assertTrue(WorkshopFuel.release(settled,receipt));
        assertFalse(WorkshopReservations.working(settled,f.hunter()));
        assertEquals(2,settled.lot(lot.id).stack.getInt("count"));
    }
    @Test void exhaustedCrystalAndOrphanedLocksCannotBeRefundedOrReplayed(){
        var state=new CommerceState();var lot=stock(state,UUID.randomUUID(),1);var f=charge(lot);
        assertTrue(WorkshopFuel.begin(state,f));
        var missing=state.toTag();missing.remove("workshop_fuel");
        assertThrows(IllegalArgumentException.class,()->CommerceState.fromTag(missing));
        var mutated=state.toTag();
        mutated.getList("lots",Tag.TAG_COMPOUND).getCompound(0).getCompound("stack").putInt("count",2);
        assertThrows(IllegalArgumentException.class,()->CommerceState.fromTag(mutated));
        assertTrue(WorkshopFuel.inserted(state,f));
        assertTrue(WorkshopFuel.settle(state,state.workshopFuel.get(f.id()),100,120));
        assertNull(state.lot(lot.id));
        var restored=CommerceState.fromTag(state.toTag());
        var receipt=restored.workshopFuel.get(f.id());
        assertTrue(WorkshopFuel.release(restored,receipt));
        assertNull(restored.lot(lot.id));
        assertFalse(WorkshopFuel.begin(restored,f));
        assertTrue(WorkshopFuel.restore(restored,receipt));
        assertTrue(WorkshopFuel.release(restored,receipt));
        assertTrue(restored.lots().isEmpty());
    }
    @Test void ambiguousPartialFuelTransferRemainsLockedAndExcludesOtherJobs(){
        var state=new CommerceState();var owner=UUID.randomUUID();var first=stock(state,owner,2);var second=stock(state,owner,2);
        var f=charge(first);assertTrue(WorkshopFuel.begin(state,f));assertFalse(WorkshopFuel.begin(state,charge(second)));
        WorkshopFuel.quarantine(state,f);
        var reloaded=CommerceState.fromTag(state.toTag());var held=reloaded.workshopFuel.get(f.id());
        assertEquals(WorkshopFuel.Phase.QUARANTINED,held.phase());
        assertFalse(WorkshopFuel.inserted(reloaded,held));assertFalse(WorkshopFuel.release(reloaded,held));
        assertEquals(2,reloaded.lot(first.id).stack.getInt("count"));
        assertTrue(WorkshopReservations.protects(reloaded,f.station(),true));
    }
}
