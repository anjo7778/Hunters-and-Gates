package com.huntersandgates.test;
import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.ModernWorldSavedData;
import com.huntersandgates.city.infrastructure.MunicipalForestryYard;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Actual ordinary server. Native default random ticks/day/weather/20TPS
 * remain untouched; the opt-in driver only observes the original lifecycle. */
@EventBusSubscriber(modid=HuntersGatesTestMod.MOD_ID)
public final class NativeSocietyForestryNaturalDedicatedGameTests {
 private static NativeSocietyForestryNaturalDedicatedGameTests active;
 final MinecraftServer server;final Path directory;final Map<String,Object> result=new LinkedHashMap<>();boolean stopping;
 private NativeSocietyForestryNaturalDedicatedGameTests(MinecraftServer server)throws Exception{
  this.server=server;directory=FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();
  check(server.isDedicatedServer()&&!(server instanceof GameTestServer)&&Boolean.getBoolean("huntersgates.municipalForestryNatural"),"One explicit ordinary natural-forestry process required");
  check(!Files.exists(directory.resolve("natural-forestry-result.json")),"Never reuse/reset an existing natural-forestry case");check(UUID.fromString(Files.readString(directory.resolve("natural-forestry.marker")).trim()).toString().length()==36,"Original fresh host marker required");rules();
  var level=server.overworld();var factory=new SavedData.Factory<ModernWorldSavedData>(ModernWorldSavedData::unreadableFile,ModernWorldSavedData::load,null);
  check(level.getDataStorage().get(factory,ModernWorldSavedData.NAME)==null,"No existing activation owner is overwritten by this isolated authored fixture");level.getDataStorage().set(ModernWorldSavedData.NAME,ModernWorldSavedData.disabled());
  result.put("scope","Actual ordinary dedicated native natural-sapling growth, real forestry input and original bench recipe/repair. No growth invocation, random-tick/day/weather/clock edit, multi-generation replanting, crash or process-restart claim.");
  result.put("pid",ProcessHandle.current().pid());result.put("native_stop_returned",false);result.put("natural_native_test_passed",false);result.put("started_time",level.getGameTime());result.put("world_seed",level.getSeed());result.put("status","running");write();
 }
 public static void start(MinecraftServer server)throws Exception{
  check(active==null,"One natural native driver per JVM");active=new NativeSocietyForestryNaturalDedicatedGameTests(server);DevelopmentRestartServer.observe(active::tick);
  var test=new TestFunction("ordinary_natural_forestry","huntersgates:ordinary_natural_forestry","huntersgates:empty",NativeFixtureReadiness.SETUP_TICK_BACKSTOP+80_000,0,true,
   h->{try{NativeSocietyMunicipalForestryLifecycleGameTests.run(h,true);}catch(Exception error){throw new IllegalStateException(error);}});
  var runner=GameTestRunner.Builder.fromBatches(GameTestBatchFactory.fromTestFunction(List.of(test),server.overworld()),server.overworld()).newStructureSpawner(new StructureGridSpawner(new BlockPos(0,80,0),1,false)).build();
  for(var info:runner.getTestInfos())info.addListener(new GameTestListener(){
   public void testStructureLoaded(GameTestInfo info){}
   public void testPassed(GameTestInfo info,GameTestRunner runner){active.result.put("natural_native_test_passed",true);active.stop(true,"");}
   public void testFailed(GameTestInfo info,GameTestRunner runner){active.stop(false,info.getError().toString());}
   public void testAddedForRerun(GameTestInfo first,GameTestInfo second,GameTestRunner runner){active.stop(false,"Never retry natural growth or reset a failed world");}
  });runner.start();
 }
 void rules(){var rules=server.overworld().getGameRules();check(server.tickRateManager().tickrate()==20F&&rules.getInt(GameRules.RULE_RANDOMTICKING)==3
  &&rules.getBoolean(GameRules.RULE_DAYLIGHT)&&rules.getBoolean(GameRules.RULE_WEATHER_CYCLE),"Original20TPS and vanilla random-tick/day/weather rules must remain unchanged");}
 void tick(){if(stopping)return;try{
  rules();var level=server.overworld();if(level.getGameTime()%200!=0)return;
  var row=new LinkedHashMap<String,Object>();row.put("time",level.getGameTime());row.put("day_time",level.getDayTime());row.put("tick_rate",server.tickRateManager().tickrate());row.put("random_tick_speed",level.getGameRules().getInt(GameRules.RULE_RANDOMTICKING));
  var life=NativeSocietyMunicipalForestryLifecycleGameTests.dedicated;
  if(life!=null){row.put("lifecycle",life.describe());var p=MunicipalForestryYard.bed(life.input.j.source);row.put("sapling_or_tree",level.getBlockState(p).toString());row.put("native_light",level.getMaxLocalRawBrightness(p.above()));row.put("position_ticking",level.isPositionEntityTicking(p));row.put("actual_players",level.players().size());}
  Files.writeString(directory.resolve("natural-forestry-progress.json"),new GsonBuilder().setPrettyPrinting().create().toJson(row));
 }catch(Throwable error){stop(false,error.toString());}}
 void stop(boolean passed,String failure){if(stopping)return;stopping=true;try{
  rules();result.put("status",passed?"passed":"failed");result.put("failure",failure);result.put("saved_time",server.overworld().getGameTime());result.put("tick_rate",server.tickRateManager().tickrate());result.put("random_tick_speed",server.overworld().getGameRules().getInt(GameRules.RULE_RANDOMTICKING));result.put("daylight_cycle",server.overworld().getGameRules().getBoolean(GameRules.RULE_DAYLIGHT));result.put("weather_cycle",server.overworld().getGameRules().getBoolean(GameRules.RULE_WEATHER_CYCLE));write();server.halt(false);
 }catch(Throwable error){error.printStackTrace();try{result.put("status","failed");result.put("failure",error.toString());write();}catch(Exception ignored){}Runtime.getRuntime().halt(74);}}
 @SubscribeEvent public static void stopped(ServerStoppedEvent event){if(active==null||event.getServer()!=active.server)return;try{active.result.put("native_stop_returned",true);active.write();}catch(Exception error){throw new IllegalStateException(error);}}
 void write()throws Exception{Files.writeString(directory.resolve("natural-forestry-result.json"),new GsonBuilder().setPrettyPrinting().create().toJson(result));}
 private static void check(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
}
