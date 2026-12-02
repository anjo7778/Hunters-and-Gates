package com.huntersandgates.test;

import com.huntersandgates.equipment.GateDepositLedger;
import com.huntersandgates.equipment.NativeExpansionDepositContext;
import com.mojang.logging.LogUtils;
import java.lang.reflect.RecordComponent;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonRuntimeGenerator;
import net.solocraft.dungeon.runtime.DungeonSiteAllocator;

/** Observe actual native layout previews without creating, editing or entering instances. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeExpansionLayoutGameTests {
    private static final int MAX_ROOMS=512,MAX_CONNECTIONS=1024;
    private static final long SEED=81273L;
    private static Object component(Object record,String name)throws ReflectiveOperationException{
        if(!record.getClass().isRecord())throw new IllegalStateException("Native preview contract is not a record");
        for(RecordComponent field:record.getClass().getRecordComponents()){
            if(field.getName().equals(name))return field.getAccessor().invoke(record);
        }
        throw new IllegalStateException("Missing native record component "+name+" on "+record.getClass().getName());
    }

    private static String geometry(Object room)throws ReflectiveOperationException{
        // Retain compact IDs, sizes, positions and bounds only. Do not copy
        // full native template data or render/copy its original artwork.
        if(!room.getClass().isRecord())throw new IllegalStateException("Native room preview is not a record");
        var fields=new LinkedHashMap<String,String>();
        for(RecordComponent field:room.getClass().getRecordComponents()){
            Object value=field.getAccessor().invoke(room);
            if(value instanceof ResourceLocation||value instanceof Vec3i||value instanceof Enum<?>
                ||value instanceof Number||value instanceof Boolean
                ||value instanceof DungeonInstanceSavedData.Bounds
                ||value instanceof net.solocraft.dungeon.runtime.DungeonTemplatePlacer.WorldBounds){
                String text=String.valueOf(value);
                if(text.length()<=240)fields.put(field.getName(),text);
            }
        }
        return fields.toString();
    }

    @GameTest(template="empty",batch="expansion_layout_preview",timeoutTicks=200)
    public static void actualUpperExpansionNativeLayoutPreviewsDoNotCreateInstances(GameTestHelper helper)throws Exception{
        if(!ModList.get().isLoaded("slrdungeons")){helper.succeed();return;}
        var server=helper.getLevel().getServer();
        var key=ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse("sololeveling:dungeon_dimension_s"));
        var target=server.getLevel(key);
        helper.assertTrue(target!=null,"Existing SLR S carrier dimension");
        var instances=DungeonInstanceSavedData.get(server);
        var ledger=GateDepositLedger.get(server);
        int beforeInstances=instances.size(),beforeReceipts=ledger.size();
        helper.assertTrue(ledger.healthy(),"Existing finite allocation ledger healthy");
        // No claim, chunk request, native generation, or test-only dungeon rank
        // override. Use a remote test-only origin and the actual planner.
        BlockPos site=DungeonSiteAllocator.siteFor(DungeonSiteAllocator.MAX_SLOTS-1);
        helper.assertTrue(site!=null,"Bounded native layout preview origin");
        for(var pilot:NativeExpansionDepositContext.pilots()){
            var preview=DungeonRuntimeGenerator.simulate(target,pilot.dungeon(),site,SEED+pilot.threat());
            helper.assertTrue(preview!=null&&Boolean.TRUE.equals(component(preview,"success")),
                "Actual native layout preview succeeds for "+pilot.rank()+"/"+pilot.dungeon()+": "+preview);
            var rooms=(List<?>)component(preview,"rooms");
            var connections=(List<?>)component(preview,"connections");
            helper.assertTrue(!rooms.isEmpty()&&rooms.size()<=MAX_ROOMS&&connections.size()<=MAX_CONNECTIONS,
                "Native preview uses bounded rooms and connections");
            LogUtils.getLogger().info("HG_PHASE6_EXPANSION_LAYOUT rank={} dungeon={} dimension={} rooms={} connections={}",
                pilot.rank(),pilot.dungeon(),target.dimension().location(),rooms.size(),connections.size());
            // Log the selected native geometry for later explicit ore-face review.
            // The output is diagnostic: no coordinates become placement permission.
            for(int i=0;i<rooms.size();i++){
                var info=geometry(rooms.get(i));
                helper.assertTrue(!info.equals("{}"),"Room preview exposes actual bounded geometry metadata");
                LogUtils.getLogger().info("HG_PHASE6_EXPANSION_ROOM rank={} index={} fields={}",pilot.rank(),i,info);
            }
            helper.assertTrue(instances.size()==beforeInstances&&ledger.size()==beforeReceipts,
                "Read-only native layout preview cannot create instances or allocate ores");
        }
        helper.succeed();
    }
}
