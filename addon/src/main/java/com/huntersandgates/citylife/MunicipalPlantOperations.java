package com.huntersandgates.citylife;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.MunicipalPlantFixtures;
import com.huntersandgates.city.infrastructure.MunicipalPowerFixtures;
import com.huntersandgates.city.infrastructure.MunicipalWaterFixtures;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.tournament.TournamentService;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;

/** Local plant work belongs to the existing CityLife worker, account and save.
 * Actual inventory extraction creates the one retained cargo; native attendance
 * and insertion settle it. Minecraft alone burns fuel and executes recipes. */
public final class MunicipalPlantOperations {
    public static final int MAX_JOBS=32*9, BATCH=8;
    public enum Work { INPUT, FUEL, OUTPUT, FILTER }
    public enum Phase { PICKUP, CARRY, RETURN, HOLD }
    // Registry names keep the Society codec usable without a bootstrapped game.
    private static final List<String> INPUTS=List.of("minecraft:oak_log","minecraft:cobblestone",
            "minecraft:sand","minecraft:raw_iron","minecraft:raw_copper");
    private static final Set<String> OUTPUTS=Set.of("minecraft:charcoal","minecraft:stone",
            "minecraft:glass","minecraft:iron_ingot","minecraft:copper_ingot");
    private static final List<String> FUELS=List.of("minecraft:coal","minecraft:charcoal");

    /** One finite plain stack, carried by the same civilian identity as its
     * native trip. HOLD contains no reusable cargo: a callback changed an owner
     * during a native write and its disposition requires inspection. */
    public static final class Job {
        final String facility,supplier,item;
        final UUID worker;
        final Work work;
        final int bank;
        Phase phase;
        int count;
        transient boolean writing;
        transient long lastActionTick=Long.MIN_VALUE;
        private Job(String facility,String supplier,UUID worker,Work work,int bank,String item,Phase phase,int count){
            this.facility=key(facility);this.supplier=key(supplier);this.worker=Objects.requireNonNull(worker);
            this.work=Objects.requireNonNull(work);this.bank=bank;this.item=Objects.requireNonNull(item);
            this.phase=Objects.requireNonNull(phase);this.count=count;
            if(!supported(work,item)||work==Work.FILTER&&bank!=-1||work!=Work.FILTER&&(bank<0||bank>=MunicipalPowerFixtures.FEEDS)
                    ||count<0||count>(work==Work.FUEL?1:BATCH)
                    ||((phase==Phase.CARRY||phase==Phase.RETURN)!=(count>0)))throw invalid();
            if(work==Work.OUTPUT&&!facility.equals(supplier))throw invalid();
        }
        public String facility(){return facility;}public String supplier(){return supplier;}
        public UUID worker(){return worker;}public Work work(){return work;}public int bank(){return bank;}
        public String item(){return item;}public Phase phase(){return phase;}public int count(){return count;}
    }
    private record Endpoint(InfrastructurePlan.Facility facility,BlockPos position,Container inventory){}
    private record Candidate(Work work,int bank,String item,String supplier){}
    private MunicipalPlantOperations(){}

