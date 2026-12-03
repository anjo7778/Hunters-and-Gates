package com.huntersandgates.test;

import com.huntersandgates.citylife.ForgePresentation;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.entity.ForgeHammerEntity;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;

/** Elapsed native movement and strike proof. No direct tick calls, position
 * changes after setup, replacement actor, fabricated products or extra wages.
 * The disposable explicit facility is not evidence of generated-world travel. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeForgeWorkstationJourneyGameTests {
    private NativeForgeWorkstationJourneyGameTests(){}

    @GameTest(template="empty",batch="huntersgates_native_forge_workstation_journey",timeoutTicks=240)
    @SuppressWarnings("unchecked")
    public static void blacksmithWalksToActualAnvilAndCompletesTimedStrike(GameTestHelper helper)throws Exception{
        List<Runnable> cleanup=new ArrayList<>();
        boolean[] armed={false},finished={false};
        Runnable close=()->{
            if(finished[0])return;
            finished[0]=true;
            for(int i=cleanup.size()-1;i>=0;i--)cleanup.get(i).run();
        };
        try{
            var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true);
            cleanup.add(fixture::close);
            var level=fixture.level;var server=level.getServer();
            var data=fixture.data;long cycle=Math.max(0,data.getSimulationCycle());

            // Give this disposable smith an actual regional residence even if
            // the ordinary biography scheduler observes it during the test.
            var field=CountryServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            var countries=(Map<MinecraftServer,CountrySavedData>)field.get(null);
            var previous=countries.get(server);
            var country=new CountryState(level.getSeed(),CountryConfig.defaults());
            var localCountry=new CountrySavedData(country);
            countries.put(server,localCountry);
            cleanup.add(()->{if(previous==null)countries.remove(server);else countries.put(server,previous);});
            var smith=new SocietyHunterProfile(UUID.randomUUID(),null,"HG workstation smith","E","Fighter");
            smith.level=1;smith.potential=50;smith.awakeningPower=100;smith.powerCeiling=500;smith.marketGold=1000;
            smith.markIndependent();HunterProgressionRules.recalculatePower(smith);data.putHunterProfile(smith);
            cleanup.add(()->data.allHunterProfiles().remove(smith));
            var home=country.country(0).cities().getFirst();
            helper.assertTrue(country.enroll(smith.hunterId,false,"HG fixture",home.x(),home.z(),true,null,cycle).residence()==0,
                    "Native residence is the same country as the explicit workshop");
            var services=SocietyServices.state(server);
            services.life().enroll(smith.hunterId,LifeState.Career.BLACKSMITH,LifeState.Specialty.FRONTLINE,"Workstation test",false,25,false,cycle,0,0);
            services.life().observe(smith.hunterId,cycle,0,0,true,false,0,LifeState.Routine.WORKING);

            BlockPos point=fixture.workshop.entrance().relative(Direction.SOUTH,6);
            BlockPos anvil=point.relative(Direction.EAST,6);
            List<ChunkPos> forced=new ArrayList<>();
            cleanup.add(()->{for(var chunk:forced)level.setChunkForced(chunk.x,chunk.z,false);});
            for(int cx=(point.getX()-4)>>4;cx<=(point.getX()+10)>>4;cx++)
                for(int cz=(point.getZ()-4)>>4;cz<=(point.getZ()+4)>>4;cz++){
                    var chunk=new ChunkPos(cx,cz);
                    if(!level.getForcedChunks().contains(chunk.toLong())){
                        level.setChunkForced(cx,cz,true);forced.add(chunk);
                    }
                }
            for(int x=-3;x<=9;x++)for(int z=-3;z<=3;z++){
                var pos=point.offset(x,0,z);
                level.setBlock(pos.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
                for(int y=0;y<3;y++)level.setBlock(pos.above(y),Blocks.AIR.defaultBlockState(),3);
            }
            level.setBlock(anvil,Blocks.ANVIL.defaultBlockState(),3);
            helper.assertTrue(fixture.workshop.usableBounds().contains(Vec3.atBottomCenterOf(point))
                    &&fixture.workshop.usableBounds().contains(Vec3.atCenterOf(anvil)),
                    "Both ends of the supported corridor are inside the actual ready workshop");
            var observer=TestHunters.unawakened(helper);
            cleanup.add(observer::close);
            observer.player.setPos(Vec3.atBottomCenterOf(point.relative(Direction.SOUTH,2)));
            observer.player.setNoGravity(true);
            level.addNewPlayer(observer.player);fixture.registerPlayer(observer.player);
            var body=(HunterEntity)SololevelingModEntities.HUNTER.get().create(level);
            helper.assertTrue(body!=null,"Native Hunter entity is available");
            body.setPos(Vec3.atBottomCenterOf(point));body.setNoAi(false);body.setOnGround(true);
            HunterPresenceManager.syncIdentity(smith,body,level.getGameTime());
            helper.assertTrue(level.addFreshEntity(body),"The actual original smith body is loaded");
            smith.presenceEntityId=body.getUUID();
            cleanup.add(()->{
                for(var hammer:level.getEntitiesOfClass(ForgeHammerEntity.class,body.getBoundingBox().inflate(12)))
                    if(hammer.ownedBy(body))hammer.discard();
                body.discard();ForgePresentation.stopped(server);
            });
            var original=body.position();var hand=body.getMainHandItem().copy();long gold=smith.marketGold;
            long stock=services.commerce().lots().stream().filter(l->l.owner.id().equals(smith.hunterId)).count();
            ForgePresentation.begin(server,data,smith);
            helper.assertTrue(body.position().equals(original)&&!body.getNavigation().isDone()
                    &&body.getNavigation().getPath()!=null&&body.getNavigation().getPath().canReach(),
                    "The ordinary presentation requests real native navigation without moving the body immediately");
            Vec3[] last={original};int[] ticks={0};UUID[] strike={null};
            helper.onEachTick(()->{
                if(finished[0])return;
                try{
                    if(++ticks[0]>=200)helper.fail("Native smith did not complete an anvil strike; position="+body.position()+" pathDone="+body.getNavigation().isDone()+" strike="+strike[0]);
                    helper.assertTrue(level.getEntity(body.getUUID())==body&&body.isAlive()
                            &&HunterPresenceManager.profileFor(data,body)==smith,
                            "The same real loaded Hunter is responsible for the work");
                    helper.assertTrue(body.position().distanceToSqr(last[0])<=4,
                            "No discontinuous relocation substitutes for ordinary walking");
                    last[0]=body.position();
                    helper.assertTrue(fixture.workshop.usableBounds().contains(body.position()),
                            "Native walking remains inside the workshop");
                    var hammers=level.getEntitiesOfClass(ForgeHammerEntity.class,body.getBoundingBox().inflate(8),
                            h->h.ownedBy(body)&&h.anvil().equals(anvil)&&!h.isRemoved());
                    for(var hammer:hammers){
                        if(hammer.age()<ForgeHammerEntity.IMPACT_TICK)continue;
                        helper.assertTrue(body.position().distanceToSqr(original)>4
                                &&body.getEyePosition().distanceToSqr(Vec3.atCenterOf(anvil))<=3.5*3.5
                                &&body.getNavigation().isDone(),
                                "The original body actually walked into anvil reach before its timed cosmetic impact");
                        helper.assertTrue(ItemStack.matches(hand,body.getMainHandItem())&&smith.marketGold==gold
                                &&services.commerce().lots().stream().filter(l->l.owner.id().equals(smith.hunterId)).count()==stock
                                &&level.getBlockState(anvil).is(Blocks.ANVIL),
                                "Walking and forging presentation preserve original equipment, stock, wallet and workstation");
                        strike[0]=hammer.getUUID();
                        close.run();helper.succeed();return;
                    }
                }catch(RuntimeException|Error failure){close.run();throw failure;}
            });
            armed[0]=true;
        }finally{if(!armed[0])close.run();}
    }
}
