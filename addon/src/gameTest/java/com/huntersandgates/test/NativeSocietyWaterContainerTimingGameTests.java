package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual native mining and cooking elapsed-time control for the new water
 * input bridge. Endpoints, two ingots, fuel and one original finite ore are
 * declared component inputs. This is not walking or natural district evidence. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyWaterContainerTimingGameTests {
    private NativeSocietyWaterContainerTimingGameTests(){}
    @GameTest(template="empty",batch="huntersgates_water_container_timing",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+1_201)
    public static void originalWaterDemandMinesItsMissingIronAndWaitsForNativeCooking(GameTestHelper h)throws Exception{
        new Run(h).start();
    }
    private static final class Run implements AutoCloseable{
        final GameTestHelper h;final NativeSocietyMunicipalWaterReturnGameTests.Fixture f;
        final CityLifeState.RepairJob job;final MunicipalOreYard.Cell ore;
        final BlockPos furnacePos,bench;final FurnaceBlockEntity furnace;
        final List<TestHunters> observers=new ArrayList<>();final LinkedHashSet<Long> chunks=new LinkedHashSet<>(),acquiredChunks=new LinkedHashSet<>();
        final boolean originalGriefing;final long money,treasury,wages,sales,setup=System.nanoTime();
        long start=-1,mined=-1,loaded=-1,output=-1;boolean closed;
        final List<java.util.Map<String,Object>> readiness=new ArrayList<>();
        int readinessPolls;long nextReadinessSample;
        Run(GameTestHelper helper)throws Exception{
            h=helper;f=new NativeSocietyMunicipalWaterReturnGameTests.Fixture(h,InfrastructurePlan.RAIN_WATER_SUPPLIER_TEMPLATE_POLICY,false);
            originalGriefing=f.level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
            try{
                ore=MunicipalOreYard.cells(f.source).stream().filter(c->c.resource()==MunicipalOreYard.Resource.IRON).findFirst().orElseThrow();
                furnacePos=MunicipalOreYard.furnace(f.source);bench=new BlockPos(f.source.footprint().minX()+9,f.source.groundY()+1,f.source.footprint().maxZ()-4);
                for(var p:List.of(ore.position(),furnacePos,bench)){
                    f.level.setBlock(p,ModernFacilityTemplates.block(f.source,p.getX(),p.getY(),p.getZ()),18);chunks.add(new ChunkPos(p).toLong());
                }
                chunks.add(new ChunkPos(MunicipalRepairSupply.locker(f.source)).toLong());
                chunks.add(new ChunkPos(MunicipalRepairSupply.locker(f.civic)).toLong());
                chunks.add(new ChunkPos(f.tanks.getFirst()).toLong());
                furnace=(FurnaceBlockEntity)f.level.getBlockEntity(furnacePos);
                h.assertTrue(furnace!=null&&furnace.isEmpty(),"The actual original native furnace starts empty");
                f.origin.setItem(0,new ItemStack(Items.IRON_PICKAXE));f.origin.setItem(1,new ItemStack(Items.IRON_INGOT,2));
                f.origin.setItem(2,new ItemStack(Items.COAL));
                job=f.dry(f.tanks.getFirst());
                f.level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true,f.level.getServer());
                f.advance();h.assertTrue(f.worker.id().equals(job.repairWorker()),"A real water demand reaches the existing finite iron owner for its missing native bucket input");
                f.at(f.source,ore.position());
                for(var facility:List.of(f.source,f.civic)){
                    var viewer=TestHunters.unawakened(h);observers.add(viewer);
                    viewer.player.setPos(Vec3.atBottomCenterOf(facility.entrance()));f.level.addNewPlayer(viewer.player);
                }
                money=f.state.totalGold();treasury=f.state.publicBalance(0);wages=f.company().totalWages();sales=f.company().totalSales();
            }catch(Exception|Error failure){close();throw failure;}
        }
        void start(){
            // The actual endpoint component requires native ticking in all
            // four declared work chunks, including its original furnace.
            // Retain only these existing inputs; the same real 30-second
            // readiness and1,200-tick mining/cooking limits still apply.
            try{
                observeReadiness("before_retention");
                for(long key:chunks)if(!f.level.getForcedChunks().contains(key)){
                    acquiredChunks.add(key);f.level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),true);
                }
            }catch(RuntimeException|Error failure){close();throw failure;}
            NativeFixtureReadiness.run(h,"native_water_container_inputs",
                    this::ready,1_200,
                    ()->{try{step();}catch(Exception failure){throw new IllegalStateException(failure);}},this::close,this::diagnostics);
        }
        /** Observe the original two viewers and loaded chunk state only. No
         * login, tickets, floor, body, clock or readiness predicate is changed. */
        private boolean ready(){
            boolean result=NativeFixtureReadiness.ready(f.level,chunks,f.source.groundY()+1);
            long now=System.nanoTime();readinessPolls++;
            if(readinessPolls<=3||now>=nextReadinessSample||result){
                observeReadiness(result?"ready":"poll");nextReadinessSample=now+2_500_000_000L;
            }
            return result;
        }
        private void observeReadiness(String phase){
            try{
                var row=new java.util.LinkedHashMap<String,Object>();row.put("phase",phase);
                row.put("game_tick",f.level.getGameTime());row.put("test_tick",h.getTick());
                row.put("wall_ms",(System.nanoTime()-setup)/1_000_000);row.put("poll_count",readinessPolls);
                row.put("native_ready",NativeFixtureReadiness.ready(f.level,chunks,f.source.groundY()+1));
                row.put("native_level",f.level.dimension().location().toString());
                row.put("density",f.state.density());row.put("start",start);row.put("mined",mined);row.put("loaded",loaded);row.put("output",output);
                row.put("ore_mask",f.state.municipalOreMask(f.source.id()));
                row.put("body",java.util.Map.of("uuid",f.body.getUUID().toString(),"position",List.of(f.body.getX(),f.body.getY(),f.body.getZ()),
                        "same_registered",f.level.getEntity(f.body.getUUID())==f.body,"alive",f.body.isAlive(),"removed",f.body.isRemoved(),"tick_count",f.body.tickCount));
                var viewers=new ArrayList<Object>();
                for(var observer:observers){
                    var player=observer.player;var v=new java.util.LinkedHashMap<String,Object>();
                    v.put("uuid",player.getUUID().toString());v.put("position",List.of(player.getX(),player.getY(),player.getZ()));
                    v.put("level",player.level().dimension().location().toString());v.put("same_level",player.level()==f.level);
                    v.put("same_registered_entity",f.level.getEntity(player.getUUID())==player);v.put("level_players_contains",f.level.players().contains(player));
                    v.put("player_list_contains",f.level.getServer().getPlayerList().getPlayer(player.getUUID())==player);
                    v.put("health",player.getHealth());v.put("alive",player.isAlive());v.put("removed",player.isRemoved());v.put("removal_reason",String.valueOf(player.getRemovalReason()));
                    v.put("tick_count",player.tickCount);v.put("spectator",player.isSpectator());v.put("creative",player.isCreative());v.put("on_ground",player.onGround());
                    var pos=player.blockPosition();var chunk=f.level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
                    v.put("native_chunk_present",chunk!=null);v.put("feet",chunk==null?"unloaded":chunk.getBlockState(pos).toString());
                    v.put("below",chunk==null?"unloaded":chunk.getBlockState(pos.below()).toString());viewers.add(v);
                }
                row.put("viewers",viewers);var states=new ArrayList<Object>();
                for(long key:chunks){
                    int x=ChunkPos.getX(key),z=ChunkPos.getZ(key);var pos=new BlockPos(x*16+8,f.source.groundY()+1,z*16+8);
                    states.add(java.util.Map.of("x",x,"z",z,"loaded",f.level.getChunkSource().getChunkNow(x,z)!=null,
                            "entity_io",f.level.areEntitiesLoaded(key),"entity_ticking",f.level.isPositionEntityTicking(pos),
                            "distance_ticking",f.level.getChunkSource().chunkMap.getDistanceManager().inEntityTickingRange(key),
                            "forced",f.level.getForcedChunks().contains(key)));
                }
                row.put("chunks",states);row.put("acquired_chunk_tickets",acquiredChunks.size());if(readiness.size()==16)readiness.remove(readiness.size()-1);readiness.add(row);
                var json=new com.google.gson.GsonBuilder().serializeNulls().disableHtmlEscaping().create();
                com.mojang.logging.LogUtils.getLogger().info("HG_WATER_CONTAINER_READINESS {}",json.toJson(row));
                var folder=java.nio.file.Path.of("water-container-readiness-evidence");java.nio.file.Files.createDirectories(folder);
                java.nio.file.Files.writeString(folder.resolve("readiness.json"),json.toJson(readiness)+"\n");
            }catch(Exception failure){com.mojang.logging.LogUtils.getLogger().error("Water-container readiness observation failed {}",phase,failure);}
        }
        void step()throws Exception{
            if(closed)return;long now=f.level.getGameTime();
            if(start<0){
                start=now;f.state.density(1);h.assertTrue(f.level.addFreshEntity(f.body),"One original native worker is published at the declared mining endpoint only after native readiness");
            }
            h.assertTrue(f.level.getEntity(f.worker.id())==f.body&&f.body.isAlive(),"Original assigned native worker retains actual attendance");
            f.duty();
            if(mined<0&&f.state.municipalOreMask(f.source.id())!=0){
                mined=now;
                h.assertTrue(now-start>=60&&f.level.getBlockState(ore.position()).isAir()
                        &&f.state.municipalOreMask(f.source.id())==(1L<<ore.index())
                        &&f.origin.getItem(0).is(Items.IRON_PICKAXE)&&f.origin.getItem(0).getDamageValue()==1
                        &&NativeSocietyMunicipalWaterReturnGameTests.count(f.origin,Items.RAW_IRON)==1,
                        "One original iron cell settles only after sixty actually elapsed native ticks, with its real loot and one tool wear receipt");
                f.at(f.source,furnacePos);
            }
            if(loaded<0&&!furnace.getItem(0).isEmpty()){
                loaded=now;
                h.assertTrue(mined>=0&&furnace.getItem(0).is(Items.RAW_IRON)&&furnace.getItem(0).getCount()==1
                        &&(furnace.getItem(1).is(Items.COAL)&&furnace.getItem(1).getCount()==1
                            ||furnace.getItem(1).isEmpty()&&f.level.getBlockState(furnacePos).getValue(net.minecraft.world.level.block.AbstractFurnaceBlock.LIT))
                        &&furnace.getItem(2).isEmpty(),
                        "The real mined ore and original coal enter the native furnace without creating an instant ingot");
                for(int i=0;i<8;i++)f.duty();
                h.assertTrue(furnace.getItem(2).isEmpty()&&NativeSocietyMunicipalWaterReturnGameTests.count(f.origin,Items.IRON_INGOT)==2,
                        "Repeated same-tick work cannot advance native cooking time");
            }
            if(output<0&&(!furnace.getItem(2).isEmpty()||NativeSocietyMunicipalWaterReturnGameTests.count(f.origin,Items.IRON_INGOT)>2)){
                output=now;h.assertTrue(loaded>=0&&now-loaded>=199,
                        "Actual native iron output observes its original two-hundred-tick recipe; no cook field or world clock is edited");
            }
            h.assertTrue(f.state.totalGold()==money&&f.state.publicBalance(0)==treasury
                    &&f.company().totalWages()==wages&&f.company().totalSales()==sales,
                    "Input extraction, processing and original unpaid custody do not move public funds, sales or wages");
            if(NativeSocietyMunicipalWaterReturnGameTests.count(f.origin,Items.IRON_INGOT)!=3)return;
            h.assertTrue(output>=0&&furnace.getItem(0).isEmpty()&&furnace.getItem(2).isEmpty(),"Native output must physically reach its original source barrel first");
            f.at(f.source,bench);f.duty();
            h.assertTrue(NativeSocietyMunicipalWaterReturnGameTests.count(f.origin,Items.IRON_INGOT)==0
                    &&NativeSocietyMunicipalWaterReturnGameTests.count(f.origin,Items.BUCKET)==1,
                    "The same water job consumes exactly its two original ingots plus the newly cooked actual ingot in the registered bucket recipe");
            f.at(f.source,f.reservoirs.getFirst());f.duty();f.at(f.source,MunicipalRepairSupply.locker(f.source));f.duty();
            h.assertTrue(job.repairCargo()!=null&&job.repairCargo().item().equals("minecraft:water_bucket")
                    &&f.level.getBlockState(f.reservoirs.getFirst()).is(Blocks.CAULDRON)
                    &&NativeSocietyMunicipalWaterReturnGameTests.count(f.origin,Items.BUCKET)==0
                    &&NativeSocietyMunicipalWaterReturnGameTests.count(f.origin,Items.WATER_BUCKET)==0
                    &&f.state.totalGold()==money&&f.state.publicBalance(0)==treasury,
                    "Only one real finished water bucket enters the original unpaid courier after actual mining, native cooking, crafting and finite-source extraction");
            close();h.succeed();
        }
        String diagnostics(){return NativeFixtureReadiness.describe(f.level,chunks,f.source.groundY()+1,setup)
                +"/start="+start+"/mined="+mined+"/loaded="+loaded+"/output="+output+"/cargo="+job.repairCargo()
                +"/oreMask="+f.state.municipalOreMask(f.source.id())+"/body="+f.body.position()+"/assigned="+job.repairWorker();}
        @Override public void close(){
            if(closed)return;observeReadiness("before_cleanup");closed=true;
            f.level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(originalGriefing,f.level.getServer());
            try{for(var observer:observers)observer.close();f.close();}
            finally{
                for(long key:acquiredChunks)f.level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);
                acquiredChunks.clear();
            }
        }
    }
}
