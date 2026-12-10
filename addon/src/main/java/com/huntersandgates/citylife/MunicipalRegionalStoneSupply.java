package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeState.RepairJob;
import com.huntersandgates.citylife.CityLifeState.DevelopmentProject;
import com.huntersandgates.citylife.CityLifeState.ParcelStatus;
import com.huntersandgates.city.infrastructure.MunicipalRegionalStoneYard;
import com.huntersandgates.city.infrastructure.MunicipalRegionalOreYard;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import com.huntersandgates.citylife.CityLifeState.Civilian;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.tournament.TournamentService;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.AABB;

/** Original regional manufacturing and funded construction may extract
 * actual finite stockpile blocks. Native loot, tool wear and observed
 * attendance own the receipt. There is no respawn or remote mining. */
final class MunicipalRegionalStoneSupply {
    private MunicipalRegionalStoneSupply(){}
    private sealed interface Demand permits RepairDemand,ConstructionDemand{}
    private record RepairDemand(UUID job,int cursor) implements Demand{}
    /** One exact current development OR existing managed repair/upgrade.
     * Reference identity plus the immutable snapshot rejects stale work. */
    record ConstructionDemand(DevelopmentProject project,RepairJob managedRepair,
                              CityLifeState.RepairFunding funding,CityLifeState.RoadRepairTarget roadTarget,
                              String upgradePolicy,String supplier,long openedCycle,int cursor,int repairIndex,
                              String product,int count) implements Demand{
        ConstructionDemand(DevelopmentProject project,String supplier,long openedCycle,int cursor,int repairIndex,
                           String product,int count){
            this(project,null,null,null,null,supplier,openedCycle,cursor,repairIndex,product,count);
        }
        static ConstructionDemand forRepair(RepairJob job,String supplier,String product,int count){
            return new ConstructionDemand(null,job,job.funding,job.roadTarget,job.upgradePolicy,
                    supplier,job.observedCycle,job.cursor,-1,product,count);
        }
    }
    record ConstructionOreTask(ConstructionDemand demand,Item material,BlockPos position){}
    private record Attendance(CityLifeState state,Demand demand,Item product,String donor,UUID worker,BlockPos cell,
                              int slot,BlockState block,ItemStack tool,MunicipalOrePolicy.Work progress){}
    private record Extraction(BlockPos cell,int slot,Block block,Item drop){}
    private static final WeakHashMap<ServerLevel,Attendance> WORK=new WeakHashMap<>();

