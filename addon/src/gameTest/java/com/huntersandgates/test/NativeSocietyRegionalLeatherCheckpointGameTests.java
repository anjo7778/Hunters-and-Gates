package com.huntersandgates.test;

import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.food.economy.RegionalLeatherHandoff;
import com.huntersandgates.society.commerce.WorkshopSaveCheckpoint;
import java.lang.reflect.Method;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkDataEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native checkpoint component only. The marker is an explicitly declared
 * fixture identity; no recovery facility, source retirement, ledger settlement,
 * runtime admission, process restart or power-loss durability is asserted. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyRegionalLeatherCheckpointGameTests {
    // A distinct bounded native lane per invocation, following the existing
    // remote municipal fixture convention. Never reuse a prior saved chunk.
    private static final AtomicInteger NEXT_LANE=new AtomicInteger();
    private NativeSocietyRegionalLeatherCheckpointGameTests(){}

    @GameTest(template="empty",batch="huntersgates_regional_locker_checkpoint",timeoutTicks=240)
    public static void regionalLockerIdentityCheckpointRetriesSameNativeSnapshot(GameTestHelper h)throws Exception{
        var level=h.getLevel();
        h.assertTrue(level.getServer() instanceof GameTestServer&&level.getServer().isSameThread()
                &&level==level.getServer().overworld(),"Remote checkpoint fixtures require the dedicated native GameTest server");
        var pos=nextFixturePosition();
        var position=new CityLifeState.Position(pos.getX(),pos.getY(),pos.getZ());
        var chunk=new ChunkPos(pos);var source=level.getChunkSource();
        h.assertTrue(!level.isOutsideBuildHeight(pos)&&level.getWorldBorder().isWithinBounds(pos)
                &&source.getChunkNow(chunk.x,chunk.z)==null
                &&source.chunkMap.read(chunk).get(10,TimeUnit.SECONDS).isEmpty(),
                "The bounded fixture lane must be an unused native chunk, never another fixture or saved location");
        level.getChunk(chunk.x,chunk.z);
        h.assertTrue(level.hasChunkAt(pos)&&level.getBlockState(pos).isAir()&&level.getBlockEntity(pos)==null,
                "The disposable native fixture begins at an empty loaded overworld cell");
        level.setBlock(pos,Blocks.BARREL.defaultBlockState(),18);
        h.assertTrue(level.getBlockEntity(pos) instanceof BarrelBlockEntity,"An actual native barrel owns the fixture");
        var barrel=(BarrelBlockEntity)level.getBlockEntity(pos);
        barrel.setItem(0,new ItemStack(Items.STICK,7));barrel.setItem(4,new ItemStack(Items.LEATHER,2));
        barrel.getPersistentData().putString("fixture_unrelated_owner","preserved");barrel.setChanged();
        var unmarked=barrel.saveWithFullMetadata(level.registryAccess());
        h.assertTrue(WorkshopSaveCheckpoint.regionalLocker(level,barrel),"The original unmarked barrel has a verified native checkpoint");
        h.assertTrue(unmarked.equals(WorkshopSaveCheckpoint.readRegionalLocker(level,barrel).orElse(null)),
                "Independent native chunk readback equals the complete original barrel NBT");

        var identity=new RegionalLeatherHandoff.Locker(UUID.randomUUID(),position,"a".repeat(64),"f/0/0/government/0",null);
        var marker=method("marker",RegionalLeatherHandoff.Locker.class,boolean.class);
        var live=method("live",BarrelBlockEntity.class);
        var saved=method("saved",ServerLevel.class,BarrelBlockEntity.class);
        var envelope=method("envelope",ServerLevel.class,BarrelBlockEntity.class);
        var retry=method("unchangedBeforeEnrollment",CompoundTag.class,CompoundTag.class,String.class,RegionalLeatherHandoff.Locker.class);
        var keyField=Class.forName("com.huntersandgates.food.NativeRegionalLeatherLocker").getDeclaredField("KEY");
        keyField.setAccessible(true);String key=(String)keyField.get(null);
        barrel.getPersistentData().put(key,((CompoundTag)marker.invoke(null,identity,false)).copy());barrel.setChanged();
        var marked=barrel.saveWithFullMetadata(level.registryAccess());
        String actualEnvelope=(String)envelope.invoke(null,level,barrel);
        h.assertTrue(actualEnvelope!=null&&identity.equals(live.invoke(null,barrel))&&saved.invoke(null,level,barrel)==null,
                "The actual native envelope contains the sole unapplied identity while disk remains unmarked");

        boolean[] armed={true};int[] failures={0};
        Consumer<ChunkDataEvent.Save> failOnce=event->{
            if(armed[0]&&event.getLevel()==level&&event.getChunk().getPos().equals(chunk)){
                armed[0]=false;failures[0]++;
                throw new IllegalStateException("Declared one-shot regional locker checkpoint failure");
            }
        };
        NeoForge.EVENT_BUS.addListener(ChunkDataEvent.Save.class,failOnce);
        try{
            h.assertTrue(!WorkshopSaveCheckpoint.regionalLocker(level,barrel)&&failures[0]==1&&!armed[0],
                    "The scoped native chunk-save callback fails exactly the first identity checkpoint");
        }finally{NeoForge.EVENT_BUS.unregister(failOnce);}

        var originalDisk=WorkshopSaveCheckpoint.readRegionalLocker(level,barrel).orElseThrow();
        h.assertTrue(level.getBlockEntity(pos)==barrel&&unmarked.equals(originalDisk)
                &&marked.equals(barrel.saveWithFullMetadata(level.registryAccess()))
                &&identity.equals(live.invoke(null,barrel))&&saved.invoke(null,level,barrel)==null,
                "Failed native save preserves the exact original disk snapshot, live owner, inventory, metadata and UUID");
        var liveProof=marked.copy();var savedProof=originalDisk.copy();
        h.assertTrue((boolean)retry.invoke(null,liveProof,savedProof,actualEnvelope,identity)
                &&(boolean)retry.invoke(null,liveProof,savedProof,actualEnvelope,identity)
                &&marked.equals(liveProof)&&unmarked.equals(savedProof),
                "The actual production retry decision accepts the unchanged native snapshots without mutating either");

        for(int attempt=0;attempt<2;attempt++){
            h.assertTrue(WorkshopSaveCheckpoint.regionalLocker(level,barrel),"The original native checkpoint succeeds after the one-shot failure");
            var readback=WorkshopSaveCheckpoint.readRegionalLocker(level,barrel).orElseThrow();
            h.assertTrue(level.getBlockEntity(pos)==barrel&&marked.equals(readback)
                    &&marked.equals(barrel.saveWithFullMetadata(level.registryAccess()))
                    &&identity.equals(live.invoke(null,barrel))&&identity.equals(saved.invoke(null,level,barrel))
                    &&barrel.getItem(0).is(Items.STICK)&&barrel.getItem(0).getCount()==7
                    &&barrel.getItem(4).is(Items.LEATHER)&&barrel.getItem(4).getCount()==2
                    &&failures[0]==1,
                    "Retry and repeated native save persist exactly the same identity and full NBT without creating material");
            h.assertTrue(!(boolean)retry.invoke(null,marked.copy(),readback.copy(),actualEnvelope,identity),
                    "A saved marker cannot authorize first enrollment again");
        }
        h.succeed();
    }

    private static BlockPos nextFixturePosition(){
        int lane=NEXT_LANE.getAndIncrement();
        if(lane<0||lane>=4096)throw new IllegalStateException("Exhausted distinct regional checkpoint fixture lanes");
        return new BlockPos(-1_700_000+(lane%64)*1024+8,80,-1_700_000+(lane/64)*1024+8);
    }
    private static Method method(String name,Class<?>...parameters)throws ReflectiveOperationException{
        var method=Class.forName("com.huntersandgates.food.NativeRegionalLeatherLocker").getDeclaredMethod(name,parameters);
        method.setAccessible(true);return method;
    }
}
