package com.huntersandgates.test.client;

import com.google.gson.JsonObject;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.city.ui.CityTerminalAccess;
import com.huntersandgates.citylife.*;
import com.huntersandgates.transport.service.TransportService;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.lang.reflect.Field;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.phys.Vec3;

/** Generated-world observation only. The sole writes move the disposable
 * customer to safe existing ground. Production owns every worker, assignment,
 * inventory, native tick, resource, payment and service transaction. */
final class RenderedMunicipalCommissioning {
    static final String POLICY="original_generated_municipal_commissioning_v1";
    private static final int INTERVAL=20,HISTORY=32;
    private final BooleanSupplier active;
    private InfrastructurePlan plan;
    private InfrastructurePlan.Facility source,supplier,shop,hospital;
    private List<InfrastructurePlan.Facility> residences=List.of();
    private final Set<UUID> residents=new TreeSet<>(),operators=new TreeSet<>();
    private final Map<UUID,Walk> walks=new TreeMap<>();
    private final Map<String,Object> witnesses=new LinkedHashMap<>(),services=new LinkedHashMap<>();
    private final List<Map<String,Object>> observations=new ArrayList<>(),ready=new ArrayList<>();
    private Map<String,Object> entry=Map.of(),latest=Map.of();
    private Map<String,Object> followDiagnostic=Map.of();
    private volatile Map<String,Object> published=Map.of();
    private UUID followed;
    private long lastTick=Long.MIN_VALUE,totalObservations,observerMoves;
    private int maximumClean;
    private String phase="unbound";

    RenderedMunicipalCommissioning(BooleanSupplier active){this.active=active;}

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

    boolean supplied(ServerPlayer player,String name){
        observe(player,false);follow(player);
        if(!available(player,shop)||!available(player,hospital)||!witnesses.keySet().containsAll(
                Set.of("finite_extraction","input_carry","fuel_carry","refill_carry","native_burn","filled_cistern"))
                ||walks.values().stream().noneMatch(Walk::witnessed))return false;
        observe(player,true);require(ready.size()<3,"Municipal readiness observation bound exceeded");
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
            var row=new LinkedHashMap<String,Object>();row.put("id",job.id().toString());row.put("work",job.work().name());
            row.put("complete",job.complete());row.put("cursor",job.cursor());row.put("restored",job.restored());
            row.put("worker",job.repairWorker()==null?"":job.repairWorker().toString());
            var cargo=job.repairCargo();row.put("cargo",cargo==null?Map.of():Map.of("supplier",cargo.supplier(),"carrier",cargo.carrier().toString(),"item",cargo.item(),"cursor",cargo.cursor()));
            repairs.add(Map.copyOf(row));
        }
        require(jobs.size()<=1&&repairs.size()<=32,"Municipal observation exceeded original bounded job owners");
        var workers=new ArrayList<Map<String,Object>>();
        for(var id:operators){var worker=state.civilian(id);if(worker==null)continue;var body=CityLifeService.transitBody(level,id);
            var row=new LinkedHashMap<String,Object>();row.put("id",id.toString());row.put("home",worker.home());row.put("employer",worker.workplace());
            row.put("routine",worker.routine().name());row.put("location",worker.location());row.put("destination",worker.destination());
            row.put("trip",worker.trip()==null?"":worker.trip().toString());row.put("health",worker.health());row.put("gold",worker.gold());
            row.put("last_routine_slot",clock(worker,"lastRoutineSlot"));row.put("last_paid_cycle",clock(worker,"lastPaidCycle"));
            row.put("body",body==null?Map.of():Map.of("uuid",body.getUUID().toString(),"entity_id",body.getId(),"position",vector(body.position()),"alive",body.isAlive()));
            workers.add(Map.copyOf(row));
            if(!entry.isEmpty()&&body!=null&&body.isAlive()&&body.getUUID().equals(id))walks.computeIfAbsent(id,ignored->new Walk()).observe(tick,body.getId(),body.position());
        }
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
    private static Map<String,Object> customer(ServerPlayer player){return Map.of("uuid",player.getUUID().toString(),"game_tick",player.serverLevel().getGameTime(),"gold",PlayerGuildFunds.balance(player),
            "bread",player.getInventory().countItem(Items.BREAD),"health",player.getHealth(),"max_health",player.getMaxHealth(),"alive",player.isAlive(),"spectator",player.isSpectator(),"position",vector(player.position()));}

