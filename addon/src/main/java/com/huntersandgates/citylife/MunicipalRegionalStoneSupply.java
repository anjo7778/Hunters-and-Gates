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
import net.minecraft.world.phys.Vec3;

/** Original regional manufacturing and funded construction may extract
 * actual finite stockpile blocks, followed by witnessed nearby original
 * natural deposits. Native loot, tool wear and observed
 * attendance own the receipt. There is no respawn or remote mining. */
final class MunicipalRegionalStoneSupply {
    private MunicipalRegionalStoneSupply(){}
    private sealed interface Demand permits RepairDemand,ConstructionDemand{}
    private record RepairDemand(UUID job,int cursor) implements Demand{}
    /** An exact current project, never a synthetic repair or supply order. */
    record ConstructionDemand(DevelopmentProject project,String supplier,long openedCycle,int cursor,int repairIndex,
                              String product,int count) implements Demand{}
    private record Attendance(CityLifeState state,Demand demand,Item product,String donor,UUID worker,BlockPos cell,
                              int slot,BlockState block,ItemStack tool,MunicipalOrePolicy.Work progress){}
    private record Extraction(BlockPos cell,int slot,Block block,Item drop){}
    private static final WeakHashMap<ServerLevel,Attendance> WORK=new WeakHashMap<>();

