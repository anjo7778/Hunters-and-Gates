package com.huntersandgates.society.commerce;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.commerce.CommerceState.*;

final class OrdinaryWorkshopStockTest {
    @Test void consumesOnlyOriginalAvailableWarehouseSupply(){
        var owner=Owner.hunter(UUID.randomUUID());var other=Owner.hunter(UUID.randomUUID());
        var plain=new CompoundTag();plain.putString("id","minecraft:oak_log");plain.putInt("count",2);
        var lot=new Lot(UUID.randomUUID(),owner,plain,"Paid original log",1);
        assertTrue(OrdinaryWorkshopStock.available(lot,owner,-1));
        lot.stockCountry=2;
        assertTrue(OrdinaryWorkshopStock.available(lot,owner,2));
        assertFalse(OrdinaryWorkshopStock.available(lot,other,2));
        assertFalse(OrdinaryWorkshopStock.available(lot,owner,1));
        assertFalse(OrdinaryWorkshopStock.available(lot,owner,-1));
        List<Consumer<Lot>> restrictions=List.of(l->l.equipped=true,l->l.uniqueAegis=true,
            l->l.dutyArmament=true,l->l.dungeonMaterialSource=UUID.randomUUID(),l->l.materialProcessed=true,
            l->l.pressShop="shop",l->l.armorSlot="head",l->l.armorViewEntity=UUID.randomUUID(),
            l->l.accessorySlot="ring",l->l.bidder=other,l->l.bid=1,l->l.regionalBid=true,
            l->l.freight=new RegionalFreightRouting.Transit(new RegionalFreightRouting.Leg(2,3,1),0,1),
            l->l.workshopFor=UUID.randomUUID(),l->l.refiningFor=UUID.randomUUID(),
            l->l.refining=new RefiningJob(UUID.randomUUID(),
                    new IndustrialKnowledge.Key(7,2,"minecraft:iron_ingot","minecraft:iron_ingot"),1,0));
        for(var restriction:restrictions){
            var blocked=new Lot(UUID.randomUUID(),owner,plain,"Original log",1);blocked.stockCountry=2;
            restriction.accept(blocked);assertFalse(OrdinaryWorkshopStock.available(blocked,owner,2));
        }
        for(var status:LotStatus.values())if(status!=LotStatus.STORED){
            lot.status=status;assertFalse(OrdinaryWorkshopStock.available(lot,owner,2));
        }
        assertEquals(plain,lot.stack);
    }
}
