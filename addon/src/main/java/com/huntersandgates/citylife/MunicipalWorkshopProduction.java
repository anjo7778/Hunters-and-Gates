package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.society.SocietyServices;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;

/** Finite native crafting for the original workshop's recorded missing assets.
 * The existing repair owns attendance, cursor, labor and the eventual write.
 * No destroyed machine contents, book, fuel or ledger stock is replayed. */
final class MunicipalWorkshopProduction {
    private MunicipalWorkshopProduction(){}
    private record Recipe(Item product,int width,int height,String pattern,Map<Character,Item> inputs,int output,boolean bench){}
    private static final Recipe TABLE=new Recipe(Items.CRAFTING_TABLE,2,2,"pppp",Map.of('p',Items.OAK_PLANKS),1,false);
    private static final Recipe FURNACE=new Recipe(Items.FURNACE,3,3,"cccc.cccc",Map.of('c',Items.COBBLESTONE),1,true);
    private static final Recipe LECTERN=new Recipe(Items.LECTERN,3,3,"sss.b..s.",Map.of('s',Items.OAK_SLAB,'b',Items.BOOKSHELF),1,true);
    private static final Recipe PLANKS=new Recipe(Items.OAK_PLANKS,1,1,"l",Map.of('l',Items.OAK_LOG),4,false);
    private static final Recipe SLABS=new Recipe(Items.OAK_SLAB,3,1,"ppp",Map.of('p',Items.OAK_PLANKS),6,true);
    private record Batch(BarrelBlockEntity barrel,List<ItemStack> before,List<ItemStack> after,BlockPos station,Recipe recipe){}
    private static Map<Item,Integer> inputs(Recipe recipe){
        var result=new LinkedHashMap<Item,Integer>();
        for(char key:recipe.pattern().toCharArray())if(key!='.')result.merge(recipe.inputs().get(key),1,Integer::sum);
        return result;
    }
    private static boolean station(ServerLevel level,InfrastructurePlan.Facility source,Recipe recipe){
        var pos=MunicipalRepairProduction.bench(source);
        return level.hasChunkAt(pos)&&(!recipe.bench()||level.getBlockState(pos).is(Blocks.CRAFTING_TABLE));
    }
    private static ItemStack nativeResult(ServerLevel level,Recipe recipe){
        var holder=level.getServer().getRecipeManager().byKey(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(recipe.product())).orElse(null);
        if(holder==null||!(holder.value() instanceof CraftingRecipe crafting)||crafting.isSpecial())return ItemStack.EMPTY;
        var grid=new ArrayList<ItemStack>();
        for(char key:recipe.pattern().toCharArray())grid.add(key=='.'?ItemStack.EMPTY:new ItemStack(recipe.inputs().get(key)));
        var input=CraftingInput.of(recipe.width(),recipe.height(),grid);
        if(!crafting.matches(input,level))return ItemStack.EMPTY;
        var result=crafting.assemble(input,level.registryAccess());
        return ItemStack.matches(result,new ItemStack(recipe.product(),recipe.output()))
                &&crafting.getRemainingItems(input).stream().allMatch(ItemStack::isEmpty)?result:ItemStack.EMPTY;
    }
    private static Recipe recipe(Item item){return item==Items.CRAFTING_TABLE?TABLE:item==Items.FURNACE?FURNACE:item==Items.LECTERN?LECTERN:null;}
    private static Batch batch(ServerLevel level,InfrastructurePlan.Facility source,BarrelBlockEntity barrel,Recipe recipe){
        if(!station(level,source,recipe))return null;
        var result=nativeResult(level,recipe);if(result.isEmpty())return null;
        var before=MunicipalRawSupply.snapshot(barrel);var after=new ArrayList<ItemStack>();
        for(var stack:before)after.add(stack.copy());
        for(var required:inputs(recipe).entrySet()){
            int remaining=required.getValue();
            for(int i=0;i<after.size()&&remaining>0;i++){
                var stack=after.get(i);if(!MunicipalRepairSupply.matches(stack,required.getKey()))continue;
                int take=Math.min(remaining,stack.getCount());remaining-=take;
                after.set(i,take==stack.getCount()?ItemStack.EMPTY:stack.copyWithCount(stack.getCount()-take));
            }
            if(remaining>0)return null;
        }
        if(!MunicipalRawSupply.insert(after,result))return null;
        return new Batch(barrel,List.copyOf(before),List.copyOf(after),MunicipalRepairProduction.bench(source),recipe);
    }
    private static InfrastructurePlan.Facility target(ServerLevel level,CityLifeState state,CityLifeState.RepairJob job){
        if(job==null||state.repairs.get(job.id)!=job||job.complete()||job.writing||job.repairCargo!=null||job.supportState()
                ||job.work!=CityLifeState.RepairWork.RESTORE_BLOCK||job.paidAhead.contains(job.cursor))return null;
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan))return null;
        var source=plan.facility(job.facility).filter(InfrastructurePlan.Facility::municipalRepairSupplier).orElse(null);
        if(source==null||!source.municipalWorkshopAutonomy()||!source.id().equals(job.facility))return null;
        var record=job.blocks.get(job.cursor);var p=record.position();var position=new BlockPos(p.x(),p.y(),p.z());
        var required=MunicipalWorkshopAssets.required(source,position,CityReconstruction.restore(record));
        return required!=null&&recipe(required.item())!=null
                &&MunicipalRepairUnit.blocked(level,source,MunicipalRepairUnit.resolve(source,position,required.replacement()))==null?source:null;
    }
    private static Batch next(ServerLevel level,CityLifeState state,CityLifeState.RepairJob job){
        var source=target(level,state,job);if(source==null)return null;
        var barrel=MunicipalRepairSupply.storage(level,state,source);if(barrel==null)return null;
        var record=job.blocks.get(job.cursor);var p=record.position();
        var required=MunicipalWorkshopAssets.required(source,new BlockPos(p.x(),p.y(),p.z()),CityReconstruction.restore(record));
        var recipe=recipe(required.item());var held=MunicipalRawSupply.snapshot(barrel);
        if(MunicipalRawSupply.count(held,required.item())>0||nativeResult(level,recipe).isEmpty())return null;
        var direct=batch(level,source,barrel,recipe);if(direct!=null)return direct;
        // Only these two acyclic prerequisite edges are allowed. Do not make
        // slabs when the original bookshelf is absent, or inspect future jobs.
        if(recipe==LECTERN&&MunicipalRawSupply.count(held,Items.BOOKSHELF)<1)return null;
        if(recipe==LECTERN&&MunicipalRawSupply.count(held,Items.OAK_SLAB)<4){
            var slabs=batch(level,source,barrel,SLABS);if(slabs!=null)return slabs;
            if(MunicipalRawSupply.count(held,Items.OAK_PLANKS)<3)return batch(level,source,barrel,PLANKS);
        }
        if(recipe==TABLE&&MunicipalRawSupply.count(held,Items.OAK_PLANKS)<4)return batch(level,source,barrel,PLANKS);
        return null;
    }
    /** Exact standing inputs for the current missing asset. Intake still owns
     * all quotes, native player stock, original treasury and wallet settlement. */
    static int intakeDemand(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String offered,boolean terminalOnly){
        if(source==null||!source.municipalWorkshopAutonomy()||state==null||state.reconstructionCommit)return 0;
        var id=net.minecraft.resources.ResourceLocation.tryParse(offered);if(id==null)return 0;
        var item=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(id);
        var barrel=MunicipalRepairSupply.storage(level,state,source);if(barrel==null)return 0;
        var stock=MunicipalRawSupply.snapshot(barrel);int maximum=0;
        for(var job:state.repairs.values()){
            if(target(level,state,job)!=source)continue;
            var record=job.blocks.get(job.cursor);var p=record.position();
            var required=MunicipalWorkshopAssets.required(source,new BlockPos(p.x(),p.y(),p.z()),CityReconstruction.restore(record));
            if(required==null||terminalOnly&&required.item()!=Items.LECTERN||MunicipalRawSupply.count(stock,required.item())>0)continue;
            var recipe=recipe(required.item());if(recipe==null||nativeResult(level,recipe).isEmpty())continue;
            int needed=inputs(recipe).getOrDefault(item,0);
            if(recipe==LECTERN&&MunicipalRawSupply.count(stock,Items.OAK_SLAB)<4){
                if(item==Items.OAK_PLANKS&&!nativeResult(level,SLABS).isEmpty())needed=3;
                if(item==Items.OAK_LOG&&MunicipalRawSupply.count(stock,Items.OAK_PLANKS)<3
                        &&!nativeResult(level,SLABS).isEmpty()&&!nativeResult(level,PLANKS).isEmpty())needed=1;
            }
            if(recipe==TABLE&&item==Items.OAK_LOG&&MunicipalRawSupply.count(stock,Items.OAK_PLANKS)<4
                    &&!nativeResult(level,PLANKS).isEmpty())needed=1;
            maximum=Math.max(maximum,needed);
        }
        return maximum;
    }
    static long intakePrice(String item){return "minecraft:oak_slab".equals(item)||"minecraft:cobblestone".equals(item)?1:0;}
    static boolean available(ServerLevel level,CityLifeState state,CityLifeState.RepairJob job){return next(level,state,job)!=null;}
    static BlockPos approach(ServerLevel level,CityLifeState state,CityLifeState.RepairJob job){
        var batch=next(level,state,job);return batch==null?null:batch.station();
    }
    /** Called inside the existing reconstruction commit. A recipe step does
     * not advance repair, charge labor, pay wages or create a self-sale. */
    static boolean prepare(ServerLevel level,CityLifeState state,CityLifeState.RepairJob job,
                           CityLifeState.Property property,CityLifeState.Business company){
        if(!state.reconstructionCommit)return false;
        var source=target(level,state,job);var batch=source==null?null:next(level,state,job);
        if(batch==null||company==null||!source.id().equals(company.facility))return false;
        var worker=CityRepairCrew.reserveWorker(level,state,job,property,company);
        if(worker==null)worker=CityDevelopment.yieldForWorkshopAssetRepair(level,state,job,company);
        if(worker==null||worker.trip!=null||!worker.destination.isEmpty()||!source.id().equals(worker.location)
                ||worker.routine!=CityLifeState.Routine.WORKING)return true;
        var body=CityLifeService.transitBody(level,worker.id);
        if(!CityRepairCrew.present(level,body,source,batch.station())||!station(level,source,batch.recipe())
                ||MunicipalRepairSupply.storage(level,state,source)!=batch.barrel()
                ||!MunicipalRawSupply.unchanged(batch.barrel(),batch.before()))return true;
        MunicipalRawSupply.commit(batch.barrel(),batch.before(),batch.after());
        state.changed();SocietyServices.changed(level.getServer());return true;
    }
}