    private static boolean safe(ServerLevel level,InfrastructurePlan.Facility f,BlockPos pos){
        return safe(level,f,pos,Blocks.STONE);
    }
    private static boolean safe(ServerLevel level,InfrastructurePlan.Facility f,BlockPos pos,Block expected){
        var ore=MunicipalRegionalOreYard.resource(f,pos);
        return ((expected==Blocks.STONE?MunicipalRegionalStoneYard.cell(f,pos):ore!=null&&ore.block==expected)
                ||MunicipalNaturalSupply.safe(level,f,pos,expected))
                &&level.hasChunkAt(pos)
                &&!level.isOutsideBuildHeight(pos)&&level.getWorldBorder().isWithinBounds(pos)
                &&level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                &&!TrainingService.blocksAt(level,pos)&&!TournamentService.protectedBlock(level,pos)
                &&level.getBlockEntity(pos)==null&&level.getBlockState(pos).is(expected)
                &&level.getEntities((Entity)null,new AABB(pos),e->e instanceof LivingEntity||e.canBeCollidedWith()).isEmpty();
    }
    private static boolean foundingCell(InfrastructurePlan.Facility f,BlockPos at,Block expected){
        var ore=MunicipalRegionalOreYard.resource(f,at);
        return expected==Blocks.STONE?MunicipalRegionalStoneYard.cell(f,at):ore!=null&&ore.block==expected;
    }
    private static List<BlockPos> cells(ServerLevel level,InfrastructurePlan.Facility f,Block expected){
        var result=new ArrayList<BlockPos>();
        if(expected==Blocks.STONE)result.addAll(MunicipalRegionalStoneYard.cells(f).stream().filter(p->safe(level,f,p,expected)).toList());
        else{
            var resource=expected==Blocks.IRON_ORE?MunicipalRegionalOreYard.Resource.IRON:MunicipalRegionalOreYard.Resource.COAL;
            result.addAll(MunicipalRegionalOreYard.cells(f,resource).stream().filter(p->safe(level,f,p,expected)).toList());
        }
        result.addAll(MunicipalNaturalSupply.cells(level,f,expected));return List.copyOf(result);
    }
    private static boolean originalWorksite(InfrastructurePlan.Facility f,BlockPos target){
        return MunicipalRegionalStoneYard.cell(f,target)||MunicipalRegionalOreYard.resource(f,target)!=null
                ||f.usableBounds().contains(Vec3.atCenterOf(target));
    }
    static boolean present(ServerLevel level,Villager body,InfrastructurePlan.Facility f,BlockPos target){
        return originalWorksite(f,target)?CityRepairCrew.present(level,body,f,target)
                :MunicipalNaturalSupply.present(level,body,f,target);
    }
    static boolean navigate(ServerLevel level,Civilian worker,Villager body,InfrastructurePlan.Facility f,BlockPos target){
        return originalWorksite(f,target)?CityRepairCrew.navigate(level,worker,body,f,target)
                :MunicipalNaturalSupply.navigate(level,worker,body,f,target);
    }
    private static ItemStack worn(ItemStack original,int amount){
        var copy=original.copy();int damage=copy.getDamageValue()+amount;
        if(damage>=copy.getMaxDamage())return ItemStack.EMPTY;
        copy.setDamageValue(damage);return copy;
    }
    /** Existing recovery and its incoming material keep priority even when
     * a completed recipe or a particular employee is not available yet. */
    private static InfrastructurePlan.Facility constructionSource(ServerLevel level,CityLifeState state,InfrastructurePlan plan){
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
        var source=constructionSource(level,state,plan);
        if(source==null||donor==null||!donor.regionalExtraction()
                ||!plan.regionalRecoveryDonors().contains(donor)||!plan.municipalFreightOrigin(donor,source))return null;
        var barrel=MunicipalRepairSupply.storage(level,state,source);if(barrel==null)return null;
        int requested=CityConstructionSupply.requests(level,state,source).stream()
                .filter(r->r.item().equals("minecraft:cobblestone")).mapToInt(CityConstructionSupply.Request::count).max().orElse(0);
        if(requested<1)return null;
        var stock=MunicipalRawSupply.snapshot(barrel);
        for(var project:state.developments()){
            if(!source.id().equals(project.supplier)
                    ||project.escrow!=DevelopmentPolicy.commitment(project.steps,project.housing())-project.cursor)continue;
            var target=plan.facility(project.facility).orElse(null);
            if(target==null||!target.site().equals(source.site())
                    ||!java.util.Objects.equals(project.reservationFingerprint,
                        plan.growthReservation(target.id()).map(InfrastructurePlan.GrowthReservation::fingerprint).orElse(null)))continue;
            String product=MunicipalRepairProduction.developmentProduct(level,state,project);if(product==null)continue;
            int missing=MunicipalConstructionRecipes.ingredientNeeds(level,product,stock).getOrDefault("minecraft:cobblestone",0);
            if(missing>0)return new ConstructionDemand(project,source.id(),project.openedCycle,project.cursor,
                    project.repairIndex,product,Math.min(requested,missing));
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
        var cells=cells(level,donor,Blocks.STONE);
        int replacementWear=naturalReplacementWear(level,donor,stock,true);
        for(int slot=0;slot<stock.size();slot++){
            var tool=stock.get(slot);if(!MunicipalRawSupply.ordinaryPickaxe(tool))continue;
            int backup=0;
            for(int other=0;other<stock.size();other++)if(other!=slot&&MunicipalRawSupply.ordinaryPickaxe(stock.get(other)))
                backup=Math.max(backup,stock.get(other).getMaxDamage()-stock.get(other).getDamageValue());
            if(!MunicipalOrePolicy.preservesReplacementWear(tool.getMaxDamage()-tool.getDamageValue(),1,replacementWear,backup))continue;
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
    /** Only a complete native tool recipe that unlocks the same current
     * construction shortage can authorize its first actual bench batch. */
    static List<ItemStack> constructionReplacementBatch(ServerLevel level,InfrastructurePlan.Facility f,List<ItemStack> before,
                                                        ConstructionDemand demand){
        if(demand==null||!f.regionalExtraction()||MunicipalRegionalProduction.workpoint(level,f,Items.FURNACE)==null
                ||constructionExtraction(level,f,before,demand)!=null)return null;
        var tool=MunicipalRepairProduction.regionalPickaxePath(level,before);
        return tool!=null&&constructionExtraction(level,f,tool.finished(),demand)!=null?tool.first():null;
    }
    static BlockPos constructionOreTask(ServerLevel level,InfrastructurePlan.Facility f,List<ItemStack> before,ConstructionDemand demand){
        var extraction=oreExtraction(level,f,before,Items.COBBLESTONE,demand);
        return extraction==null?null:extraction.cell();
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
        var cells=cells(level,f,Blocks.STONE);
        if(cells.size()<missing)return null;
        // Do not let an insufficiently durable earlier slot conceal a
        // suitable later pickaxe. Keep all unrelated or worn tools intact.
        int replacementWear=naturalReplacementWear(level,f,stock);
        for(int slot=0;slot<stock.size();slot++){
            var tool=stock.get(slot);
            if(!MunicipalRawSupply.ordinaryPickaxe(tool)||tool.getMaxDamage()-tool.getDamageValue()<missing)continue;
            int reserveInOtherTool=0;
            for(int other=0;other<stock.size();other++)if(other!=slot&&MunicipalRawSupply.ordinaryPickaxe(stock.get(other)))
                reserveInOtherTool=Math.max(reserveInOtherTool,stock.get(other).getMaxDamage()-stock.get(other).getDamageValue());
            // Only a fully proved natural replacement path preempts current
            // work. The same live demand then owns real ore/soil extraction,
            // native smelting and original pickaxe recipes before work resumes.
            if(!MunicipalOrePolicy.preservesReplacementWear(tool.getMaxDamage()-tool.getDamageValue(),missing,replacementWear,reserveInOtherTool))continue;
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
    /** Do not consume the last three real ingots for an axe when that
     * would strand its own finite iron supply. A new pickaxe wins only if
     * the actual remaining ore/fuel, native furnace and second tool recipe
     * prove a complete path back to the same current timber demand. */
    static List<ItemStack> timberReplacementBatch(ServerLevel level,InfrastructurePlan.Facility f,List<ItemStack> before,Item product){
        if(!f.regionalOre()||MunicipalRegionalProduction.workpoint(level,f,Items.FURNACE)==null)return null;
        var timber=MunicipalTimberSupply.regionalTaskWithStock(level,f,before,product);
        if(timber==null||timber.kind()!=MunicipalTimberSupply.Kind.TOOL)return null;
        var axe=MunicipalRepairProduction.timberToolPath(level,before);if(axe==null)return null;
        var needs=MunicipalRegionalIronSupply.pickaxeInputs(level,f,axe.finished());if(needs==null)return null;
        int raw=Math.max(0,needs.raw()-MunicipalRawSupply.count(axe.finished(),Items.RAW_IRON));
        int coal=needs.fuel()&&MunicipalRawSupply.count(axe.finished(),Items.COAL)==0?1:0;
        var steps=oreSteps(level,f,raw,coal);if(steps.isEmpty())return null;
        for(var tool:axe.finished())if(MunicipalRawSupply.ordinaryPickaxe(tool)
                &&tool.getMaxDamage()-tool.getDamageValue()>=steps.size()
                &&steps.stream().allMatch(step->!step.block().defaultBlockState().requiresCorrectToolForDrops()
                    ||tool.isCorrectToolForDrops(step.block().defaultBlockState())))return null;
        var pickaxe=MunicipalRepairProduction.regionalPickaxePath(level,before);
        return pickaxe!=null&&oreExtraction(level,f,pickaxe.finished(),product)!=null?pickaxe.first():null;
    }
    /** Exact shortage of real raw iron and fuel upstream of the existing
     * smelting plan. The original tool must have enough durability for
     * every remaining ore/fuel cell; no circular new-tool assumption. */
    static BlockPos oreTask(ServerLevel level,InfrastructurePlan.Facility f,List<ItemStack> stock,Item product){
        var plan=oreExtraction(level,f,stock,product);
        return plan==null?null:plan.cell();
    }
    private static Extraction oreExtraction(ServerLevel level,InfrastructurePlan.Facility f,List<ItemStack> stock,Item product){
        return oreExtraction(level,f,stock,product,null);
    }
    private static Extraction oreExtraction(ServerLevel level,InfrastructurePlan.Facility f,List<ItemStack> stock,Item product,
                                             ConstructionDemand construction){
        if(!f.regionalOre())return null;
        if(construction==null?MunicipalRegionalIronSupply.plan(level,f,stock,product)!=null
                :MunicipalRegionalStoneSupply.constructionTask(level,f,stock,construction)!=null
                    ||constructionReplacementBatch(level,f,stock,construction)!=null
                    ||MunicipalRegionalIronSupply.constructionPlan(level,f,stock,construction)!=null)return null;
        var needs=construction==null?MunicipalRegionalIronSupply.inputs(level,f,stock,product)
                :MunicipalRegionalIronSupply.pickaxeInputs(level,f,stock);
        if(needs==null)return null;
        int raw=Math.max(0,needs.raw()-MunicipalRawSupply.count(stock,Items.RAW_IRON));
        int coal=needs.fuel()&&MunicipalRawSupply.count(stock,Items.COAL)==0?1:0;
        int total=raw+coal;
        if(total<=0||raw>3)return null;
        var steps=oreSteps(level,f,raw,coal);
        if(steps.isEmpty())return null;
        for(int slot=0;slot<stock.size();slot++){
            var tool=stock.get(slot);
            if(!MunicipalRawSupply.ordinaryPickaxe(tool)||tool.getMaxDamage()-tool.getDamageValue()<steps.size()
                    ||steps.stream().anyMatch(step->step.block().defaultBlockState().requiresCorrectToolForDrops()
                        &&!tool.isCorrectToolForDrops(step.block().defaultBlockState())))continue;
            var projected=new ArrayList<>(stock);boolean fits=true;int wear=0;
            // Every original overburden and resource cell contributes its real
            // ordinary item and one wear, before proving the complete recipe.
            for(var step:steps){
                projected.set(slot,worn(tool,++wear));
                if(!MunicipalRawSupply.insert(projected,new ItemStack(step.drop()))){fits=false;break;}
            }
            boolean downstream=fits&&(construction==null
                    ?MunicipalRepairProduction.regionalHardwareFirstBatch(level,product,projected)!=null
                        ||MunicipalRegionalIronSupply.plan(level,f,projected,product)!=null
                    :MunicipalRegionalIronSupply.constructionPlan(level,f,projected,construction)!=null);
            if(downstream){
                var next=steps.getFirst();
                if(safe(level,f,next.position(),next.block()))return new Extraction(next.position(),slot,next.block(),next.drop());
            }
        }
        return null;
    }

    private static int naturalReplacementWear(ServerLevel level,InfrastructurePlan.Facility f,List<ItemStack> stock){
        return naturalReplacementWear(level,f,stock,false);
    }
    private static int naturalReplacementWear(ServerLevel level,InfrastructurePlan.Facility f,List<ItemStack> stock,boolean construction){
        var needs=construction?MunicipalRegionalIronSupply.pickaxeInputs(level,f,stock)
                :MunicipalRegionalIronSupply.bootstrapInputs(level,f,stock);if(needs==null)return 0;
        int raw=Math.max(0,needs.raw()-MunicipalRawSupply.count(stock,Items.RAW_IRON));
        int coal=needs.fuel()&&MunicipalRawSupply.count(stock,Items.COAL)==0?1:0;
        var steps=oreSteps(level,f,raw,coal);
        if(steps.isEmpty()||!construction&&steps.stream().allMatch(c->foundingCell(f,c.position(),c.block())))return 0;
        for(int slot=0;slot<stock.size();slot++){
            var tool=stock.get(slot);
            if(!MunicipalRawSupply.ordinaryPickaxe(tool)||tool.getMaxDamage()-tool.getDamageValue()<steps.size()
                    ||steps.stream().anyMatch(c->c.block().defaultBlockState().requiresCorrectToolForDrops()
                        &&!tool.isCorrectToolForDrops(c.block().defaultBlockState())))continue;
            var projected=new ArrayList<>(stock);int wear=0;boolean fits=true;
            for(var step:steps){projected.set(slot,worn(tool,++wear));if(!MunicipalRawSupply.insert(projected,new ItemStack(step.drop()))){fits=false;break;}}
            if(!fits||!MunicipalRawSupply.remove(projected,Items.RAW_IRON,needs.raw())
                    ||needs.fuel()&&!MunicipalRawSupply.remove(projected,Items.COAL,1)
                    ||!MunicipalRawSupply.insert(projected,new ItemStack(Items.IRON_INGOT,needs.ingots())))continue;
            // Detached existing native smelt + wood/stick/pickaxe recipes;
            // no projected item, wear or ingot is committed by this proof.
            if(MunicipalRepairProduction.regionalPickaxePath(level,projected)!=null)return steps.size();
        }
        return 0;
    }

    /** Coal retains priority. One original cell shared by multiple finite
     * prefixes is charged once; the order of each real top-down face survives.
     * At most four desired ore/fuel cells each contribute at most32 witnesses. */
    private static List<MunicipalNaturalSupply.MiningCell> oreSteps(ServerLevel level,InfrastructurePlan.Facility f,int raw,int coal){
        if(raw<0||raw>3||coal<0||coal>1)return List.of();
        var result=new java.util.LinkedHashMap<BlockPos,MunicipalNaturalSupply.MiningCell>();
        for(var expected:List.of(Blocks.COAL_ORE,Blocks.IRON_ORE)){
            int needed=expected==Blocks.COAL_ORE?coal:raw;if(needed==0)continue;
            var candidates=new java.util.LinkedHashSet<>(cells(level,f,expected));
            candidates.addAll(MunicipalNaturalSupply.prospectiveCells(level,f,expected));
            int selected=0;
            for(var at:candidates){
                var prefix=MunicipalNaturalSupply.quarryPrefix(level,f,at,expected);
                if(prefix.isEmpty()){
                    if(MunicipalNaturalSupply.quarryCell(level,f,at)||!safe(level,f,at,expected))continue;
                    prefix=List.of(new MunicipalNaturalSupply.MiningCell(at,expected,expected==Blocks.COAL_ORE?Items.COAL:Items.RAW_IRON));
                }
                for(var step:prefix){
                    var previous=result.putIfAbsent(step.position(),step);
                    if(previous!=null&&!previous.equals(step))return List.of();
                }
                if(++selected==needed)break;
            }
            if(selected<needed)return List.of();
        }
        return List.copyOf(result.values());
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
    static boolean workConstructionOre(ServerLevel level,CityLifeState state,ConstructionDemand demand,InfrastructurePlan.Facility f,
                        Civilian person,Villager body,BarrelBlockEntity barrel,List<ItemStack> before,BlockPos pos){
        if(demand==null)return false;
        return perform(level,state,demand,f,person,body,barrel,before,pos,Items.COBBLESTONE,
                oreExtraction(level,f,before,Items.COBBLESTONE,demand));
    }
    private static boolean current(ServerLevel level,CityLifeState state,InfrastructurePlan plan,InfrastructurePlan.Facility donor,
                                   Demand demand,Item product){
        if(demand instanceof ConstructionDemand construction)
            return construction.equals(constructionDemand(level,state,plan,donor));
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
                ||!present(level,body,f,pos)||body.isOnFire()||body.isInWater()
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
            if(!foundingCell(f,pos,extraction.block())
                    &&!MunicipalNaturalSupply.retireBeforeExtraction(level,state,f,pos,extraction.block()))return false;
            if(!MunicipalRawSupply.unchanged(barrel,before)
                    ||!block.equals(level.getBlockState(pos))||!present(level,body,f,pos))return false;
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
