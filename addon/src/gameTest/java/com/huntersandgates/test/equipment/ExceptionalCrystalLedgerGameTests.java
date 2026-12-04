package com.huntersandgates.test.equipment;

import com.huntersandgates.equipment.ExceptionalCrystalLedger;

import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.huntersandgates.equipment.ExceptionalCrystalRules.*;

/** Controlled receipt/serialization fixture. Does not claim a natural God encounter was cleared. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class ExceptionalCrystalLedgerGameTests {
    @GameTest(template="empty",batch="equipment_content",timeoutTicks=80)
    public static void exceptionalRollsAreReservedOnceEvenOnEmptyOutcomeAndAcrossReload(GameTestHelper helper){
        var ledger=new ExceptionalCrystalLedger();
        var finder=UUID.randomUUID();
        var registries=helper.getLevel().registryAccess();
        long seed=124897L;
        for(var expected:Outcome.values()){
            UUID id=null;
            for(int i=1;i<100_000;i++){
                var candidate=new UUID(123L,i);
                if(outcome(roll(seed,candidate))==expected){id=candidate;break;}
            }
            helper.assertTrue(id!=null,"Bounded deterministic fixture for "+expected);
            var receipt=discover(ledger,id,seed,finder,"actual_test_encounter","marker").orElseThrow();
            helper.assertTrue(receipt.outcome()==expected&&receipt.finder().equals(finder),"Exact deterministic receipt");
            helper.assertTrue(!ledger.available(id)&&discover(ledger,id,seed+1,UUID.randomUUID(),"replacement","other").isEmpty(),
                "Replacement mob, killer, or seed cannot reroll the instance");
            var restored=ExceptionalCrystalLedger.load(ledger.save(new CompoundTag(),registries),registries);
            helper.assertTrue(restored.healthy()&&restored.receipt(id).filter(receipt::equals).isPresent()
                &&!restored.available(id)&&discover(restored,id,seed,finder,"actual_test_encounter","marker").isEmpty(),
                "Even empty outcomes survive native serialization and block repeated extraction");
        }
        helper.assertTrue(ledger.size()==3,"One receipt per independently authorized instance");
        var saved=ledger.save(new CompoundTag(),registries);
        var corrupt=saved.copy();var rows=(ListTag)corrupt.get("receipts");
        var first=rows.getCompound(0);
        first.putString("outcome",first.getString("outcome").equals("GOD")?"OMEGA":"GOD");
        var quarantined=ExceptionalCrystalLedger.load(corrupt,registries);
        helper.assertTrue(!quarantined.healthy()&&!quarantined.available(UUID.randomUUID())
            &&quarantined.save(new CompoundTag(),registries).equals(corrupt),"Forged saved result fails closed without data loss");
        var duplicate=saved.copy();var duplicateRows=(ListTag)duplicate.get("receipts");
        duplicateRows.add(duplicateRows.getCompound(0).copy());
        helper.assertTrue(!ExceptionalCrystalLedger.load(duplicate,registries).healthy(),"Duplicate receipt is quarantined");
        helper.succeed();
    }
    @SuppressWarnings("unchecked")
    private static java.util.Optional<ExceptionalCrystalLedger.Receipt> discover(ExceptionalCrystalLedger ledger,UUID instance,long seed,UUID finder,
                                                               String encounter,String marker){
        try{
            var method=ExceptionalCrystalLedger.class.getDeclaredMethod("discover",UUID.class,long.class,UUID.class,String.class,String.class);
            if(!method.trySetAccessible())throw new AssertionError("Test-only receipt access unavailable");
            return (java.util.Optional<ExceptionalCrystalLedger.Receipt>)method.invoke(ledger,instance,seed,finder,encounter,marker);
        }catch(ReflectiveOperationException failure){throw new AssertionError("Cannot exercise native receipt reservation",failure);}
    }
}
