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
        // A saved version-one miss whose roll becomes a version-two artifact must remain a miss.
        UUID legacyId=null;long legacySeed=129L;
        for(int i=1;i<100000;i++){
            var candidate=new UUID(24L,i);int roll=ExceptionalTreasureRules.roll(legacySeed,candidate);
            if(roll>=920&&roll<980){legacyId=candidate;break;}
        }
        helper.assertTrue(legacyId!=null,"Bounded legacy miss fixture");
        var legacy=new CompoundTag();legacy.putInt("schema",1);
        var legacyRows=new ListTag();var legacyRow=new CompoundTag();
        legacyRow.putUUID("instance",legacyId);legacyRow.putUUID("finder",owner);legacyRow.putLong("seed",legacySeed);
        legacyRow.putString("encounter","test_encounter");legacyRow.putString("marker","test_marker");
        legacyRow.putString("outcome","");legacyRows.add(legacyRow);legacy.put("receipts",legacyRows);
        var migrated=ExceptionalTreasureLedger.load(legacy,registries);
        helper.assertTrue(migrated.healthy()&&migrated.receipt(legacyId).orElseThrow().tableVersion()==1
            &&migrated.receipt(legacyId).orElseThrow().outcome().isEmpty()&&!migrated.available(legacyId),
            "Previously saved miss cannot become a relic or reroll");
        var saved=migrated.save(new CompoundTag(),registries);
        var reloaded=ExceptionalTreasureLedger.load(saved,registries);
        helper.assertTrue(saved.getInt("schema")==2&&reloaded.healthy()&&!reloaded.available(legacyId)
            &&reloaded.receipt(legacyId).orElseThrow().tableVersion()==1,"Version-one outcome persists in version-two storage");
        var corrupt=ledger.save(new CompoundTag(),registries);
        ((ListTag)corrupt.get("receipts")).getCompound(0).putString("outcome","minecraft:diamond");
        var blocked=ExceptionalTreasureLedger.load(corrupt,registries);
        helper.assertTrue(!blocked.healthy()&&!blocked.available(UUID.randomUUID())
            &&blocked.save(new CompoundTag(),registries).equals(corrupt),"Invalid saved item quarantined without data loss");
        helper.succeed();
    }
}