    private static boolean safe(ServerLevel level,InfrastructurePlan.Facility f,BlockPos pos){
        return safe(level,f,pos,Blocks.STONE);
    }
    private static boolean safe(ServerLevel level,InfrastructurePlan.Facility f,BlockPos pos,Block expected){
        var ore=MunicipalRegionalOreYard.resource(f,pos);
        return (expected==Blocks.STONE?MunicipalRegionalStoneYard.cell(f,pos):ore!=null&&ore.block==expected)
                &&level.hasChunkAt(pos)
                &&!level.isOutsideBuildHeight(pos)&&level.getWorldBorder().isWithinBounds(pos)
                &&level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                &&!TrainingService.blocksAt(level,pos)&&!TournamentService.protectedBlock(level,pos)
                &&level.getBlockEntity(pos)==null&&level.getBlockState(pos).is(expected)
                &&level.getEntities((Entity)null,new AABB(pos),e->e instanceof LivingEntity||e.canBeCollidedWith()).isEmpty();
    }
    private static ItemStack worn(ItemStack original,int amount){
        var copy=original.copy();int damage=copy.getDamageValue()+amount;
        if(damage>=copy.getMaxDamage())return ItemStack.EMPTY;
        copy.setDamageValue(damage);return copy;
    }
    /** Existing recovery and its incoming material keep priority even when
     * a completed recipe or a particular employee is not available yet. */
    static InfrastructurePlan.Facility constructionSource(ServerLevel level,CityLifeState state,InfrastructurePlan plan){
        if(state==null||state.reconstructionCommit||!level.getServer().isSameThread()
                ||level!=level.getServer().overworld()||!MunicipalPowerService.bound(state,plan))return null;
        var source=plan.repairSupplier().orElse(null);
        if(source==null||!source.municipalWorkshopAssetRepair()||!CityDevelopment.sourceReady(level,state,source)
                ||state.publicBalance(source.countryId())<=100
                ||state.repairs.values().stream().anyMatch(job->source.id().equals(job.facility)
                    &&(!job.complete()||job.repairCargo!=null||job.repairPayment!=null))
                ||state.parcels.values().stream().anyMatch(p->p.destination.equals(source.id())&&p.status!=ParcelStatus.CLAIMED
                    &&(p.municipalDonation()||p.municipalPublicSupply())))return null;
        return source;
    }
    /** Read the original consumer's real current shortage. Future building
     * items and another city's source never activate this finite reserve. */
    static ConstructionDemand constructionDemand(ServerLevel level,CityLifeState state,InfrastructurePlan plan,
                                                  InfrastructurePlan.Facility donor){
        if(donor==null||!donor.regionalExtraction())return null;
        return constructionProjectDemand(level,state,plan,donor,"minecraft:cobblestone");
    }
    /** Shared exact funded consumer demand. Existing hardware recovery
     * still wins before this lane. Within the requested material, ready
     * disaster repairs precede new development, then optional upgrades.
     * Callers retain their individual native resource and reserve policy. */
    static ConstructionDemand constructionProjectDemand(ServerLevel level,CityLifeState state,InfrastructurePlan plan,
                                                         InfrastructurePlan.Facility donor,String material){
        var source=constructionSource(level,state,plan);
        if(source==null||donor==null||!plan.regionalRecoveryDonors().contains(donor)
                ||!plan.municipalFreightOrigin(donor,source))return null;
        var barrel=MunicipalRepairSupply.storage(level,state,source);if(barrel==null)return null;
        int requested=CityConstructionSupply.requests(level,state,source).stream()
                .filter(r->r.item().equals(material)).mapToInt(CityConstructionSupply.Request::count).max().orElse(0);
        if(requested<1)return null;
        var stock=MunicipalRawSupply.snapshot(barrel);
        var recovery=managedRepairDemand(level,state,source,stock,material,requested,false);
        if(recovery!=null)return recovery;
        for(var project:state.developments()){
            if(!source.id().equals(project.supplier)
                    ||project.escrow!=DevelopmentPolicy.commitment(project.steps,project.housing())-project.cursor)continue;
            var target=plan.facility(project.facility).orElse(null);
            if(target==null||!target.site().equals(source.site())
                    ||!java.util.Objects.equals(project.reservationFingerprint,
                        plan.growthReservation(target.id()).map(InfrastructurePlan.GrowthReservation::fingerprint).orElse(null)))continue;
            String product=MunicipalRepairProduction.developmentProduct(level,state,project);if(product==null)continue;
            int missing=MunicipalConstructionRecipes.ingredientNeeds(level,product,stock).getOrDefault(material,0);
            if(missing>0)return new ConstructionDemand(project,source.id(),project.openedCycle,project.cursor,
                    project.repairIndex,product,Math.min(requested,missing));
        }
        return managedRepairDemand(level,state,source,stock,material,requested,true);
    }
    private static ConstructionDemand managedRepairDemand(ServerLevel level,CityLifeState state,
            InfrastructurePlan.Facility source,List<ItemStack> stock,String material,int requested,boolean upgrade){
        for(var job:state.repairs.values()){
            if((job.upgradePolicy!=null)!=upgrade)continue;
            var demand=CityConstructionSupply.managedRepairDemand(level,state,source,job);
            if(demand==null||MunicipalRawSupply.count(stock,demand.required().item())>0)continue;
            // Production of new inputs must be tied to a currently observed
            // writable original unit, not an unloaded or obstructed claim.
            if(CityOriginalRepair.inspect(level,CityOriginalRepair.at(level,state,job))!=CityOriginalRepair.Check.READY)continue;
            int missing=MunicipalConstructionRecipes.ingredientNeeds(level,demand.item(),stock).getOrDefault(material,0);
            if(missing>0)return ConstructionDemand.forRepair(job,source.id(),demand.item(),Math.min(requested,missing));
        }
        return null;
    }
    /** The same donor must retain a complete possible furnace replacement.
     * Actual finished hardware or eight held cobblestones need no tool hold;
     * only the remaining native-cell shortage needs usable tool durability. */
    private static int constructionSurplus(ServerLevel level,InfrastructurePlan.Facility donor,List<ItemStack> stock,BlockPos removed){
        int cobble=MunicipalRawSupply.count(stock,Items.COBBLESTONE);
        if(MunicipalRawSupply.count(stock,Items.FURNACE)>0)return cobble;
        int harvestable=0;
        var cells=MunicipalRegionalStoneYard.cells(donor).stream().filter(p->!p.equals(removed)&&safe(level,donor,p)).toList();
        for(var tool:stock){
            if(!MunicipalRawSupply.ordinaryPickaxe(tool))continue;
            int usable=(int)cells.stream().filter(p->tool.isCorrectToolForDrops(level.getBlockState(p))).count();
            harvestable=Math.max(harvestable,Math.min(usable,tool.getMaxDamage()-tool.getDamageValue()));
        }
        return Math.max(0,cobble-Math.max(0,8-harvestable));
    }
    /** Original construction freight may move only surplus cobblestone.
     * This cap does not reinterpret other items or the hardware-repair lane. */
    static int constructionOffer(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility donor,
                                 InfrastructurePlan.Facility destination,ItemStack held,int wanted){
        if(!donor.regionalExtraction()||!held.is(Items.COBBLESTONE))return wanted;
        var plan=InfrastructureServer.planFor(level).orElse(null);var source=constructionSource(level,state,plan);
        if(source==null||!source.equals(destination)||!plan.regionalRecoveryDonors().contains(donor)
                ||!plan.municipalFreightOrigin(donor,source)||!MunicipalRepairSupply.matches(held,Items.COBBLESTONE))return 0;
        var barrel=MunicipalStorageRecovery.donorStock(level,state,donor);if(barrel==null)return 0;
        return Math.max(0,Math.min(Math.min(wanted,held.getCount()),
                constructionSurplus(level,donor,MunicipalRawSupply.snapshot(barrel),null)));
    }
    static BlockPos constructionTask(ServerLevel level,InfrastructurePlan.Facility donor,List<ItemStack> stock,ConstructionDemand demand){
        var extraction=constructionExtraction(level,donor,stock,demand);return extraction==null?null:extraction.cell();
    }
    private static Extraction constructionExtraction(ServerLevel level,InfrastructurePlan.Facility donor,List<ItemStack> stock,
                                                       ConstructionDemand demand){
        if(demand==null||!level.getServer().isSameThread()||!donor.regionalExtraction()||stock.size()!=27
                ||MunicipalRegionalProduction.workpoint(level,donor,Items.FURNACE)==null)return null;
        int available=constructionSurplus(level,donor,stock,null);
        if(available>=demand.count())return null;
        var cells=MunicipalRegionalStoneYard.cells(donor).stream().filter(p->safe(level,donor,p)).toList();
        for(int slot=0;slot<stock.size();slot++){
            var tool=stock.get(slot);if(!MunicipalRawSupply.ordinaryPickaxe(tool))continue;
            for(var cell:cells){
                if(!tool.isCorrectToolForDrops(level.getBlockState(cell)))continue;
                var after=new ArrayList<>(stock);after.set(slot,worn(tool,1));
                if(MunicipalRawSupply.insert(after,new ItemStack(Items.COBBLESTONE))
                        &&constructionSurplus(level,donor,after,cell)>available)
                    return new Extraction(cell,slot,Blocks.STONE,Items.COBBLESTONE);
            }
        }
        return null;
    }
    /** Keep an original finite hardware reserve and never export iron or
     * coal owned by another cohort. No mining is authorized by this quote. */
    static int constructionOreOffer(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility donor,
                                    InfrastructurePlan.Facility destination,ItemStack held,int wanted){
        if(!donor.regionalOre()||!held.is(Items.RAW_IRON)&&!held.is(Items.COAL))return wanted;
        var plan=InfrastructureServer.planFor(level).orElse(null);var source=constructionSource(level,state,plan);
        if(source==null||!source.equals(destination)||!plan.regionalRecoveryDonors().contains(donor)
                ||!plan.municipalFreightOrigin(donor,source)||!MunicipalRepairSupply.matches(held,held.getItem()))return 0;
        var stock=MunicipalStorageRecovery.donorStock(level,state,donor);if(stock==null)return 0;
        return MunicipalConstructionOrePolicy.offer(held.is(Items.COAL),
                MunicipalRawSupply.count(MunicipalRawSupply.snapshot(stock),held.getItem()),held.getCount(),wanted);
    }