    private static IllegalArgumentException invalid(){return new IllegalArgumentException("Invalid municipal plant custody");}
    private static String key(String value){if(value==null||value.isBlank()||value.length()>128)throw invalid();return value;}
    private static boolean supported(Work work,String item){return switch(work){
        case INPUT->INPUTS.contains(item);case FUEL->FUELS.contains(item);case OUTPUT->OUTPUTS.contains(item);
        case FILTER->"minecraft:charcoal".equals(item);};}
    private static String output(String raw){return switch(raw){
        case "minecraft:oak_log"->"minecraft:charcoal";case "minecraft:cobblestone"->"minecraft:stone";
        case "minecraft:sand"->"minecraft:glass";case "minecraft:raw_iron"->"minecraft:iron_ingot";
        case "minecraft:raw_copper"->"minecraft:copper_ingot";default->"";};}
    private static Item item(String id){return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));}
    private static String id(ItemStack stack){return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();}
    private static boolean plain(ItemStack stack){return stack.isEmpty()||stack.getCount()>0&&stack.getCount()<=stack.getMaxStackSize()
            &&MunicipalRepairSupply.matches(stack,stack.getItem());}

    public static JsonArray write(CityLifeState state){
        var rows=new JsonArray();
        for(var job:state.plantOperations.values()){
            var row=new JsonObject();row.addProperty("facility",job.facility);row.addProperty("supplier",job.supplier);
            row.addProperty("worker",job.worker.toString());row.addProperty("work",job.work.name());row.addProperty("bank",job.bank);
            row.addProperty("item",job.item);row.addProperty("phase",job.phase.name());row.addProperty("count",job.count);rows.add(row);
        }
        return rows;
    }
    static void read(CityLifeState state,JsonArray rows){
        if(rows==null||rows.size()>MAX_JOBS)throw invalid();
        var workers=new HashSet<UUID>();
        for(var raw:rows){
            if(!raw.isJsonObject())throw invalid();var row=raw.getAsJsonObject();
            if(!row.keySet().equals(Set.of("facility","supplier","worker","work","bank","item","phase","count")))throw invalid();
            Job job;
            try{job=new Job(text(row,"facility"),text(row,"supplier"),UUID.fromString(text(row,"worker")),
                    Work.valueOf(text(row,"work")),number(row,"bank"),text(row,"item"),Phase.valueOf(text(row,"phase")),number(row,"count"));}
            catch(RuntimeException malformed){throw invalid();}
            if(job.phase!=Phase.HOLD&&!workers.add(job.worker)||state.plantOperations.putIfAbsent(job.facility,job)!=null)throw invalid();
        }
    }
    private static String text(JsonObject row,String field){
        var value=row.get(field);if(value==null||!value.isJsonPrimitive()||!value.getAsJsonPrimitive().isString())throw invalid();
        return key(value.getAsString());
    }
    private static int number(JsonObject row,String field){
        var value=row.get(field);if(value==null||!value.isJsonPrimitive()||!value.getAsJsonPrimitive().isNumber())throw invalid();
        return new BigDecimal(value.getAsString()).intValueExact();
    }
    /** Structural save validation deliberately does not grant physical readiness
     * or require a living/on-duty worker. Interrupted cargo remains retained. */
    static void validate(CityLifeState state){
        if(state.plantOperations.size()>MAX_JOBS)throw invalid();
        var workers=new HashSet<UUID>();var sites=new HashSet<String>();
        for(var entry:state.plantOperations.entrySet()){
            var job=entry.getValue();var plant=state.property(job.facility);var source=state.property(job.supplier);
            var worker=state.civilian(job.worker);
            if(!entry.getKey().equals(job.facility)||job.phase!=Phase.HOLD&&!workers.add(job.worker)||plant==null||!plant.kind.equals("GOVERNMENT")
                    ||source==null||plant.country!=source.country||plant.city!=source.city
                    ||!sites.add(plant.country+":"+plant.city)||worker==null||worker.country!=plant.country||worker.city!=plant.city
                    ||!job.facility.equals(job.supplier)&&!source.kind.equals("WORKSHOP")
                    ||job.phase!=Phase.HOLD&&(state.repairs.values().stream().anyMatch(r->job.worker.equals(r.repairWorker)
                        ||r.repairCargo!=null&&job.worker.equals(r.repairCargo.carrier()))
                    ||CityDevelopment.assigned(state,worker)))throw invalid();
        }
    }
    public static boolean assigned(CityLifeState state,Civilian worker){return worker!=null&&state.plantOperations.values().stream()
            .anyMatch(job->(job.phase!=Phase.HOLD||job.writing)&&job.worker.equals(worker.id));}
    static boolean holdsProperty(CityLifeState state,String facility){return state.plantOperations.values().stream()
            .anyMatch(job->(job.phase!=Phase.HOLD||job.writing)&&(job.facility.equals(facility)||job.supplier.equals(facility)
                ||state.civilian(job.worker)!=null&&facility.equals(state.civilian(job.worker).workplace)));}
    private static Job assignedJob(CityLifeState state,Civilian worker){
        if(worker==null)return null;
        return state.plantOperations.values().stream().filter(job->(job.phase!=Phase.HOLD||job.writing)&&job.worker.equals(worker.id)).findFirst().orElse(null);
    }
    private static boolean current(ServerLevel level,CityLifeState state,InfrastructurePlan plan){
        return level.getServer().isSameThread()&&level==level.getServer().overworld()
                &&MunicipalPowerService.bound(state,plan)&&CityLifeService.state(level.getServer())==state
                &&InfrastructureServer.planFor(level).orElse(null)==plan;
    }
    private static InfrastructurePlan.Facility plant(ServerLevel level,CityLifeState state,InfrastructurePlan plan,String id){
        if(!current(level,state,plan))return null;var f=plan.facility(id).orElse(null);
        return f!=null&&f.kind()==FacilityKind.GOVERNMENT&&f.municipalOperatingUtilities()
                &&MunicipalPowerService.commissioned(level,state,f)?f:null;
    }
    private static boolean writable(ServerLevel level,BlockPos pos){
        if(!level.hasChunkAt(pos)||!level.getWorldBorder().isWithinBounds(pos)||level.isOutsideBuildHeight(pos)
                ||TrainingService.blocksAt(level,pos)||TournamentService.protectedBlock(level,pos))return false;
        for(int x:new int[]{-2,0,2})for(int z:new int[]{-2,0,2})if(!level.hasChunkAt(pos.offset(x,0,z)))return false;
        return true;
    }
    private static Endpoint stock(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility f){
        if(f==null||!writable(level,MunicipalRepairSupply.locker(f)))return null;
        var barrel=MunicipalRepairSupply.storage(level,state,f);
        return barrel==null||!plainContainer(level,barrel)?null:new Endpoint(f,MunicipalRepairSupply.locker(f),barrel);
    }
    /** Check metadata before reading slots, so loot-bearing containers are
     * neither opened nor unpacked by municipal automation. Native recipe and
     * burn fields remain entirely owned by the ordinary furnace. */
    static boolean plainContainer(ServerLevel level,BlockEntity be){
        if(be==null||be.isRemoved()||!level.hasChunkAt(be.getBlockPos())
                ||level.getBlockEntity(be.getBlockPos())!=be)return false;
        var tag=be.saveWithoutMetadata(level.registryAccess());
        return !tag.contains("CustomName")&&!tag.contains("Lock")&&!tag.contains("LootTable")&&!tag.contains("LootTableSeed")
                &&(!tag.contains("components")||tag.getCompound("components").isEmpty())
                &&!be.isRemoved()&&level.getBlockEntity(be.getBlockPos())==be;
    }
    private static Endpoint furnace(ServerLevel level,InfrastructurePlan.Facility plant,int bank){
        if(plant==null||bank<0||bank>=MunicipalPowerFixtures.FEEDS)return null;
        var pos=MunicipalPlantFixtures.furnace(plant,bank);
        if(!writable(level,pos)||!level.isPositionEntityTicking(pos)||!level.getBlockState(pos).is(Blocks.FURNACE)
                ||MunicipalPowerFixtures.cells(plant).stream().filter(c->c.bit()==bank)
                    .anyMatch(c->!level.hasChunkAt(c.position())||!MunicipalPowerFixtures.intact(level.getBlockState(c.position()),c.block())))return null;
        return level.getBlockEntity(pos) instanceof FurnaceBlockEntity machine&&plainContainer(level,machine)?new Endpoint(plant,pos,machine):null;
    }
    private static Endpoint filter(ServerLevel level,InfrastructurePlan.Facility plant){
        if(plant==null)return null;var pos=MunicipalWaterFixtures.filterStorage(plant);
        return writable(level,pos)&&level.getBlockState(pos).is(Blocks.BARREL)
                &&level.getBlockEntity(pos) instanceof BarrelBlockEntity barrel&&plainContainer(level,barrel)?new Endpoint(plant,pos,barrel):null;
    }
    private static Endpoint supplier(ServerLevel level,CityLifeState state,InfrastructurePlan plan,Job job){
        var civic=plant(level,state,plan,job.facility);if(civic==null)return null;
        if(job.facility.equals(job.supplier))return stock(level,state,civic);
        var source=plan.repairSupplierAt(civic.site()).filter(f->f.id().equals(job.supplier)).orElse(null);
        return stock(level,state,source);
    }
    private static Endpoint origin(ServerLevel level,CityLifeState state,InfrastructurePlan plan,Job job){
        return job.work==Work.OUTPUT?furnace(level,plant(level,state,plan,job.facility),job.bank):supplier(level,state,plan,job);
    }
    private static Endpoint destination(ServerLevel level,CityLifeState state,InfrastructurePlan plan,Job job){
        var civic=plant(level,state,plan,job.facility);
        return switch(job.work){case OUTPUT->stock(level,state,civic);case FILTER->filter(level,civic);
            case INPUT,FUEL->furnace(level,civic,job.bank);};
    }
    private static boolean sameEndpoint(ServerLevel level,Endpoint endpoint){
        return endpoint!=null&&writable(level,endpoint.position)&&endpoint.inventory instanceof BlockEntity be
                &&!be.isRemoved()&&level.getBlockEntity(endpoint.position)==be&&plainContainer(level,be);
    }
    private static List<ItemStack> snapshot(Container inventory){
        var result=new ArrayList<ItemStack>();for(int i=0;i<inventory.getContainerSize();i++)result.add(inventory.getItem(i).copy());return result;
    }
    private static boolean same(Container inventory,List<ItemStack> before){
        if(inventory.getContainerSize()!=before.size())return false;
        for(int i=0;i<before.size();i++)if(!ItemStack.matches(inventory.getItem(i),before.get(i)))return false;
        return true;
    }
    private static int count(Container inventory,String item){int n=0;for(var stack:snapshot(inventory))
        if(MunicipalRepairSupply.matches(stack,item(item)))n+=stack.getCount();return n;}
    private static boolean recipe(ServerLevel level,String raw){
        if(!INPUTS.contains(raw))return false;
        var input=new SingleRecipeInput(new ItemStack(item(raw)));
        var holder=level.getServer().getRecipeManager().getRecipeFor(RecipeType.SMELTING,input,level).orElse(null);
        if(holder==null)return false;var recipe=holder.value();
        return recipe.matches(input,level)&&recipe.getCookingTime()>0
                &&ItemStack.matches(recipe.assemble(input,level.registryAccess()),new ItemStack(item(output(raw))))
                &&recipe.getRemainingItems(input).stream().allMatch(ItemStack::isEmpty);
    }
    private static boolean fuel(ServerLevel level,String item){return FUELS.contains(item)
            &&new ItemStack(item(item)).getBurnTime(RecipeType.SMELTING)>0;}
    private static boolean machine(ServerLevel level,Endpoint endpoint){
        if(endpoint==null||!(endpoint.inventory instanceof FurnaceBlockEntity))return false;
        var before=snapshot(endpoint.inventory);if(before.size()!=3||before.stream().anyMatch(s->!plain(s)))return false;
        var input=before.get(0);var fuel=before.get(1);var output=before.get(2);
        boolean admitted=(input.isEmpty()||INPUTS.contains(id(input))&&recipe(level,id(input)))
                &&(fuel.isEmpty()||fuel(level,id(fuel)))&&(output.isEmpty()||OUTPUTS.contains(id(output)))
                &&(input.isEmpty()||output.isEmpty()||output(id(input)).equals(id(output)));
        return admitted&&sameEndpoint(level,endpoint)&&same(endpoint.inventory,before);
    }
    private static boolean employer(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility civic,Business company){
        if(company==null||company.job!=CityLifeState.Job.ENGINEER)return false;var property=state.property(company.facility);
        return property!=null&&property.kind.equals("WORKSHOP")&&property.country==civic.countryId()&&property.city==civic.cityId()
                &&property.owner.kind()!=OwnerKind.PLAYER&&!property.locked&&property.renter==null
                &&InfrastructureServer.isReady(level,company.facility);
    }
    private static boolean eligible(CityLifeState state,Civilian worker,Business company){
        return worker!=null&&company!=null&&state.civilian(worker.id)==worker&&state.business(company.facility)==company
                &&worker.job==CityLifeState.Job.ENGINEER&&worker.health>=16&&worker.recoveryUntil<0
                &&company.employees.contains(worker.id)&&company.facility.equals(worker.workplace)
                &&(worker.routine==Routine.WORKING||worker.routine==Routine.COMMUTING)
                &&CityRepairCrew.incidentFree(state,worker)&&!CityDevelopment.assigned(state,worker)
                &&state.repairs.values().stream().noneMatch(r->worker.id.equals(r.repairWorker))
                &&CityRepairProcurement.carriedJob(state,worker)==null;
    }
    private static boolean valid(ServerLevel level,CityLifeState state,InfrastructurePlan plan,Job job,Civilian worker){
        var civic=plant(level,state,plan,job.facility);var company=worker==null?null:state.business(worker.workplace);
        return civic!=null&&state.plantOperations.get(job.facility)==job&&worker!=null&&worker.id.equals(job.worker)
                &&employer(level,state,civic,company)&&eligible(state,worker,company)&&supplierAuthorized(level,state,plan,job,civic);
    }
    private static boolean supplierAuthorized(ServerLevel level,CityLifeState state,InfrastructurePlan plan,Job job,InfrastructurePlan.Facility civic){
        if(job.facility.equals(job.supplier))return true;
        var source=plan.repairSupplierAt(civic.site()).filter(f->f.id().equals(job.supplier)).orElse(null);
        var property=state.property(job.supplier);var company=state.business(job.supplier);
        return source!=null&&property!=null&&company!=null&&property.kind.equals("WORKSHOP")
                &&property.country==civic.countryId()&&property.city==civic.cityId()
                &&property.owner.equals(Owner.publicOwner(property.country))&&!property.locked&&property.renter==null
                &&InfrastructureServer.isReady(level,source.id());
    }
    private static long price(Job job,int amount){return job.facility.equals(job.supplier)?0:RepairMaterialPolicy.price(job.item)*amount;}
    private static boolean payable(ServerLevel level,CityLifeState state,Job job,Civilian worker,int amount){
        var plant=state.property(job.facility);var company=worker==null?null:state.business(worker.workplace);
        if(plant==null||company==null||amount<1)return false;
        long price=price(job,amount);var seller=job.facility.equals(job.supplier)?null:state.business(job.supplier);
        if(!job.facility.equals(job.supplier)&&(price<=0||seller==null||seller.totalSales>Long.MAX_VALUE-price))return false;
        long wage=CityLifeService.cycle(level.getServer())<=worker.lastPaidCycle?0:
                Math.min(CityLifeState.wage(worker.job),Math.min(company.cash+1+(seller==company?price:0),CityLifeState.MAX_MONEY-worker.gold));
        return state.publicBalance(plant.country)>=price+1&&company.cash<=CityLifeState.MAX_MONEY-1-(seller==company?price:0)
                &&(seller==null||seller==company||seller.cash<=CityLifeState.MAX_MONEY-price)&&company.totalWages<=Long.MAX_VALUE-wage;
    }
    private static void pay(ServerLevel level,CityLifeState state,Job job,Civilian worker,int amount){
        var property=state.property(job.facility);var company=state.business(worker.workplace);long price=price(job,amount);
        state.publicFunds.put(property.country,state.publicBalance(property.country)-price-1);company.cash++;
        if(price>0){var seller=state.business(job.supplier);seller.cash+=price;seller.totalSales+=price;}
        state.payWork(worker.id,CityLifeService.cycle(level.getServer()));
    }
    private static void changed(ServerLevel level,CityLifeState state){state.changed();SocietyServices.changed(level.getServer());}
    private static void finish(ServerLevel level,CityLifeState state,Job job){
        finish(level,state,job,false);
    }
    private static void finish(ServerLevel level,CityLifeState state,Job job,boolean completed){
        if(state.plantOperations.remove(job.facility,job)){
            var worker=state.civilian(job.worker);
            if(worker!=null&&(job.phase!=Phase.HOLD||job.writing)){if(worker.trip==null&&(worker.destination.equals(job.facility)||worker.destination.equals(job.supplier)))worker.destination="";
                // A confirmed local handoff releases this job, not the
                // employee's current shift. Preserve the original slot so a
                // later native schedule boundary still owns ordinary travel.
                if(!completed)worker.lastRoutineSlot=-1;}
            changed(level,state);
        }
    }
    private static String fromStock(ServerLevel level,CityLifeState state,InfrastructurePlan plan,InfrastructurePlan.Facility civic,String item){
        var local=stock(level,state,civic);if(local!=null&&count(local.inventory,item)>0)return civic.id();
        var workshop=plan.repairSupplierAt(civic.site()).orElse(null);var source=stock(level,state,workshop);
        if(source==null)return null;
        return count(source.inventory,item)>0||MunicipalRawSupply.plantTask(level,state,workshop,item)!=null?workshop.id():null;
    }
    private static Candidate candidate(ServerLevel level,CityLifeState state,InfrastructurePlan plan,InfrastructurePlan.Facility civic){
        var local=stock(level,state,civic);if(local==null)return null;
        // Collected output frees the actual machine before another batch is loaded.
        for(int bank=0;bank<MunicipalPowerFixtures.FEEDS;bank++){
            var machine=furnace(level,civic,bank);if(!machine(level,machine))continue;
            var result=machine.inventory.getItem(2);
            if(!result.isEmpty()&&receiveSlot(local.inventory,result,-1)>=0)return new Candidate(Work.OUTPUT,bank,id(result),civic.id());
        }
        // Filter work precedes recurring fuel/input batches so a continuously
        // supplied furnace cannot starve treatment of its available charcoal.
        var filter=filter(level,civic);
        if(filter!=null&&count(filter.inventory,"minecraft:charcoal")<BATCH
                &&receiveSlot(filter.inventory,new ItemStack(Items.CHARCOAL),-1)>=0){
            var source=fromStock(level,state,plan,civic,"minecraft:charcoal");
            if(source!=null)return new Candidate(Work.FILTER,-1,"minecraft:charcoal",source);
        }
        // Fuel any already loaded bank before queuing another input batch.
        // Empty cold banks receive inputs before a still-burning bank refills.
        int rotation=(int)Math.floorMod(level.getGameTime()/20,MunicipalPowerFixtures.FEEDS);
        var banks=new ArrayList<Integer>();for(int i=0;i<MunicipalPowerFixtures.FEEDS;i++)banks.add((rotation+i)%MunicipalPowerFixtures.FEEDS);
        banks.sort(Comparator.comparingInt(bank->MunicipalGeneration.burning(level,MunicipalPlantFixtures.furnace(civic,bank))?1:0));
        for(int bank:banks){
            var machine=furnace(level,civic,bank);if(!machine(level,machine))continue;
            var input=machine.inventory.getItem(0);var fuel=machine.inventory.getItem(1);var result=machine.inventory.getItem(2);
            if(!input.isEmpty()&&fuel.isEmpty()&&!MunicipalGeneration.burning(level,machine.position)
                    &&(result.isEmpty()||result.getCount()<result.getMaxStackSize())){
                for(var item:FUELS){var source=fromStock(level,state,plan,civic,item);
                    if(source!=null&&fuel(level,item))return new Candidate(Work.FUEL,bank,item,source);}
            }
        }
        for(int bank:banks){
            var machine=furnace(level,civic,bank);if(!machine(level,machine))continue;
            var input=machine.inventory.getItem(0);var result=machine.inventory.getItem(2);
            if(!input.isEmpty()||!result.isEmpty())continue;
            for(var item:INPUTS){var source=fromStock(level,state,plan,civic,item);
                if(source!=null&&recipe(level,item))return new Candidate(Work.INPUT,bank,item,source);}
        }
        return null;
    }
    private static boolean higherPriority(ServerLevel level,CityLifeState state,InfrastructurePlan plan,InfrastructurePlan.Facility civic){
        for(var job:state.repairs.values()){
            if(job.complete()||job.writing||job.repairWorker!=null)continue;
            var f=plan.facility(job.facility).orElse(null);var property=state.property(job.facility);
            if(f==null||!f.site().equals(civic.site())||property==null||!property.owner.equals(Owner.publicOwner(property.country))
                    ||property.locked||property.renter!=null||!InfrastructureServer.isReady(level,f.id()))continue;
            var target=MunicipalRepairSelection.current(f,job);
            if(target==null||!level.hasChunkAt(target.position())||!MunicipalRepairSelection.ready(level,f,job))continue;
            var required=job.work==RepairWork.WATER_REFILL
                    ?MunicipalWaterMaintenance.required(f,target.position())&&MunicipalWaterMaintenance.needsWater(level.getBlockState(target.position()))
                        ?new MunicipalRepairSupply.Required(Items.WATER_BUCKET,MunicipalWaterMaintenance.filled()):null
                    :target.required();
            if(required==null||job.work!=RepairWork.WATER_REFILL
                    &&(target.unit()==null||!MunicipalRepairUnit.needsWork(level,target.unit())||MunicipalRepairUnit.blocked(level,f,target.unit())!=null))continue;
            var local=MunicipalRepairSupply.storage(level,state,f);
            if(local!=null&&count(local,BuiltInRegistries.ITEM.getKey(required.item()).toString())>=required.count())return true;
            var demand=CityRepairProcurement.destination(level,state,job);var source=CityRepairProcurement.supplier(level,state,demand);
            var stock=source==null?null:MunicipalRepairSupply.storage(level,state,source);
            if(demand!=null&&stock!=null&&CityRepairProcurement.payable(level,state,demand,source)
                    &&(count(stock,demand.item())>0||MunicipalRepairProduction.available(level,state,source,demand.item())
                        ||MunicipalRawSupply.task(level,state,source,demand.item())!=null))return true;
        }
        var project=state.development;var source=plan.repairSupplierAt(civic.site()).orElse(null);
        if(project!=null&&!project.commissioned&&project.worker==null&&source!=null&&source.id().equals(project.supplier)){
            var product=MunicipalRepairProduction.developmentProduct(level,state,project,source);
            return product!=null&&(MunicipalRepairProduction.available(level,state,source,product)
                    ||MunicipalRawSupply.task(level,state,source,product)!=null);
        }
        return false;
    }
    private static void yieldForPriority(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility civic){
        // Existing repair/development attendance may require the workshop.
        // Let the ordinary travel owner return one idle local engineer only
        // when actual actionable work has priority over another plant job.
        var worker=state.civilians.values().stream().filter(c->!assigned(state,c)&&eligible(state,c,state.business(c.workplace))
                &&employer(level,state,civic,state.business(c.workplace))&&c.trip==null&&c.destination.isEmpty()
                &&c.routine==Routine.WORKING&&c.location.equals(civic.id())&&!c.location.equals(c.workplace))
                .min(Comparator.comparing(Civilian::id)).orElse(null);
        if(worker!=null&&worker.lastRoutineSlot!=-1){worker.lastRoutineSlot=-1;changed(level,state);}
    }
    /** At most one current operator per admitted civic plant. No absent native
     * body is moved and no route, resource, stock or worker is manufactured. */
    public static void advance(ServerLevel level,CityLifeState state,InfrastructurePlan plan,long cycle){
        if(!current(level,state,plan)||state.reconstructionCommit||cycle!=CityLifeService.cycle(level.getServer()))return;
        state.reconstructionCommit=true;
        try{
            var plants=plan.allPowerFacilities().stream().filter(f->f.kind()==FacilityKind.GOVERNMENT&&f.municipalOperatingUtilities()).toList();
            if(plants.isEmpty())return;
            // The original server time rotates this bounded observation; it
            // is not another saved clock or a grant of offline work.
            int first=(int)Math.floorMod(Math.floorDiv(level.getGameTime(),20)*8,plants.size());
            for(int offset=0;offset<Math.min(8,plants.size());offset++){
                var civic=plants.get((first+offset)%plants.size());var held=state.plantOperations.get(civic.id());
                // Unknown writes retire reusable cargo and release the employee.
                // A later pass reopens only after observing both native owners;
                // no refund or work fee is inferred from that inspection.
                if(held!=null&&held.phase==Phase.HOLD){
                    var from=origin(level,state,plan,held);var to=destination(level,state,plan,held);
                    if(sameEndpoint(level,from)&&sameEndpoint(level,to)
                            &&(!(from.inventory instanceof FurnaceBlockEntity)||machine(level,from))
                            &&(!(to.inventory instanceof FurnaceBlockEntity)||machine(level,to)))finish(level,state,held);
                }
                if(state.plantOperations.containsKey(civic.id())||state.plantOperations.size()>=MAX_JOBS
                        ||plant(level,state,plan,civic.id())!=civic)continue;
                if(higherPriority(level,state,plan,civic)){yieldForPriority(level,state,civic);continue;}
                var task=candidate(level,state,plan,civic);if(task==null||!current(level,state,plan))continue;
                var worker=state.civilians.values().stream().filter(c->!assigned(state,c)&&eligible(state,c,state.business(c.workplace))
                        &&employer(level,state,civic,state.business(c.workplace))&&c.trip==null&&c.destination.isEmpty()
                        // Held cargo may finish after a native shift boundary;
                        // a fresh duty must wait for the ordinary scheduler.
                        &&c.lastRoutineSlot==level.getGameTime()/6_000
                        &&c.routine==Routine.WORKING&&(c.location.equals(c.workplace)||c.location.equals(civic.id())))
                        .min(Comparator.comparing(Civilian::id)).orElse(null);
                if(worker==null)continue;
                var job=new Job(civic.id(),task.supplier,worker.id,task.work,task.bank,task.item,Phase.PICKUP,0);
                if(!payable(level,state,job,worker,1))continue;
                state.plantOperations.put(civic.id(),job);changed(level,state);
            }
        }finally{state.reconstructionCommit=false;}
    }
    private static String route(Job job){return job.phase==Phase.PICKUP||job.phase==Phase.RETURN?job.supplier:job.facility;}
    private static boolean settled(Civilian worker,String facility){return worker.trip==null&&worker.destination.isEmpty()
            &&worker.routine==Routine.WORKING&&worker.location.equals(facility);}
    public static boolean duty(ServerLevel level,CityLifeState state,Civilian worker){
        var job=assignedJob(state,worker);if(job==null)return false;
        if(state.reconstructionCommit||job.writing)return true;
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!valid(level,state,plan,job,worker)){
            if(job.count==0){finish(level,state,job);return false;}
            // Invalid ownership or a dead/recovering employee never destroys
            // retained material, replaces the person or teleports a return.
            return false;
        }
        if(worker.trip!=null)CityLifeService.updateTrip(level.getServer(),state,worker);
        if(worker.trip==null){
            var target=route(job);
            if(worker.location.equals(target)&&worker.destination.isEmpty()){
                worker.routine=Routine.WORKING;step(level,state,plan,job,worker);
            }else{worker.routine=Routine.COMMUTING;CityLifeService.travel(level.getServer(),state,worker,target);}
        }
        state.changed();return true;
    }
    private static int fixedSlot(Job job,boolean returning){
        if(returning)return job.work==Work.OUTPUT?2:-1;
        return switch(job.work){case INPUT->0;case FUEL->1;case OUTPUT,FILTER->-1;};
    }
    private static int receiveSlot(Container inventory,ItemStack incoming,int fixed){
        if(fixed>=0){var stack=inventory.getItem(fixed);return (stack.isEmpty()||ItemStack.isSameItemSameComponents(stack,incoming))
                &&stack.getCount()<Math.min(incoming.getMaxStackSize(),inventory.getMaxStackSize(incoming))?fixed:-1;}
        for(int i=0;i<inventory.getContainerSize();i++){var stack=inventory.getItem(i);
            if(!stack.isEmpty()&&ItemStack.isSameItemSameComponents(stack,incoming)
                    &&stack.getCount()<Math.min(incoming.getMaxStackSize(),inventory.getMaxStackSize(incoming)))return i;}
        for(int i=0;i<inventory.getContainerSize();i++)if(inventory.getItem(i).isEmpty())return i;
        return -1;
    }
    private static boolean needed(ServerLevel level,Job job,Endpoint target){
        if(target==null)return false;
        if(job.work==Work.FILTER)return count(target.inventory,job.item)<BATCH;
        if(job.work==Work.OUTPUT)return true;
        if(!machine(level,target))return false;
        var input=target.inventory.getItem(0);var result=target.inventory.getItem(2);
        if(job.work==Work.INPUT)return input.isEmpty()&&result.isEmpty()&&recipe(level,job.item);
        return !input.isEmpty()&&target.inventory.getItem(1).isEmpty()&&!MunicipalGeneration.burning(level,target.position)
                &&(result.isEmpty()||result.getCount()<result.getMaxStackSize())&&fuel(level,job.item);
    }
    private static boolean ownership(ServerLevel level,CityLifeState state,InfrastructurePlan plan,Job job,Civilian worker,Endpoint endpoint,boolean origin){
        var actual=origin?origin(level,state,plan,job):destination(level,state,plan,job);
        return valid(level,state,plan,job,worker)&&actual!=null&&actual.inventory==endpoint.inventory&&sameEndpoint(level,endpoint)
                &&settled(worker,endpoint.facility.id())
                &&CityRepairCrew.present(level,CityLifeService.transitBody(level,worker.id),endpoint.facility,endpoint.position);
    }
    private static void step(ServerLevel level,CityLifeState state,InfrastructurePlan plan,Job job,Civilian worker){
        if(state.reconstructionCommit||job.writing||job.lastActionTick==level.getGameTime()||!valid(level,state,plan,job,worker))return;
        job.lastActionTick=level.getGameTime();job.writing=true;state.reconstructionCommit=true;
        try{
            if(job.phase==Phase.PICKUP)pickup(level,state,plan,job,worker);
            else if(job.phase==Phase.CARRY||job.phase==Phase.RETURN)deliver(level,state,plan,job,worker);
        }finally{
            try{changed(level,state);}finally{job.writing=false;state.reconstructionCommit=false;}
        }
    }
    private static void pickup(ServerLevel level,CityLifeState state,InfrastructurePlan plan,Job job,Civilian worker){
        var from=origin(level,state,plan,job);var to=destination(level,state,plan,job);
        if(!needed(level,job,to)){finish(level,state,job);return;}
        if(from==null||!ownership(level,state,plan,job,worker,from,true))return;
        int slot=-1;
        if(job.work==Work.OUTPUT){if(machine(level,from)&&MunicipalRepairSupply.matches(from.inventory.getItem(2),item(job.item)))slot=2;}
        else for(int i=0;i<from.inventory.getContainerSize();i++)if(MunicipalRepairSupply.matches(from.inventory.getItem(i),item(job.item))){slot=i;break;}
        if(slot<0){
            if(job.work==Work.OUTPUT||job.facility.equals(job.supplier)
                    ||MunicipalRawSupply.plantTask(level,state,from.facility,job.item)==null)finish(level,state,job);
            return;
        }
        var before=snapshot(from.inventory);var incoming=before.get(slot);
        int targetSlot=receiveSlot(to.inventory,incoming,fixedSlot(job,false));if(targetSlot<0)return;
        int amount=Math.min(job.work==Work.FUEL?1:BATCH,incoming.getCount());
        if(job.work==Work.INPUT){
            int empty=0;var civic=plant(level,state,plan,job.facility);
            for(int bank=0;bank<MunicipalPowerFixtures.FEEDS;bank++){
                var machine=furnace(level,civic,bank);
                if(machine(level,machine)&&machine.inventory.getItem(0).isEmpty()&&machine.inventory.getItem(2).isEmpty())empty++;
            }
            // Small existing stock feeds several idle banks instead of all
            // three declared inputs being monopolized by the first furnace.
            amount=Math.min(amount,Math.max(1,count(from.inventory,job.item)/Math.max(1,empty)));
        }
        amount=Math.min(amount,Math.min(incoming.getMaxStackSize(),to.inventory.getMaxStackSize(incoming))-to.inventory.getItem(targetSlot).getCount());
        if(job.work==Work.FILTER)amount=Math.min(amount,BATCH-count(to.inventory,job.item));
        // Admission requires one affordable item, not an unaffordable full
        // batch. This bounded reduction also handles funds changing while the
        // actual employee travels to the source.
        while(amount>0&&!payable(level,state,job,worker,amount))amount--;
        if(amount<=0){finish(level,state,job);return;}
        var reserved=new ArrayList<>(before);reserved.set(slot,incoming.getCount()==amount?ItemStack.EMPTY:incoming.copyWithCount(incoming.getCount()-amount));
        if(!needed(level,job,to)||!ownership(level,state,plan,job,worker,from,true)||!same(from.inventory,before))return;
        boolean attempted=false;
        try{
            attempted=true;from.inventory.setItem(slot,reserved.get(slot).copy());
        }finally{
            // A native setter may throw after the exact extraction. Only that
            // observed reservation can publish reusable saved cargo.
            if(attempted){
                if(sameEndpoint(level,from)&&same(from.inventory,reserved)){job.count=amount;job.phase=Phase.CARRY;}
                else{job.count=0;job.phase=Phase.HOLD;}
                from.inventory.setChanged();
            }
        }
    }
    private static void deliver(ServerLevel level,CityLifeState state,InfrastructurePlan plan,Job job,Civilian worker){
        boolean returning=job.phase==Phase.RETURN;
        var to=returning?origin(level,state,plan,job):destination(level,state,plan,job);
        if(!returning&&(!needed(level,job,to)||!payable(level,state,job,worker,job.count))){job.phase=Phase.RETURN;return;}
        if(!returning&&job.work==Work.FILTER&&count(to.inventory,job.item)+job.count>BATCH){job.phase=Phase.RETURN;return;}
        if(to==null||!ownership(level,state,plan,job,worker,to,returning))return;
        var incoming=new ItemStack(item(job.item),job.count);int slot=receiveSlot(to.inventory,incoming,fixedSlot(job,returning));
        if(slot<0||Math.min(incoming.getMaxStackSize(),to.inventory.getMaxStackSize(incoming))-to.inventory.getItem(slot).getCount()<job.count){
            if(!returning)job.phase=Phase.RETURN;return;
        }
        var before=snapshot(to.inventory);var after=new ArrayList<>(before);
        after.set(slot,incoming.copyWithCount(before.get(slot).getCount()+job.count));int amount=job.count;
        if(!returning&&!needed(level,job,to)||!ownership(level,state,plan,job,worker,to,returning)||!same(to.inventory,before))return;
        // Retire saved custody before callback-capable publication. A foreign
        // or uncertain destination never authorizes refunding that same cargo.
        job.count=0;job.phase=Phase.HOLD;
        try{to.inventory.setItem(slot,after.get(slot).copy());}
        finally{
            if(sameEndpoint(level,to)&&same(to.inventory,after)){
                if(ownership(level,state,plan,job,worker,to,returning)&&(returning||payable(level,state,job,worker,amount))){
                    if(!returning)pay(level,state,job,worker,amount);finish(level,state,job,true);
                }
                // Completed native delivery without current authorization is
                // retained as HOLD, without payment or a duplicate cargo.
            }else if(ownership(level,state,plan,job,worker,to,returning)&&same(to.inventory,before)){
                job.count=amount;job.phase=returning?Phase.RETURN:Phase.CARRY;
            }
            to.inventory.setChanged();
        }
    }
    /** The existing native movement owns every step between stock and machine.
     * This hook never claims attendance from a saved destination or trip timer. */
    public static boolean physicalResponse(ServerLevel level,CityLifeState state,Civilian worker,Villager body){
        var job=assignedJob(state,worker);if(job==null)return false;
        if(state.reconstructionCommit||job.writing)return true;
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(job.phase==Phase.HOLD||!valid(level,state,plan,job,worker)||body==null||!body.isAlive()||body.isPassenger()
                ||level.getEntity(worker.id)!=body)return false;
        if(!settled(worker,route(job)))return false;
        var target=job.phase==Phase.PICKUP||job.phase==Phase.RETURN?origin(level,state,plan,job):destination(level,state,plan,job);
        if(target==null)return true;
        if(job.phase==Phase.PICKUP&&job.work!=Work.OUTPUT&&!job.facility.equals(job.supplier)&&count(target.inventory,job.item)==0){
            var task=MunicipalRawSupply.plantTask(level,state,target.facility,job.item);
            if(task!=null){
                if(CityRepairCrew.present(level,body,target.facility,task.position()))
                    MunicipalRawSupply.plantWork(level,state,target.facility,worker,job.item,job,
                            ()->valid(level,state,plan,job,worker)&&job.phase==Phase.PICKUP&&job.count==0
                                &&needed(level,job,destination(level,state,plan,job))&&payable(level,state,job,worker,1));
                return CityRepairCrew.navigate(level,worker,body,target.facility,task.position());
            }
        }
        if(CityRepairCrew.present(level,body,target.facility,target.position))step(level,state,plan,job,worker);
        if(state.plantOperations.get(job.facility)!=job)return true;
        target=job.phase==Phase.PICKUP||job.phase==Phase.RETURN?origin(level,state,plan,job):destination(level,state,plan,job);
        return target==null||!settled(worker,target.facility.id())||CityRepairCrew.navigate(level,worker,body,target.facility,target.position);
    }
    /** Immediate standing plant shortage before subtracting workshop stock.
     * The intake/raw owners keep their own actual inventory and funded quotes. */
    public static int requestedSupply(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility supplier,String item){
        if(state==null||!level.getServer().isSameThread())return 0;
        boolean previous=state.reconstructionCommit;state.reconstructionCommit=true;
        try{return requestedSupplyGuarded(level,state,supplier,item);}finally{state.reconstructionCommit=previous;}
    }
    private static int requestedSupplyGuarded(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility supplier,String item){
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!current(level,state,plan)||supplier==null||plan.repairSupplierAt(supplier.site()).filter(supplier::equals).isEmpty()
                ||!INPUTS.contains(item)&&!FUELS.contains(item)||stock(level,state,supplier)==null)return 0;
        var civic=plan.powerGridAt(supplier.site()).stream().filter(f->f.kind()==FacilityKind.GOVERNMENT&&f.municipalOperatingUtilities()).findFirst().orElse(null);
        if(civic==null||plant(level,state,plan,civic.id())!=civic)return 0;
        var local=stock(level,state,civic);if(local==null)return 0;int demand=0;
        for(int bank=0;bank<MunicipalPowerFixtures.FEEDS;bank++){
            var machine=furnace(level,civic,bank);if(!machine(level,machine))continue;
            if(INPUTS.contains(item)&&machine.inventory.getItem(0).isEmpty()&&machine.inventory.getItem(2).isEmpty()&&recipe(level,item))demand+=BATCH;
            if("minecraft:coal".equals(item)&&machine.inventory.getItem(1).isEmpty()&&!MunicipalGeneration.burning(level,machine.position))demand++;
        }
        if("minecraft:charcoal".equals(item)){var filter=filter(level,civic);if(filter!=null)demand=Math.max(0,BATCH-count(filter.inventory,item));}
        var held=state.plantOperations.get(civic.id());
        if(held!=null&&held.item.equals(item)&&held.phase==Phase.CARRY)demand-=held.count;
        return current(level,state,plan)&&stock(level,state,civic)!=null
                ?Math.max(0,Math.min(MunicipalPowerFixtures.FEEDS*BATCH,demand-count(local.inventory,item))):0;
    }
    public static List<String> status(ServerLevel level,InfrastructurePlan.Facility civic){
        if(civic==null||!civic.municipalOperatingUtilities()||civic.kind()!=FacilityKind.GOVERNMENT)return List.of();
        var state=CityLifeService.state(level.getServer());var job=state==null?null:state.plantOperations.get(civic.id());
        if(job==null)return List.of("Plant operators use finite local stock and the commissioned local workshop. Stocks and native yard resources deplete without regeneration; work waits for an available engineer, supplies and funds.");
        if(job.phase==Phase.HOLD)return List.of("Plant transfer awaits a loaded inspection of both native inventories. The engineer is released; no cargo refund or fee was granted.");
        return List.of("Plant duty: "+job.work.name().toLowerCase()+" / "+job.phase.name().toLowerCase()+"; "+job.item
                +(job.count>0?" ×"+job.count+" in the assigned engineer's custody.":"."));
    }
}
