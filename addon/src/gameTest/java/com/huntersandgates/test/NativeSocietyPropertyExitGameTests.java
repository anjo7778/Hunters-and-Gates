package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityPropertyAccess;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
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

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void revokedGuestRetainsLastPublicExitWhenEntranceIsBlocked(GameTestHelper helper)throws Exception{
        exercise(helper,false);
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void revokedGuestRejectsObstructedRememberedExitThenRecovers(GameTestHelper helper)throws Exception{
        exercise(helper,true);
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
