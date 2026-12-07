package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityPropertyAccess;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real native deed operations and server-player ejection, using explicitly
 * prepared disposable geometry. Not a naturally generated walking journey. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyPropertyExitGameTests {
    private static final String BATCH="huntersgates_city_property_exit";
    private static final TicketType<ChunkPos> FULL_ONLY=TicketType.create("huntersgates_property_exit_test_full",Comparator.comparingLong(ChunkPos::toLong));

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void revokedGuestRetainsLastPublicExitWhenEntranceIsBlocked(GameTestHelper helper)throws Exception{
        exercise(helper,false);
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void revokedGuestRejectsObstructedRememberedExitThenRecovers(GameTestHelper helper)throws Exception{
        exercise(helper,true);
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void publicExitRequiresLoadedNativeCollisionHaloAtExactBodyBoundary(GameTestHelper helper)throws Exception{
        var level=helper.getLevel();var source=level.getChunkSource();
        var center=new ChunkPos(121_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(),1_000)*8,-121_000);
        var west=new ChunkPos(center.x-1,center.z);
        helper.assertTrue(source.getChunkNow(center.x,center.z)==null&&source.getChunkNow(west.x,west.z)==null,
                "The disposable body-edge control starts with neither FULL chunk loaded");
        try(var actor=TestHunters.unawakened(helper);var cells=new CellEdits(helper,level)){
            level.getChunk(center.x,center.z);
            var standing=new BlockPos(center.getMinBlockX()+1,80,center.getMinBlockZ()+8);
            // Prepare only the actual body column. CellEdits.standing would
            // intentionally load the neighboring collision halo too early.
            cells.write(standing.below(),Blocks.SMOOTH_STONE.defaultBlockState());
            cells.write(standing,Blocks.AIR.defaultBlockState());cells.write(standing.above(),Blocks.AIR.defaultBlockState());
            var point=new Vec3(standing.getX()+actor.player.getBbWidth()/2.0,standing.getY(),standing.getZ()+.5);
            actor.player.setPos(point);
            helper.assertTrue(actor.player.getBoundingBox().minX==standing.getX()
                    &&source.getChunkNow(center.x,center.z)!=null&&source.getChunkNow(west.x,west.z)==null,
                    "The native body has an exact integer minimum; its extra epsilon collision column lies in the missing western FULL chunk");
            var forced=java.util.Set.copyOf(level.getForcedChunks());long balance=PlayerGuildFunds.balance(actor.player);
            helper.assertTrue(!nativeSafe(actor.player,point)&&source.getChunkNow(west.x,west.z)==null
                    &&actor.player.position().equals(point)&&PlayerGuildFunds.balance(actor.player)==balance
                    &&java.util.Set.copyOf(level.getForcedChunks()).equals(forced),
                    "An unobserved native collision column denies the exit without loading it, moving the player or changing money or forced tickets");
            level.getChunk(west.x,west.z);
            helper.assertTrue(nativeSafe(actor.player,point),
                    "The same supported native body is admitted once its actual collision halo has been explicitly prepared");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void publicExitRejectsTicketedHolderUntilItsNativeFullChunkExists(GameTestHelper helper)throws Exception{
        var level=helper.getLevel();var source=level.getChunkSource();
        var position=new ChunkPos(121_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(),1_000)*8,-123_000);
        helper.assertTrue(!level.hasChunk(position.x,position.z)&&source.getChunkNow(position.x,position.z)==null,
                "The pending-FULL control starts without a native holder or completed terrain at its disposable location");
        try(var actor=TestHunters.unawakened(helper);var cells=new CellEdits(helper,level)){
            var standing=new BlockPos(position.getMinBlockX()+8,80,position.getMinBlockZ()+8);
            var point=Vec3.atBottomCenterOf(standing);actor.player.setPos(point);
            var forced=java.util.Set.copyOf(level.getForcedChunks());long balance=PlayerGuildFunds.balance(actor.player),tick=level.getGameTime();
            try{
                source.addRegionTicket(FULL_ONLY,position,0,position);
                // Execute the real ticket-distance and visible-map publication
                // stages, before running queued terrain generation. No holder,
                // future, chunk or native readiness value is replaced.
                source.chunkMap.getDistanceManager().runAllUpdates(source.chunkMap);
                var promote=ChunkMap.class.getDeclaredMethod("promoteChunkMap");promote.setAccessible(true);promote.invoke(source.chunkMap);
                helper.assertTrue(level.hasChunk(position.x,position.z)&&source.getChunkNow(position.x,position.z)==null,
                        "Native ticket admission exposes a real FULL-level holder before its actual FULL chunk exists");
                helper.assertTrue(!nativeSafe(actor.player,point)&&source.getChunkNow(position.x,position.z)==null
                        &&level.getGameTime()==tick&&actor.player.position().equals(point)
                        &&PlayerGuildFunds.balance(actor.player)==balance&&java.util.Set.copyOf(level.getForcedChunks()).equals(forced),
                        "Checking an exit cannot turn a pending native holder into generated terrain or change clocks, position, money or forced ownership");
                level.getChunk(position.x,position.z);cells.standing(standing);
                helper.assertTrue(nativeSafe(actor.player,point),
                        "Explicit native generation and ordinary support preparation make the same location eligible");
            }finally{source.removeRegionTicket(FULL_ONLY,position,0,position);}
        }
        helper.succeed();
    }

    private static boolean nativeSafe(ServerPlayer player,Vec3 point)throws Exception{
        var method=CityPropertyAccess.class.getDeclaredMethod("safe",ServerPlayer.class,Vec3.class);
        method.setAccessible(true);return (boolean)method.invoke(null,player,point);
    }

    private static void exercise(GameTestHelper helper,boolean obstructRemembered)throws Exception{
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true);
            var owner=TestHunters.unawakened(helper);var guest=TestHunters.unawakened(helper);
            var cells=new CellEdits(helper,fixture.level)){
            var home=fixture.home;var entrance=home.entrance();
            var outside=entrance.relative(home.facing(),8);
            var inside=entrance.relative(home.facing().getOpposite(),3).atY(home.privateFloorY());
            cells.standing(outside);cells.standing(inside);
            var plan=InfrastructureServer.planFor(fixture.level).orElseThrow();
            helper.assertTrue(plan.at(outside.getX(),outside.getY(),outside.getZ()).isEmpty()
                    &&home.usableBounds().contains(Vec3.atBottomCenterOf(inside)),
                    "The remembered point is an actual exterior outside all deeds; the interior is private");
            owner.state().golds=1_000_000;
            helper.assertTrue(CityLifeService.purchase(owner.player,home.id(),0).ok()
                    &&CityLifeService.access(owner.player,home.id(),guest.player.getUUID(),true).ok(),
                    "The real native purchase and guest grant succeed");
            Vec3 publicPoint=Vec3.atBottomCenterOf(outside),privatePoint=Vec3.atBottomCenterOf(inside);
            guest.player.setPos(publicPoint);CityPropertyAccess.enforce(guest.player);
            guest.player.setPos(privatePoint);CityPropertyAccess.enforce(guest.player);
            helper.assertTrue(guest.player.position().equals(privatePoint)&&fixture.level.noCollision(guest.player),
                    "An authorized guest can occupy the private room normally");

            // Cover every original bounded entrance fallback without changing
            // the recorded deed, native clock, or movement/ejection mechanism.
            for(int out=0;out<=4;out++)for(int lateral=-3;lateral<=3;lateral++)
                cells.write(entrance.relative(home.facing(),out).relative(home.facing().getClockWise(),lateral),
                        Blocks.STONE.defaultBlockState());
            if(obstructRemembered)cells.write(outside,Blocks.STONE.defaultBlockState());
            helper.assertTrue(CityLifeService.access(owner.player,home.id(),guest.player.getUUID(),false).ok()
                    &&!CityLifeService.mayUse(guest.player,inside,false),
                    "The current owner revokes the original grant; no old card can authorize the interior");
            var property=fixture.state.property(home.id());
            long version=property.version(),ownerGold=PlayerGuildFunds.balance(owner.player),guestGold=PlayerGuildFunds.balance(guest.player);
            var forced=java.util.Set.copyOf(fixture.level.getForcedChunks());
            CityPropertyAccess.enforce(guest.player);
            if(obstructRemembered){
                helper.assertTrue(guest.player.position().equals(privatePoint),
                        "An obstructed remembered exit and blocked entrance must not cause an unsafe teleport");
                cells.standing(entrance);
                CityPropertyAccess.enforce(guest.player);
                helper.assertTrue(guest.player.position().equals(Vec3.atBottomCenterOf(entrance)),
                        "Clearing the original public entrance allows normal safe ejection without another grant");
            }else{
                helper.assertTrue(guest.player.position().equals(publicPoint),
                        "The actual earlier public exit survives the authorized private-room visit and blocked entrance");
            }
            helper.assertTrue(!home.usableBounds().contains(guest.player.position())
                    &&fixture.level.noCollision(guest.player)
                    &&property.version()==version&&property.owner().id().equals(owner.player.getUUID())
                    &&!property.mayEnter(guest.player.getUUID(),CityLifeService.cycle(guest.player.server))
                    &&PlayerGuildFunds.balance(owner.player)==ownerGold&&PlayerGuildFunds.balance(guest.player)==guestGold
                    &&java.util.Set.copyOf(fixture.level.getForcedChunks()).equals(forced),
                    "Ejection preserves the deed, revoked permissions, both wallets and forced-chunk ownership");
        }
        helper.succeed();
    }

    private static final class CellEdits implements AutoCloseable{
        final GameTestHelper helper;final ServerLevel level;final Map<BlockPos,BlockState> originals=new LinkedHashMap<>();
        CellEdits(GameTestHelper helper,ServerLevel level){this.helper=helper;this.level=level;}
        void standing(BlockPos pos){
            for(int x=(pos.getX()-2)>>4;x<=(pos.getX()+2)>>4;x++)
                for(int z=(pos.getZ()-2)>>4;z<=(pos.getZ()+2)>>4;z++)level.getChunk(x,z);
            write(pos.below(),Blocks.SMOOTH_STONE.defaultBlockState());
            write(pos,Blocks.AIR.defaultBlockState());write(pos.above(),Blocks.AIR.defaultBlockState());
        }
        void write(BlockPos pos,BlockState value){
            var old=level.getBlockState(pos);
            helper.assertTrue(!old.hasBlockEntity()&&level.getBlockEntity(pos)==null,
                    "Disposable exit preparation must preserve original block entities");
            originals.putIfAbsent(pos,old);
            level.setBlock(pos,value,3);
            helper.assertTrue(level.getBlockState(pos).equals(value),"The actual native exit cell has its declared state");
        }
        @Override public void close(){
            try{
                var entries=List.copyOf(originals.entrySet());
                for(int i=entries.size()-1;i>=0;i--)level.setBlock(entries.get(i).getKey(),entries.get(i).getValue(),3);
            }finally{originals.clear();}
        }
    }
}
