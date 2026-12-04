package com.huntersandgates.society.commerce;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class DungeonMaterialEscrowTest {
    @Test void paidLocalOreHandoffMovesExactStackAndRetainsPermanentSource(){
        UUID source=UUID.randomUUID(),hunter=UUID.randomUUID();
        var state=new CommerceState();var exact=new CompoundTag();
        exact.putString("id","huntersgates:raw_mithril");exact.putInt("count",3);
        var lot=new CommerceState.Lot(CommerceState.materialLotId(source),CommerceState.Owner.hunter(hunter),
                exact,"Recovered mithril",1);
        lot.dungeonMaterialSource=source;lot.stockCountry=2;lot.ownedSinceCycle=4;lot.endsCycle=4;
        state.lots.put(lot.id,lot);
        assertFalse(state.handoffRecoveredOre(lot,2,5)); // no funded bid observed
        lot.bids=1;
        assertFalse(state.handoffRecoveredOre(lot,1,5));
        assertFalse(state.handoffRecoveredOre(lot,2,4));
        lot.status=CommerceState.LotStatus.IN_TRANSIT;
        assertFalse(state.handoffRecoveredOre(lot,2,5));
        lot.status=CommerceState.LotStatus.STORED;
        lot.materialProcessed=true;
        assertFalse(state.handoffRecoveredOre(lot,2,5));
        lot.materialProcessed=false;
        assertTrue(state.handoffRecoveredOre(lot,2,5));
        assertFalse(state.handoffRecoveredOre(lot,2,5));
        assertNull(state.lot(lot.id));assertEquals(1,state.lots.size());
        var destination=state.lots.values().iterator().next();
        assertEquals(exact,destination.stack);assertEquals(lot.owner,destination.owner);
        assertEquals(2,destination.stockCountry);assertEquals(4,destination.ownedSinceCycle);
        assertNull(destination.dungeonMaterialSource);assertFalse(state.canRecoverMaterial(source));
        var restored=CommerceState.fromTag(state.toTag());
        assertEquals(exact,restored.lot(destination.id).stack);assertEquals(1,restored.materialSourceCount());
        assertFalse(restored.canRecoverMaterial(source));
    }
    @Test void originalOreCannotRecoverAgainAfterClaimPruneAndReload(){
        UUID instance=UUID.randomUUID();
        UUID source=com.huntersandgates.immersion.DungeonMaterialPolicy.oreSource(instance,11,80,-9);
        var state=new CommerceState();
        var lot=new CommerceState.Lot(CommerceState.materialLotId(source),CommerceState.Owner.player(UUID.randomUUID()),
                new CompoundTag(),"Claimed original ore",5);
        lot.dungeonMaterialSource=source;lot.status=CommerceState.LotStatus.CLAIMED;
        state.lots.put(lot.id,lot);
        assertTrue(state.pruneClaimedLots());
        var restored=CommerceState.fromTag(state.toTag());
        assertFalse(restored.canRecoverMaterial(com.huntersandgates.immersion.DungeonMaterialPolicy.oreSource(instance,11,80,-9)));
        assertTrue(restored.canRecoverMaterial(com.huntersandgates.immersion.DungeonMaterialPolicy.oreSource(instance,12,80,-9)));
    }
    @Test void claimedMaterialRetainsSourceAfterWarehousePruneAndSave(){
        var state=new CommerceState();UUID source=UUID.randomUUID(),buyer=UUID.randomUUID();
        var lot=new CommerceState.Lot(CommerceState.materialLotId(source),CommerceState.Owner.player(buyer),
                new CompoundTag(),"Already claimed material",5);
        lot.dungeonMaterialSource=source;lot.status=CommerceState.LotStatus.CLAIMED;
        state.lots.put(lot.id,lot);
        assertTrue(state.materialRecovered(source));assertFalse(state.canRecoverMaterial(source));
        assertTrue(state.pruneClaimedLots());assertNull(state.lot(lot.id));
        assertTrue(state.materialRecovered(source));assertFalse(state.canRecoverMaterial(source));
        assertEquals(1,state.materialSourceCount());assertFalse(state.pruneClaimedLots());
        var restored=CommerceState.fromTag(state.toTag());
        assertTrue(restored.materialRecovered(source));assertFalse(restored.canRecoverMaterial(source));
        assertTrue(restored.canRecoverMaterial(UUID.randomUUID()));
        var corrupt=state.toTag();var receipts=(ListTag)corrupt.get("retired_material_sources");
        receipts.add(receipts.get(0).copy());
        assertThrows(IllegalArgumentException.class,()->CommerceState.fromTag(corrupt));
        var overlap=state.toTag();var active=new CommerceState();active.lots.put(lot.id,lot);
        overlap.put("lots",active.toTag().get("lots").copy());
        assertThrows(IllegalArgumentException.class,()->CommerceState.fromTag(overlap));
    }
    @Test void recoveryHistoryNeverEvictsReceiptsAtCapacity(){
        var state=new CommerceState();UUID buyer=UUID.randomUUID();
        for(int i=0;i<CommerceState.MAX_MATERIAL_SOURCES;i++){
            UUID source=new UUID(0,i+1L);
            var lot=new CommerceState.Lot(CommerceState.materialLotId(source),CommerceState.Owner.player(buyer),
                    new CompoundTag(),"Claimed",1);
            lot.dungeonMaterialSource=source;lot.status=CommerceState.LotStatus.CLAIMED;
            state.lots.put(lot.id,lot);assertTrue(state.pruneClaimedLots());
        }
        assertEquals(CommerceState.MAX_MATERIAL_SOURCES,state.materialSourceCount());
        assertTrue(state.materialRecovered(new UUID(0,1)));
        assertFalse(state.canRecoverMaterial(UUID.randomUUID()));
        assertTrue(state.lots().isEmpty());
    }
    @Test void onlySourceBoundMaterialLotsMayHaveGuildOwnership(){
        var state=new CommerceState();UUID source=UUID.randomUUID(),guild=UUID.randomUUID();
        var exact=new CompoundTag();exact.putString("id","minecraft:bone");exact.putInt("count",7);
        var lot=new CommerceState.Lot(CommerceState.materialLotId(source),CommerceState.Owner.guild(guild),exact,"Original material",4);
        lot.dungeonMaterialSource=source;state.lots.put(lot.id,lot);
        var restored=CommerceState.fromTag(state.toTag()).lot(lot.id);
        assertEquals(source,restored.dungeonMaterialSource);assertEquals(lot.owner,restored.owner);assertEquals(exact,restored.stack);
        var missing=state.toTag();((CompoundTag)((ListTag)missing.get("lots")).getFirst()).remove("dungeon_material_source");
        assertThrows(IllegalArgumentException.class,()->CommerceState.fromTag(missing));
        var wrong=state.toTag();((CompoundTag)((ListTag)wrong.get("lots")).getFirst()).putUUID("dungeon_material_source",UUID.randomUUID());
        assertThrows(IllegalArgumentException.class,()->CommerceState.fromTag(wrong));
        lot.dutyArmament=true;assertThrows(IllegalArgumentException.class,()->CommerceState.fromTag(state.toTag()));
        lot.dutyArmament=false;lot.owner=CommerceState.Owner.player(UUID.randomUUID());
        assertEquals(source,CommerceState.fromTag(state.toTag()).lot(lot.id).dungeonMaterialSource);
        lot.owner=CommerceState.Owner.hunter(UUID.randomUUID());lot.materialProcessed=true;
        var product=CommerceState.fromTag(state.toTag()).lot(lot.id);
        assertTrue(product.materialProcessed);assertEquals(lot.owner,product.owner);assertEquals(source,product.dungeonMaterialSource);
        lot.owner=CommerceState.Owner.guild(guild);
        assertThrows(IllegalArgumentException.class,()->CommerceState.fromTag(state.toTag()));
    }
}
