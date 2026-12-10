package com.huntersandgates.test;
import com.google.gson.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.transport.service.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;

/** Original source recipe/repair continuation. Natural mode never invokes
 * a grower, RNG, random tick, weather or clock; it observes real server ticks.
 * Neither case certifies multi-generation replanting or process restart. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMunicipalForestryLifecycleGameTests {
 @GameTest(template="empty",batch="huntersgates_forestry_full_bench",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+8_000)
 public static void originalPublicWorkshopHarvestsObservedOakAndRestoresItsActualBenchThroughOriginalRecipeAndFee(GameTestHelper h)throws Exception{run(h,false);}
 // Ordinary dedicated-only entry: GameTestServer intentionally disables
 // random ticking. Its default profile cannot certify natural growth.
 public static void originalUntouchedNativeSaplingGrowsNaturallyAndFundsRealHarvestRecipeBenchRepairWithoutGrantedInputs(GameTestHelper h)throws Exception{run(h,true);}
 static Lifecycle dedicated;
 static void run(GameTestHelper h,boolean natural)throws Exception{
  if(natural)h.assertTrue(!(h.getLevel().getServer() instanceof GameTestServer)&&h.getLevel().getGameRules().getInt(net.minecraft.world.level.GameRules.RULE_RANDOMTICKING)==3,"Only ordinary native random ticking can qualify natural growth");
  var j=new NativeSocietyMunicipalJourneyGameTests.Journey(h,false,false,natural?"natural-forestry-bench-scene.json":"forestry-bench-scene.json",true,false,false,null,true);
  final Lifecycle life;try{life=new Lifecycle(h,j,natural);}catch(Exception|Error error){j.close();throw error;}
  if(natural)dedicated=life;
  NativeFixtureReadiness.run(h,natural?"natural_forestry_bench":"full_forestry_bench",()->NativeFixtureReadiness.ready(j.level,j.chunks,j.source.groundY()+1)
   &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(j.level.getServer())&&j.society.data.isWorldAgeInitialized(),natural?80_000:8_000,
   ()->{try{life.tick();}catch(Exception|Error error){life.receipt(false,error.toString());life.close();throw new IllegalStateException(error);}},life::close,life::describe);
 }
 static final class Lifecycle implements AutoCloseable{
  final GameTestHelper h;final NativeSocietyMunicipalForestryGameTests.Scene input;final boolean natural;
  NativeSocietyPaidHunterIncomeObservation income;boolean inputPassed,closed,wrote,passed;
  long workStarted=-1,inputTick=-1,baselineWhole,baselineCity,baselineInflow,baselineOutflow,baselineSettled,baselineFirm,baselineSales,baselineWorker,baselineWages;
  final List<Map<String,Object>> trace=new ArrayList<>();
  Lifecycle(GameTestHelper h,NativeSocietyMunicipalJourneyGameTests.Journey j,boolean natural)throws Exception{
   this.h=h;this.natural=natural;input=new NativeSocietyMunicipalForestryGameTests.Scene(h,j,natural);
   input.receiptName=natural?"natural-forestry-lifecycle-input.json":"forestry-lifecycle-input.json";
   input.receiptScope="Subordinate actual native forestry input inside original bench lifecycle; no adversarial cold-cell edit is performed in this lifecycle";
   input.inputFinished=()->{inputPassed=true;inputTick=j.level.getGameTime();};
  }
  long number(String key)throws Exception{
   var method=input.j.getClass().getDeclaredMethod("moneyBoundary");method.setAccessible(true);var boundary=method.invoke(input.j);var getter=boundary.getClass().getDeclaredMethod(key);getter.setAccessible(true);return (Long)getter.invoke(boundary);
  }
  long stockCost(){return input.j.company.stock().entrySet().stream().mapToLong(e->Math.multiplyExact((long)e.getValue(),e.getKey().supplierPrice())).sum();}
  List<TransportState.Trip> trips(){return TransportService.state(input.j.level.getServer()).trips().stream().filter(t->t.actor().kind()==TransportState.ActorKind.CIVILIAN&&t.actor().id().equals(input.j.worker.id())).toList();}
  void money()throws Exception{
   var j=input.j;long settlement=number("settledCountryZero")-baselineSettled,paid=trips().stream().mapToLong(TransportState.Trip::paid).sum();
   h.assertTrue(income.problem()==null&&number("total")==baselineWhole+income.totalCredited(),"Original whole-account boundary changes only through exact observed original native market receipts");
   h.assertTrue(j.state.totalGold()==baselineCity+settlement-paid&&j.state.externalInflow()==baselineInflow+settlement&&j.state.externalOutflow()==baselineOutflow+paid,"Original city accounts preserve exact actual fare settlement and escrow without forestry credits");
   h.assertTrue(j.worker.gold()==baselineWorker+j.company.totalWages()-baselineWages-paid,"Only original employer wages and actual original trips change the real engineer account");
  }
  void tick()throws Exception{
   if(closed)return;var j=input.j;long now=j.level.getGameTime();
   if(!inputPassed){
    input.tick();
    if(workStarted<0&&input.body!=null){
     workStarted=now;baselineWhole=number("total");baselineCity=j.state.totalGold();baselineInflow=j.state.externalInflow();baselineOutflow=j.state.externalOutflow();baselineSettled=number("settledCountryZero");
     baselineFirm=j.company.cash()+j.company.totalWages()+stockCost();baselineSales=j.company.totalSales();baselineWorker=j.worker.gold();baselineWages=j.company.totalWages();income=new NativeSocietyPaidHunterIncomeObservation(j.level.getServer(),j.society.data);
    }
    if(workStarted>=0){h.assertTrue(now-workStarted<2_400,"The original forestry-input2400 tick limit remains unchanged inside the full lifecycle");money();}return;
   }
   input.ticks++;double step=input.body.position().distanceTo(input.previous);input.walked+=step;input.largest=Math.max(input.largest,step);input.previous=input.body.position();
   h.assertTrue(step<=1.5&&input.body.isAlive()&&!input.body.isNoAi()&&!input.body.isNoGravity(),"Every later actual engineer frame retains original native movement and physics");
   h.assertTrue(now-workStarted<8_000,"Full actual source production/repair retains its declared original8000 work tick bound after natural growth");money();
   if((now-workStarted)%20==0){
    var row=new LinkedHashMap<String,Object>();row.put("tick",now);row.put("body",input.body.position().toString());row.put("location",j.worker.location());row.put("routine",j.worker.routine());row.put("job_complete",input.originalDemand.complete());
    var path=input.body.getNavigation().getPath();row.put("native_path",path==null?null:path.getTarget().toShortString());row.put("source",j.sourceStock.saveWithFullMetadata(j.level.registryAccess()).toString());trace.add(row);if(trace.size()>80)trace.removeFirst();
   }
   if(!input.originalDemand.complete())return;
   var p=input.originalDemand.blocks().getFirst().position();var bench=new BlockPos(p.x(),p.y(),p.z());
   h.assertTrue(input.originalDemand.restored()==1&&j.level.getBlockState(bench).is(Blocks.CRAFTING_TABLE),"The exact original real bench is physically restored once by its original job");
   h.assertTrue(j.company.totalSales()==baselineSales&&j.company.cash()+j.company.totalWages()+stockCost()==baselineFirm+1,"Own-source native log/plank/table crafting makes no self-sale and only the original single labor fee settles, retaining real wages and ordinary stock costs");
   h.assertTrue(input.count(Items.OAK_LOG)==0&&input.count(Items.OAK_PLANKS)==0&&input.count(Items.CRAFTING_TABLE)==0&&input.count(Items.IRON_PICKAXE)==1,"The one real harvested log is consumed through original full native recipe batches and actual bench placement, never duplicated in native stock");
   h.assertTrue(input.nativeHarvestProblem.isEmpty()&&input.nativeHarvests.values().stream().filter("minecraft:oak_log"::equals).count()==1,"No second tree/log grant funds this same original bench repair");
   passed=true;receipt(true,"");input.receipt(true,"");j.passed=true;close();h.succeed();
  }
  String describe(){return "natural="+natural+",input="+inputPassed+",work_started="+workStarted+",input_tick="+inputTick+","+input.describe();}
  void receipt(boolean passed,String error){try{
   var j=input.j;var r=new LinkedHashMap<String,Object>();r.put("passed",passed);r.put("error",error);r.put("natural_growth",natural);r.put("scope","Original authored public source, actual native oak input, exact native recipe, original engineer walking/attendance, actual bench restoration and exact original fee/account boundaries. Natural mode observes only original server random ticks. No multi-generation replanting, regional resource or process-restart qualification.");
   r.put("description",describe());r.put("work_started",workStarted);r.put("input_tick",inputTick);r.put("finished_tick",j.level.getGameTime());r.put("work_limit",8000);r.put("original_demand",input.originalDemand.id());r.put("baseline_firm_with_wages_stock",baselineFirm);r.put("actual_firm_with_wages_stock",j.company.cash()+j.company.totalWages()+stockCost());r.put("baseline_sales",baselineSales);r.put("actual_sales",j.company.totalSales());
   r.put("state",JsonParser.parseString(CityLifeCodec.encode(j.state)));r.put("source",j.sourceStock.saveWithFullMetadata(j.level.registryAccess()).toString());r.put("body",input.body==null?null:input.body.saveWithoutId(new CompoundTag()).toString());r.put("market_problem",income==null?null:income.problem());r.put("market_events",income==null?null:income.events());r.put("trace",trace);
   var directory=java.nio.file.Path.of("road-custody-evidence");java.nio.file.Files.createDirectories(directory);java.nio.file.Files.writeString(directory.resolve(natural?"native-natural-forestry-bench.json":"native-forestry-bench.json"),new GsonBuilder().setPrettyPrinting().create().toJson(r));wrote=true;
  }catch(Exception e){throw new IllegalStateException(e);}}
  public void close(){if(closed)return;if(!wrote)receipt(false,"Stopped before full native lifecycle acceptance");closed=true;if(income!=null)income.close();input.close();}
 }
}
