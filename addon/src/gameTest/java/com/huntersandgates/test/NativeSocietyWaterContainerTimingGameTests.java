package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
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
    private static final int WORK_TICKS=1_200;
    private static final int CYCLE_TICKS=NativeSocietyMunicipalJourneyGameTests.NATIVE_CYCLE_TICKS;
    @GameTest(template="empty",batch="huntersgates_water_container_timing",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+1_201)
    public static void originalWaterDemandMinesItsMissingIronAndWaitsForNativeCooking(GameTestHelper h)throws Exception{
        // A daily retail restock legitimately moves treasury gold. Wait before
        // installing any accounts, so that all four first receipts and the
        // entire unchanged work budget fit in a single native Society cycle.
        var level=h.getLevel();
        var data=HunterSocietySavedData.get(level);
        class Admission {
            final long setup=System.nanoTime(),requested=level.getGameTime();
            Run run;
            long admitted=-1,cycle=-1;
            long remaining(){return CYCLE_TICKS-(level.getGameTime()-data.getLastSimulationTick());}
            boolean ready(){
                if(run==null){
                    // Reserve one extra work window for chunk IO and first receipts.
                    // Waiting, fixture construction and IO share the same 30s limit.
                    if(!data.isWorldAgeInitialized()||data.getLastSimulationTick()<0
                            ||remaining()>CYCLE_TICKS||remaining()<2L*WORK_TICKS)return false;
                    admitted=level.getGameTime();cycle=CityLifeService.cycle(level.getServer());
                    try{run=new Run(h,setup);run.retain();}
                    catch(Exception failure){throw new IllegalStateException(failure);}
                }
                return run.ready();
            }
            void step(){
                if(cycle!=CityLifeService.cycle(level.getServer())||run.start<0&&remaining()<WORK_TICKS)
                    h.fail("First receipts and the full native water work window must share one Society cycle: "+diagnostics());
                try{run.step();}catch(Exception failure){throw new IllegalStateException(failure);}
            }
            void close(){if(run!=null)run.close();}
            String diagnostics(){return "requested="+requested+"/admitted="+admitted+"/cycle="+cycle
                    +"/last_simulation_tick="+data.getLastSimulationTick()+"/remaining="+remaining()
                    +(run==null?"":"/"+run.diagnostics());}
        }
        var admission=new Admission();
        NativeFixtureReadiness.run(h,"native_water_container_inputs",admission::ready,WORK_TICKS,
                admission::step,admission::close,admission::diagnostics);
    }
    private static final class Run implements AutoCloseable{
        final GameTestHelper h;final NativeSocietyMunicipalWaterReturnGameTests.Fixture f;
        final CityLifeState.RepairJob job;final MunicipalOreYard.Cell ore;
        final BlockPos furnacePos,bench;final FurnaceBlockEntity furnace;
        final List<TestHunters> observers=new ArrayList<>();final LinkedHashSet<Long> chunks=new LinkedHashSet<>(),acquiredChunks=new LinkedHashSet<>();
        final boolean originalGriefing;final long setup;
        long money,treasury,wages,sales;boolean activeBaseline;
        com.google.gson.JsonObject declaredCity;
        net.minecraft.nbt.CompoundTag declaredSource,declaredFurnace;
        java.util.Map<String,Long> declaredBaseline=java.util.Map.of();
        final List<java.util.Map<String,Object>> setupRestocks=new ArrayList<>();
        long start=-1,mined=-1,loaded=-1,output=-1;boolean closed;
        final List<java.util.Map<String,Object>> readiness=new ArrayList<>();
        final List<java.util.Map<String,Object>> finances=new ArrayList<>();
        int readinessPolls;long nextReadinessSample;
        Run(GameTestHelper helper,long setup)throws Exception{
            this.setup=setup;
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
                declaredBaseline=java.util.Map.of("total",money,"treasury",treasury,"wages",wages,"sales",sales,"worker_gold",f.worker.gold());
                declaredCity=citySnapshot();declaredSource=f.origin.saveWithFullMetadata(f.level.registryAccess());
                declaredFurnace=furnace.saveWithFullMetadata(f.level.registryAccess());
                observeFinance("declared_baseline");
            }catch(Exception|Error failure){close();throw failure;}
        }
        void retain(){
            // The actual endpoint component requires native ticking in all
            // four declared work chunks, including its original furnace.
            // Retain only these existing inputs; the same real 30-second
            // readiness and 1,200-tick mining/cooking limits still apply.
            try{
                observeReadiness("before_retention");
                for(long key:chunks)if(!f.level.getForcedChunks().contains(key)){
                    acquiredChunks.add(key);f.level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),true);
                }
            }catch(RuntimeException|Error failure){close();throw failure;}
        }
        /** Wait within the original setup deadline for the declared native
         * chunks and the existing ordinary current-cycle restock receipts.
         * No owner is advanced or rewritten by this readiness observation. */
        private boolean ready(){
            boolean result=NativeFixtureReadiness.ready(f.level,chunks,f.source.groundY()+1)&&requiredRestocksReady();
            long now=System.nanoTime();readinessPolls++;
            if(readinessPolls<=3||now>=nextReadinessSample||result){
                observeReadiness(result?"ready":"poll");nextReadinessSample=now+2_500_000_000L;
            }
            return result;
        }
        private com.google.gson.JsonObject citySnapshot(){
            return com.google.gson.JsonParser.parseString(CityLifeCodec.encode(f.state)).getAsJsonObject();
        }
        private boolean requiredRestocksReady(){
            long cycle=CityLifeService.cycle(f.level.getServer());if(cycle<0)return false;int found=0;
            for(var raw:citySnapshot().getAsJsonArray("businesses")){
                var row=raw.getAsJsonObject();var property=f.state.property(row.get("facility").getAsString());
                if(property!=null&&java.util.Set.of("WORKSHOP","SHOP","SUPERMARKET","RESTAURANT").contains(property.kind())){
                    found++;if(row.get("lastRestockCycle").getAsLong()!=cycle)return false;
                }
            }
            return found==4;
        }
        private static java.util.Map<String,com.google.gson.JsonObject> businesses(com.google.gson.JsonObject city){
            var result=new java.util.LinkedHashMap<String,com.google.gson.JsonObject>();
            for(var raw:city.getAsJsonArray("businesses")){var row=raw.getAsJsonObject();result.put(row.get("facility").getAsString(),row);}
            return result;
        }
        private static java.util.Map<String,Long> wallets(com.google.gson.JsonObject city){
            var result=new java.util.LinkedHashMap<String,Long>();
            for(var raw:city.getAsJsonArray("civilians")){var row=raw.getAsJsonObject();result.put(row.get("id").getAsString(),row.get("gold").getAsLong());}
            return result;
        }
        private void establishActiveBaseline(){
            h.assertTrue(!activeBaseline&&start<0&&mined<0&&loaded<0&&output<0&&job.repairCargo()==null&&job.cursor()==0
                            &&f.state.municipalOreMask(f.source.id())==0&&f.level.getEntity(f.worker.id())==null
                            &&NativeFixtureReadiness.ready(f.level,chunks,f.source.groundY()+1)&&requiredRestocksReady(),
                    "The active baseline is taken once after original readiness and ordinary restock, before publication or any extraction duty");
            var current=citySnapshot();var beforeBusinesses=businesses(declaredCity);var afterBusinesses=businesses(current);
            h.assertTrue(beforeBusinesses.keySet().equals(afterBusinesses.keySet()),"Ordinary setup retains every original business account identity");
            var expectedCosts=java.util.Map.of("WORKSHOP",40L,"SHOP",152L,"SUPERMARKET",72L,"RESTAURANT",72L);
            var seen=new java.util.HashSet<String>();long total=0;long cycle=CityLifeService.cycle(f.level.getServer());
            for(var entry:beforeBusinesses.entrySet()){
                String id=entry.getKey();var before=entry.getValue();var after=afterBusinesses.get(id);var property=f.state.property(id);
                h.assertTrue(property!=null&&property.owner().kind()==CityLifeState.OwnerKind.PUBLIC
                                &&before.get("country").equals(after.get("country"))&&before.get("job").equals(after.get("job"))
                                &&before.get("totalSales").equals(after.get("totalSales"))&&before.get("totalWages").equals(after.get("totalWages")),
                        "Setup stocking changes neither original public company identity nor any sale or wage receipt");
                if(!expectedCosts.containsKey(property.kind())){
                    h.assertTrue(before.get("cash").equals(after.get("cash"))&&before.get("stock").equals(after.get("stock"))
                                    &&before.get("lastRestockCycle").equals(after.get("lastRestockCycle")),
                            "Every business outside the four original retail stock owners keeps all its money and goods");
                    continue;
                }
                h.assertTrue(seen.add(property.kind())&&before.get("lastRestockCycle").getAsLong()==-1
                                &&after.get("lastRestockCycle").getAsLong()==cycle,
                        "Each original retail owner records exactly its first ordinary current-cycle restock");
                var expected=before.getAsJsonObject("stock").deepCopy();long paid=0;
                for(var good:CityLifeState.Good.values())if(good.admitted(property.kind())){
                    int previous=expected.has(good.name())?expected.get(good.name()).getAsInt():0;
                    expected.addProperty(good.name(),previous+8);paid+=8*good.supplierPrice();
                }
                h.assertTrue(paid==expectedCosts.get(property.kind())&&after.getAsJsonObject("stock").equals(expected)
                                &&before.get("cash").getAsLong()-after.get("cash").getAsLong()==paid,
                        "Each declared retail restock gains its exact eight ordinary goods per product for the original finite supplier payment");
                total+=paid;setupRestocks.add(java.util.Map.of("facility",id,"kind",property.kind(),"cost",paid,
                        "before_cash",before.get("cash").getAsLong(),"after_cash",after.get("cash").getAsLong(),
                        "before_stock",before.get("stock").deepCopy(),"after_stock",after.get("stock").deepCopy(),
                        "before_cycle",-1L,"after_cycle",cycle));
            }
            var expectedFunds=declaredCity.getAsJsonArray("publicFunds").deepCopy();
            for(var raw:expectedFunds){var row=raw.getAsJsonObject();if(row.get("country").getAsInt()==0)row.addProperty("amount",row.get("amount").getAsLong()+total);}
            h.assertTrue(seen.equals(expectedCosts.keySet())&&total==336&&current.getAsJsonArray("publicFunds").equals(expectedFunds)
                            &&f.state.publicBalance(0)==declaredBaseline.get("treasury")+total&&f.state.totalGold()==declaredBaseline.get("total")
                            &&wallets(declaredCity).equals(wallets(current))&&f.worker.gold()==declaredBaseline.get("worker_gold")
                            &&declaredCity.get("initialCapital").equals(current.get("initialCapital"))
                            &&declaredCity.get("externalInflow").equals(current.get("externalInflow"))
                            &&declaredCity.get("externalOutflow").equals(current.get("externalOutflow")),
                    "The four observed company payments40+152+72+72 account for the entire336 treasury increase while every wallet and total capital remain unchanged");
            h.assertTrue(declaredSource.equals(f.origin.saveWithFullMetadata(f.level.registryAccess()))
                            &&declaredFurnace.equals(furnace.saveWithFullMetadata(f.level.registryAccess()))
                            &&f.original.carrier.hg$getServices()!=null&&f.original.carrier.hg$getServices().cityLife()==f.state
                            &&f.state.civilian(f.worker.id())==f.worker,
                    "Setup retains the exact native mining inputs, empty furnace and original state/person owners before work accounting starts");
            money=f.state.totalGold();treasury=f.state.publicBalance(0);wages=f.company().totalWages();sales=f.company().totalSales();
            activeBaseline=true;observeFinance("active_baseline");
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
                row.put("finance",finance());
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
                observeFinance("before_first_duty");
                establishActiveBaseline();
                start=now;f.state.density(1);h.assertTrue(f.level.addFreshEntity(f.body),"One original native worker is published at the declared mining endpoint only after native readiness");
            }
            h.assertTrue(f.level.getEntity(f.worker.id())==f.body&&f.body.isAlive(),"Original assigned native worker retains actual attendance");
            f.duty();
            if(now==start)observeFinance("after_first_duty");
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
            if(f.state.totalGold()!=money||f.state.publicBalance(0)!=treasury
                    ||f.company().totalWages()!=wages||f.company().totalSales()!=sales)
                observeFinance("before_financial_assertion");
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
        /** Read the existing fixture owners before cleanup replaces them.
         * Retain the declared and once-established active accounting boundaries. */
        private java.util.Map<String,Object> finance()throws Exception{
            var row=new java.util.LinkedHashMap<String,Object>();
            row.put("game_tick",f.level.getGameTime());row.put("test_tick",h.getTick());
            row.put("cycle",CityLifeService.cycle(f.level.getServer()));
            row.put("baseline",java.util.Map.of("total",money,"treasury",treasury,"sales",sales,"wages",wages));
            row.put("declared_baseline",declaredBaseline);row.put("active_baseline_captured",activeBaseline);
            row.put("setup_restock_attribution",List.copyOf(setupRestocks));
            var company=f.company();
            row.put("current",java.util.Map.of("total",f.state.totalGold(),"treasury",f.state.publicBalance(0),
                    "sales",company.totalSales(),"wages",company.totalWages(),"cash",company.cash(),"worker_gold",f.worker.gold(),
                    "external_inflow",f.state.externalInflow(),"external_outflow",f.state.externalOutflow()));
            row.put("equal",java.util.Map.of("total",f.state.totalGold()==money,"treasury",f.state.publicBalance(0)==treasury,
                    "sales",company.totalSales()==sales,"wages",company.totalWages()==wages));
            var installed=f.original.carrier.hg$getServices();
            row.put("same_installed_state",installed!=null&&installed.cityLife()==f.state);
            row.put("same_logical_worker",f.state.civilian(f.worker.id())==f.worker);
            row.put("same_registered_body",f.level.getEntity(f.worker.id())==f.body);
            row.put("body_tick_count",f.body.tickCount);row.put("body_position",List.of(f.body.getX(),f.body.getY(),f.body.getZ()));
            row.put("start",start);row.put("mined",mined);row.put("loaded",loaded);row.put("output",output);
            row.put("ore_mask",f.state.municipalOreMask(f.source.id()));
            var city=com.google.gson.JsonParser.parseString(CityLifeCodec.encode(f.state)).getAsJsonObject();
            if(city.getAsJsonArray("businesses").size()>64||city.getAsJsonArray("civilians").size()>512)
                throw new IllegalStateException("Unexpectedly unbounded financial fixture owners");
            var owners=new com.google.gson.JsonObject();
            for(String key:List.of("initialCapital","externalInflow","externalOutflow","publicFunds","businessCursor","personCursor",
                    "businesses","civilians","repairs","development","housingDevelopment","housing"))
                if(city.has(key))owners.add(key,city.get(key));
            row.put("city_owners",owners);
            var registry=f.level.registryAccess();
            row.put("source_native",f.origin.saveWithFullMetadata(registry).toString());
            row.put("furnace_native",furnace.saveWithFullMetadata(registry).toString());
            var sourcePos=MunicipalRepairSupply.locker(f.source);
            var sourceChunk=f.level.getChunkSource().getChunkNow(sourcePos.getX()>>4,sourcePos.getZ()>>4);
            var furnaceChunk=f.level.getChunkSource().getChunkNow(furnacePos.getX()>>4,furnacePos.getZ()>>4);
            row.put("same_native_source",sourceChunk!=null&&sourceChunk.getBlockEntities().get(sourcePos)==f.origin);
            row.put("same_native_furnace",furnaceChunk!=null&&furnaceChunk.getBlockEntities().get(furnacePos)==furnace);
            return row;
        }
        private void observeFinance(String phase){
            var row=new java.util.LinkedHashMap<String,Object>();row.put("phase",phase);
            try{row.putAll(finance());}
            catch(Exception failure){row.put("observation_error",failure.toString());}
            try{
                if(finances.size()==8)finances.remove(finances.size()-1);finances.add(row);
                var json=new com.google.gson.GsonBuilder().serializeNulls().disableHtmlEscaping().create();
                com.mojang.logging.LogUtils.getLogger().info("HG_WATER_CONTAINER_FINANCE {}",json.toJson(row));
                var folder=java.nio.file.Path.of("water-container-finance-evidence");java.nio.file.Files.createDirectories(folder);
                java.nio.file.Files.writeString(folder.resolve("finance.json"),json.toJson(finances)+"\n");
            }catch(Exception failure){com.mojang.logging.LogUtils.getLogger().error("Water-container finance observation_error {} {}",phase,failure.toString());}
        }
        @Override public void close(){
            if(closed)return;observeFinance("before_cleanup");observeReadiness("before_cleanup");closed=true;
            f.level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(originalGriefing,f.level.getServer());
            try{for(var observer:observers)observer.close();f.close();}
            finally{
                for(long key:acquiredChunks)f.level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);
                acquiredChunks.clear();
            }
        }
    }
}
