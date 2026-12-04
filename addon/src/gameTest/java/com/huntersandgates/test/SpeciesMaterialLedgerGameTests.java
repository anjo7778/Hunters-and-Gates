package com.huntersandgates.test;

import com.huntersandgates.bestiary.SpeciesMaterialLedger;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.*;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class SpeciesMaterialLedgerGameTests {
    @GameTest(template="empty",batch="gate_deposit",timeoutTicks=40)
    public static void markerClaimsSurviveReloadAndPreserveUnknownData(GameTestHelper helper)throws Exception{
        var ledger=new SpeciesMaterialLedger();
        var id=UUID.randomUUID();
        var a=new SpeciesMaterialLedger.Key(id,"r0:wave","slime_0");
        var b=new SpeciesMaterialLedger.Key(id,"r0:wave","slime_1");
        helper.assertTrue(ledger.reserve(a)&&!ledger.reserve(a)&&ledger.reserve(b),"Each distinct marker pays once");
        var registries=helper.getLevel().registryAccess();
        var tag=ledger.save(new CompoundTag(),registries);
        var bytes=new java.io.ByteArrayOutputStream();NbtIo.writeCompressed(tag,bytes);
        var copy=NbtIo.readCompressed(new java.io.ByteArrayInputStream(bytes.toByteArray()),NbtAccounter.unlimitedHeap());
        var restored=SpeciesMaterialLedger.load(copy,registries);
        helper.assertTrue(restored.healthy()&&!restored.isDirty()&&restored.size()==2&&!restored.available(a)
            &&!restored.reserve(b),"Compressed NBT retains claim identity");
        helper.assertTrue(restored.reserve(new SpeciesMaterialLedger.Key(UUID.randomUUID(),"r0:wave","slime_0")),
            "A genuinely different dungeon has its own supply");
        var future=tag.copy();future.putInt("schema",999);
        var blocked=SpeciesMaterialLedger.load(future,registries);
        helper.assertTrue(!blocked.healthy()&&!blocked.reserve(a)&&future.equals(blocked.save(new CompoundTag(),registries)),
            "Unknown schema is preserved and refuses payouts");
        var duplicate=tag.copy();var rows=duplicate.getList("claims",Tag.TAG_COMPOUND);rows.add(rows.getCompound(0).copy());
        helper.assertTrue(!SpeciesMaterialLedger.load(duplicate,registries).healthy(),"Duplicate saved marker denied");
        helper.succeed();
    }
}
