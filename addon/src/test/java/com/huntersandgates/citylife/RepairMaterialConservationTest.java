package com.huntersandgates.citylife;

import com.google.gson.JsonParser;
import com.huntersandgates.citylife.CityLifeState.*;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class RepairMaterialConservationTest {
    private static CityLifeState populated(){
        var state=new CityLifeState();assertTrue(state.bind("a".repeat(64)));
        state.registerFacility("f/0/0/house/1","HOUSE",0,0,"Home");
        state.registerFacility("f/0/0/shop/0","SHOP",0,0,"Shop");
        state.registerFacility("f/0/0/workshop/0","WORKSHOP",0,0,"Workshop");
        assertFalse(state.civilians().isEmpty(),"The original populated home supplies a real existing carrier identity");
        return state;
    }
    @Test void explicitOriginalShapeQuotesRetainExistingPricesAndHaveNoUniversalFallback(){
        for(String item:List.of("smooth_quartz_stairs","smooth_quartz_slab","smooth_stone_slab","oak_fence","iron_door","sea_lantern","crafting_table")){
            String id="minecraft:"+item;long price=RepairMaterialPolicy.price(id);
            assertTrue(price>0);assertEquals(id,RepairMaterialPolicy.itemFor(id));
            assertEquals(1,RepairMaterialPolicy.intakeTarget(id,id));
            assertFalse(RepairMaterialPolicy.canPay(price,0,0,id));
            assertTrue(RepairMaterialPolicy.canPay(price+1,0,0,id));
            assertEquals(0,RepairMaterialPolicy.intakeTarget(id,"minecraft:gold_ingot"));
        }
        assertEquals(18,RepairMaterialPolicy.price("minecraft:redstone_block"));
        assertEquals(26,RepairMaterialPolicy.price("minecraft:water_bucket"));
        assertEquals("minecraft:cauldron",RepairMaterialPolicy.itemFor("minecraft:water_cauldron"));
        for(String unsupported:List.of("minecraft:diamond_block","minecraft:chest","minecraft:shulker_box","unknown:material")){
            assertNull(RepairMaterialPolicy.itemFor(unsupported));assertEquals(0,RepairMaterialPolicy.price(unsupported));
        }
    }
    @Test void eachNewMaterialUsesTheExistingSingleItemCargoCodecIncludingPendingReturn(){
        for(String item:List.of("smooth_quartz_stairs","smooth_quartz_slab","smooth_stone_slab","oak_fence","iron_door","furnace","barrel")){
            var state=populated();var worker=state.civilians().iterator().next();String id="minecraft:"+item;
            var properties=item.endsWith("slab")?Map.of("type","double"):item.equals("iron_door")?Map.of("half","upper"):Map.<String,String>of();
            var job=new RepairJob(UUID.randomUUID(),"f/0/0/shop/0",List.of(new RepairBlock(new Position(4,81,4),id,properties)),1);
            job.repairWorker=worker.id();job.repairCargo=new RepairCargo("f/0/0/workshop/0",worker.id(),id,0);state.repairs.put(job.id,job);
            long money=state.totalGold();var decoded=CityLifeCodec.decode(CityLifeCodec.encode(state));
            assertEquals(job.repairCargo,decoded.repairs.get(job.id).repairCargo());assertEquals(money,decoded.totalGold());
            job.cursor=1;job.repairWorker=null;
            assertEquals(job.repairCargo,CityLifeCodec.decode(CityLifeCodec.encode(state)).repairs.get(job.id).repairCargo());
            job.repairCargo=new RepairCargo("f/0/0/workshop/0",worker.id(),"minecraft:redstone_block",0);
            assertThrows(RuntimeException.class,()->CityLifeCodec.decode(CityLifeCodec.encode(state)));
        }
    }
    @Test void legacyUnorderedDoorRecordsKeepTheirIdsOrderCursorAndDefaultWorkMode(){
        var state=populated();var blocks=List.of(
                new RepairBlock(new Position(4,82,4),"minecraft:iron_door",Map.of("half","upper")),
                new RepairBlock(new Position(6,81,4),"minecraft:white_concrete",Map.of()),
                new RepairBlock(new Position(4,81,4),"minecraft:iron_door",Map.of("half","lower")));
        var job=new RepairJob(UUID.randomUUID(),"f/0/0/shop/0",blocks,1);job.cursor=1;job.restored=1;state.repairs.put(job.id,job);
        var json=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();
        json.getAsJsonArray("repairs").get(0).getAsJsonObject().remove("work");
        var decoded=CityLifeCodec.decode(json.toString()).repairs.get(job.id);
        assertEquals(blocks,decoded.blocks());assertEquals(1,decoded.cursor());assertEquals(1,decoded.restored());assertEquals(RepairWork.RESTORE_BLOCK,decoded.work());
    }
}
