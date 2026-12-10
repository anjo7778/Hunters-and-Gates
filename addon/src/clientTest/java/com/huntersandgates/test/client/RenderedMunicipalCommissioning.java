package com.huntersandgates.test.client;

import com.google.gson.JsonObject;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.city.ui.CityTerminalAccess;
import com.huntersandgates.citylife.*;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.test.MunicipalObserverFollowPolicy;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.huntersandgates.transport.vehicle.RoadTrafficServer;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.lang.reflect.Field;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Generated-world observation only. Ordinary bounded FULL exploration and
 * relocation move the disposable customer to safe existing ground. Production owns every worker, assignment,
 * inventory, native tick, resource, payment and service transaction. */
final class RenderedMunicipalCommissioning {
    static final String POLICY="original_generated_municipal_commissioning_v1";
    private static final int INTERVAL=20,HISTORY=32;
    private static final long SOCIETY_CYCLE_TICKS=24_000;
    private final BooleanSupplier active;
    private final BiConsumer<ServerPlayer,ChunkPos> explore;
    private InfrastructurePlan plan;
    private InfrastructurePlan.Facility source,supplier,shop,hospital;
    private List<InfrastructurePlan.Facility> residences=List.of();
    private final Set<UUID> residents=new TreeSet<>(),operators=new TreeSet<>();
    private final Map<UUID,Walk> walks=new TreeMap<>();
    private final Map<String,Object> witnesses=new LinkedHashMap<>(),services=new LinkedHashMap<>();
    private final List<Map<String,Object>> observations=new ArrayList<>(),ready=new ArrayList<>();
    private final List<Map<String,Object>> vehicleHistory=new ArrayList<>();
    private final ModernObserverProtection observerProtection;
    private final MunicipalObserverFollowPolicy observerPolicy=new MunicipalObserverFollowPolicy();
    private final List<Map<String,Object>> observerReacquisitions=new ArrayList<>();
    private int observerObstructionMoves;
    private Map<String,Object> entry=Map.of(),latest=Map.of();
    private Map<String,Object> followDiagnostic=Map.of(),supplyDiagnostic=Map.of(),currentOperatorTrips=Map.of();
    private Map<String,Object> vehicleDiagnostic=Map.of(),presenceDiagnostic=Map.of();
    private volatile Map<String,Object> published=Map.of();
    private UUID followed;
    private long lastTick=Long.MIN_VALUE,lastSupplyTick=Long.MIN_VALUE,totalObservations,observerMoves,observerAnchorRequests,observerMeterRequests;
    private long lastVehicleTick=Long.MIN_VALUE,lastPresenceTick=Long.MIN_VALUE,presenceChunk=Long.MIN_VALUE;
    private int maximumClean;
    private String phase="unbound";
    private long refillEntry=-1,refillDeadline,refillWallStart,refillJobsTick=-1,refillEligibleTick=-1;
    private List<CityLifeState.RepairJob> originalRefills=List.of();
    private List<Map<String,Object>> originalRefillIdentities=List.of();
    private List<String> originalRefillIds=List.of();
    private final List<Map<String,Object>> refillProgress=new ArrayList<>();

    RenderedMunicipalCommissioning(BooleanSupplier active,BiConsumer<ServerPlayer,ChunkPos> explore,ModernObserverProtection observerProtection){this.active=active;this.explore=explore;this.observerProtection=observerProtection;}