    private void follow(ServerPlayer player){
        var state=state(player);var wanted=new LinkedHashSet<UUID>();
        for(var raw:MunicipalPlantCustody.write(state)){JsonObject job=raw.getAsJsonObject();if(job.get("facility").getAsString().equals(source.id()))wanted.add(UUID.fromString(job.get("worker").getAsString()));}
        for(var job:state.repairs())if(job.facility().equals(source.id())&&job.repairWorker()!=null)wanted.add(job.repairWorker());
        wanted.retainAll(operators);if(followed==null||!wanted.contains(followed))followed=wanted.stream().findFirst().orElseGet(()->operators.stream().findFirst().orElse(null));
        var worker=followed==null?null:state.civilian(followed);Vec3 anchor=Vec3.atBottomCenterOf(supplier.entrance());
        if(worker!=null){var body=CityLifeService.transitBody(player.serverLevel(),worker.id());
            if(body!=null)anchor=body.position();
            else if(worker.trip()!=null)anchor=TransportService.currentRoadPosition(player.server,worker.trip()).orElse(anchor);
            else anchor=plan.facility(worker.location()).map(f->Vec3.atBottomCenterOf(f.entrance())).orElse(anchor);}
        if(!player.isSpectator()&&player.distanceToSqr(anchor)<20*20)return;
        var point=standing(player.serverLevel(),anchor);
        followDiagnostic=Map.of("worker",followed==null?"":followed.toString(),"trip",worker==null||worker.trip()==null?"":worker.trip().toString(),"anchor",vector(anchor),"loaded_standing_found",point!=null);
        if(point==null){publish();throw new IllegalStateException("No loaded existing ground near the original municipal worker/trip; retained exact observer-anchor diagnostic");}
        player.setGameMode(GameType.SURVIVAL);player.teleportTo(player.serverLevel(),point.x,point.y,point.z,player.getYRot(),0);observerMoves++;
    }
    private static Vec3 standing(ServerLevel level,Vec3 anchor){
        var center=BlockPos.containing(anchor);
        for(int radius:new int[]{4,8,12})for(int dx:new int[]{-radius,0,radius})for(int dz:new int[]{-radius,0,radius}){
            if(dx==0&&dz==0)continue;
            for(int dy=3;dy>=-6;dy--){var pos=center.offset(dx,dy,dz);
                if(!level.hasChunkAt(pos)||!level.hasChunkAt(pos.above())||!level.hasChunkAt(pos.below())||!level.getWorldBorder().isWithinBounds(pos))continue;
                if(level.getBlockState(pos).getCollisionShape(level,pos).isEmpty()&&level.getBlockState(pos.above()).getCollisionShape(level,pos.above()).isEmpty()
                        &&level.getFluidState(pos).isEmpty()&&level.getFluidState(pos.above()).isEmpty()
                        &&!level.getBlockState(pos.below()).getCollisionShape(level,pos.below()).isEmpty())return Vec3.atBottomCenterOf(pos).add(.0,.05,.0);
            }
        }
        return null;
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
        result.put("observer_follow",followDiagnostic);
        var movement=new LinkedHashMap<String,Object>();walks.forEach((id,walk)->movement.put(id.toString(),walk.snapshot()));result.put("native_worker_movement",Map.copyOf(movement));published=Map.copyOf(result);
    }
    private static Map<String,Object> facility(InfrastructurePlan.Facility f){return Map.of("id",f.id(),"kind",f.kind().name(),"country",f.countryId(),"city",f.cityId(),"policy",f.templateId(),
            "entrance",List.of(f.entrance().getX(),f.entrance().getY(),f.entrance().getZ()),"bounds",List.of(f.footprint().minX(),f.minimumY(),f.footprint().minZ(),f.footprint().maxX(),f.maximumY(),f.footprint().maxZ()));}
    private static List<Double> vector(Vec3 point){return List.of(point.x,point.y,point.z);}
    private static void require(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
    private static final class Walk {
        private Vec3 previous;private long tick=-1;private int body=-1;private double distance,maximumStep;private final List<Map<String,Object>> samples=new ArrayList<>();
        private List<Map<String,Object>> witness=List.of();private double witnessedDistance;
        void observe(long now,int entity,Vec3 position){
            if(now==tick)return;double step=previous!=null&&body==entity?previous.distanceTo(position):0;
            if(witness.isEmpty()){
                if(body!=entity)samples.clear();
                Vec3 retained=samples.isEmpty()?null:point(samples.getLast());
                if(retained==null||retained.distanceTo(position)>=.5){
                    if(samples.size()==16)samples.removeFirst();samples.add(Map.of("game_tick",now,"entity_id",entity,"position",vector(position)));
                    double measured=0;for(int i=1;i<samples.size();i++)measured+=point(samples.get(i-1)).distanceTo(point(samples.get(i)));
                    if(measured>4){witness=List.copyOf(samples);witnessedDistance=measured;}
                }
            }
            distance+=step;maximumStep=Math.max(maximumStep,step);previous=position;body=entity;tick=now;
        }
        boolean witnessed(){return !witness.isEmpty();}
        private static Vec3 point(Map<String,Object> sample){var point=(List<?>)sample.get("position");return new Vec3(((Number)point.get(0)).doubleValue(),((Number)point.get(1)).doubleValue(),((Number)point.get(2)).doubleValue());}
        Map<String,Object> snapshot(){return Map.of("distance",distance,"maximum_step",maximumStep,"witness_completed",witnessed(),"witness_distance",witnessedDistance,"samples",witnessed()?witness:List.copyOf(samples));}
    }
}
