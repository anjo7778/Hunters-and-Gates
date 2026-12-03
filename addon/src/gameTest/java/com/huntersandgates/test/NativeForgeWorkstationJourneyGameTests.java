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

/** Elapsed native movement and strike proof. No direct tick calls, position
 * changes after setup, replacement actor, fabricated products or extra wages.
 * The disposable explicit facility is not evidence of generated-world travel. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeForgeWorkstationJourneyGameTests {
    private NativeForgeWorkstationJourneyGameTests(){}
    private record Walk(HunterEntity body,Vec3 original,ItemStack hand,long gold,long stock){}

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
            List<ChunkPos> required=new ArrayList<>(),forced=new ArrayList<>();
            cleanup.add(()->{for(var chunk:forced)level.setChunkForced(chunk.x,chunk.z,false);});
            for(int cx=(point.getX()-4)>>4;cx<=(point.getX()+10)>>4;cx++)
                for(int cz=(point.getZ()-4)>>4;cz<=(point.getZ()+4)>>4;cz++){
                    var chunk=new ChunkPos(cx,cz);required.add(chunk);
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
            Walk[] walk={null};Vec3[] last={null};int[] preparing={0},ticks={0};UUID[] strike={null};
            cleanup.add(()->{
                // Clear the actual native presence before dropping the profile,
                // including a partially initialized factory result on failure.
                if(smith.presenceEntityId!=null&&level.getEntity(smith.presenceEntityId) instanceof HunterEntity body)
                    for(var hammer:level.getEntitiesOfClass(ForgeHammerEntity.class,body.getBoundingBox().inflate(12)))
                        if(hammer.ownedBy(body))hammer.discard();
                HunterPresenceManager.clearProfile(server,smith);ForgePresentation.stopped(server);
            });
            helper.onEachTick(()->{
                if(finished[0])return;
                try{
                    if(walk[0]==null){
                        // Forcing a chunk schedules entity IO; it does not make
                        // a newly added body visible or ticking synchronously.
                        boolean ready=required.stream().allMatch(chunk->level.areEntitiesLoaded(chunk.toLong())
                                &&level.isPositionEntityTicking(new BlockPos(chunk.getMiddleBlockX(),point.getY(),chunk.getMiddleBlockZ())));
                        // Preparation shares the unchanged 240-tick GameTest deadline.
                        // Native entity IO may legitimately take over 40 ticks.
                        if(!ready){preparing[0]++;return;}
                        // syncIdentity alone is not presence admission: native
                        // reconciliation correctly retires unanchored bodies.
                        helper.assertTrue(HunterPresenceManager.anchorProfileAt(server,smith,point,UUID.randomUUID()),
                                "The native presence owner accepts the actual workshop anchor");
                        var nativeBody=smith.presenceEntityId==null?null:level.getEntity(smith.presenceEntityId);
                        helper.assertTrue(nativeBody instanceof HunterEntity,
                                "The native presence factory materializes the original smith beside the real observer");
                        var body=(HunterEntity)nativeBody;
                        helper.assertTrue(smith.presenceAnchored&&!smith.presenceAmbient&&!body.isNoAi()
                                &&HunterPresenceManager.profileFor(data,body)==smith,
                                "Native presence admission retains an anchored identity and enabled original AI");
                        body.setOnGround(true); // Initial contact with the explicit supported fixture floor.
                        var observation=new Walk(body,body.position(),body.getMainHandItem().copy(),smith.marketGold,
                                services.commerce().lots().stream().filter(l->l.owner.id().equals(smith.hunterId)).count());
                        walk[0]=observation;last[0]=observation.original();
                        ForgePresentation.begin(server,data,smith);
                        helper.assertTrue(body.position().equals(observation.original())&&!body.getNavigation().isDone()
                                &&body.getNavigation().getPath()!=null&&body.getNavigation().getPath().canReach(),
                                "The ordinary presentation requests real native navigation without moving the body immediately");
                        return;
                    }
                    var observation=walk[0];var body=observation.body();var original=observation.original();
                    if(++ticks[0]>=200)helper.fail("Native smith did not complete an anvil strike; preparationTicks="+preparing[0]+" position="+body.position()+" pathDone="+body.getNavigation().isDone()+" strike="+strike[0]);
                    helper.assertTrue(body.isAlive()&&!body.isRemoved(),
                            "The original native smith remains alive; removal="+body.getRemovalReason()+" anchored="+smith.presenceAnchored+" presence="+smith.presenceEntityId);
                    helper.assertTrue(level.getEntity(body.getUUID())==body,
                            "The native entity manager retains the exact original loaded smith UUID");
                    helper.assertTrue(HunterPresenceManager.profileFor(data,body)==smith&&body.getUUID().equals(smith.presenceEntityId),
                            "The same authoritative native profile owns the original smith body");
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
                                &&body.position().distanceToSqr(Vec3.atBottomCenterOf(anvil))<=1.5*1.5
                                &&Math.abs(body.getY()-anvil.getY())<=.5
                                &&body.getEyePosition().distanceToSqr(Vec3.atCenterOf(anvil))<=3.5*3.5
                                &&body.getNavigation().isDone(),
                                "The original body actually walked beside the anvil on the same floor before its timed cosmetic impact");
                        helper.assertTrue(ItemStack.matches(observation.hand(),body.getMainHandItem())&&smith.marketGold==observation.gold()
                                &&services.commerce().lots().stream().filter(l->l.owner.id().equals(smith.hunterId)).count()==observation.stock()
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