    List<InfrastructurePlan.Facility> resolve(ServerPlayer player,InfrastructurePlan original,
                                             InfrastructurePlan.Facility retail,InfrastructurePlan.Facility clinic){
        require(plan==null&&original!=null&&retail!=null&&clinic!=null,"Missing original municipal reservations");
        plan=original;shop=retail;hospital=clinic;
        require(shop.site().equals(hospital.site())&&shop.municipalOperatingUtilities()&&hospital.municipalOperatingUtilities(),
                "Paid services must use their original same-site operating grid");
        source=plan.powerGridAt(shop.site()).stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).findFirst().orElseThrow();
        supplier=plan.repairSupplierAt(source.site()).orElseThrow(()->new IllegalStateException("The generated civic plant has no original local workshop"));
        require(source.municipalOperatingUtilities()&&supplier.municipalOperatingSupplier(),"Generated municipal policies are not operating policies");
        residences=plan.facilities().stream().filter(f->f.site().equals(source.site())
                &&(f.kind()==FacilityKind.APARTMENT||f.kind()==FacilityKind.HOUSE&&f.id().endsWith("/1")))
                .sorted(Comparator.comparing(InfrastructurePlan.Facility::id)).toList();
        require(!residences.isEmpty()&&residences.size()<=3,"No bounded original inhabited residences for the plant's workforce");
        phase="exploring original reservations";publish();
        var targets=new LinkedHashSet<InfrastructurePlan.Facility>();
        targets.add(source);targets.add(supplier);targets.add(shop);targets.add(hospital);targets.addAll(residences);
        return List.copyOf(targets);
    }

    boolean workforceReady(ServerPlayer player){
        var current=CityLifeService.state(player.server);
        if(current==null||!current.infrastructureFingerprint().equals(plan.fingerprint()))return false;
        observe(player,false);var state=state(player);
        if(!InfrastructureServer.isReady(player.serverLevel(),source.id())||!InfrastructureServer.isReady(player.serverLevel(),supplier.id())
                ||!InfrastructureServer.isReady(player.serverLevel(),shop.id())||!InfrastructureServer.isReady(player.serverLevel(),hospital.id()))return false;
        for(var home:residences)if(!InfrastructureServer.isReady(player.serverLevel(),home.id())||state.property(home.id())==null)return false;
        var company=state.business(supplier.id());
        if(state.property(source.id())==null||company==null||company.employees().isEmpty())return false;
        for(var citizen:state.civilians())if(residences.stream().anyMatch(f->f.id().equals(citizen.home())))residents.add(citizen.id());
        require(!residents.isEmpty()&&residents.size()<=64,"Original municipal workforce is absent or unbounded");
        for(var id:company.employees())if(residents.contains(id))operators.add(id);
        if(operators.isEmpty())return false;
        return true;
    }

    List<InfrastructurePlan.Facility> nativeOwners(){return List.of(source,supplier);}

    boolean prepared(ServerPlayer player){
        if(!workforceReady(player))return false;
        require(entry.isEmpty(),"Municipal entry observation cannot be replaced");
        observe(player,true);entry=latest;maximumClean=0;publish();
        require(Boolean.FALSE.equals(entry.get("do_daylight_cycle"))&&Boolean.TRUE.equals(entry.get("mob_griefing")),
                "Original municipal startup requires its declared frozen daylight and native mining permission");
        // This is a fresh-world cold-start proof. An already changed source
        // remains useful failure evidence; it cannot be reset into a fixture.
        require(cold(entry),"Generated municipal startup was not observed cold; retained original state cannot be reset or credited retrospectively");
        return true;
    }

    void begin(ServerPlayer player,String name){
        require(!entry.isEmpty(),"Observe original municipal owners before following work");
        phase=name;observe(player,true);follow(player);publish();
    }

    boolean milestone(ServerPlayer player,String name){
        require(Set.of("finite_extraction","refill_carry","filled_cistern","plant_custody","native_burn").contains(name),"Invalid original physical work milestone");
        observe(player,false);follow(player);
        return name.equals("plant_custody")?witnesses.keySet().containsAll(Set.of("input_carry","fuel_carry")):witnesses.containsKey(name);
    }

    record RefillSchedule(long entryTick,long deadlineTick,long gameTick,long observedAtNanos,boolean eligible){}

    RefillSchedule refillSchedule(ServerPlayer player){
        var state=state(player);var level=player.serverLevel();var nativeData=SocietyServices.nativeData(player.server);
        long tick=level.getGameTime(),now=System.nanoTime(),cycle=nativeData.getSimulationCycle();
        require(!entry.isEmpty()&&nativeData.isWorldAgeInitialized(),"Original refill schedule requires the existing initialized native world");
        if(refillEntry<0){
            // Freeze at the first actual sample, even if ordinary maintenance
            // has not yet created its jobs. Finding work never renews this bound.
            refillEntry=tick;refillDeadline=Math.addExact(tick,SOCIETY_CYCLE_TICKS);refillWallStart=now;
            phase="observing original refill eligibility on native Society schedule";
        }
        require(tick>=refillEntry&&tick<=refillDeadline,"Original refill eligibility exceeded its frozen native cycle bound");
        boolean jobsJustLatched=false;
        if(originalRefills.isEmpty()){
            originalRefills=state.repairs().stream().filter(j->j.facility().equals(source.id())
                    &&j.work()==CityLifeState.RepairWork.WATER_REFILL&&!j.complete()).sorted(Comparator.comparing(CityLifeState.RepairJob::id)).toList();
            require(originalRefills.size()<=MunicipalWaterFixtures.OPERATING_CISTERNS,"Original refill job observation is unbounded");
            if(!originalRefills.isEmpty()){
                originalRefillIdentities=originalRefills.stream().map(RenderedMunicipalCommissioning::repairIdentity).toList();refillJobsTick=tick;jobsJustLatched=true;
                originalRefillIds=originalRefills.stream().map(job->job.id().toString()).toList();
            }
        }
        for(var job:originalRefills)require(state.repairs().stream().anyMatch(current->current==job),"Original pending refill owner was replaced");
        boolean eligible=!originalRefills.isEmpty()&&originalRefills.stream().allMatch(job->cycle>job.observedCycle());
        observe(player,false);follow(player);
        if(refillProgress.isEmpty()||tick-((Number)refillProgress.getLast().get("game_tick")).longValue()>=INTERVAL
                ||jobsJustLatched||eligible){
            require(refillProgress.size()<1203,"Original native refill schedule observation bound exceeded");
            var row=new LinkedHashMap<String,Object>();row.put("game_tick",tick);row.put("day_tick",level.getDayTime());row.put("cycle",cycle);
            row.putAll(nativeSchedule(player));row.put("entry_tick",refillEntry);row.put("deadline_tick",refillDeadline);
            row.put("wall_elapsed_millis",(now-refillWallStart)/1_000_000L);row.put("job_ids",originalRefillIds);
            refillProgress.add(Map.copyOf(row));
        }
        if(eligible)refillEligibleTick=tick;publish();
        return new RefillSchedule(refillEntry,refillDeadline,tick,now,eligible);
    }

    private static Map<String,Object> nativeSchedule(ServerPlayer player){
        var data=SocietyServices.nativeData(player.server);
        var rules=player.serverLevel().getGameRules();
        return Map.of("last_simulation_tick",data.getLastSimulationTick(),"initial_world_day",data.getInitialWorldDay(),
                "world_age_initialized",data.isWorldAgeInitialized(),"do_daylight_cycle",rules.getBoolean(GameRules.RULE_DAYLIGHT),
                "mob_griefing",rules.getBoolean(GameRules.RULE_MOBGRIEFING));
    }
    private static Map<String,Object> repairIdentity(CityLifeState.RepairJob job){
        return Map.of("id",job.id().toString(),"facility",job.facility(),"work",job.work().name(),"observed_cycle",job.observedCycle(),
                "blocks",job.blocks().stream().map(block->Map.of("position",List.of(block.position().x(),block.position().y(),block.position().z()),
                        "block",block.block(),"properties",block.properties())).toList());
    }

    boolean supplied(ServerPlayer player,String name){
        observe(player,false);follow(player);
        if(!witnesses.keySet().containsAll(
                Set.of("finite_extraction","input_carry","fuel_carry","refill_carry","native_burn","filled_cistern"))
                ||walks.values().stream().noneMatch(Walk::witnessed))return false;
        long tick=player.serverLevel().getGameTime();
        if(lastSupplyTick!=Long.MIN_VALUE&&tick-lastSupplyTick<INTERVAL)return false;
        lastSupplyTick=tick;
        var power=MunicipalPowerService.reading(player.server,source.id());var water=MunicipalWaterService.reading(player.server,source.id());
        boolean capacity=power.available()&&water.available()
                &&power.capacity()>=MunicipalGeneration.PUMP_UNITS+MunicipalPowerFixtures.powerDemand(shop)+MunicipalPowerFixtures.powerDemand(hospital)
                &&water.capacity()>=MunicipalWaterFixtures.demand(shop)+MunicipalWaterFixtures.demand(hospital);
        // Following an original worker does not keep both remote service meters
        // loaded. Once the actual source has usable capacity, explore only the
        // missing authored meter chunks through the unchanged shared budget.
        // The existing sample interval bounds retries; no consumer is ticketed.
        var chunks=new LinkedHashSet<ChunkPos>();
        for(var facility:List.of(shop,hospital)){
            MunicipalPowerFixtures.cells(facility).forEach(cell->chunks.add(new ChunkPos(cell.position())));
            MunicipalWaterFixtures.cells(facility).forEach(cell->chunks.add(new ChunkPos(cell.position())));
        }
        require(!chunks.isEmpty()&&chunks.size()<=8,"Original municipal service meters exceeded their bounded local footprints");
        var requested=new ArrayList<List<Integer>>();var level=player.serverLevel();
        if(capacity)for(var chunk:chunks){
            if(level.hasChunkAt(new BlockPos(chunk.getMinBlockX(),source.groundY(),chunk.getMinBlockZ())))continue;
            require(active.getAsBoolean(),"Municipal meter exploration outlived its original deadline");
            explore.accept(player,chunk);observerMeterRequests++;requested.add(List.of(chunk.x,chunk.z));
        }
        supplyDiagnostic=Map.of("game_tick",tick,"phase",name,"source_power",power.status().name(),"source_power_capacity",power.capacity(),
                "source_water",water.status().name(),"source_water_capacity",water.capacity(),
                "meter_chunks",chunks.stream().map(chunk->List.of(chunk.x,chunk.z)).toList(),"requested_chunks",List.copyOf(requested));
        if(!capacity){publish();return false;}
        // The accepted row itself must contain the current native burn, tanks
        // and both consumer allocations. Earlier samples cannot qualify it.
        observe(player,true);
        for(String consumer:List.of("shop","hospital")){
            var utilities=(Map<?,?>)latest.get(consumer);
            if(!Boolean.TRUE.equals(utilities.get("power_available"))||!Boolean.TRUE.equals(utilities.get("water_available")))return false;
        }
        require(ready.size()<3,"Municipal readiness observation bound exceeded");
        ready.add(Map.of("phase",name,"observation",latest));phase="observed live supply: "+name;publish();return true;
    }

    void beforeService(ServerPlayer player,String name){
        require(Set.of("grocery","medical").contains(name)&&!services.containsKey(name),"Invalid or duplicate original service observation");
        observe(player,true);var facility=name.equals("grocery")?shop:hospital;
        require(CityTerminalAccess.permitted(player,facility.id())&&available(player,facility),"The original counter lost actual access, power or water allocation");
        services.put(name,Map.of("facility",facility.id(),"counter_access",true,"before",customer(player),"utilities_before",latest));publish();
    }

    @SuppressWarnings("unchecked")
    void afterService(ServerPlayer player,String name){
        var previous=(Map<String,Object>)services.get(name);require(previous!=null&&!previous.containsKey("after"),"Missing original service entry");
        observe(player,true);var receipt=new LinkedHashMap<>(previous);receipt.put("after",customer(player));receipt.put("utilities_after",latest);
        services.put(name,Map.copyOf(receipt));publish();
    }

    Map<String,Object> snapshot(){return published;}

    private CityLifeState state(ServerPlayer player){
        require(player.server.isSameThread()&&active.getAsBoolean()&&player.isAlive()&&!player.isRemoved(),"Original municipal observer is unavailable");
        require(InfrastructureServer.planFor(player.serverLevel()).orElse(null)==plan,"Original generated municipal plan changed");
        var state=CityLifeService.state(player.server);
        require(state!=null&&state.infrastructureFingerprint().equals(plan.fingerprint()),"Original municipal state is not bound to its generated plan");
        return state;
    }

    private static boolean available(ServerPlayer player,InfrastructurePlan.Facility facility){
        return MunicipalPowerService.reading(player.server,facility.id()).available()
                &&MunicipalWaterService.reading(player.server,facility.id()).available();
    }

    private void observe(ServerPlayer player,boolean force){
        var state=state(player);var level=player.serverLevel();long tick=level.getGameTime();
        if(!force&&lastTick!=Long.MIN_VALUE&&tick-lastTick<INTERVAL)return;
        require(lastTick==Long.MIN_VALUE||tick>=lastTick,"Native municipal clock moved backwards");lastTick=tick;totalObservations++;
        var company=state.business(supplier.id());
        if(company!=null)for(var id:company.employees())if(residents.contains(id))operators.add(id);
        require(operators.size()<=8,"Original municipal employer exceeds the existing employee bound");
        var jobs=new ArrayList<Map<String,Object>>();
        for(var raw:MunicipalPlantCustody.write(state)){
            var row=raw.getAsJsonObject();if(!row.get("facility").getAsString().equals(source.id()))continue;
            var job=new LinkedHashMap<String,Object>();for(var key:List.of("facility","supplier","worker","work","item","phase"))job.put(key,row.get(key).getAsString());
            job.put("bank",row.get("bank").getAsInt());job.put("count",row.get("count").getAsInt());jobs.add(Map.copyOf(job));
        }
        var repairs=new ArrayList<Map<String,Object>>();
        for(var job:state.repairs())if(job.facility().equals(source.id())&&(!job.complete()||job.repairWorker()!=null)){
            var row=new LinkedHashMap<String,Object>(repairIdentity(job));
            row.put("complete",job.complete());row.put("cursor",job.cursor());row.put("restored",job.restored());
            row.put("worker",job.repairWorker()==null?"":job.repairWorker().toString());
            var cargo=job.repairCargo();row.put("cargo",cargo==null?Map.of():Map.of("supplier",cargo.supplier(),"carrier",cargo.carrier().toString(),"item",cargo.item(),"cursor",cargo.cursor()));
            repairs.add(Map.copyOf(row));
        }
        require(jobs.size()<=1&&repairs.size()<=32,"Municipal observation exceeded original bounded job owners");
        var workers=new ArrayList<Map<String,Object>>();
        var trips=new LinkedHashMap<String,Object>();
        var transport=TransportService.state(player.server);
        for(var id:operators){var worker=state.civilian(id);
            if(worker==null){var walk=walks.get(id);if(walk!=null)walk.interrupt(tick);continue;}
            var body=CityLifeService.transitBody(level,id);
            var row=new LinkedHashMap<String,Object>();row.put("id",id.toString());row.put("home",worker.home());row.put("employer",worker.workplace());
            row.put("routine",worker.routine().name());row.put("location",worker.location());row.put("destination",worker.destination());
            row.put("trip",worker.trip()==null?"":worker.trip().toString());row.put("health",worker.health());row.put("gold",worker.gold());
            row.put("last_routine_slot",clock(worker,"lastRoutineSlot"));row.put("last_paid_cycle",clock(worker,"lastPaidCycle"));
            trips.put(id.toString(),tripObservation(transport,worker.trip()==null||transport==null?null:transport.trip(worker.trip())));
            row.put("body",body==null?Map.of():Map.of("uuid",body.getUUID().toString(),"entity_id",body.getId(),"position",vector(body.position()),"alive",body.isAlive()));
            workers.add(Map.copyOf(row));
            if(!entry.isEmpty()){
                if(body!=null&&body.isAlive()&&body.getUUID().equals(id))walks.computeIfAbsent(id,ignored->new Walk()).observe(tick,body);
                else{var walk=walks.get(id);if(walk!=null)walk.interrupt(tick);}
            }
        }
        // Full ticket/route diagnostics describe the current original owners once.
        // Historical custody witnesses retain their existing trip UUID and body
        // evidence without repeating these passive details in every snapshot.
        currentOperatorTrips=Map.of("game_tick",tick,"trips",Map.copyOf(trips));
        var banks=new ArrayList<Map<String,Object>>();for(int bank=0;bank<MunicipalPowerFixtures.FEEDS;bank++){
            var row=new LinkedHashMap<>(inventory(level,MunicipalPlantFixtures.furnace(source,bank)));row.put("bank",bank);banks.add(Map.copyOf(row));}
        var clean=new ArrayList<Integer>();var waste=new ArrayList<Integer>();int amount=0;
        for(int i=0;i<MunicipalWaterFixtures.OPERATING_CISTERNS;i++){
            int water=water(level,MunicipalWaterFixtures.cistern(source,i));clean.add(water);waste.add(water(level,MunicipalWaterFixtures.wastewater(source,i)));amount+=Math.max(0,water);}
        if(!entry.isEmpty())maximumClean=Math.max(maximumClean,amount);
        var yard=new ArrayList<Boolean>();var yardLoaded=new ArrayList<Boolean>();for(var cell:MunicipalOreYard.cells(supplier)){
            boolean loaded=level.hasChunkAt(cell.position());yardLoaded.add(loaded);yard.add(loaded&&level.getBlockState(cell.position()).is(cell.resource().block));}
        var reserves=new ArrayList<Boolean>();var reserveLoaded=new ArrayList<Boolean>();for(var pos:MunicipalReserveIntake.waterCells(supplier)){
            boolean loaded=level.hasChunkAt(pos);reserveLoaded.add(loaded);reserves.add(loaded&&level.getBlockState(pos).is(Blocks.WATER)&&level.getFluidState(pos).isSource());}
        var row=new LinkedHashMap<String,Object>();row.put("game_tick",tick);row.put("day_tick",level.getDayTime());row.put("cycle",CityLifeService.cycle(player.server));
        row.putAll(nativeSchedule(player));
        row.put("source_ready",InfrastructureServer.isReady(level,source.id()));row.put("supplier_ready",InfrastructureServer.isReady(level,supplier.id()));
        row.put("source_stock",inventory(level,MunicipalRepairSupply.locker(source)));row.put("supplier_stock",inventory(level,MunicipalRepairSupply.locker(supplier)));
        row.put("filter",inventory(level,MunicipalWaterFixtures.filterStorage(source)));row.put("furnaces",List.copyOf(banks));
        row.put("clean",List.copyOf(clean));row.put("waste",List.copyOf(waste));row.put("yard_original_cells",List.copyOf(yard));row.put("yard_loaded_cells",List.copyOf(yardLoaded));row.put("reserve_source_cells",List.copyOf(reserves));row.put("reserve_loaded_cells",List.copyOf(reserveLoaded));
        row.put("source_owner",owner(state.property(source.id())));row.put("supplier_owner",owner(state.property(supplier.id())));
        row.put("depletion_mask",Long.toString(state.municipalOperatingOreMask(supplier.id())));row.put("plant_jobs",List.copyOf(jobs));row.put("repair_jobs",List.copyOf(repairs));row.put("workers",List.copyOf(workers));
        row.put("accounts",Map.of("treasury",state.publicBalance(source.countryId()),"supplier_cash",company==null?0:company.cash(),"supplier_sales",company==null?0:company.totalSales(),"supplier_wages",company==null?0:company.totalWages(),
                "total_gold",state.totalGold(),"initial_capital",state.initialCapital(),"external_inflow",state.externalInflow(),"external_outflow",state.externalOutflow()));
        var generation=MunicipalGeneration.reading(level,source);row.put("generation",Map.of("loaded",generation.loaded(),"intact_mask",generation.intactMask(),"burning_mask",generation.burningMask(),"active_mask",generation.activeMask()));
        row.put("shop",utility(player,shop));row.put("hospital",utility(player,hospital));row.put("observer",Map.of("uuid",player.getUUID().toString(),"position",vector(player.position()),"spectator",player.isSpectator()));
        latest=Map.copyOf(row);if(observations.size()==HISTORY)observations.removeFirst();observations.add(latest);
        if(!entry.isEmpty()){
            long depleted=state.municipalOperatingOreMask(supplier.id());
            for(int i=0;i<yard.size();i++)if((depleted&(1L<<i))!=0&&yardLoaded.get(i)&&!yard.get(i)){
                witnesses.putIfAbsent("finite_extraction",latest);break;
            }
            for(var job:jobs)if(job.get("phase").equals("CARRY")&&(int)job.get("count")>0&&present(workers,(String)job.get("worker"))){
                if(job.get("work").equals("INPUT"))witnesses.putIfAbsent("input_carry",latest);
                if(job.get("work").equals("FUEL"))witnesses.putIfAbsent("fuel_carry",latest);
            }
            for(var repair:repairs){var cargo=(Map<?,?>)repair.get("cargo");if("minecraft:water_bucket".equals(cargo.get("item"))&&present(workers,(String)cargo.get("carrier")))witnesses.putIfAbsent("refill_carry",latest);}
            if(banks.stream().anyMatch(b->Boolean.TRUE.equals(b.get("lit"))&&((Number)b.getOrDefault("burn_time",0)).intValue()>0))witnesses.putIfAbsent("native_burn",latest);
            if(amount>=3)witnesses.putIfAbsent("filled_cistern",latest);
        }
        publish();
    }

    private static boolean present(List<Map<String,Object>> workers,String id){return workers.stream().anyMatch(w->w.get("id").equals(id)
            &&id.equals(((Map<?,?>)w.get("body")).get("uuid"))&&Boolean.TRUE.equals(((Map<?,?>)w.get("body")).get("alive")));}
    private static Map<String,Object> owner(CityLifeState.Property property){return property==null?Map.of():Map.of("kind",property.owner().kind().name(),"id",property.owner().id().toString(),"locked",property.locked(),"renter",property.renter()==null?"":property.renter().toString());}
    @SuppressWarnings("unchecked")
    private static boolean cold(Map<String,Object> row){
        if(!row.get("depletion_mask").equals("0")||((List<Integer>)row.get("clean")).stream().anyMatch(v->v!=0)
                ||((List<Integer>)row.get("waste")).stream().anyMatch(v->v!=0)
                ||((List<Boolean>)row.get("yard_loaded_cells")).contains(false)||((List<Boolean>)row.get("yard_original_cells")).contains(false)
                ||((List<Boolean>)row.get("reserve_loaded_cells")).contains(false)||((List<Boolean>)row.get("reserve_source_cells")).contains(false))return false;
        for(var bank:(List<Map<String,Object>>)row.get("furnaces"))if(!Boolean.TRUE.equals(bank.get("loaded"))
                ||!bank.getOrDefault("burn_time",-1).equals(0)||!((List<?>)bank.getOrDefault("items",List.of(1))).isEmpty())return false;
        for(var key:List.of("source_stock","filter")){var inventory=(Map<String,Object>)row.get(key);
            if(!Boolean.TRUE.equals(inventory.get("loaded"))||!((List<?>)inventory.getOrDefault("items",List.of(1))).isEmpty())return false;}
        var stock=(Map<String,Object>)row.get("supplier_stock");var items=(List<Map<String,Object>>)stock.getOrDefault("items",List.of());
        return Boolean.TRUE.equals(stock.get("loaded"))&&items.size()==1&&items.getFirst().get("item").equals("minecraft:iron_pickaxe")
                &&items.getFirst().get("count").equals(1)&&items.getFirst().get("damage").equals(0);
    }
    private static long clock(CityLifeState.Civilian worker,String name){
        try{Field field=CityLifeState.Civilian.class.getDeclaredField(name);field.setAccessible(true);return field.getLong(worker);}
        catch(ReflectiveOperationException failure){throw new IllegalStateException("Cannot observe original worker clock",failure);}
    }
    private static int water(ServerLevel level,BlockPos pos){return level.hasChunkAt(pos)?MunicipalWaterFixtures.waterLevel(level.getBlockState(pos)):-1;}
    private static Map<String,Object> inventory(ServerLevel level,BlockPos pos){
        var result=new LinkedHashMap<String,Object>();result.put("position",List.of(pos.getX(),pos.getY(),pos.getZ()));
        result.put("loaded",level.hasChunkAt(pos));if(!level.hasChunkAt(pos))return Map.copyOf(result);
        var block=level.getBlockState(pos);result.put("block",BuiltInRegistries.BLOCK.getKey(block.getBlock()).toString());result.put("ticking",level.isPositionEntityTicking(pos));
        var entity=level.getBlockEntity(pos);if(entity==null)return Map.copyOf(result);
        // Save the existing entity directly; getItem/isEmpty could unpack a
        // foreign loot table. Observing metadata must never generate stock.
        var tag=entity.saveWithoutMetadata(level.registryAccess());var stacks=new ArrayList<Map<String,Object>>();
        for(var raw:tag.getList("Items",Tag.TAG_COMPOUND)){var item=(net.minecraft.nbt.CompoundTag)raw;
            var stack=ItemStack.parseOptional(level.registryAccess(),item);if(stack.isEmpty())continue;
            stacks.add(Map.of("slot",item.getByte("Slot")&255,"item",BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),"count",stack.getCount(),"damage",stack.getDamageValue(),"plain",stack.getComponentsPatch().isEmpty()));}
        result.put("items",List.copyOf(stacks));result.put("metadata",List.of("CustomName","Lock","LootTable","LootTableSeed","components").stream().filter(tag::contains).toList());
        if(entity instanceof FurnaceBlockEntity){result.put("burn_time",tag.getInt("BurnTime"));result.put("cook_time",tag.getInt("CookTime"));result.put("lit",block.is(Blocks.FURNACE)&&block.getValue(AbstractFurnaceBlock.LIT));}
        return Map.copyOf(result);
    }
    private static Map<String,Object> utility(ServerPlayer player,InfrastructurePlan.Facility facility){
        var power=MunicipalPowerService.reading(player.server,facility.id());var water=MunicipalWaterService.reading(player.server,facility.id());
        return Map.of("facility",facility.id(),"power",power.status().name(),"power_available",power.available(),"power_capacity",power.capacity(),"power_allocated",power.allocated(),
                "water",water.status().name(),"water_available",water.available(),"water_capacity",water.capacity(),"water_allocated",water.allocated());
    }
    private Map<String,Object> customer(ServerPlayer player){
        require(!observerProtection.activeFor(player)&&!player.isInvulnerable()&&!player.getAbilities().invulnerable,
                "Real municipal services require the original unprotected customer");
        var result=new LinkedHashMap<String,Object>(Map.of("uuid",player.getUUID().toString(),"game_tick",player.serverLevel().getGameTime(),"gold",PlayerGuildFunds.balance(player),
            "bread",player.getInventory().countItem(Items.BREAD),"health",player.getHealth(),"max_health",player.getMaxHealth(),"alive",player.isAlive(),"spectator",player.isSpectator(),"position",vector(player.position())));
        result.put("observer_guard_active",observerProtection.activeFor(player));
        result.put("entity_invulnerable",player.isInvulnerable());result.put("ability_invulnerable",player.getAbilities().invulnerable);
        return Map.copyOf(result);
    }

    private void follow(ServerPlayer player){
        var state=state(player);var wanted=new LinkedHashSet<UUID>();
        for(var raw:MunicipalPlantCustody.write(state)){JsonObject job=raw.getAsJsonObject();if(job.get("facility").getAsString().equals(source.id()))wanted.add(UUID.fromString(job.get("worker").getAsString()));}
        for(var job:state.repairs())if(job.facility().equals(source.id())&&job.repairWorker()!=null)wanted.add(job.repairWorker());
        var level=player.serverLevel();var transport=TransportService.state(player.server);
        wanted.retainAll(operators);UUID previous=followed;String selectionReason;
        if(!wanted.isEmpty()){
            if(followed!=null&&wanted.contains(followed))selectionReason="assigned_original_job_owner_retained";
            else{followed=wanted.iterator().next();selectionReason="assigned_original_job_owner_selected";}
        }else if(followed!=null&&operators.contains(followed)&&observableOperator(level,state,transport,followed)){
            selectionReason="visible_original_operator_retained";
        }else{
            var visible=operators.stream().filter(id->observableOperator(level,state,transport,id)).findFirst();
            followed=visible.orElseGet(()->operators.stream().findFirst().orElse(null));
            selectionReason=visible.isPresent()?"visible_original_operator_selected":"first_original_operator_fallback";
        }
        var worker=followed==null?null:state.civilian(followed);
        var ticket=worker==null||worker.trip()==null||transport==null?null:transport.trip(worker.trip());
        var body=worker==null?null:CityLifeService.transitBody(level,worker.id());
        var vehicle=liveRoadVehicle(level,transport,worker,ticket);
        observeVehicle(level,worker,ticket,vehicle);
        Vec3 estimated=worker==null||worker.trip()==null?null:TransportService.currentRoadPosition(player.server,worker.trip()).orElse(null);
        Vec3 anchor=Vec3.atBottomCenterOf(supplier.entrance());String anchorKind="supplier_fallback";
        if(body!=null){anchor=body.position();anchorKind="original_body";}
        else if(vehicle!=null){
            // A materialized road ticket retains its last offscreen elapsed
            // estimate while its original native car owns the actual pose.
            // Follow that already loaded owner; never move or create the car.
            anchor=vehicle.position();anchorKind="original_live_vehicle";
        }else if(worker!=null&&worker.trip()!=null){if(estimated!=null){anchor=estimated;anchorKind="ticket_road_estimate";}}
        else if(worker!=null){var location=plan.facility(worker.location()).orElse(null);
            if(location!=null){anchor=Vec3.atBottomCenterOf(location.entrance());anchorKind="original_location";}}
        var center=BlockPos.containing(anchor);boolean anchorLoaded=level.hasChunkAt(center);
        Vec3 awaiting=awaitingTeleport(player);
        Entity nativeAnchor=body!=null?body:vehicle;
        boolean liveAnchor=nativeAnchor!=null&&nativeAnchor.level()==level&&nativeAnchor.isAlive()&&!nativeAnchor.isRemoved();
        boolean carrierRequired=body!=null&&body.isPassenger();
        boolean authorizedCarrier=carrierRequired&&vehicle!=null&&body.getVehicle()==vehicle;
        boolean carrierTicking=authorizedCarrier&&level.isPositionEntityTicking(vehicle.blockPosition());
        boolean anchorTicking=liveAnchor&&level.isPositionEntityTicking(nativeAnchor.blockPosition())&&(!carrierRequired||carrierTicking);
        boolean coldLiveAnchor=liveAnchor&&!anchorTicking;
        var diagnostic=new LinkedHashMap<String,Object>();
        diagnostic.put("game_tick",level.getGameTime());diagnostic.put("worker",followed==null?"":followed.toString());
        diagnostic.put("selection_reason",selectionReason);
        diagnostic.put("previous_original_worker",previous!=null&&operators.contains(previous)?previous.toString():"");
        diagnostic.put("trip",worker==null||worker.trip()==null?"":worker.trip().toString());
        diagnostic.put("anchor",vector(anchor));diagnostic.put("anchor_kind",anchorKind);
        diagnostic.put("anchor_loaded_before",anchorLoaded);diagnostic.put("anchor_loading",loading(level,center));
        diagnostic.put("ticket_road_estimate",estimated==null?List.of():vector(estimated));
        diagnostic.put("observer_before",vector(player.position()));diagnostic.put("city_density",state.density());
        diagnostic.put("managed_view_count",managedViewCount(player));
        diagnostic.put("traffic_density",transport==null?-1:transport.options().trafficDensity());
        diagnostic.put("transport_clock",TransportService.clock(player.server));
        diagnostic.put("ticket",tripObservation(transport,ticket));diagnostic.put("vehicle",vehicleObservation(level,transport,ticket,vehicle));
        diagnostic.put("native_road_admission",ticket==null?Map.of():RoadTrafficServer.admissionDiagnostics(level,ticket.id()));
        diagnostic.put("native_vehicle_diagnostic",vehicle!=null&&vehicle.getUUID().toString().equals(vehicleDiagnostic.get("entity_uuid"))
                &&ticket.id().toString().equals(vehicleDiagnostic.get("trip"))?vehicleDiagnostic:Map.of());
        diagnostic.put("body",entityObservation(level,body));
        diagnostic.put("live_anchor_present",liveAnchor);diagnostic.put("anchor_entity_ticking",anchorTicking);
        diagnostic.put("anchor_carrier_required",carrierRequired);diagnostic.put("anchor_carrier_authorized",authorizedCarrier);
        diagnostic.put("anchor_carrier_entity_ticking",carrierTicking);
        diagnostic.put("unmatched_original_carrier",carrierRequired&&!authorizedCarrier
                ?unmatchedCarrierObservation(level,transport,body):Map.of());
        diagnostic.put("awaiting_native_teleport_ack",awaiting!=null);
        diagnostic.put("pending_native_teleport_position",awaiting==null?List.of():vector(awaiting));
        diagnostic.put("observer_wait_reason","");
        diagnostic.put("native_presence_sample",presenceObservation(player,center,awaiting!=null));
        var visible=worker==null?null:level.getEntity(worker.id());
        diagnostic.put("other_visible_uuid_entity",visible==body?Map.of():entityObservation(level,visible));
        diagnostic.put("body_uuid_known",worker!=null&&((com.huntersandgates.society.mixin.CityEntitySectionsAccessor)(Object)level)
                .hg$entitySections().isLoaded(worker.id()));
        var saved=worker==null?null:worker.position();
        diagnostic.put("saved_body_loading",saved==null?Map.of():loading(level,new BlockPos(saved.x(),saved.y(),saved.z())));
        var home=worker==null?null:plan.facility(worker.home()).orElse(null);
        diagnostic.put("home_loading",home==null?Map.of():loading(level,home.entrance()));
        diagnostic.put("supplier_loading",loading(level,supplier.entrance()));
        diagnostic.put("requested_chunks",List.of());diagnostic.put("standing",List.of());
        diagnostic.put("standing_search_performed",false);diagnostic.put("loaded_standing_found",false);
        diagnostic.put("deferred_ground",false);diagnostic.put("deferred_ground_reason","");
        boolean near=player.isAlive()&&!player.isRemoved()&&player.gameMode.getGameModeForPlayer()==GameType.SURVIVAL
                &&player.distanceToSqr(anchor)<20*20;diagnostic.put("within_follow_radius",near);
        if(awaiting!=null){
            require(active.getAsBoolean(),"Municipal observer acknowledgement wait outlived its original deadline");
            diagnostic.put("observer_wait_reason","awaiting the original client's native teleport acknowledgement");
            followDiagnostic=Map.copyOf(diagnostic);publish();return;
        }
        // A nearby original body can remain in a loaded, non-ticking chunk.
        // Cold live owners still need an ordinary observer on closer existing ground.
        // Absent-body/ticket-estimate fallback behavior remains unchanged.
        var nativeObservation=vehicleDiagnostic.get("native") instanceof Map<?,?> map?map:Map.of();
        boolean observerObstructs=authorizedCarrier&&MunicipalObserverFollowPolicy.obstructs(player.getUUID(),nativeObservation);
        diagnostic.put("observer_obstructs_original_vehicle",observerObstructs);
        if(near&&authorizedCarrier&&vehicle!=null&&player.getCamera()==player){
            var at=vehicle.blockPosition();var observer=player.blockPosition();
            boolean reacquire=coldLiveAnchor&&observerPolicy.admit(vehicle.getUUID(),true,true,
                    level.hasChunkAt(at)&&level.areEntitiesLoaded(new ChunkPos(at).toLong()),
                    level.isPositionEntityTicking(at),level.getChunkSource().chunkMap.getDistanceManager().inEntityTickingRange(new ChunkPos(at).toLong()),
                    observer.getX(),observer.getZ(),at.getX(),at.getZ());
            if(reacquire||observerObstructs&&observerObstructionMoves<8){
                require(active.getAsBoolean(),"Municipal observer reacquisition outlived its original deadline");
                var point=sameChunkStanding(level,player,vehicle);
                var attempt=new LinkedHashMap<String,Object>();attempt.put("game_tick",level.getGameTime());
                attempt.put("reason",reacquire?"original cold carrier in adjacent loaded chunk":"original observer blocks native pedestrian sweep or marked crossing");
                attempt.put("vehicle",vehicle.getUUID().toString());attempt.put("trip",ticket.id().toString());attempt.put("worker",worker.id().toString());
                attempt.put("vehicle_native_ticks",vehicle.tickCount);attempt.put("vehicle_position",vector(vehicle.position()));
                attempt.put("observer_before",vector(player.position()));attempt.put("standing",point==null?List.of():vector(point));attempt.put("relocated",point!=null);
                if(!reacquire)observerObstructionMoves++;
                if(point!=null){player.setGameMode(GameType.SURVIVAL);player.teleportTo(level,point.x,point.y,point.z,player.getYRot(),0);observerMoves++;}
                observerReacquisitions.add(Map.copyOf(attempt));diagnostic.put("observer_reacquisition",Map.copyOf(attempt));
                followDiagnostic=Map.copyOf(diagnostic);publish();return;
            }
        }
        if(near&&!coldLiveAnchor){followDiagnostic=Map.copyOf(diagnostic);publish();return;}
        boolean closerOnly=near&&coldLiveAnchor;
        var point=standing(level,anchor,closerOnly?player.distanceToSqr(anchor)-.0001:Double.POSITIVE_INFINITY,
                closerOnly?player.position().subtract(anchor).horizontalDistanceSqr()-.0001:Double.POSITIVE_INFINITY);
        diagnostic.put("standing_search_performed",true);diagnostic.put("strictly_closer_standing_required",closerOnly);
        if(point==null&&closerOnly){
            // Inspect every original candidate for a closer loaded point before
            // waiting. Coldness alone never requests more terrain or expands the search.
            require(active.getAsBoolean(),"Municipal observer closer-ground wait outlived its original deadline");
            diagnostic.put("observer_wait_reason","no strictly closer loaded standing point in the original bounded search");
            followDiagnostic=Map.copyOf(diagnostic);publish();return;
        }
        var requested=new ArrayList<List<Integer>>();
        if(point==null&&anchorKind.equals("original_live_vehicle")&&vehicle!=null&&canWaitOnExistingGround(player,vehicle)){
            // An elevated native car need not have a nearby standing point.
            // Existing safe ground inside the real 96-block visibility band is
            // enough to keep observing it without requesting more chunks. Only
            // original work milestones can pass, under their unchanged deadlines.
            require(active.getAsBoolean(),"Municipal observer ground wait outlived its original deadline");
            diagnostic.put("deferred_ground",true);
            diagnostic.put("deferred_ground_reason","original loaded ticking vehicle remains within native visibility of existing dry supported observer ground");
            followDiagnostic=Map.copyOf(diagnostic);publish();return;
        }
        if(point==null){
            // Earlier exploration did not retain these chunks. In particular,
            // the original employee can still be at a now-unloaded home when
            // the cold plant snapshot completes. Explore only this existing
            // standing-search area through the caller's unchanged shared
            // 2,048-request budget; never ticket a chunk or move the worker.
            var chunks=new LinkedHashSet<ChunkPos>();chunks.add(new ChunkPos(center));
            for(int z=Math.floorDiv(center.getZ()-12,16);z<=Math.floorDiv(center.getZ()+12,16);z++)
                for(int x=Math.floorDiv(center.getX()-12,16);x<=Math.floorDiv(center.getX()+12,16);x++)chunks.add(new ChunkPos(x,z));
            require(chunks.size()<=9,"Municipal observer search exceeded its original local radius");
            for(var chunk:chunks){
                if(level.hasChunkAt(new BlockPos(chunk.getMinBlockX(),center.getY(),chunk.getMinBlockZ())))continue;
                require(active.getAsBoolean(),"Municipal observer exploration outlived its original deadline");
                explore.accept(player,chunk);observerAnchorRequests++;requested.add(List.of(chunk.x,chunk.z));
                point=standing(level,anchor);if(point!=null)break;
            }
        }
        diagnostic.put("requested_chunks",List.copyOf(requested));diagnostic.put("loaded_standing_found",point!=null);
        diagnostic.put("standing",point==null?List.of():vector(point));
        followDiagnostic=Map.copyOf(diagnostic);
        if(point==null){publish();throw new IllegalStateException("No loaded existing ground near the original municipal worker/trip; retained exact observer-anchor diagnostic");}
        require(active.getAsBoolean(),"Municipal observer relocation outlived its original deadline");
        boolean sameStanding=player.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&player.distanceToSqr(point)<.0001;
        if(sameStanding){
            diagnostic.put("observer_wait_reason","already on the same loaded standing point");
            followDiagnostic=Map.copyOf(diagnostic);publish();return;
        }
        player.setGameMode(GameType.SURVIVAL);player.teleportTo(player.serverLevel(),point.x,point.y,point.z,player.getYRot(),0);observerMoves++;
        publish();
    }

    /** Same pinned read-only pending-ack query used by the existing native road-counter fixture. */
    private static Vec3 awaitingTeleport(ServerPlayer player){
        try{var field=net.minecraft.server.network.ServerGamePacketListenerImpl.class.getDeclaredField("awaitingPositionFromClient");
            field.setAccessible(true);return (Vec3)field.get(player.connection);}
        catch(ReflectiveOperationException error){throw new IllegalStateException("Cannot inspect the pinned native teleport acknowledgement",error);}
    }

    /** One bounded no-load promotion snapshot per existing observation interval.
     * Native prepareEntityTickingChunk waits on this exact radius-two FULL neighborhood.
     * Reads never join futures, request terrain, add tickets or change native visibility. */
    private Map<String,Object> presenceObservation(ServerPlayer player,BlockPos anchor,boolean awaiting){
        var level=player.serverLevel();long now=level.getGameTime();var center=new ChunkPos(anchor);long key=center.toLong();
        if(lastPresenceTick!=Long.MIN_VALUE&&now-lastPresenceTick<INTERVAL)return presenceChunk==key?presenceDiagnostic:Map.of();
        lastPresenceTick=now;presenceChunk=key;
        var row=new LinkedHashMap<String,Object>();row.put("game_tick",now);row.put("anchor_chunk",List.of(center.x,center.z));
        var section=player.getLastSectionPos();var current=net.minecraft.core.SectionPos.of(player);var view=player.getChunkTrackingView();
        var observer=new LinkedHashMap<String,Object>();observer.put("uuid",player.getUUID().toString());observer.put("position",vector(player.position()));
        observer.put("alive",player.isAlive());observer.put("removed",player.isRemoved());observer.put("spectator",player.isSpectator());
        observer.put("game_mode",player.gameMode.getGameModeForPlayer().name());observer.put("awaiting_native_teleport_ack",awaiting);
        observer.put("last_section",List.of(section.x(),section.y(),section.z()));observer.put("current_section",List.of(current.x(),current.y(),current.z()));
        observer.put("last_section_matches_current",section.asLong()==current.asLong());
        observer.put("camera_uuid",player.getCamera().getUUID().toString());observer.put("camera_is_original_player",player.getCamera()==player);
        observer.put("tracking_view_contains_anchor",view.contains(center.x,center.z));
        if(view instanceof ChunkTrackingView.Positioned positioned){
            observer.put("tracking_view_center",List.of(positioned.center().x,positioned.center().z));observer.put("tracking_view_distance",positioned.viewDistance());
        }else{observer.put("tracking_view_center",List.of());observer.put("tracking_view_distance",-1);}
        row.put("observer",Map.copyOf(observer));
        var map=level.getChunkSource().chunkMap;var manager=((com.huntersandgates.society.mixin.CityEntitySectionsAccessor)(Object)level).hg$entitySections();
        var dependencies=new ArrayList<Map<String,Object>>();
        for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){
            int x=center.x+dx,z=center.z+dz;long chunk=ChunkPos.asLong(x,z);var at=new BlockPos(x*16+8,anchor.getY(),z*16+8);
            var state=new LinkedHashMap<String,Object>();state.put("chunk",List.of(x,z));
            try{state.put("full_chunk_now",level.getChunkSource().getChunkNow(x,z)!=null);}
            catch(RuntimeException error){state.put("full_chunk_now_read_error",error.getClass().getSimpleName());}
            state.put("entities_loaded",level.areEntitiesLoaded(chunk));
            state.put("entity_manager_can_tick",manager.canPositionTick(at));
            state.put("distance_manager_entity_ticking",map.getDistanceManager().inEntityTickingRange(chunk));
            ChunkHolder visible=map.getVisibleChunkIfPresent(chunk);state.put("visible_holder",holderObservation(visible));
            try{var method=ChunkMap.class.getDeclaredMethod("getUpdatingChunkIfPresent",long.class);method.setAccessible(true);
                ChunkHolder updating=(ChunkHolder)method.invoke(map,chunk);state.put("updating_is_visible_object",updating==visible);
                if(updating!=visible)state.put("updating_holder",holderObservation(updating));
            }catch(ReflectiveOperationException error){state.put("updating_holder_read_error",error.getClass().getSimpleName());}
            dependencies.add(Map.copyOf(state));
        }
        row.put("full_dependencies",List.copyOf(dependencies));presenceDiagnostic=Map.copyOf(row);return presenceDiagnostic;
    }
    private static Map<String,Object> holderObservation(ChunkHolder holder){
        if(holder==null)return Map.of("present",false);
        var row=new LinkedHashMap<String,Object>();row.put("present",true);row.put("ticket_level",holder.getTicketLevel());row.put("queue_level",holder.getQueueLevel());
        row.put("ticket_target_full_status",String.valueOf(holder.getFullStatus()));
        row.put("latest_completed_generation_status",diagnosticText(holder::getLatestStatus));
        row.put("persisted_status",diagnosticText(holder::getPersistedStatus));
        row.put("full_future",futureObservation(holder.getFullChunkFuture()));row.put("ticking_future",futureObservation(holder.getTickingChunkFuture()));
        row.put("entity_ticking_future",futureObservation(holder.getEntityTickingChunkFuture()));return Map.copyOf(row);
    }
    private static String diagnosticText(java.util.function.Supplier<?> read){
        try{return String.valueOf(read.get());}catch(RuntimeException error){return "read_error:"+error.getClass().getSimpleName();}
    }
    private static String futureObservation(java.util.concurrent.CompletableFuture<? extends ChunkResult<?>> future){
        if(future==null)return "absent";if(!future.isDone())return "pending";
        try{ChunkResult<?> result=future.getNow(null);return result==null?"completed_null":result.isSuccess()?"completed_success":"completed_unavailable";}
        catch(RuntimeException error){return "completed_exception:"+error.getClass().getSimpleName();}
    }

    /** Initial observation follows an existing original view; production still
     * owns every job assignment, boarding decision and eventual custody witness. */
    private static boolean observableOperator(ServerLevel level,CityLifeState state,TransportState transport,UUID id){
        var worker=state.civilian(id);if(worker==null)return false;
        var body=CityLifeService.transitBody(level,id);
        if(body!=null&&body.level()==level&&body.isAlive()&&!body.isRemoved())return true;
        var ticket=transport==null||worker.trip()==null?null:transport.trip(worker.trip());
        return liveRoadVehicle(level,transport,worker,ticket)!=null;
    }

    /** Passive original-owner trajectory; never sampled faster than the existing
     * municipal interval, and no full trip/driver maps are copied into history. */
    private void observeVehicle(ServerLevel level,CityLifeState.Civilian worker,TransportState.Trip ticket,Entity vehicle){
        long now=level.getGameTime();
        if(vehicle==null||worker==null||ticket==null||lastVehicleTick!=Long.MIN_VALUE&&now-lastVehicleTick<INTERVAL)return;
        lastVehicleTick=now;
        var row=new LinkedHashMap<String,Object>();row.put("game_tick",now);row.put("worker",worker.id().toString());
        row.put("trip",ticket.id().toString());row.put("registration",ticket.vehicle().toString());
        row.put("entity_uuid",vehicle.getUUID().toString());row.put("entity_id",vehicle.getId());row.put("native_ticks",vehicle.tickCount);
        row.put("position",vector(vehicle.position()));row.put("velocity",vector(vehicle.getDeltaMovement()));row.put("on_ground",vehicle.onGround());
        row.put("entity_ticking",level.isPositionEntityTicking(vehicle.blockPosition()));
        row.put("passengers",vehicle.getPassengers().stream().limit(16).map(e->e.getUUID().toString()).toList());
        row.put("native_progress",vehicle.getPersistentData().getDouble("huntersgates_progress"));
        if(vehicleHistory.size()==HISTORY)vehicleHistory.removeFirst();vehicleHistory.add(Map.copyOf(row));
        // The existing bounded, loaded-only native inspection is retained once
        // with its own tick/identity, rather than duplicated in every snapshot.
        vehicleDiagnostic=Map.of("game_tick",now,"entity_uuid",vehicle.getUUID().toString(),"trip",ticket.id().toString(),
                "registration",ticket.vehicle().toString(),"native",RoadTrafficServer.diagnostics(level,ticket.vehicle()));
    }

    private static boolean canWaitOnExistingGround(ServerPlayer player,Entity vehicle){
        var level=player.serverLevel();var at=vehicle.blockPosition();
        if(vehicle.level()!=level||level.getEntity(vehicle.getUUID())!=vehicle||!vehicle.isAlive()||vehicle.isRemoved()
                ||!level.hasChunkAt(at)||!level.areEntitiesLoaded(new ChunkPos(at).toLong())||!level.isPositionEntityTicking(at)
                ||!player.isAlive()||player.isRemoved()||player.gameMode.getGameModeForPlayer()!=GameType.SURVIVAL||player.isPassenger()||!player.onGround()
                ||player.distanceToSqr(vehicle)>=96*96)return false;
        var feet=player.blockPosition();var bounds=player.getBoundingBox();var border=level.getWorldBorder();
        if(feet.getY()<=level.getMinBuildHeight()||bounds.minY<level.getMinBuildHeight()||bounds.maxY>level.getMaxBuildHeight()
                ||bounds.minX<border.getMinX()||bounds.maxX>border.getMaxX()||bounds.minZ<border.getMinZ()||bounds.maxZ>border.getMaxZ())return false;
        // Check the native collision reader's one-block margin first so these
        // support/body/fluid reads cannot request a missing terrain chunk.
        int minX=(((int)Math.floor(bounds.minX-1.0E-7))-1)>>4,maxX=(((int)Math.floor(bounds.maxX+1.0E-7))+1)>>4;
        int minZ=(((int)Math.floor(bounds.minZ-1.0E-7))-1)>>4,maxZ=(((int)Math.floor(bounds.maxZ+1.0E-7))+1)>>4;
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)if(level.getChunkSource().getChunkNow(x,z)==null)return false;
        var terrain=new LoadedGround(level);
        boolean safe=terrain.getBlockState(feet.below()).isFaceSturdy(terrain,feet.below(),net.minecraft.core.Direction.UP)
                &&terrain.noCollision(player,bounds)&&!terrain.containsLiquid(bounds);
        return safe&&terrain.available;
    }

    /** Bounded diagnostics only; no native admission, path request or ticket mutation. */
    private static Map<String,Object> tripObservation(TransportState transport,TransportState.Trip ticket){
        if(transport==null||ticket==null)return Map.of();
        var row=new LinkedHashMap<String,Object>();row.put("id",ticket.id().toString());
        row.put("actor",ticket.actor().id().toString());row.put("actor_kind",ticket.actor().kind().name());
        row.put("status",ticket.status().name());row.put("purpose",ticket.purpose().name());
        row.put("origin",ticket.origin());row.put("destination",ticket.destination());row.put("leg",ticket.leg());
        row.put("current_route",ticket.currentRoute());row.put("elapsed",ticket.elapsed());
        row.put("departure_cycle",ticket.departureCycle());row.put("last_cycle",ticket.lastCycle());
        row.put("paid",ticket.paid());row.put("refundable",ticket.refundable());row.put("materialized",ticket.materialized());
        row.put("vehicle",ticket.vehicle()==null?"":ticket.vehicle().toString());
        var route=transport.route(ticket.currentRoute());
        row.put("route",route==null?Map.of():Map.of("mode",route.mode().name(),"status",route.status().name(),
                "origin",route.origin(),"destination",route.destination(),"distance",route.distance(),"duration",route.duration()));
        return Map.copyOf(row);
    }
    private static Entity liveRoadVehicle(ServerLevel level,TransportState transport,CityLifeState.Civilian worker,TransportState.Trip ticket){
        if(transport==null||worker==null||ticket==null||ticket.terminal()||!ticket.materialized()
                ||!ticket.id().equals(worker.trip())||ticket.actor().kind()!=TransportState.ActorKind.CIVILIAN
                ||!ticket.actor().id().equals(worker.id()))return null;
        var registration=transport.vehicle(ticket.vehicle());
        if(registration==null||registration.status()!=TransportState.VehicleStatus.TRAVELLING)return null;
        var raw=level.getEntity(registration.entityId());
        if(!(raw instanceof io.github.foundationgames.automobility.entity.AutomobileEntity)||!raw.isAlive()||raw.isRemoved()
                ||raw.level()!=level||!raw.getPersistentData().hasUUID(AutomobilityAdapter.VEHICLE_TAG)
                ||!registration.id().equals(raw.getPersistentData().getUUID(AutomobilityAdapter.VEHICLE_TAG))
                ||!raw.getPersistentData().hasUUID(AutomobilityAdapter.TRIP_TAG))return null;
        var primary=transport.trip(raw.getPersistentData().getUUID(AutomobilityAdapter.TRIP_TAG));
        if(primary==null||primary.terminal()||!primary.materialized()||!registration.id().equals(primary.vehicle())
                ||registration.trip()!=null&&!registration.trip().equals(primary.id())
                ||!TransportState.sharedRoad(registration)&&!ticket.id().equals(primary.id()))return null;
        return raw;
    }
    private static Map<String,Object> vehicleObservation(ServerLevel level,TransportState transport,TransportState.Trip ticket,Entity authorized){
        var registration=transport==null||ticket==null||ticket.vehicle()==null?null:transport.vehicle(ticket.vehicle());
        if(registration==null)return Map.of();
        var row=new LinkedHashMap<String,Object>();row.put("id",registration.id().toString());
        row.put("entity_uuid",registration.entityId().toString());row.put("status",registration.status().name());
        row.put("model",registration.model());row.put("trip",registration.trip()==null?"":registration.trip().toString());
        row.put("authorized_anchor",authorized!=null);
        row.put("entity_uuid_known",((com.huntersandgates.society.mixin.CityEntitySectionsAccessor)(Object)level)
                .hg$entitySections().isLoaded(registration.entityId()));
        var entity=level.getEntity(registration.entityId());row.put("native",entityObservation(level,entity));
        if(entity!=null){var tags=entity.getPersistentData();
            row.put("tag_vehicle",tags.hasUUID(AutomobilityAdapter.VEHICLE_TAG)?tags.getUUID(AutomobilityAdapter.VEHICLE_TAG).toString():"");
            row.put("tag_trip",tags.hasUUID(AutomobilityAdapter.TRIP_TAG)?tags.getUUID(AutomobilityAdapter.TRIP_TAG).toString():"");
            row.put("native_progress",tags.getDouble("huntersgates_progress"));row.put("native_stuck",tags.getInt("huntersgates_stuck"));
            row.put("board_until",tags.getLong("huntersgates_board_until"));}
        return Map.copyOf(row);
    }
    /** Observe the already loaded original rider/car only. Do not query
     * another driving decision, allocate tags or alter either ticket/body. */
    private static Map<String,Object> unmatchedCarrierObservation(ServerLevel level,TransportState transport,Entity body){
        var carrier=body==null?null:body.getVehicle();if(carrier==null)return Map.of();
        var row=new LinkedHashMap<String,Object>();row.put("native",entityObservation(level,carrier));
        try{
            var field=Entity.class.getDeclaredField("persistentData");field.setAccessible(true);
            var tags=(net.minecraft.nbt.CompoundTag)field.get(carrier);
            var bodyTags=(net.minecraft.nbt.CompoundTag)field.get(body);
            row.put("body_trip_tag",bodyTags!=null&&bodyTags.hasUUID(AutomobilityAdapter.TRIP_TAG)
                    ?bodyTags.getUUID(AutomobilityAdapter.TRIP_TAG).toString():"");
            if(tags!=null){
                var vehicleId=tags.hasUUID(AutomobilityAdapter.VEHICLE_TAG)?tags.getUUID(AutomobilityAdapter.VEHICLE_TAG):null;
                var tripId=tags.hasUUID(AutomobilityAdapter.TRIP_TAG)?tags.getUUID(AutomobilityAdapter.TRIP_TAG):null;
                row.put("vehicle_tag",vehicleId==null?"":vehicleId.toString());row.put("trip_tag",tripId==null?"":tripId.toString());
                var registration=transport==null||vehicleId==null?null:transport.vehicle(vehicleId);
                row.put("registration",registration==null?Map.of():Map.of("id",registration.id().toString(),
                        "entity",registration.entityId().toString(),"status",registration.status().name(),
                        "trip",registration.trip()==null?"":registration.trip().toString()));
                row.put("ticket",tripObservation(transport,transport==null||tripId==null?null:transport.trip(tripId)));
            }
        }catch(ReflectiveOperationException|RuntimeException failure){row.put("read_failure",failure.getClass().getName());}
        return Map.copyOf(row);
    }
    private static Map<String,Object> entityObservation(ServerLevel level,Entity entity){
        if(entity==null)return Map.of();
        var row=new LinkedHashMap<String,Object>();row.put("uuid",entity.getUUID().toString());row.put("entity_id",entity.getId());
        row.put("type",BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());row.put("alive",entity.isAlive());
        row.put("removed",entity.isRemoved());row.put("position",vector(entity.position()));row.put("loading",loading(level,entity.blockPosition()));
        row.put("passenger",entity.isPassenger());row.put("vehicle",entity.getVehicle()==null?"":entity.getVehicle().getUUID().toString());
        row.put("passenger_count",entity.getPassengers().size());
        row.put("passengers",entity.getPassengers().stream().limit(16).map(e->e.getUUID().toString()).toList());
        if(entity instanceof net.minecraft.world.entity.Mob mob){var path=mob.getNavigation().getPath();
            row.put("navigation_done",mob.getNavigation().isDone());
            row.put("path",path==null?Map.of():Map.of("target",block(path.getTarget()),"can_reach",path.canReach(),
                    "done",path.isDone(),"nodes",path.getNodeCount(),"next_node",path.getNextNodeIndex(),
                    "end",path.getEndNode()==null?List.of():block(path.getEndNode().asBlockPos())));}
        return Map.copyOf(row);
    }
    private static Map<String,Object> loading(ServerLevel level,BlockPos position){
        boolean loaded=level.hasChunkAt(position);
        return Map.of("position",block(position),"chunk_loaded",loaded,
                "entities_loaded",level.areEntitiesLoaded(new ChunkPos(position).toLong()),"entity_ticking",loaded&&level.isPositionEntityTicking(position));
    }
    private static List<Integer> block(BlockPos position){return List.of(position.getX(),position.getY(),position.getZ());}
    private static int managedViewCount(ServerPlayer player){
        try{Field field=CityLifeService.class.getDeclaredField("MATERIALIZED");field.setAccessible(true);
            var servers=(Map<?,?>)field.get(null);var views=servers.get(player.server);
            return views instanceof Set<?> set?set.size():0;
        }catch(ReflectiveOperationException failure){throw new IllegalStateException("Cannot observe original civilian view budget",failure);}
    }
    private static Vec3 standing(ServerLevel level,Vec3 anchor){return standing(level,anchor,Double.POSITIVE_INFINITY,Double.POSITIVE_INFINITY);}
    private static Vec3 standing(ServerLevel level,Vec3 anchor,double closerThanSquared,double closerThanHorizontalSquared){
        var center=BlockPos.containing(anchor);
        for(int radius:new int[]{4,8,12})for(int dx:new int[]{-radius,0,radius})for(int dz:new int[]{-radius,0,radius}){
            if(dx==0&&dz==0)continue;
            for(int dy=3;dy>=-6;dy--){var pos=center.offset(dx,dy,dz);
                Vec3 candidate=Vec3.atBottomCenterOf(pos).add(.0,.05,.0);
                if(candidate.distanceToSqr(anchor)>=closerThanSquared)continue;
                // Native chunk admission is horizontal. Settling onto support
                // must not make this same standing column look closer again.
                if(candidate.subtract(anchor).horizontalDistanceSqr()>=closerThanHorizontalSquared)continue;
                if(!level.hasChunkAt(pos)||!level.hasChunkAt(pos.above())||!level.hasChunkAt(pos.below())||!level.getWorldBorder().isWithinBounds(pos))continue;
                var terrain=new LoadedGround(level);
                if(terrain.getBlockState(pos).getCollisionShape(terrain,pos).isEmpty()&&terrain.getBlockState(pos.above()).getCollisionShape(terrain,pos.above()).isEmpty()
                        &&terrain.getFluidState(pos).isEmpty()&&terrain.getFluidState(pos.above()).isEmpty()
                        &&!terrain.getBlockState(pos.below()).getCollisionShape(terrain,pos.below()).isEmpty()&&terrain.available
                        &&clearOfNativeTraffic(level,new AABB(candidate.x-.3,candidate.y,candidate.z-.3,candidate.x+.3,candidate.y+1.8,candidate.z+.3)))return candidate;
            }
        }
        return null;
    }

    /** Reacquire only loaded supported ground in the original carrier chunk.
     * This moves the disposable observer, never a worker, car or native clock. */
    private static Vec3 sameChunkStanding(ServerLevel level,ServerPlayer player,Entity vehicle){
        var center=vehicle.blockPosition();var chunk=new ChunkPos(center);var border=level.getWorldBorder();
        for(int radius:new int[]{4,8,12})for(int dx:new int[]{-radius,0,radius})for(int dz:new int[]{-radius,0,radius}){
            if(dx==0&&dz==0)continue;
            for(int dy=3;dy>=-6;dy--){
                var pos=center.offset(dx,dy,dz);
                if(!new ChunkPos(pos).equals(chunk)||!level.hasChunkAt(pos)||!border.isWithinBounds(pos))continue;
                var point=Vec3.atBottomCenterOf(pos).add(0,.05,0);var bounds=player.getBoundingBox().move(point.subtract(player.position()));
                if(bounds.minY<level.getMinBuildHeight()||bounds.maxY>level.getMaxBuildHeight()
                        ||bounds.minX<border.getMinX()||bounds.maxX>border.getMaxX()
                        ||bounds.minZ<border.getMinZ()||bounds.maxZ>border.getMaxZ())continue;
                var terrain=new LoadedGround(level);
                if(terrain.getBlockState(pos.below()).isFaceSturdy(terrain,pos.below(),net.minecraft.core.Direction.UP)
                        &&terrain.noCollision(player,bounds)&&!terrain.containsLiquid(bounds)&&terrain.available&&clearOfNativeTraffic(level,bounds))return point;
            }
        }
        return null;
    }
    /** Conservative observer clearance from actual loaded automobile bodies
     * and their forward braking space. This never changes the native driver's
     * collision, pedestrian protection, route or stop decision. */
    private static boolean clearOfNativeTraffic(ServerLevel level,AABB observer){
        // Use the original painted rectangles, including stripe gaps. Standing
        // behind the car can still occupy its protected crosswalk.
        var furniture=com.huntersandgates.transport.roads.RoadFurnitureServer.planFor(level).orElse(null);
        if(furniture!=null)for(var signal:furniture.near(((int)Math.floor(observer.getCenter().x))>>4,((int)Math.floor(observer.getCenter().z))>>4)){
            for(var head:signal.heads()){
                var a=com.huntersandgates.transport.roads.RoadFurniturePlan.offset(signal.junction(),head.approach(),9,-6);
                var b=com.huntersandgates.transport.roads.RoadFurniturePlan.offset(signal.junction(),head.approach(),11,6);
                var crossing=new AABB(Math.min(a.x(),b.x()),signal.groundY()+.5,Math.min(a.z(),b.z()),
                        Math.max(a.x(),b.x())+1,signal.groundY()+5,Math.max(a.z(),b.z())+1);
                if(observer.intersects(crossing))return false;
            }
        }

        for(var car:level.getEntitiesOfClass(io.github.foundationgames.automobility.entity.AutomobileEntity.class,observer.inflate(16))){
            if(car.isRemoved()||!car.isAlive())continue;
            var movement=car.getLookAngle().multiply(1,0,1).normalize().scale(12);
            var bodies=car.hitboxes.stream().filter(h->!h.isRemoved()).map(Entity::getBoundingBox).toList();
            if(bodies.isEmpty())bodies=List.of(car.getBoundingBox());
            for(var body:bodies)if(body.inflate(.5,.1,.5).expandTowards(movement).intersects(observer))return false;
        }
        return true;
    }

    /** Native ground shapes may read neighbors. Every such read stays in
     * completed loaded chunks; any unavailable cell invalidates this candidate. */
    private static final class LoadedGround implements CollisionGetter {
        private final ServerLevel level;
        private boolean available=true;
        LoadedGround(ServerLevel level){this.level=level;}
        private LevelChunk chunk(BlockPos pos){
            if(level.isOutsideBuildHeight(pos)||!level.getWorldBorder().isWithinBounds(pos)){available=false;return null;}
            var chunk=level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
            if(chunk==null)available=false;return chunk;
        }
        @Override public BlockState getBlockState(BlockPos pos){var chunk=chunk(pos);return chunk==null?Blocks.BARRIER.defaultBlockState():chunk.getBlockState(pos);}
        @Override public FluidState getFluidState(BlockPos pos){return getBlockState(pos).getFluidState();}
        @Override public BlockEntity getBlockEntity(BlockPos pos){var chunk=chunk(pos);return chunk==null?null:chunk.getBlockEntities().get(pos);}
        @Override public int getHeight(){return level.getHeight();}
        @Override public int getMinBuildHeight(){return level.getMinBuildHeight();}
        @Override public WorldBorder getWorldBorder(){return level.getWorldBorder();}
        @Override public BlockGetter getChunkForCollisions(int x,int z){return this;}
        @Override public List<VoxelShape> getEntityCollisions(Entity context,AABB box){return level.getEntityCollisions(context,box);}
        boolean containsLiquid(AABB box){
            var min=BlockPos.containing(box.minX,box.minY,box.minZ);
            var max=BlockPos.containing(Math.nextDown(box.maxX),Math.nextDown(box.maxY),Math.nextDown(box.maxZ));
            for(var pos:BlockPos.betweenClosed(min,max))if(!getFluidState(pos).isEmpty())return true;
            return false;
        }
    }
    private void publish(){
        if(plan==null)return;var result=new LinkedHashMap<String,Object>();result.put("schema",1);result.put("policy",POLICY);result.put("phase",phase);result.put("infrastructure",plan.fingerprint());
        result.put("source",facility(source));result.put("supplier",facility(supplier));result.put("shop",facility(shop));result.put("hospital",facility(hospital));
        result.put("residences",residences.stream().map(RenderedMunicipalCommissioning::facility).toList());result.put("original_residents",residents.stream().map(UUID::toString).toList());result.put("original_operators",operators.stream().map(UUID::toString).toList());
        result.put("yard_positions",MunicipalOreYard.cells(supplier).stream().map(c->List.of(c.position().getX(),c.position().getY(),c.position().getZ())).toList());
        result.put("reserve_positions",MunicipalReserveIntake.waterCells(supplier).stream().map(p->List.of(p.getX(),p.getY(),p.getZ())).toList());
        result.put("sample_interval_ticks",INTERVAL);result.put("retained_limit",HISTORY);result.put("observations_total",totalObservations);result.put("observations",List.copyOf(observations));
        result.put("entry",entry);result.put("latest",latest);result.put("witnesses",Map.copyOf(witnesses));result.put("readiness",List.copyOf(ready));result.put("services",Map.copyOf(services));
        result.put("maximum_clean_observed",maximumClean);result.put("observer_relocations",observerMoves);
        result.put("observer_anchor_requests",observerAnchorRequests);
        result.put("observer_follow",followDiagnostic);
        result.put("observer_vehicle_history",List.copyOf(vehicleHistory));
        result.put("observer_reacquisitions",List.copyOf(observerReacquisitions));
        result.put("current_operator_trips",currentOperatorTrips);
        result.put("observer_meter_requests",observerMeterRequests);result.put("observer_supply",supplyDiagnostic);
        var schedule=new LinkedHashMap<String,Object>();schedule.put("policy","native_society_refill_eligibility_v2");schedule.put("native_cycle_ticks",SOCIETY_CYCLE_TICKS);
        schedule.put("stall_timeout_millis",240_000);schedule.put("entry_tick",refillEntry);schedule.put("deadline_tick",refillDeadline);
        schedule.put("first_jobs_tick",refillJobsTick);schedule.put("original_jobs",originalRefillIdentities);schedule.put("eligible_tick",refillEligibleTick);
        schedule.put("progress",List.copyOf(refillProgress));result.put("refill_schedule",Map.copyOf(schedule));
        var movement=new LinkedHashMap<String,Object>();walks.forEach((id,walk)->movement.put(id.toString(),walk.snapshot()));result.put("native_worker_movement",Map.copyOf(movement));published=Map.copyOf(result);
    }
    private static Map<String,Object> facility(InfrastructurePlan.Facility f){return Map.of("id",f.id(),"kind",f.kind().name(),"country",f.countryId(),"city",f.cityId(),"policy",f.templateId(),
            "entrance",List.of(f.entrance().getX(),f.entrance().getY(),f.entrance().getZ()),"bounds",List.of(f.footprint().minX(),f.minimumY(),f.footprint().minZ(),f.footprint().maxX(),f.maximumY(),f.footprint().maxZ()));}
    private static List<Double> vector(Vec3 point){return List.of(point.x,point.y,point.z);}
    private static void require(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
    private static final class Walk {
        private Vec3 previous;private long tick=-1;private int body=-1,nativeTick=-1,segment;
        private double distance,maximumStep;private final List<Map<String,Object>> samples=new ArrayList<>();
        private List<Map<String,Object>> witness=List.of();private double witnessedDistance;
        void observe(long now,Entity entity){
            if(now==tick)return;tick=now;
            boolean ticking=entity.level() instanceof ServerLevel level&&level.isPositionEntityTicking(entity.blockPosition());
            if(entity.isPassenger()||!ticking){
                // Riding or cold-body samples never earn on-foot distance. Breaking
                // continuity also prevents an alighting/rematerialization jump.
                breakContinuity();return;
            }
            int id=entity.getId();Vec3 position=entity.position();
            boolean continuous=previous!=null&&body==id&&entity.tickCount>nativeTick;
            if(!continuous){segment++;if(witness.isEmpty())samples.clear();}
            double step=continuous?previous.distanceTo(position):0;
            if(witness.isEmpty()){
                Vec3 retained=samples.isEmpty()?null:point(samples.getLast());
                if(retained==null||retained.distanceTo(position)>=.5){
                    if(samples.size()==16)samples.removeFirst();
                    samples.add(Map.of("game_tick",now,"entity_id",id,"uuid",entity.getUUID().toString(),"position",vector(position),
                            "passenger",entity.isPassenger(),"vehicle",entity.getVehicle()==null?"":entity.getVehicle().getUUID().toString(),
                            "native_ticks",entity.tickCount,"entity_ticking",ticking,"on_foot_segment",segment));
                    double measured=0;for(int i=1;i<samples.size();i++)measured+=point(samples.get(i-1)).distanceTo(point(samples.get(i)));
                    if(measured>4){witness=List.copyOf(samples);witnessedDistance=measured;}
                }
            }
            distance+=step;maximumStep=Math.max(maximumStep,step);previous=position;body=id;nativeTick=entity.tickCount;
        }
        void interrupt(long now){if(now==tick)return;tick=now;breakContinuity();}
        private void breakContinuity(){previous=null;body=-1;nativeTick=-1;if(witness.isEmpty())samples.clear();}
        boolean witnessed(){return !witness.isEmpty();}
        private static Vec3 point(Map<String,Object> sample){var point=(List<?>)sample.get("position");return new Vec3(((Number)point.get(0)).doubleValue(),((Number)point.get(1)).doubleValue(),((Number)point.get(2)).doubleValue());}
        Map<String,Object> snapshot(){return Map.of("policy","original_native_on_foot_movement_v1","distance",distance,"maximum_step",maximumStep,
                "witness_completed",witnessed(),"witness_distance",witnessedDistance,"samples",witnessed()?witness:List.copyOf(samples));}
    }
}
