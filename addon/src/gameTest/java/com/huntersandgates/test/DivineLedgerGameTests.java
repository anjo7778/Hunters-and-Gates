package com.huntersandgates.test;

import com.huntersandgates.equipment.ExceptionalCrystalLedger;
import com.huntersandgates.equipment.ExceptionalCrystalRules;
import com.huntersandgates.evolution.divine.DivineProgression;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Controlled NBT restore checks, not a claim of a real boss victory or native combat certification. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class DivineLedgerGameTests {
    @GameTest(template="empty",batch="evolution_divine_ledger",timeoutTicks=40)
    public static void nativeEvolutionDivineLedgerRebuildsOnlyDistinctOrderedProofs(GameTestHelper helper) {
        var registries=helper.getLevel().registryAccess();
        UUID owner=new UUID(1,2),other=new UUID(3,4);
        var root=new CompoundTag(); root.putInt("schema",2);
        var rows=new ListTag();
        rows.add(row(4,owner,40,true));
        rows.add(row(2,owner,20,true));
        rows.add(row(1,owner,10,false));
        rows.add(row(3,owner,30,true));
        rows.add(row(5,other,10,false));
        root.put("receipts",rows);
        var data=ExceptionalCrystalLedger.load(root,registries);
        helper.assertTrue(data.healthy()&&data.size()==5,"Original receipts restore in any serialization order");
        var p=data.divineProgress(owner);
        helper.assertTrue(p.stage()==DivineProgression.Stage.BEYOND_GOD&&p.godTick()==20
                &&p.gravityAscensionTick()==30&&p.postAscensionVictories()==1,"Only later distinct receipts certify each milestone");
        helper.assertTrue(data.divineProgress(other).stage()==DivineProgression.Stage.OMEGA_QUALIFIED,
                "A different Hunter cannot inherit another owner's qualification");
        var saved=data.save(new CompoundTag(),registries);
        helper.assertTrue(ExceptionalCrystalLedger.load(saved,registries).divineProgress(owner).equals(p),
                "Derived history survives native NBT round-trip");
        var duplicate=root.copy(); ((ListTag)duplicate.get("receipts")).add(rows.getFirst().copy());
        helper.assertTrue(!ExceptionalCrystalLedger.load(duplicate,registries).healthy(),"Duplicate instance quarantines whole original archive");
        var repeated=root.copy(); ((ListTag)repeated.get("receipts")).add(row(6,owner,40,true));
        helper.assertTrue(!ExceptionalCrystalLedger.load(repeated,registries).healthy(),"Repeated same-owner proof time cannot mint another victory");
        var downgraded=root.copy();downgraded.putInt("schema",1);
        var blocked=ExceptionalCrystalLedger.load(downgraded,registries);
        helper.assertTrue(!blocked.healthy()&&blocked.save(new CompoundTag(),registries).equals(downgraded),"Downgraded proof archive remains read-only and preserved");
        var legacy=new CompoundTag();legacy.putInt("schema",1);var legacyRows=new ListTag();
        var old=row(1,owner,10,false);old.remove("divine");legacyRows.add(old);legacy.put("receipts",legacyRows);
        var oldData=ExceptionalCrystalLedger.load(legacy,registries);
        helper.assertTrue(oldData.healthy()&&oldData.divineProgress(owner).equals(DivineProgression.EMPTY)
                &&oldData.save(new CompoundTag(),registries).equals(legacy),"Legacy discoveries never backfill new qualifications");
        helper.succeed();
    }
    private static CompoundTag row(long id,UUID finder,long tick,boolean complete) {
        UUID instance=new UUID(0,id);long seed=19;
        var row=new CompoundTag();row.putUUID("instance",instance);row.putUUID("finder",finder);row.putLong("seed",seed);
        row.putString("encounter","fixture:god");row.putString("marker","fixture:boss");
        row.putString("outcome",ExceptionalCrystalRules.outcome(ExceptionalCrystalRules.roll(seed,instance)).name());
        var proof=new CompoundTag();proof.putString("family","gravity");proof.putLong("tick",tick);proof.putBoolean("complete_gravity",complete);
        row.put("divine",proof);return row;
    }
}
