package com.huntersandgates.test;

import com.huntersandgates.endgame.SystemArchiveLedger;
import com.huntersandgates.endgame.PrivateSystemArchive;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.*;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class SystemArchiveGameTests {
    @GameTest(template="empty",batch="private_system_archive",timeoutTicks=40)
    public static void privateArchivePreservesUniqueOwnerHistoryAcrossCompressedSave(GameTestHelper helper)throws Exception{
        var ledger=new SystemArchiveLedger();
        var owner=UUID.randomUUID();var stranger=UUID.randomUUID();var instance=UUID.randomUUID();
        var entry=new SystemArchiveLedger.Entry(instance,"huntersgates:fixture","huntersgates:fixture_dimension",30,3,1,100);
        // Persistence fixture only; the actual red-gate journey separately checks native observation.
        var append=SystemArchiveLedger.class.getDeclaredMethod("append",UUID.class,SystemArchiveLedger.Entry.class);
        var own=SystemArchiveLedger.class.getDeclaredMethod("own",UUID.class);
        append.setAccessible(true);own.setAccessible(true);
        helper.assertTrue((Boolean)append.invoke(ledger,owner,entry)&&!(Boolean)append.invoke(ledger,owner,entry),
            "Owner-instance history cannot be replayed");
        helper.assertTrue(((java.util.List<?>)own.invoke(ledger,stranger)).isEmpty(),"Unrelated owner has no entries");
        var registries=helper.getLevel().registryAccess();
        var tag=ledger.save(new CompoundTag(),registries);
        var out=new ByteArrayOutputStream();NbtIo.writeCompressed(tag,out);
        var restored=SystemArchiveLedger.load(NbtIo.readCompressed(new ByteArrayInputStream(out.toByteArray()),
            NbtAccounter.unlimitedHeap()),registries);
        helper.assertTrue(restored.healthy()&&!restored.isDirty()
                &&((java.util.List<?>)own.invoke(restored,owner)).equals(java.util.List.of(entry))
                &&!(Boolean)append.invoke(restored,owner,entry),
            "Native compressed save retains original private history and denies repeated clear");
        var duplicate=tag.copy();var rows=duplicate.getList("entries",Tag.TAG_COMPOUND);rows.add(rows.getCompound(0).copy());
        var blocked=SystemArchiveLedger.load(duplicate,registries);
        helper.assertTrue(!blocked.healthy()&&duplicate.equals(blocked.save(new CompoundTag(),registries)),
            "Duplicate archive quarantines original data without reset");
        try(var player=TestHunters.awakened(helper)){
            player.state().Player=true;
            player.player.getPersistentData().putString("slr_dungeon_instance",instance.toString());
            helper.assertTrue(!PrivateSystemArchive.observe(player.player)
                    &&PrivateSystemArchive.ownEntries(player.player).orElseThrow().isEmpty(),
                "Forged-looking instance identity in ordinary world creates no archive");
            player.state().Player=false;
            helper.assertTrue(PrivateSystemArchive.ownEntries(player.player).isEmpty(),"Native locked System denies view");
        }
        helper.succeed();
    }
}
