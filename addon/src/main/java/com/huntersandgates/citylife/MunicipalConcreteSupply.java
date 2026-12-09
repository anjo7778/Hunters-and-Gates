package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.DevelopmentBlueprint;
import com.huntersandgates.city.infrastructure.InfrastructureGeneration;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.MunicipalConstructionYard;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.city.infrastructure.MunicipalWaterFixtures;
import com.huntersandgates.city.infrastructure.MunicipalWaterReservoir;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ConcretePowderBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Physical concrete work in the fresh supplier's frozen dry basin. The
 * native powder placement determines hydration from actual water contact.
 * A saved receipt owns every removed powder and collected concrete unit;
 * an unreceipted player block or liquid is never adopted as supplier stock. */
final class MunicipalConcreteSupply {
    private MunicipalConcreteSupply(){}
    private static Item item(String id){return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));}
    private static boolean safe(ServerLevel level,BlockPos pos){
        return level.hasChunkAt(pos)&&level.getWorldBorder().isWithinBounds(pos)&&level.getBlockEntity(pos)==null
                &&!TrainingService.blocksAt(level,pos)&&!com.huntersandgates.tournament.TournamentService.protectedBlock(level,pos);
    }
    private static boolean observed(ServerLevel level,BlockPos pos,BlockState expected){
        return safe(level,pos)&&level.getBlockState(pos).equals(expected);
    }
    private static boolean shell(ServerLevel level,InfrastructurePlan.Facility source){
        return MunicipalConstructionYard.supports(source)&&MunicipalConstructionYard.shell(source).stream()
                .allMatch(p->safe(level,p)&&level.getBlockState(p).equals(Blocks.SMOOTH_STONE.defaultBlockState()))
                &&safe(level,MunicipalConstructionYard.water(source))&&safe(level,MunicipalConstructionYard.work(source))
                &&safe(level,MunicipalConstructionYard.water(source).above())&&level.getBlockState(MunicipalConstructionYard.water(source).above()).isAir()
                &&safe(level,MunicipalConstructionYard.work(source).above())&&level.getBlockState(MunicipalConstructionYard.work(source).above()).isAir();
    }
    private static boolean water(ServerLevel level,InfrastructurePlan.Facility source,ConstructionWork receipt){
        var pos=MunicipalConstructionYard.water(source);
        return receipt!=null&&receipt.waterOwned&&safe(level,pos)&&level.getBlockState(pos).is(Blocks.WATER)
                &&level.getFluidState(pos).isSource();
    }
    private static boolean emptyCell(ServerLevel level,InfrastructurePlan.Facility source,ConstructionWork receipt){
        var pos=MunicipalConstructionYard.work(source);if(!safe(level,pos))return false;
        var actual=level.getBlockState(pos);
        return actual.isAir()||water(level,source,receipt)&&actual.is(Blocks.WATER)&&!actual.getFluidState().isSource();
    }
    private static BlockPos reservoir(ServerLevel level,InfrastructurePlan.Facility source){
        return MunicipalWaterReservoir.cells(source).stream().filter(p->safe(level,p)
                &&MunicipalWaterFixtures.waterLevel(level.getBlockState(p))==3).findFirst().orElse(null);
    }
    static boolean active(CityLifeState state,InfrastructurePlan.Facility source){
        var receipt=state.constructionWorks.get(source.id());return receipt!=null&&receipt.phase!=ConstructionWork.Phase.IDLE;
    }
    /** A real full existing cistern can supply a real native bucket. Its
     * container may first be made by the already bounded iron supply path. */
    static String preparationProduct(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,
                                     String product,List<ItemStack> stock){
        if(product==null||!MunicipalConstructionRecipes.concrete(item(product))||!MunicipalConstructionYard.supports(source))return product;
        if(!water(level,source,state.constructionWorks.get(source.id()))&&MunicipalRawSupply.count(stock,Items.WATER_BUCKET)==0
                &&MunicipalRawSupply.count(stock,Items.BUCKET)==0&&reservoir(level,source)!=null)return "minecraft:bucket";
        return MunicipalRawSupply.toolSlot(stock)<0?"minecraft:iron_pickaxe":product;
    }
    static Map<String,Integer> ingredientNeeds(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,
                                               String product,List<ItemStack> stock){
        if(product!=null&&MunicipalConstructionRecipes.concrete(item(product))&&!MunicipalConstructionYard.supports(source))
            return MunicipalRawSupply.count(stock,item(product))>0?Map.of():Map.of(product,1);
        var owned=state.constructionWorks.get(source.id());
        boolean active=owned!=null&&owned.phase!=ConstructionWork.Phase.IDLE;
        String material=active?owned.product:product;
        boolean concrete=material!=null&&MunicipalConstructionRecipes.concrete(item(material))&&MunicipalConstructionYard.supports(source);
        boolean pending=active||concrete&&MunicipalRawSupply.count(stock,item(material))==0;
        var result=new LinkedHashMap<String,Integer>();
        if(!active)result.putAll(MunicipalConstructionRecipes.ingredientNeeds(level,product,stock));
        if(concrete&&pending&&MunicipalRawSupply.toolSlot(stock)<0
                &&(!active||owned.phase!=ConstructionWork.Phase.COLLECTED))
            MunicipalConstructionRecipes.ingredientNeeds(level,"minecraft:iron_pickaxe",stock).forEach((key,n)->result.merge(key,n,Math::max));
        if(concrete&&pending&&(!active||owned.phase==ConstructionWork.Phase.POWDER)
                &&!water(level,source,owned)
                &&MunicipalRawSupply.count(stock,Items.WATER_BUCKET)==0){
            result.put("minecraft:water_bucket",1);
            if(reservoir(level,source)!=null&&MunicipalRawSupply.count(stock,Items.BUCKET)==0)
                MunicipalConstructionRecipes.ingredientNeeds(level,"minecraft:bucket",stock).forEach((key,n)->result.merge(key,n,Math::max));
        }
        return java.util.Collections.unmodifiableMap(result);
    }
    static MunicipalRawSupply.Task task(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,Item product){
        if(!MunicipalConstructionRecipes.concrete(product)||!shell(level,source)||active(state,source))return null;
        var barrel=MunicipalRepairSupply.storage(level,state,source);if(barrel==null)return null;
        var held=MunicipalRawSupply.snapshot(barrel);var receipt=state.constructionWorks.get(source.id());
        if(MunicipalRawSupply.count(held,MunicipalConstructionRecipes.powder(product))<1||MunicipalRawSupply.toolSlot(held)<0
                ||!emptyCell(level,source,receipt))return null;
        BlockPos pos=MunicipalConstructionYard.approach(source);
        if(!water(level,source,receipt)){
            if(!level.getBlockState(MunicipalConstructionYard.water(source)).isAir())return null;
            if(MunicipalRawSupply.count(held,Items.WATER_BUCKET)==0){
                pos=reservoir(level,source);
                if(pos==null||MunicipalRawSupply.count(held,Items.BUCKET)==0)return null;
            }
        }
        return new MunicipalRawSupply.Task(MunicipalRawSupply.Kind.HARDEN,pos,null,product,1);
    }
    static MunicipalRawSupply.Task recovery(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,DevelopmentProject project){
        var receipt=state.constructionWorks.get(source.id());
        if(receipt==null||receipt.phase==ConstructionWork.Phase.IDLE||!MunicipalConstructionYard.supports(source)
                ||receipt.repairJob!=null||!receipt.target.equals(project.facility)||receipt.openedCycle!=project.openedCycle
                ||!state.developments().contains(project)||!source.id().equals(project.supplier)
                ||receipt.phase!=ConstructionWork.Phase.COLLECTED&&!safe(level,MunicipalConstructionYard.work(source)))return null;
        return recoveryTask(level,state,source,receipt);
    }
    static MunicipalRawSupply.Task recovery(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,RepairJob job){
        var receipt=state.constructionWorks.get(source.id());
        if(receipt==null||receipt.phase==ConstructionWork.Phase.IDLE||!MunicipalConstructionYard.supports(source)
                ||!job.id.equals(receipt.repairJob)||!receipt.target.equals(job.facility)||receipt.openedCycle!=job.observedCycle
                ||state.repairs.get(job.id)!=job||receipt.phase!=ConstructionWork.Phase.COLLECTED&&!safe(level,MunicipalConstructionYard.work(source)))return null;
        return recoveryTask(level,state,source,receipt);
    }
    private static String prerequisite(ServerLevel level,InfrastructurePlan.Facility source,ConstructionWork receipt,List<ItemStack> stock){
        if(receipt.phase==ConstructionWork.Phase.IDLE||receipt.phase==ConstructionWork.Phase.COLLECTED)return null;
        if(receipt.phase==ConstructionWork.Phase.POWDER&&!water(level,source,receipt)
                &&MunicipalRawSupply.count(stock,Items.WATER_BUCKET)==0&&MunicipalRawSupply.count(stock,Items.BUCKET)==0
                &&reservoir(level,source)!=null)return "minecraft:bucket";
        return MunicipalRawSupply.toolSlot(stock)<0?"minecraft:iron_pickaxe":null;
    }
    private static MunicipalRawSupply.Task recoveryTask(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,ConstructionWork receipt){
        BlockPos point=receipt.phase==ConstructionWork.Phase.COLLECTED?MunicipalRepairSupply.locker(source):MunicipalConstructionYard.approach(source);
        var barrel=MunicipalRepairSupply.storage(level,state,source);
        if(barrel!=null){
            var stock=MunicipalRawSupply.snapshot(barrel);String required=prerequisite(level,source,receipt,stock);
            if(required!=null){
                var step=MunicipalConstructionRecipes.firstStep(level,required,stock);
                if(step!=null&&step.kind()==MunicipalConstructionRecipes.Kind.CRAFT)point=MunicipalRepairProduction.bench(source);
                else{var raw=MunicipalRawSupply.task(level,state,source,required);if(raw!=null)point=raw.position();}
                return new MunicipalRawSupply.Task(MunicipalRawSupply.Kind.HARDEN,point,null,item(receipt.product),1);
            }
        }
        if(receipt.phase==ConstructionWork.Phase.POWDER&&!water(level,source,receipt)&&barrel!=null
                &&MunicipalRawSupply.count(MunicipalRawSupply.snapshot(barrel),Items.WATER_BUCKET)==0){
            var cistern=reservoir(level,source);
            if(cistern!=null&&MunicipalRawSupply.count(MunicipalRawSupply.snapshot(barrel),Items.BUCKET)>0)point=cistern;
        }
        return new MunicipalRawSupply.Task(MunicipalRawSupply.Kind.HARDEN,point,null,item(receipt.product),1);
    }
    private static boolean craftPrerequisite(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,
                                             Civilian worker,BarrelBlockEntity barrel,String product){
        var pos=MunicipalRepairProduction.bench(source);var original=ModernFacilityTemplates.block(source,pos.getX(),pos.getY(),pos.getZ());
        if(original==null||!original.is(Blocks.CRAFTING_TABLE)||!level.hasChunkAt(pos)||!level.getBlockState(pos).is(Blocks.CRAFTING_TABLE)
                ||!CityRepairCrew.present(level,CityLifeService.transitBody(level,worker.id),source,pos))return false;
        var step=MunicipalConstructionRecipes.firstStep(level,product,MunicipalRawSupply.snapshot(barrel));
        if(step==null||step.kind()!=MunicipalConstructionRecipes.Kind.CRAFT||MunicipalRepairSupply.storage(level,state,source)!=barrel
                ||!MunicipalRawSupply.unchanged(barrel,step.before()))return false;
        MunicipalRawSupply.commit(barrel,step.before(),step.after());return true;
    }
    private static boolean current(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,DevelopmentProject project,Item product){
        if(!state.developments().contains(project)||!project.supplier.equals(source.id())||project.commissioned
                ||project.cargoReturn||project.cargoCount!=0)return false;
        var target=InfrastructureServer.facility(level,project.facility).orElse(null);if(target==null||!target.municipalDevelopmentLot())return false;
        var steps=DevelopmentBlueprint.steps(target);int index=project.repairIndex>=0?project.repairIndex:project.cursor;
        return project.steps==steps.size()&&index>=0&&index<steps.size()&&steps.get(index).item()==product
                &&InfrastructureGeneration.developmentClear(level,target,steps,project.cursor,project.repairIndex);
    }
    private static boolean current(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,
                                   CityRepairProcurement.Destination demand,Item product){
        if(demand==null)return false;
        var job=demand.job();
        return state.repairs.get(job.id)==job&&!job.complete()&&!job.writing&&job.repairCargo==null
                &&demand.equals(CityRepairProcurement.destination(level,state,job))
                &&source.equals(CityRepairProcurement.supplier(level,state,job))
                &&BuiltInRegistries.ITEM.getKey(product).toString().equals(demand.item())
                &&CityRepairProcurement.needsWork(level,demand)&&!CityRepairProcurement.alreadySupplied(level,state,demand)
                &&CityRepairProcurement.payable(state,demand,state.business(source.id()));
    }
    private static MunicipalRepairSupply.Input input(BarrelBlockEntity barrel,InfrastructurePlan.Facility source,Item item,BlockState result){
        for(int slot=0;slot<barrel.getContainerSize();slot++)if(MunicipalRepairSupply.matches(barrel.getItem(slot),item))
            return new MunicipalRepairSupply.Input(MunicipalRepairSupply.locker(source),barrel,slot,new MunicipalRepairSupply.Required(item,result));
        return null;
    }
    private static ConstructionWork receipt(CityLifeState state,InfrastructurePlan.Facility source){
        var existing=state.constructionWorks.get(source.id());if(existing!=null)return existing;
        if(state.constructionWorks.size()>=InfrastructurePlan.MAX_MUNICIPAL_SITES)return null;
        var created=new ConstructionWork(source.id());state.constructionWorks.put(source.id(),created);return created;
    }
    private static void idle(ConstructionWork receipt){
        receipt.target="";receipt.product="";receipt.openedCycle=-1;receipt.worker=null;receipt.repairJob=null;
        receipt.workIndex=-1;receipt.phase=ConstructionWork.Phase.IDLE;
    }
    private static boolean draw(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,BarrelBlockEntity barrel,BlockPos pos){
        if(!pos.equals(reservoir(level,source)))return false;
        var original=level.getBlockState(pos);var dry=Blocks.CAULDRON.defaultBlockState();boolean[] attempted={false};
        return MunicipalRepairSupply.exchangeForWrite(level,input(barrel,source,Items.BUCKET,dry),new ItemStack(Items.WATER_BUCKET),()->{
            if(MunicipalRepairSupply.storage(level,state,source)!=barrel||!observed(level,pos,original))return false;
            attempted[0]=true;return level.setBlock(pos,dry,3)&&observed(level,pos,dry);
        },()->!attempted[0]||observed(level,pos,original),()->attempted[0]&&observed(level,pos,dry));
    }
    private static boolean fill(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,BarrelBlockEntity barrel,ConstructionWork receipt,Civilian worker){
        var pos=MunicipalConstructionYard.water(source);var original=level.getBlockState(pos);
        if(!original.isAir()||!shell(level,source)||!emptyCell(level,source,receipt)
                ||!CityRepairCrew.present(level,CityLifeService.transitBody(level,worker.id),source,pos))return false;
        boolean[] attempted={false};
        try{
            return MunicipalRepairSupply.exchangeForWrite(level,input(barrel,source,Items.WATER_BUCKET,Blocks.WATER.defaultBlockState()),new ItemStack(Items.BUCKET),()->{
                if(MunicipalRepairSupply.storage(level,state,source)!=barrel||!observed(level,pos,original))return false;
                attempted[0]=true;
                return ((BucketItem)Items.WATER_BUCKET).emptyContents(null,level,pos,null,new ItemStack(Items.WATER_BUCKET))
                        &&observed(level,pos,Blocks.WATER.defaultBlockState());
            },()->!attempted[0]||observed(level,pos,original),()->attempted[0]&&observed(level,pos,Blocks.WATER.defaultBlockState()));
        }finally{
            if(attempted[0]&&observed(level,pos,Blocks.WATER.defaultBlockState()))receipt.waterOwned=true;
        }
    }
    private static boolean place(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,DevelopmentProject project,
                                 CityRepairProcurement.Destination demand,Civilian worker,BarrelBlockEntity barrel,ConstructionWork receipt,Item product){
        var pos=MunicipalConstructionYard.work(source);var powder=MunicipalConstructionRecipes.powder(product);
        if(!(project!=null?current(level,state,source,project,product):current(level,state,source,demand,product))
                ||!shell(level,source)||!water(level,source,receipt)||!emptyCell(level,source,receipt)
                ||!CityRepairCrew.present(level,CityLifeService.transitBody(level,worker.id),source,pos)
                ||!(powder instanceof BlockItem blockItem)||!(blockItem.getBlock() instanceof ConcretePowderBlock))return false;
        var original=level.getBlockState(pos);var expected=Block.byItem(product).defaultBlockState();
        var context=new DirectionalPlaceContext(level,pos,Direction.DOWN,new ItemStack(powder),Direction.UP);
        // This native method itself checks actual adjacent fluid hydration.
        // The adapter never substitutes a manually authored concrete state.
        if(!context.canPlace()||!expected.equals(blockItem.getBlock().getStateForPlacement(context))
                ||!expected.canSurvive(level,pos)||!level.isUnobstructed(expected,pos,CollisionContext.empty()))return false;
        boolean[] attempted={false};
        try{
            return MunicipalRepairSupply.exchangeForWrite(level,input(barrel,source,powder,expected),ItemStack.EMPTY,()->{
                if(!observed(level,pos,original)||MunicipalRepairSupply.storage(level,state,source)!=barrel)return false;
                receipt.target=project!=null?project.facility:demand.job().facility;
                receipt.openedCycle=project!=null?project.openedCycle:demand.job().observedCycle;receipt.worker=worker.id;
                receipt.workIndex=project!=null?(project.repairIndex>=0?project.repairIndex:project.cursor):demand.job().workIndex();
                receipt.repairJob=project!=null?null:demand.job().id;
                receipt.product=BuiltInRegistries.ITEM.getKey(product).toString();receipt.phase=ConstructionWork.Phase.POWDER;
                attempted[0]=true;
                return placeReserved(level,source,receipt,worker);
            },()->!attempted[0],()->false);
        }finally{
            if(attempted[0]&&observed(level,pos,expected))receipt.phase=ConstructionWork.Phase.BLOCK;
            // An interrupted/unknown write retains its real material receipt.
            // Neither absence nor a conflicting foreign block creates stock.
        }
    }
    private static boolean placeReserved(ServerLevel level,InfrastructurePlan.Facility source,ConstructionWork receipt,Civilian worker){
        var pos=MunicipalConstructionYard.work(source);var powder=MunicipalConstructionRecipes.powder(item(receipt.product));
        if(receipt.phase!=ConstructionWork.Phase.POWDER||!shell(level,source)||!water(level,source,receipt)
                ||!emptyCell(level,source,receipt)||!(powder instanceof BlockItem blockItem)
                ||!CityRepairCrew.present(level,CityLifeService.transitBody(level,worker.id),source,pos))return false;
        var original=level.getBlockState(pos);var expected=Block.byItem(item(receipt.product)).defaultBlockState();
        var context=new DirectionalPlaceContext(level,pos,Direction.DOWN,new ItemStack(powder),Direction.UP);
        if(!context.canPlace()||!expected.equals(blockItem.getBlock().getStateForPlacement(context))
                ||!expected.canSurvive(level,pos)||!level.isUnobstructed(expected,pos,CollisionContext.empty()))return false;
        // Once the world write is attempted, only the observed original
        // concrete can be collected. Exceptions cannot replay the powder.
        receipt.phase=ConstructionWork.Phase.BLOCK;
        boolean placed=blockItem.place(context).consumesAction();
        if(!placed&&observed(level,pos,original))receipt.phase=ConstructionWork.Phase.POWDER;
        return placed&&observed(level,pos,expected);
    }
    private static boolean collect(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,
                                   Civilian worker,BarrelBlockEntity barrel,ConstructionWork receipt){
        var pos=MunicipalConstructionYard.work(source);var expected=Block.byItem(item(receipt.product)).defaultBlockState();
        if(!observed(level,pos,expected)||!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING))return false;
        var before=MunicipalRawSupply.snapshot(barrel);int slot=MunicipalRawSupply.toolSlot(before);if(slot<0)return false;
        var tool=before.get(slot).copy();if(!tool.isCorrectToolForDrops(expected))return false;
        var body=CityLifeService.transitBody(level,worker.id);
        if(!CityRepairCrew.present(level,body,source,pos))return false;
        var drops=Block.getDrops(expected,level,pos,null,body,tool.copy());
        if(drops.size()!=1||!ItemStack.matches(drops.getFirst(),new ItemStack(item(receipt.product)))
                ||!MunicipalRawSupply.insert(new ArrayList<>(before),drops.getFirst()))return false;
        boolean attempted=false;
        try{
            if(!MunicipalRawSupply.unchanged(barrel,before)||!observed(level,pos,expected))return false;
            attempted=true;return level.setBlock(pos,Blocks.AIR.defaultBlockState(),3)&&level.getBlockState(pos).isAir();
        }finally{
            if(attempted&&safe(level,pos)&&level.getBlockState(pos).isAir()){
                // The missing native block, not a logical elapsed timer,
                // authorizes this single collected item. Keep its receipt
                // across a full/displaced locker and across reload.
                receipt.phase=ConstructionWork.Phase.COLLECTED;
                if(MunicipalRepairSupply.storage(level,state,source)==barrel&&MunicipalRawSupply.unchanged(barrel,before)){
                    int wear=tool.getDamageValue()+1;
                    if(wear>=tool.getMaxDamage())barrel.setItem(slot,ItemStack.EMPTY);
                    else{barrel.getItem(slot).setDamageValue(wear);barrel.setChanged();}
                }
            }
        }
    }
    private static boolean settle(BarrelBlockEntity barrel,ConstructionWork receipt){
        var before=MunicipalRawSupply.snapshot(barrel);var after=new ArrayList<>(before);
        if(!MunicipalRawSupply.insert(after,new ItemStack(item(receipt.product)))||!MunicipalRawSupply.unchanged(barrel,before))return false;
        for(int slot=0;slot<before.size();slot++)if(!ItemStack.matches(before.get(slot),after.get(slot))){
            // Native setItem installs its slot before comparator notification.
            // Retire the one-unit receipt even if that later callback throws.
            try{barrel.setItem(slot,after.get(slot));}finally{idle(receipt);}
            return true;
        }
        return false;
    }
    static boolean work(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,DevelopmentProject project,
                        Civilian worker,MunicipalRawSupply.Task task){
        return work(level,state,source,project,null,worker,task);
    }
    static boolean work(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,CityRepairProcurement.Destination demand,
                        Civilian worker,MunicipalRawSupply.Task task){
        return work(level,state,source,null,demand,worker,task);
    }
    private static boolean work(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,DevelopmentProject project,
                                CityRepairProcurement.Destination demand,Civilian worker,MunicipalRawSupply.Task task){
        if(task.kind()!=MunicipalRawSupply.Kind.HARDEN||!MunicipalConstructionYard.supports(source)
                ||!level.getServer().isSameThread()||!(project!=null?source.id().equals(project.supplier)&&worker.id.equals(project.worker)
                    :demand!=null&&worker.id.equals(demand.job().repairWorker))
                ||!CityRepairCrew.present(level,CityLifeService.transitBody(level,worker.id),source,task.position()))return false;
        var barrel=MunicipalRepairSupply.storage(level,state,source);if(barrel==null)return false;
        var receipt=state.constructionWorks.get(source.id());
        try{
            if(receipt!=null&&receipt.phase!=ConstructionWork.Phase.IDLE){
                if((project!=null?recovery(level,state,source,project):recovery(level,state,source,demand.job()))==null)return false;
                if(receipt.phase==ConstructionWork.Phase.COLLECTED)return CityRepairCrew.present(level,CityLifeService.transitBody(level,worker.id),source,
                        MunicipalRepairSupply.locker(source))&&settle(barrel,receipt);
                String required=prerequisite(level,source,receipt,MunicipalRawSupply.snapshot(barrel));
                if(required!=null){
                    var step=MunicipalConstructionRecipes.firstStep(level,required,MunicipalRawSupply.snapshot(barrel));
                    return step!=null&&step.kind()==MunicipalConstructionRecipes.Kind.CRAFT
                            ?craftPrerequisite(level,state,source,worker,barrel,required)
                            :MunicipalRawSupply.workConstructionPrerequisite(level,state,source,worker,receipt,required);
                }
                var pos=MunicipalConstructionYard.work(source);var expected=Block.byItem(item(receipt.product)).defaultBlockState();
                if(receipt.phase==ConstructionWork.Phase.POWDER&&observed(level,pos,expected))receipt.phase=ConstructionWork.Phase.BLOCK;
                if(receipt.phase==ConstructionWork.Phase.POWDER){
                    if(!water(level,source,receipt))return task.position().equals(MunicipalConstructionYard.approach(source))
                            ?fill(level,state,source,barrel,receipt,worker):draw(level,state,source,barrel,task.position());
                    return placeReserved(level,source,receipt,worker);
                }
                return receipt.phase==ConstructionWork.Phase.BLOCK&&collect(level,state,source,worker,barrel,receipt);
            }
            if(!(project!=null?current(level,state,source,project,task.raw()):current(level,state,source,demand,task.raw()))
                    ||task(level,state,source,task.raw())==null)return false;
            if(!task.position().equals(MunicipalConstructionYard.approach(source)))return draw(level,state,source,barrel,task.position());
            receipt=receipt(state,source);if(receipt==null)return false;
            if(!water(level,source,receipt))return fill(level,state,source,barrel,receipt,worker);
            return place(level,state,source,project,demand,worker,barrel,receipt,task.raw());
        }finally{state.changed();SocietyServices.changed(level.getServer());}
    }
}
