package com.huntersandgates.equipment;

import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class ExceptionalTreasureLedgerGameTests{
    @GameTest(template="empty",batch="equipment_content",timeoutTicks=60)
    public static void missAndActualTreasureIdSurviveNativeSerialization(GameTestHelper helper){
        var ledger=new ExceptionalTreasureLedger();var owner=UUID.randomUUID();var registries=helper.getLevel().registryAccess();
        for(boolean found:new boolean[]{false,true}){
            UUID id=null;long seed=128L;
            for(int i=1;i<100000;i++){
                var candidate=new UUID(23L,i);
                if((!ExceptionalTreasureRules.outcome(ExceptionalTreasureRules.roll(seed,candidate)).isBlank())==found){
                    id=candidate;break;
                }
            }
            helper.assertTrue(id!=null,"Bounded deterministic fixture");
            var row=ledger.discover(id,seed,owner,"test_encounter","test_marker").orElseThrow();
            helper.assertTrue((!row.outcome().isBlank())==found&&!ledger.available(id)
                &&ledger.discover(id,seed+1,UUID.randomUUID(),"other","other").isEmpty(),"No repeat for empty or successful rolls");
            var restored=ExceptionalTreasureLedger.load(ledger.save(new CompoundTag(),registries),registries);
            helper.assertTrue(restored.healthy()&&restored.receipt(id).filter(row::equals).isPresent()&&!restored.available(id),
                "Actual serialized receipt survives reload");
        }
        var corrupt=ledger.save(new CompoundTag(),registries);
        ((ListTag)corrupt.get("receipts")).getCompound(0).putString("outcome","minecraft:diamond");
        var blocked=ExceptionalTreasureLedger.load(corrupt,registries);
        helper.assertTrue(!blocked.healthy()&&!blocked.available(UUID.randomUUID())
            &&blocked.save(new CompoundTag(),registries).equals(corrupt),"Invalid saved item quarantined without data loss");
        helper.succeed();
    }
}