    static ConstructionOreTask constructionOreTask(ServerLevel level,CityLifeState state,InfrastructurePlan plan,
                                                      InfrastructurePlan.Facility donor,List<ItemStack> stock){
        if(donor==null||!donor.regionalOre())return null;
        // Fuel can unlock both native smelting and other current recipes.
        for(var material:List.of(Items.COAL,Items.RAW_IRON)){
            var demand=constructionProjectDemand(level,state,plan,donor,
                    material==Items.COAL?"minecraft:coal":"minecraft:raw_iron");
            var extraction=constructionOreExtraction(level,donor,stock,demand,material);
            if(extraction!=null)return new ConstructionOreTask(demand,material,extraction.cell());
        }
        return null;
    }
    private static Extraction constructionOreExtraction(ServerLevel level,InfrastructurePlan.Facility donor,
            List<ItemStack> stock,ConstructionDemand demand,Item material){
        if(demand==null||!level.getServer().isSameThread()||!donor.regionalOre()||stock.size()!=27
                ||MunicipalRegionalProduction.workpoint(level,donor,Items.FURNACE)==null
                ||material!=Items.COAL&&material!=Items.RAW_IRON)return null;
        boolean coal=material==Items.COAL;
        int held=MunicipalRawSupply.count(stock,material);
        if(!MunicipalConstructionOrePolicy.needsExtraction(coal,held,demand.count()))return null;
        var resource=coal?MunicipalRegionalOreYard.Resource.COAL:MunicipalRegionalOreYard.Resource.IRON;
        // Require one additional use above the original stone, iron and coal
        // reserves. An ordinary held ingot or furnace is not assumed here;
        // the conservative guard can hold work rather than consume the tool.
        int reservedUses=MunicipalConstructionOrePolicy.toolReserve(
                MunicipalRawSupply.count(stock,Items.COBBLESTONE),
                MunicipalRawSupply.count(stock,Items.RAW_IRON),
                MunicipalRawSupply.count(stock,Items.COAL));
        // Existing native cells and the actual tool are authoritative. Never
        // restore ore, force chunks or create stock to satisfy the quote.
        for(int slot=0;slot<stock.size();slot++){
            var tool=stock.get(slot);
            if(!MunicipalRawSupply.ordinaryPickaxe(tool)
                    ||tool.getMaxDamage()-tool.getDamageValue()<=reservedUses)continue;
            for(var cell:MunicipalRegionalOreYard.cells(donor,resource)){
                if(!safe(level,donor,cell,resource.block)||!tool.isCorrectToolForDrops(level.getBlockState(cell)))continue;
                var after=new ArrayList<>(stock);after.set(slot,worn(tool,1));
                if(MunicipalRawSupply.insert(after,new ItemStack(material)))
                    return new Extraction(cell,slot,resource.block,material);
            }
        }
        return null;
    }
    static boolean workConstructionOre(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility f,
            Civilian person,Villager body,BarrelBlockEntity barrel,List<ItemStack> before,ConstructionOreTask task){
        if(task==null)return false;
        return perform(level,state,task.demand(),f,person,body,barrel,before,task.position(),task.material(),
                constructionOreExtraction(level,f,before,task.demand(),task.material()));
    }
    /** Detached proof that the current entire furnace shortage can be met
     * with real remaining safe stone cells, tool durability and stock space.
     * Actual native loot is still checked at every extraction. */
    static BlockPos task(ServerLevel level,InfrastructurePlan.Facility f,List<ItemStack> stock){
        var plan=extraction(level,f,stock);
        return plan==null?null:plan.cell();
    }
    private static Extraction extraction(ServerLevel level,InfrastructurePlan.Facility f,List<ItemStack> stock){
        if(!level.getServer().isSameThread()||!f.regionalExtraction()||stock.size()!=27
                ||MunicipalRawSupply.count(stock,Items.FURNACE)>0
                ||MunicipalRepairProduction.regionalHardwareFirstBatch(level,Items.FURNACE,stock)!=null)return null;
        int missing=8-MunicipalRawSupply.count(stock,Items.COBBLESTONE);
        if(missing<=0||missing>8)return null;
        var cells=MunicipalRegionalStoneYard.cells(f).stream().filter(pos->safe(level,f,pos)).toList();
        if(cells.size()<missing)return null;
        // Do not let an insufficiently durable earlier slot conceal a
        // suitable later pickaxe. Keep all unrelated or worn tools intact.
        for(int slot=0;slot<stock.size();slot++){
            var tool=stock.get(slot);
            if(!MunicipalRawSupply.ordinaryPickaxe(tool)||tool.getMaxDamage()-tool.getDamageValue()<missing)continue;
            var eligible=cells.stream().filter(pos->tool.isCorrectToolForDrops(level.getBlockState(pos))).toList();
            if(eligible.size()<missing)continue;
            var projected=new ArrayList<>(stock);boolean fits=true;
            for(int n=1;n<=missing;n++){
                projected.set(slot,worn(tool,n));
                if(!MunicipalRawSupply.insert(projected,new ItemStack(Items.COBBLESTONE))){fits=false;break;}
            }
            if(fits&&MunicipalRepairProduction.regionalHardwareFirstBatch(level,Items.FURNACE,projected)!=null)
                return new Extraction(eligible.getFirst(),slot,Blocks.STONE,Items.COBBLESTONE);
        }
        return null;
    }
    /** Return only the first actual recipe batch after proving a complete
     * replacement pickaxe, all remaining extraction, and final furnace.
     * Existing usable tools and complete hardware recipes always win. */
    static List<ItemStack> replacementBatch(ServerLevel level,InfrastructurePlan.Facility f,List<ItemStack> before){
        if(!f.regionalExtraction()||MunicipalRegionalProduction.workpoint(level,f,Items.FURNACE)==null
                ||MunicipalRawSupply.count(before,Items.FURNACE)>0
                ||MunicipalRepairProduction.regionalHardwareFirstBatch(level,Items.FURNACE,before)!=null
                ||extraction(level,f,before)!=null)return null;
        var tool=MunicipalRepairProduction.regionalPickaxePath(level,before);
        return tool!=null&&extraction(level,f,tool.finished())!=null?tool.first():null;
    }
    /** Exact shortage of real raw iron and fuel upstream of the existing
     * smelting plan. The original tool must have enough durability for
     * every remaining ore/fuel cell; no circular new-tool assumption. */
    static BlockPos oreTask(ServerLevel level,InfrastructurePlan.Facility f,List<ItemStack> stock,Item product){
        var plan=oreExtraction(level,f,stock,product);
        return plan==null?null:plan.cell();
    }
    private static Extraction oreExtraction(ServerLevel level,InfrastructurePlan.Facility f,List<ItemStack> stock,Item product){
        if(!f.regionalOre()||MunicipalRegionalIronSupply.plan(level,f,stock,product)!=null)return null;
        var needs=MunicipalRegionalIronSupply.inputs(level,f,stock,product);
        if(needs==null)return null;
        int raw=Math.max(0,needs.raw()-MunicipalRawSupply.count(stock,Items.RAW_IRON));
        int coal=needs.fuel()&&MunicipalRawSupply.count(stock,Items.COAL)==0?1:0;
        int total=raw+coal;
        if(total<=0||raw>3)return null;
        var ironCells=MunicipalRegionalOreYard.cells(f,MunicipalRegionalOreYard.Resource.IRON).stream()
                .filter(pos->safe(level,f,pos,Blocks.IRON_ORE)).toList();
        var coalCells=MunicipalRegionalOreYard.cells(f,MunicipalRegionalOreYard.Resource.COAL).stream()
                .filter(pos->safe(level,f,pos,Blocks.COAL_ORE)).toList();
        if(ironCells.size()<raw||coalCells.size()<coal)return null;
        for(int slot=0;slot<stock.size();slot++){
            var tool=stock.get(slot);
            if(!MunicipalRawSupply.ordinaryPickaxe(tool)||tool.getMaxDamage()-tool.getDamageValue()<total
                    ||raw>0&&!tool.isCorrectToolForDrops(Blocks.IRON_ORE.defaultBlockState())
                    ||coal>0&&!tool.isCorrectToolForDrops(Blocks.COAL_ORE.defaultBlockState()))continue;
            var projected=new ArrayList<>(stock);boolean fits=true;
            // Simulate each exact one-item native loot receipt and wear.
            // Coal goes first so partial work never assumes already owned fuel.
            for(int n=1;n<=total;n++){
                projected.set(slot,worn(tool,n));
                if(!MunicipalRawSupply.insert(projected,new ItemStack(n<=coal?Items.COAL:Items.RAW_IRON))){fits=false;break;}
            }
            if(fits&&MunicipalRegionalIronSupply.plan(level,f,projected,product)!=null)
                return coal>0?new Extraction(coalCells.getFirst(),slot,Blocks.COAL_ORE,Items.COAL)
                        :new Extraction(ironCells.getFirst(),slot,Blocks.IRON_ORE,Items.RAW_IRON);
        }
        return null;
    }

