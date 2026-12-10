package com.huntersandgates.test;

import com.huntersandgates.citylife.*;
import java.util.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.component.DataComponents;
import net.neoforged.neoforge.gametest.*;

/** Native recipe/demand component. Initial finite iron/log and one nearly
 * worn commissioned tool are declared fixture inputs. This does not claim
 * external forestry/mining, traveled work, sixty-tick mining or disk restart. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMunicipalToolProductionGameTests {
    @GameTest(template="empty",batch="huntersgates_finite_native_tooling",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+100)
    public static void originalMissingToolUsesActualMixedNativeRecipesAndNeverSpendsForeignComponents(GameTestHelper h)throws Exception{
        var j=new NativeSocietyMunicipalJourneyGameTests.Journey(h,false,false,"tool-manufacture-scene.json",true);
        var phase=new int[1];final net.minecraft.world.entity.npc.Villager[] nativeBody={null};final ItemStack[] foreignItem={null};
        NativeFixtureReadiness.run(h,"finite_native_workshop_tooling",()->NativeFixtureReadiness.ready(j.level,j.chunks,j.source.groundY()+1)
                &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(j.level.getServer())&&j.society.data.isWorldAgeInitialized(),99,
                ()->{try{
                    if(phase[0]==2)return;
                    var type=Class.forName("com.huntersandgates.citylife.MunicipalRepairProduction");var benchMethod=type.getDeclaredMethod("bench",com.huntersandgates.city.infrastructure.InfrastructurePlan.Facility.class);benchMethod.setAccessible(true);
                    var bench=(net.minecraft.core.BlockPos)benchMethod.invoke(null,j.source);var stand=MunicipalRepairSupply.locker(j.source).relative(j.source.facing());
                    if(nativeBody[0]==null){
                        j.state.density(1);var fresh=EntityType.VILLAGER.create(j.level);j.body=fresh;fresh.setUUID(j.worker.id());fresh.setPersistenceRequired();fresh.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
                        fresh.setPos(stand.getX()+.5,stand.getY(),stand.getZ()+.5);h.assertTrue(j.level.addFreshEntity(fresh),"One initial actual engineer body starts beside the existing native bench");nativeBody[0]=fresh;return;
                    }
                    var body=nativeBody[0];if(!body.onGround())return;
                    if(phase[0]==0){
                    CityLifeState.RepairJob job=null;
                    var recorder=Class.forName("com.huntersandgates.citylife.MunicipalRoadRepair").getDeclaredMethod("recordThreatened",net.minecraft.server.level.ServerLevel.class,CityLifeState.class,net.minecraft.core.BlockPos.class);recorder.setAccessible(true);
                    search:for(var fragment:j.roadConduits.fragments())for(var cell:fragment.cells()){
                        if(cell.channel()!=com.huntersandgates.city.infrastructure.MunicipalConduitGeometry.Channel.ELECTRICITY||cell.position().distSqr(j.civic.entrance())>32*32)continue;
                        job=(CityLifeState.RepairJob)recorder.invoke(null,j.level,j.state,cell.position());
                        if(job!=null){h.assertTrue(j.level.setBlock(cell.position(),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),2),"One original native fault creates the declared tool demand");break search;}
                    }
                    h.assertTrue(job!=null,"The actual original road owner admits the separate finite recipe component");j.job=job;
                    field(job,"repairWorker",j.worker.id());var access=value(job,"roadAccess");field(access,"carrier",j.worker.id());field(j.worker,"routine",CityLifeState.Routine.WORKING);
                    var tool=Class.forName("com.huntersandgates.citylife.MunicipalToolProduction");
                    var types=new Class<?>[]{net.minecraft.server.level.ServerLevel.class,CityLifeState.class,CityLifeState.RepairJob.class,com.huntersandgates.city.infrastructure.InfrastructurePlan.Facility.class,CityLifeState.Civilian.class};
                    var requested=tool.getDeclaredMethod("requested",types);requested.setAccessible(true);var produce=tool.getDeclaredMethod("work",types);produce.setAccessible(true);
                    Object[] args={j.level,j.state,job,j.source,j.worker};
                    h.assertTrue(Boolean.FALSE.equals(requested.invoke(null,args)),"The original actually usable source tool prevents replacement manufacture");
                    ItemStack original=null;for(int slot=0;slot<j.sourceStock.getContainerSize();slot++)if(j.sourceStock.getItem(slot).is(Items.IRON_PICKAXE)){original=j.sourceStock.getItem(slot);break;}
                    h.assertTrue(original!=null,"The initial original finite commissioned native tool exists");original.setDamageValue(original.getMaxDamage()-1);
                    var lease=MunicipalRoadTool.issue(j.level,j.sourceStock,body,j.state.infrastructureFingerprint(),j.source.id(),j.state.property(j.source.id()).version(),()->true).orElseThrow();
                    h.assertTrue(MunicipalRoadTool.wear(j.level,body,lease)&&body.getMainHandItem().isEmpty(),"One native durability event really consumes the declared nearly worn tool");
                    var foreign=new ItemStack(Items.IRON_INGOT,3);var data=new CompoundTag();data.putBoolean("unrelated",true);foreign.set(DataComponents.CUSTOM_DATA,CustomData.of(data));
                    int empty=0;for(int slot=0;slot<j.sourceStock.getContainerSize();slot++)if(j.sourceStock.getItem(slot).isEmpty()){
                        j.sourceStock.setItem(slot,empty==0?new ItemStack(Items.IRON_INGOT,3):empty==1?new ItemStack(Items.OAK_LOG):foreign);if(++empty==3)break;
                    }
                    h.assertTrue(empty==3&&Boolean.TRUE.equals(requested.invoke(null,args)),"Only an actual missing-tool assignment admits native manufacture from declared finite source inputs");
                    foreignItem[0]=foreign;field(job,"repairWorker",null);phase[0]=1;return;
                    }
                    var job=j.job;
                    var crew=Class.forName("com.huntersandgates.citylife.CityRepairCrew");
                    var types=new Class<?>[]{net.minecraft.server.level.ServerLevel.class,CityLifeState.class,CityLifeState.RepairJob.class,com.huntersandgates.city.infrastructure.InfrastructurePlan.Facility.class,CityLifeState.Civilian.class};
                    var present=crew.getDeclaredMethod("present",net.minecraft.server.level.ServerLevel.class,net.minecraft.world.entity.npc.Villager.class,com.huntersandgates.city.infrastructure.InfrastructurePlan.Facility.class,net.minecraft.core.BlockPos.class);present.setAccessible(true);
                    if(!Boolean.TRUE.equals(present.invoke(null,j.level,body,j.source,bench))){
                        var navigate=crew.getDeclaredMethod("navigate",net.minecraft.server.level.ServerLevel.class,CityLifeState.Civilian.class,net.minecraft.world.entity.npc.Villager.class,com.huntersandgates.city.infrastructure.InfrastructurePlan.Facility.class,net.minecraft.core.BlockPos.class);navigate.setAccessible(true);
                        navigate.invoke(null,j.level,j.worker,body,j.source,bench);return;
                    }
                    field(job,"repairWorker",j.worker.id());field(j.worker,"routine",CityLifeState.Routine.WORKING);var access=value(job,"roadAccess");
                    var tool=Class.forName("com.huntersandgates.citylife.MunicipalToolProduction");var requested=tool.getDeclaredMethod("requested",types);requested.setAccessible(true);var produce=tool.getDeclaredMethod("work",types);produce.setAccessible(true);Object[] args={j.level,j.state,job,j.source,j.worker};
                    var foreign=foreignItem[0];long money=j.state.totalGold();int iron=count(j,Items.IRON_INGOT),logs=count(j,Items.OAK_LOG);

                    var before=j.sourceStock.saveWithFullMetadata(j.level.registryAccess());field(j.worker,"routine",CityLifeState.Routine.SHELTERED);
                    h.assertTrue(Boolean.FALSE.equals(produce.invoke(null,args))&&before.equals(j.sourceStock.saveWithFullMetadata(j.level.registryAccess())),"An off-duty worker cannot consume actual native ingredients");field(j.worker,"routine",CityLifeState.Routine.WORKING);
                    h.assertTrue(body.onGround(),"The actual engineer stands on its existing native workshop floor");
                        h.assertTrue(Boolean.TRUE.equals(produce.invoke(null,args))&&Boolean.TRUE.equals(produce.invoke(null,args))&&Boolean.TRUE.equals(produce.invoke(null,args)),"One actual native log-to-planks, planks-to-sticks and mixed iron/stick pickaxe recipe each executes from real stock");
                        h.assertTrue(count(j,Items.IRON_PICKAXE)==1&&count(j,Items.IRON_INGOT)==iron-3&&count(j,Items.OAK_LOG)==logs-1
                                &&count(j,Items.OAK_PLANKS)==2&&count(j,Items.STICK)==2&&j.state.totalGold()==money,"Actual native recipe inputs, full surplus batches and original money are conserved");
                        h.assertTrue(java.util.stream.IntStream.range(0,j.sourceStock.getContainerSize()).anyMatch(slot->j.sourceStock.getItem(slot)==foreign&&foreign.getCount()==3),"Unrelated native components are never consumed or rewritten");
                        var done=j.sourceStock.saveWithFullMetadata(j.level.registryAccess());h.assertTrue(Boolean.FALSE.equals(produce.invoke(null,args))&&done.equals(j.sourceStock.saveWithFullMetadata(j.level.registryAccess())),"A real manufactured tool prevents repeated output or input consumption");
                        h.assertTrue(MunicipalRoadTool.issue(j.level,j.sourceStock,body,j.state.infrastructureFingerprint(),j.source.id(),j.state.property(j.source.id()).version(),()->true).isEmpty()
                                &&count(j,Items.IRON_PICKAXE)==1&&body.getMainHandItem().isEmpty(),"A completed bench recipe cannot remotely issue the tool from its separate original source locker");
                        phase[0]=2;
                        j.passed=true;writeReceipt(j,body,true);j.close();h.succeed();
                }catch(Exception error){try{writeReceipt(j,nativeBody[0],false);}catch(Exception evidence){error.addSuppressed(evidence);}j.close();throw new IllegalStateException(error);}},j::close,()->"Finite native mixed-tool recipe component");
    }
    private static void writeReceipt(NativeSocietyMunicipalJourneyGameTests.Journey j,net.minecraft.world.entity.npc.Villager body,boolean passed)throws Exception{
        var directory=java.nio.file.Path.of("road-custody-evidence");java.nio.file.Files.createDirectories(directory);
        var row=new java.util.LinkedHashMap<String,Object>();row.put("passed",passed);row.put("scope","Actual native recipe/demand component with declared initial finite input; no traveled production, natural upstream discovery, elapsed mining or restart claim");
        row.put("state",com.google.gson.JsonParser.parseString(CityLifeCodec.encode(j.state)));row.put("source",j.sourceStock.saveWithFullMetadata(j.level.registryAccess()).toString());row.put("body",body==null?null:body.saveWithoutId(new CompoundTag()).toString());
        java.nio.file.Files.writeString(directory.resolve("finite-tool-manufacture-component.json"),new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(row));
    }
    private static int count(NativeSocietyMunicipalJourneyGameTests.Journey j,Item item){int count=0;for(int slot=0;slot<j.sourceStock.getContainerSize();slot++)if(j.sourceStock.getItem(slot).is(item)&&!j.sourceStock.getItem(slot).has(DataComponents.CUSTOM_DATA))count+=j.sourceStock.getItem(slot).getCount();return count;}
    private static Object value(Object o,String name)throws Exception{var f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);}
    private static void field(Object o,String name,Object value)throws Exception{var f=o.getClass().getDeclaredField(name);f.setAccessible(true);f.set(o,value);}
}
