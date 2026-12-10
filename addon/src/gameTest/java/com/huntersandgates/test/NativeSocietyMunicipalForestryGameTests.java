package com.huntersandgates.test;

import com.huntersandgates.citylife.*;
import com.huntersandgates.city.infrastructure.*;
import java.util.*;
import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.*;

/** Actual native-call component with one declared initial sapling/worker.
 * Its single direct original TreeGrower invocation qualifies observation and
 * native loot custody, NOT naturally elapsed growth or complete downstream
 * development, source travel, regional forestry or cold process restart. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMunicipalForestryGameTests {
    @GameTest(template="empty",batch="huntersgates_native_forestry",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+2400)
    public static void originalNativeOakGrowthAttendedHarvestAndDeniedJoinConserveActualSourceStock(GameTestHelper helper)throws Exception{
        var j=new NativeSocietyMunicipalJourneyGameTests.Journey(helper,false,false,"native-forestry-component-scene.json",true,false,false,null,true);
        final Scene scene;
        try{scene=new Scene(helper,j);}catch(Exception|Error failure){j.close();throw failure;}
        NativeFixtureReadiness.run(helper,"native_forestry_component",()->NativeFixtureReadiness.ready(j.level,j.chunks,j.source.groundY()+1)
                &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(j.level.getServer())&&j.society.data.isWorldAgeInitialized(),2400,
            ()->{try{scene.tick();}catch(Exception|Error error){scene.receipt(false,error.toString());scene.close();throw new IllegalStateException(error);}},scene::close,scene::describe);
    }
    @GameTest(template="empty",batch="huntersgates_native_forestry_stage",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+2400)
    public static void originalNativeSaplingStageIsNotAColdEditPermit(GameTestHelper h)throws Exception{
        var j=new NativeSocietyMunicipalJourneyGameTests.Journey(h,false,false,"native-forestry-stage-scene.json",true,false,false,null,true);
        final Scene scene;try{scene=new Scene(h,j);}catch(Exception|Error error){j.close();throw error;}
        NativeFixtureReadiness.run(h,"native_forestry_stage",()->NativeFixtureReadiness.ready(j.level,j.chunks,j.source.groundY()+1)
                &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(j.level.getServer())&&j.society.data.isWorldAgeInitialized(),2400,
            ()->{try{
                var districts=(Map<?,?>)value(j.state,"municipalDistricts");scene.forest=value(districts.get(j.source.id()),"forestry");
                var bed=MunicipalForestryYard.bed(j.source);var seed=j.level.getBlockState(bed);
                h.assertTrue(seed.is(Blocks.OAK_SAPLING)&&seed.getValue(SaplingBlock.STAGE)==0&&"GROWING".equals(value(scene.forest,"phase").toString()),"One original stage0 native seed is declared before publication");
                ((SaplingBlock)Blocks.OAK_SAPLING).advanceTree(j.level,bed,seed,j.level.random);
                h.assertTrue(j.level.getBlockState(bed).equals(seed.setValue(SaplingBlock.STAGE,1))&&"GROWING".equals(value(scene.forest,"phase").toString()),"The actual original native maturation alone retains the same seed receipt");
                h.assertTrue(j.level.setBlock(bed,seed,3)&&"UNCERTAIN".equals(value(scene.forest,"phase").toString()),"An external same-sapling stage reset cannot reuse that consumed native-call permit");
                ((SaplingBlock)Blocks.OAK_SAPLING).advanceTree(j.level,bed,seed,j.level.random);
                h.assertTrue("UNCERTAIN".equals(value(scene.forest,"phase").toString())&&((Map<?,?>)value(scene.forest,"standing")).isEmpty()
                        &&((List<?>)value(scene.forest,"pending")).isEmpty()&&((Map<?,?>)value(scene.forest,"published")).isEmpty()&&scene.count(Items.OAK_LOG)==0,
                    "A later real maturation cannot heal cold ownership or invent tree cells/native stock");
                scene.receiptName="native-forestry-stage-control.json";scene.receiptScope="Actual native stage0-to1 observation and external cold-stage refusal only; no elapsed growth, harvest, finance or lifecycle acceptance";
                scene.receipt(true,"");j.passed=true;scene.close();h.succeed();
            }catch(Exception|Error error){scene.receipt(false,error.toString());scene.close();throw new IllegalStateException(error);}},scene::close,scene::describe);
    }
    static final class Scene implements AutoCloseable {
        final GameTestHelper h;final NativeSocietyMunicipalJourneyGameTests.Journey j;final boolean natural;
        Runnable inputFinished;String receiptName="native-forestry-component.json",receiptScope="Native growth-call/attended harvest/drop denial/actual source-stock component only; no natural elapsed-growth or downstream/restart acceptance";
        final java.util.function.Consumer<EntityJoinLevelEvent> joined=this::joined;
        final java.util.function.Consumer<net.neoforged.neoforge.event.level.BlockEvent.NeighborNotifyEvent> changed=this::changed;
        final Map<CityLifeState.Position,String> nativeHarvests=new LinkedHashMap<>();String nativeHarvestProblem="";
        final List<Map<String,Object>> trace=new ArrayList<>();
        Object forest;Class<?> supply;Method target,work,navigate;
        Villager body;Vec3 previous;double walked,largest;int phase,ticks,denied,accepted,originalToolDamage;long money;
        String grownSnapshot;boolean closed,receiptWritten;UUID acceptedLog;CityLifeState.RepairJob originalDemand;int actualHarvests;
        Scene(GameTestHelper h,NativeSocietyMunicipalJourneyGameTests.Journey j)throws Exception{this(h,j,false);}
        Scene(GameTestHelper h,NativeSocietyMunicipalJourneyGameTests.Journey j,boolean natural)throws Exception{
            this.h=h;this.j=j;this.natural=natural;
            var method=Class.forName("com.huntersandgates.citylife.MunicipalRepairProduction").getDeclaredMethod("bench",InfrastructurePlan.Facility.class);method.setAccessible(true);
            var bench=(BlockPos)method.invoke(null,j.source);h.assertTrue(j.level.getBlockState(bench).is(Blocks.CRAFTING_TABLE),"The original commissioned native bench physically exists before its declared fault");
            CityReconstruction.observe(j.level,List.of(bench));
            originalDemand=j.state.repairs().stream().filter(job->job.facility().equals(j.source.id())&&job.blocks().stream().anyMatch(b->b.position().equals(new CityLifeState.Position(bench.getX(),bench.getY(),bench.getZ())))).findFirst().orElseThrow();
            h.assertTrue(j.level.setBlock(bench,Blocks.AIR.defaultBlockState(),3),"One declared actual original bench fault creates the real current wood-recipe demand before the native clock matures");
            NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,joined);
            NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,changed);
        }
        void joined(EntityJoinLevelEvent event){
            if(!(event.getEntity() instanceof ItemEntity drop)||event.getLevel()!=j.level||!drop.getItem().is(Items.OAK_LOG)
                    ||!j.source.id().equals(drop.getPersistentData().getString("HG_MUNICIPAL_FORESTRY_SOURCE")))return;
            if(denied==0){denied++;event.setCanceled(true);}else if(!event.isCanceled()){accepted++;acceptedLog=drop.getUUID();}
        }
        /** Real original neighbor notification after the actual native cell
         * changed, before the original bounded harvest transaction commits
         * its stock tool. Includes normal entity cadence as well as this
         * component's calls; native random decay has no reconstruction guard. */
        void changed(net.neoforged.neoforge.event.level.BlockEvent.NeighborNotifyEvent event){
            if(event.getLevel()!=j.level||forest==null||closed)return;
            try{
                if(!(Boolean)value(j.state,"reconstructionCommit")||"UNCERTAIN".equals(value(forest,"phase").toString())||!j.level.getBlockState(event.getPos()).isAir())return;
                var p=event.getPos();var position=new CityLifeState.Position(p.getX(),p.getY(),p.getZ());
                var before=((Map<?,?>)value(forest,"standing")).get(position);if(!(before instanceof CityLifeState.RepairBlock block))return;
                if(!Set.of("minecraft:oak_log","minecraft:oak_leaves").contains(block.block()))return;
                if(nativeHarvests.containsKey(position))nativeHarvestProblem="Repeated original native harvest notification for "+position;
                int damage=-1;for(int i=0;i<j.sourceStock.getContainerSize();i++)if(j.sourceStock.getItem(i).is(Items.IRON_PICKAXE))damage=j.sourceStock.getItem(i).getDamageValue();
                if(damage!=originalToolDamage+nativeHarvests.size())nativeHarvestProblem="Native source tool before actual cell removal: "+damage+" vs "+(originalToolDamage+nativeHarvests.size());
                nativeHarvests.put(position,block.block());
            }catch(Exception error){nativeHarvestProblem=error.toString();}
        }
        void tick()throws Exception{
            if(closed)return;ticks++;
            if(phase==0){
                var districts=(Map<?,?>)value(j.state,"municipalDistricts");forest=value(districts.get(j.source.id()),"forestry");
                h.assertTrue(j.source.municipalForestry()&&forest!=null&&("GROWING".equals(value(forest,"phase").toString())||natural&&"STANDING".equals(value(forest,"phase").toString())),"Only the explicit new original public bed has one commissioning seed receipt");
                h.assertTrue(CityLifeService.cycle(j.level.getServer())>originalDemand.observedCycle(),"The actual original native clock matures this originally recorded unpaid demand");
                var bed=MunicipalForestryYard.bed(j.source);
                if(natural){
                    if("GROWING".equals(value(forest,"phase").toString())){
                        h.assertTrue(ticks<72_000&&j.level.getBlockState(bed).is(Blocks.OAK_SAPLING)&&j.level.getBlockState(bed.below()).is(Blocks.DIRT),"The actual untouched commissioning seed must grow through original native random ticks within three original native days; no growth call, clock/RNG/feature/weather edit or retry");return;
                    }
                    h.assertTrue(j.level.getBlockState(bed).is(Blocks.OAK_LOG),"The original naturally elapsed grower owns the real native trunk");
                }else{
                    h.assertTrue(j.level.getBlockState(bed).is(Blocks.OAK_SAPLING)&&j.level.getBlockState(bed.below()).is(Blocks.DIRT),"The declared original native commissioning sapling and soil physically exist");
                    ((SaplingBlock)Blocks.OAK_SAPLING).advanceTree(j.level,bed,j.level.getBlockState(bed),j.level.random);
                    h.assertTrue(j.level.getBlockState(bed).getValue(SaplingBlock.STAGE)==1&&"GROWING".equals(value(forest,"phase").toString()),"Only the actual original native stage0-to1 maturation retains its original seed receipt");
                    h.assertTrue(TreeGrower.OAK.growTree(j.level,j.level.getChunkSource().getGenerator(),bed,j.level.getBlockState(bed),j.level.random),"One original unmodified native feature invocation grows the declared tree; there is no feature reroll");
                }
                h.assertTrue("STANDING".equals(value(forest,"phase").toString())&&((Map<?,?>)value(forest,"standing")).size()>1,"Only this observed successful native call admits its real tree cells");
                grownSnapshot=CityLifeCodec.encode(j.state);h.assertTrue(grownSnapshot.equals(CityLifeCodec.encode(CityLifeCodec.decode(grownSnapshot))),"Actual observed tree cells survive the original owner codec without a second native tree");
                money=j.state.totalGold();h.assertTrue(count(Items.OAK_LOG)==0,"No initial native log stock is supplied to this component");
                for(int i=0;i<j.sourceStock.getContainerSize();i++)if(j.sourceStock.getItem(i).is(Items.IRON_PICKAXE))originalToolDamage=j.sourceStock.getItem(i).getDamageValue();
                var stand=bed.west(2).north(7);body=EntityType.VILLAGER.create(j.level);body.setUUID(j.worker.id());body.setPersistenceRequired();body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
                body.setPos(stand.getX()+.5,stand.getY(),stand.getZ()+.5);j.body=body;h.assertTrue(j.level.addFreshEntity(body),"One existing original engineer has a declared initial actual native body beside the source yard");
                field(originalDemand,"repairWorker",j.worker.id());
                field(j.worker,"routine",CityLifeState.Routine.WORKING);j.state.density(1);previous=body.position();
                supply=Class.forName("com.huntersandgates.citylife.MunicipalForestrySupply");
                target=supply.getDeclaredMethod("target",net.minecraft.server.level.ServerLevel.class,CityLifeState.class,InfrastructurePlan.Facility.class);target.setAccessible(true);
                work=supply.getDeclaredMethod("work",net.minecraft.server.level.ServerLevel.class,CityLifeState.class,InfrastructurePlan.Facility.class,CityLifeState.Civilian.class,Object.class,BlockPos.class);work.setAccessible(true);
                navigate=Class.forName("com.huntersandgates.citylife.CityRepairCrew").getDeclaredMethod("navigate",net.minecraft.server.level.ServerLevel.class,CityLifeState.Civilian.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class);navigate.setAccessible(true);
                phase=1;return;
            }
            double step=body.position().distanceTo(previous);largest=Math.max(largest,step);walked+=step;previous=body.position();h.assertTrue(step<=1.5,"Every post-publication movement frame remains ordinary native movement within the original bound");
            h.assertTrue(body.isAlive()&&j.state.totalGold()==money,"The same real engineer and all original money remain intact");
            if(count(Items.OAK_LOG)==0){
                var p=(BlockPos)target.invoke(null,j.level,j.state,j.source);h.assertTrue(p!=null,"The original observed tree/drop still owns the next bounded native work target");
                navigate.invoke(null,j.level,j.worker,body,j.source,p);
                int ownedBefore=((Map<?,?>)value(forest,"standing")).size();
                work.invoke(null,j.level,j.state,j.source,j.worker,originalDemand.id(),p);
                int removed=ownedBefore-((Map<?,?>)value(forest,"standing")).size();h.assertTrue(removed>=0&&removed<=1,"One native harvest call removes at most its one exact original tree cell");actualHarvests+=removed;
                if(ticks%20==0){var row=new LinkedHashMap<String,Object>();row.put("tick",ticks);row.put("position",body.position().toString());row.put("target",p.toShortString());row.put("phase",value(forest,"phase").toString());row.put("pending",value(forest,"pending"));row.put("published",value(forest,"published"));trace.add(row);}
                return;
            }
            h.assertTrue(count(Items.OAK_LOG)==1&&denied==1&&accepted==1&&acceptedLog!=null,"One real harvested log survives one denied join and enters native stock exactly once under its accepted UUID");
            int damage=-1;for(int i=0;i<j.sourceStock.getContainerSize();i++)if(j.sourceStock.getItem(i).is(Items.IRON_PICKAXE))damage=j.sourceStock.getItem(i).getDamageValue();
            h.assertTrue(nativeHarvestProblem.isEmpty()&&damage==originalToolDamage+nativeHarvests.size()&&nativeHarvests.values().stream().filter("minecraft:oak_log"::equals).count()==1,"Each actual attended harvested tree cell has exactly its original native tool durability event");
            h.assertTrue(j.level.getEntity(acceptedLog)==null&&body.getInventory().isEmpty(),"Collected native drop is consumed into the original source barrel, with no duplicate body inventory");
            h.assertTrue(walked>0&&largest<=1.5,"Native navigation performs the actual within-source approach");
            if(inputFinished!=null){phase=2;inputFinished.run();return;}
            var cells=(Map<?,?>)value(forest,"standing");var any=cells.values().stream().findFirst().orElseThrow();var position=(CityLifeState.Position)any.getClass().getMethod("position").invoke(any);var p=new BlockPos(position.x(),position.y(),position.z());var before=j.level.getBlockState(p);
            h.assertTrue(j.level.setBlock(p,Blocks.AIR.defaultBlockState(),3)&&j.level.setBlock(p,before,3),"The declared adversarial external edit really removes and replaces one tracked native cell");
            h.assertTrue("UNCERTAIN".equals(value(forest,"phase").toString())&&target.invoke(null,j.level,j.state,j.source)==null&&count(Items.OAK_LOG)==1,"A cold identical replacement cannot rejoin or issue another item");
            receipt(true,"");j.passed=true;close();h.succeed();
        }
        int count(Item item){int total=0;for(int i=0;i<j.sourceStock.getContainerSize();i++)if(j.sourceStock.getItem(i).is(item))total+=j.sourceStock.getItem(i).getCount();return total;}
        String describe(){return "phase="+phase+",ticks="+ticks+",denied="+denied+",accepted="+accepted+",walked="+walked+",largest="+largest;}
        void receipt(boolean passed,String error){try{
            var row=new LinkedHashMap<String,Object>();row.put("passed",passed);row.put("scope",receiptScope);row.put("accepted_log_uuid",acceptedLog);row.put("denied_log_joins",denied);row.put("accepted_log_joins",accepted);row.put("error",error);row.put("description",describe());row.put("actual_harvests_in_component_calls",actualHarvests);row.put("all_actual_native_harvests",nativeHarvests.entrySet().stream().map(e->Map.of("position",e.getKey(),"block",e.getValue())).toList());row.put("native_harvest_problem",nativeHarvestProblem);row.put("original_demand",originalDemand==null?null:originalDemand.id());row.put("state",com.google.gson.JsonParser.parseString(CityLifeCodec.encode(j.state)));row.put("grown_owner",grownSnapshot);row.put("source",j.sourceStock.saveWithFullMetadata(j.level.registryAccess()).toString());row.put("body",body==null?null:body.saveWithoutId(new CompoundTag()).toString());row.put("trace",trace);
            var dir=java.nio.file.Path.of("road-custody-evidence");java.nio.file.Files.createDirectories(dir);java.nio.file.Files.writeString(dir.resolve(receiptName),new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(row));receiptWritten=true;
        }catch(Exception evidence){throw new IllegalStateException(evidence);}}
        public void close(){if(closed)return;if(!receiptWritten)receipt(false,"Native component stopped before acceptance (including unchanged tick-limit failure)");closed=true;NeoForge.EVENT_BUS.unregister(joined);NeoForge.EVENT_BUS.unregister(changed);j.close();}
    }
    private static Object value(Object owner,String field)throws Exception{var f=owner.getClass().getDeclaredField(field);f.setAccessible(true);return f.get(owner);}
    private static void field(Object owner,String field,Object value)throws Exception{var f=owner.getClass().getDeclaredField(field);f.setAccessible(true);f.set(owner,value);}
}