    static boolean work(ServerLevel level,CityLifeState state,RepairJob job,InfrastructurePlan.Facility f,Civilian person,Villager body,
                        BarrelBlockEntity barrel,List<ItemStack> before,BlockPos pos){
        return perform(level,state,job==null||state.repairs.get(job.id)!=job?null:new RepairDemand(job.id,job.cursor),
                f,person,body,barrel,before,pos,Items.FURNACE,extraction(level,f,before));
    }
    static boolean workOre(ServerLevel level,CityLifeState state,RepairJob job,InfrastructurePlan.Facility f,Civilian person,Villager body,
                        BarrelBlockEntity barrel,List<ItemStack> before,BlockPos pos,Item product){
        return perform(level,state,job==null||state.repairs.get(job.id)!=job?null:new RepairDemand(job.id,job.cursor),
                f,person,body,barrel,before,pos,product,oreExtraction(level,f,before,product));
    }
    static boolean workConstruction(ServerLevel level,CityLifeState state,ConstructionDemand demand,InfrastructurePlan.Facility f,
                        Civilian person,Villager body,BarrelBlockEntity barrel,List<ItemStack> before,BlockPos pos){
        return perform(level,state,demand,f,person,body,barrel,before,pos,Items.COBBLESTONE,constructionExtraction(level,f,before,demand));
    }
    private static boolean current(ServerLevel level,CityLifeState state,InfrastructurePlan plan,InfrastructurePlan.Facility donor,
                                   Demand demand,Item product){
        if(demand instanceof ConstructionDemand construction){
            if(product==Items.COBBLESTONE)return construction.equals(constructionDemand(level,state,plan,donor));
            if(donor.regionalOre()&&(product==Items.COAL||product==Items.RAW_IRON))
                return construction.equals(constructionProjectDemand(level,state,plan,donor,
                        product==Items.COAL?"minecraft:coal":"minecraft:raw_iron"));
            return false;
        }
        if(demand instanceof RepairDemand repair){
            var job=MunicipalRegionalProduction.currentDemand(level,state,plan,product);
            return job!=null&&repair.job().equals(job.id)&&repair.cursor()==job.cursor;
        }
        return false;
    }
    private static boolean perform(ServerLevel level,CityLifeState state,Demand demand,InfrastructurePlan.Facility f,Civilian person,Villager body,
                        BarrelBlockEntity barrel,List<ItemStack> before,BlockPos pos,Item product,Extraction extraction){
        var infrastructure=InfrastructureServer.planFor(level).orElse(null);
        if(state.reconstructionCommit||demand==null||infrastructure==null||extraction==null||!pos.equals(extraction.cell())
                ||!current(level,state,infrastructure,f,demand,product)
                ||!f.equals(MunicipalRegionalProduction.donor(level,state,infrastructure,person))
                ||MunicipalRegionalProduction.workpoint(level,f,Items.FURNACE)==null
                ||body!=CityLifeService.transitBody(level,person.id)
                ||!CityRepairCrew.present(level,body,f,pos)||body.isOnFire()||body.isInWater()
                ||MunicipalStorageRecovery.donorStock(level,state,f)!=barrel||!MunicipalRawSupply.unchanged(barrel,before)){
            WORK.remove(level);return false;
        }
        int slot=extraction.slot();
        var tool=before.get(slot);var block=level.getBlockState(pos);long now=level.getGameTime();var old=WORK.get(level);
        var progress=MunicipalOrePolicy.observe(old!=null&&old.state()==state&&old.demand().equals(demand)
                &&old.product()==product&&old.donor().equals(f.id())&&old.worker().equals(person.id)&&old.cell().equals(pos)
                &&old.slot()==slot&&old.block().equals(block)&&ItemStack.matches(old.tool(),tool)?old.progress():null,now);
        if(old==null||old.progress().last()!=now)body.swing(InteractionHand.MAIN_HAND);
        if(!progress.complete()){
            WORK.put(level,new Attendance(state,demand,product,f.id(),person.id,pos,slot,block,tool.copy(),progress));return false;
        }
        WORK.remove(level);
        var drops=Block.getDrops(block,level,pos,null,body,tool);
        if(drops.size()!=1||!MunicipalRepairSupply.matches(drops.getFirst(),extraction.drop())
                ||drops.getFirst().getCount()!=1)return false;
        var after=new ArrayList<>(before);after.set(slot,worn(tool,1));
        if(!MunicipalRawSupply.insert(after,drops.getFirst())||!safe(level,f,pos,extraction.block())
                ||!current(level,state,infrastructure,f,demand,product)
                ||!MunicipalRawSupply.unchanged(barrel,before)||!block.equals(level.getBlockState(pos)))return false;
        state.reconstructionCommit=true;
        try{
            try{level.setBlock(pos,Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);}
            finally{
                if(level.hasChunkAt(pos)&&level.getBlockState(pos).isAir()&&level.getBlockEntity(pos)==null
                        &&MunicipalStorageRecovery.donorStock(level,state,f)==barrel
                        &&MunicipalRawSupply.unchanged(barrel,before)){
                    MunicipalRawSupply.commit(barrel,before,after);
                    state.changed();SocietyServices.changed(level.getServer());
                }
            }
            return MunicipalRawSupply.unchanged(barrel,after);
        }finally{state.reconstructionCommit=false;}
    }
    static void stopped(ServerLevel level){WORK.remove(level);}
}
