package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.city.infrastructure.MunicipalRegionalSmelter;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.tournament.TournamentService;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;

/** Finite raw iron and fuel are real public stock. The original native
 * furnace alone cooks; the regional worker only loads and collects actual
 * items. This is not an ore generator or a replacement smelting scheduler. */
final class MunicipalRegionalIronSupply {
    private MunicipalRegionalIronSupply(){}
    enum Kind { FUEL, LOAD, COLLECT, WAIT }
    record Plan(Kind kind,BlockPos position,FurnaceBlockEntity machine){
        boolean actionable(){return kind!=Kind.WAIT;}
    }

    private static boolean plain(ItemStack stack,Item item,int maximum){
        return stack.isEmpty()||MunicipalRepairSupply.matches(stack,item)&&stack.getCount()<=maximum;
    }
    private static FurnaceBlockEntity machine(ServerLevel level,InfrastructurePlan.Facility facility){
        if(!facility.regionalSmelting())return null;
        var pos=MunicipalRegionalSmelter.furnace(facility);
        if(!level.hasChunkAt(pos)||level.isOutsideBuildHeight(pos)||!level.getWorldBorder().isWithinBounds(pos)
                ||TrainingService.blocksAt(level,pos)||TournamentService.protectedBlock(level,pos))return null;
        var expected=ModernFacilityTemplates.block(facility,pos.getX(),pos.getY(),pos.getZ());
        var block=level.getBlockState(pos);
        if(expected==null||!expected.is(Blocks.FURNACE)||!block.is(Blocks.FURNACE)
                ||!block.setValue(FurnaceBlock.LIT,false).equals(expected)
                ||!(level.getBlockEntity(pos) instanceof FurnaceBlockEntity furnace)
                ||furnace.isRemoved()||furnace.getType()!=BlockEntityType.FURNACE||furnace.getContainerSize()!=3)return null;
        var tag=furnace.saveWithoutMetadata(level.registryAccess());
        if(tag.contains("CustomName")||!tag.getString("Lock").isEmpty()||tag.contains("LootTable")||tag.contains("LootTableSeed")
                ||!tag.contains("BurnTime",Tag.TAG_ANY_NUMERIC))return null;
        var input=furnace.getItem(0);var fuel=furnace.getItem(1);var output=furnace.getItem(2);
        if(!plain(input,Items.RAW_IRON,3)||!plain(fuel,Items.COAL,1)||!plain(output,Items.IRON_INGOT,3)
                ||input.getCount()+output.getCount()>3)return null;
        return furnace;
    }

    /** Simulate only the complete finite missing-iron path. A previously
     * usable pickaxe, actionable forestry or ready hardware recipe wins.
     * The detached stock never becomes actual ingots. */
    record Inputs(FurnaceBlockEntity machine,int ingots,int raw,boolean fuel){}
    static Inputs inputs(ServerLevel level,InfrastructurePlan.Facility facility,List<ItemStack> before,Item product){
        return inputs(level,facility,before,product,true);
    }
    /** Read only the same native furnace/recipe inputs while deciding whether
     * ordinary stone work would consume the last viable natural tool path.
     * Avoid calling the stone-work selector recursively. */
    static Inputs bootstrapInputs(ServerLevel level,InfrastructurePlan.Facility facility,List<ItemStack> before){
        return inputs(level,facility,before,Items.FURNACE,false);
    }
    private static Inputs inputs(ServerLevel level,InfrastructurePlan.Facility facility,List<ItemStack> before,Item product,boolean preferExistingWork){
        if(!level.getServer().isSameThread()||before.size()!=27||!facility.regionalSmelting()
                ||(product!=Items.FURNACE&&product!=Items.CRAFTING_TABLE&&product!=Items.LECTERN)
                ||MunicipalRegionalProduction.workpoint(level,facility,Items.FURNACE)==null
                ||MunicipalRawSupply.count(before,product)>0
                ||MunicipalRepairProduction.regionalHardwareFirstBatch(level,product,before)!=null)return null;
        if(product==Items.FURNACE){
            if(preferExistingWork&&(MunicipalRegionalStoneSupply.task(level,facility,before)!=null
                    ||MunicipalRegionalStoneSupply.replacementBatch(level,facility,before)!=null))return null;
        }else if(MunicipalTimberSupply.regionalTaskWithStock(level,facility,before,product)!=null)return null;
        return pickaxeInputs(level,facility,before);
    }
    /** The installed native furnace is distinct from exported hardware.
     * Construction may replace its real pickaxe even while a finished
     * furnace item remains in the same original reserve. */
    static Inputs pickaxeInputs(ServerLevel level,InfrastructurePlan.Facility facility,List<ItemStack> before){
        if(!level.getServer().isSameThread()||before.size()!=27||!facility.regionalSmelting()
                ||MunicipalRegionalProduction.workpoint(level,facility,Items.FURNACE)==null)return null;
        int missing=3-MunicipalRawSupply.count(before,Items.IRON_INGOT);
        if(missing<=0||missing>3)return null;
        var furnace=machine(level,facility);int ticks=MunicipalRawSupply.recipeTicks(level,Items.RAW_IRON);
        // One ordinary coal charge covers this bounded vanilla recipe path.
        // Native fuel behavior remains authoritative; a changed runtime
        // fuel or recipe can hold the actual process, never create ingots.
        if(furnace==null||ticks<=0||ticks>400)return null;
        var input=furnace.getItem(0);var fuel=furnace.getItem(1);var output=furnace.getItem(2);
        int needRaw=Math.max(0,missing-input.getCount()-output.getCount());
        int cooking=Math.max(0,missing-output.getCount());
        int burn=furnace.saveWithoutMetadata(level.registryAccess()).getInt("BurnTime");
        boolean fuelNeeded=cooking>0&&burn<cooking*ticks&&fuel.isEmpty();
        return new Inputs(furnace,missing,needRaw,fuelNeeded);
    }
    static Plan plan(ServerLevel level,InfrastructurePlan.Facility facility,List<ItemStack> before,Item product){
        var needs=inputs(level,facility,before,product);
        if(needs==null)return null;
        return plan(level,facility,before,needs,stock->{
            if(product==Items.FURNACE)return MunicipalRegionalStoneSupply.replacementBatch(level,facility,stock)!=null;
            var timber=MunicipalTimberSupply.regionalTaskWithStock(level,facility,stock,product);
            return timber!=null&&timber.kind()==MunicipalTimberSupply.Kind.TOOL;
        });
    }
    static Plan constructionPlan(ServerLevel level,InfrastructurePlan.Facility facility,List<ItemStack> before,
                                 MunicipalRegionalStoneSupply.ConstructionDemand demand){
        if(demand==null||MunicipalRegionalStoneSupply.constructionTask(level,facility,before,demand)!=null
                ||MunicipalRegionalStoneSupply.constructionReplacementBatch(level,facility,before,demand)!=null)return null;
        return plan(level,facility,before,pickaxeInputs(level,facility,before),
                stock->MunicipalRegionalStoneSupply.constructionReplacementBatch(level,facility,stock,demand)!=null);
    }
    static Plan constructionOutputPlan(ServerLevel level,InfrastructurePlan.Facility facility,List<ItemStack> before,
                                        MunicipalTimberSupply.ConstructionOutputDemand demand){
        if(demand==null||MunicipalTimberSupply.constructionOutputTaskWithStock(level,facility,before,demand)!=null)return null;
        return plan(level,facility,before,pickaxeInputs(level,facility,before),stock->{
            var timber=MunicipalTimberSupply.constructionOutputTaskWithStock(level,facility,stock,demand);
            return timber!=null&&timber.kind()==MunicipalTimberSupply.Kind.TOOL;
        });
    }
    private static Plan plan(ServerLevel level,InfrastructurePlan.Facility facility,List<ItemStack> before,Inputs needs,
                             java.util.function.Predicate<List<ItemStack>> downstream){
        if(needs==null)return null;
        var furnace=needs.machine();var output=furnace.getItem(2);
        var projected=new ArrayList<>(before);
        if(!MunicipalRawSupply.remove(projected,Items.RAW_IRON,needs.raw())
                ||needs.fuel()&&!MunicipalRawSupply.remove(projected,Items.COAL,1)
                ||!MunicipalRawSupply.insert(projected,new ItemStack(Items.IRON_INGOT,needs.ingots())))return null;
        if(!downstream.test(projected))return null;
        Kind kind=!output.isEmpty()?Kind.COLLECT:needs.fuel()?Kind.FUEL:needs.raw()>0?Kind.LOAD:Kind.WAIT;
        return new Plan(kind,MunicipalRegionalSmelter.furnace(facility),furnace);
    }

    private static int ordinarySlot(List<ItemStack> stock,Item item){
        for(int i=0;i<stock.size();i++)if(MunicipalRepairSupply.matches(stock.get(i),item)
                &&stock.get(i).getCount()<=stock.get(i).getMaxStackSize())return i;
        return -1;
    }
    /** Debit the single real source item before calling the native receiving
     * setter. An exact receiving-slot receipt settles even if notification
     * throws. Only unchanged original owners and an unchanged destination
     * can prove an ordinary refund; ambiguous callback mutation cannot mint. */
    private static boolean moveOne(Container from,int fromSlot,Container to,int toSlot,BooleanSupplier owners){
        var original=from.getItem(fromSlot).copy();var target=to.getItem(toSlot).copy();
        if(original.isEmpty()||original.getCount()>original.getMaxStackSize()||!owners.getAsBoolean()
                ||!target.isEmpty()&&(!ItemStack.isSameItemSameComponents(original,target)||target.getCount()>=target.getMaxStackSize()))return false;
        var remaining=original.getCount()==1?ItemStack.EMPTY:original.copyWithCount(original.getCount()-1);
        var expected=target.isEmpty()?original.copyWithCount(1):target.copyWithCount(target.getCount()+1);
        from.getItem(fromSlot).shrink(1);boolean accepted=false;
        try{
            to.setItem(toSlot,expected.copy());
        }finally{
            try{
                if(owners.getAsBoolean()){
                    accepted=ItemStack.matches(to.getItem(toSlot),expected);
                    if(!accepted&&ItemStack.matches(to.getItem(toSlot),target)
                            &&ItemStack.matches(from.getItem(fromSlot),remaining))from.setItem(fromSlot,original.copy());
                }
            }finally{
                try{from.setChanged();}finally{to.setChanged();}
            }
        }
        return accepted;
    }

    static boolean work(ServerLevel level,CityLifeState state,RepairJob job,InfrastructurePlan.Facility facility,
                        Civilian person,Villager body,BarrelBlockEntity barrel,Item product,Plan requested){
        return work(level,state,job,null,facility,person,body,barrel,product,requested);
    }
    static boolean workConstruction(ServerLevel level,CityLifeState state,MunicipalRegionalStoneSupply.ConstructionDemand demand,
                        InfrastructurePlan.Facility facility,Civilian person,Villager body,BarrelBlockEntity barrel,Plan requested){
        if(demand==null)return false;
        return work(level,state,null,demand,facility,person,body,barrel,Items.COBBLESTONE,requested);
    }
    private static boolean work(ServerLevel level,CityLifeState state,RepairJob job,
                        MunicipalRegionalStoneSupply.ConstructionDemand construction,InfrastructurePlan.Facility facility,
                        Civilian person,Villager body,BarrelBlockEntity barrel,Item product,Plan requested){
        var infrastructure=InfrastructureServer.planFor(level).orElse(null);
        BooleanSupplier demandCurrent=()->infrastructure!=null&&(construction!=null
                ?construction.equals(MunicipalRegionalStoneSupply.constructionDemand(level,state,infrastructure,facility))
                :job!=null&&MunicipalRegionalProduction.currentDemand(level,state,infrastructure,product)==job);
        return workSelected(level,state,facility,person,body,barrel,requested,demandCurrent,
                stock->construction==null?plan(level,facility,stock,product):constructionPlan(level,facility,stock,construction));
    }
    static boolean workConstructionOutput(ServerLevel level,CityLifeState state,MunicipalTimberSupply.ConstructionOutputDemand demand,
                                           InfrastructurePlan.Facility facility,Civilian person,Villager body,BarrelBlockEntity barrel,Plan requested){
        var infrastructure=InfrastructureServer.planFor(level).orElse(null);
        BooleanSupplier demandCurrent=()->infrastructure!=null&&demand!=null
                &&demand.equals(MunicipalTimberSupply.constructionOutputDemand(level,state,infrastructure,facility));
        return workSelected(level,state,facility,person,body,barrel,requested,demandCurrent,
                stock->constructionOutputPlan(level,facility,stock,demand));
    }
    /** One original native machine transfer transaction for every demand
     * kind. The caller supplies only exact read-only current-demand/plan
     * predicates; neither predicate can credit an item or advance cooking. */
    private static boolean workSelected(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility facility,
                                        Civilian person,Villager body,BarrelBlockEntity barrel,Plan requested,
                                        BooleanSupplier demandCurrent,java.util.function.Function<List<ItemStack>,Plan> select){
        var infrastructure=InfrastructureServer.planFor(level).orElse(null);
        if(state.reconstructionCommit||!demandCurrent.getAsBoolean()||requested==null||!requested.actionable()
                ||!facility.equals(MunicipalRegionalProduction.donor(level,state,infrastructure,person))
                ||MunicipalStorageRecovery.donorStock(level,state,facility)!=barrel
                ||!CityRepairCrew.present(level,body,facility,requested.position())||body.isOnFire()||body.isInWater())return false;
        var before=MunicipalRawSupply.snapshot(barrel);
        var current=select.apply(before);
        if(!requested.equals(current)||!MunicipalRawSupply.unchanged(barrel,before)||!demandCurrent.getAsBoolean())return false;
        var furnace=current.machine();var locker=MunicipalRepairSupply.locker(facility);
        BooleanSupplier owners=()->level.hasChunkAt(locker)&&level.hasChunkAt(current.position())
                &&level.getBlockEntity(locker)==barrel&&!barrel.isRemoved()
                &&level.getBlockEntity(current.position())==furnace&&!furnace.isRemoved();
        state.reconstructionCommit=true;
        try{
            if(current.kind()==Kind.COLLECT){
                var receipt=MunicipalSupplyIntake.receivingSlot(barrel,before,new ItemStack(Items.IRON_INGOT));
                return receipt!=null&&moveOne(furnace,2,barrel,receipt.slot(),owners);
            }
            var item=current.kind()==Kind.FUEL?Items.COAL:Items.RAW_IRON;
            int slot=ordinarySlot(before,item);
            return slot>=0&&moveOne(barrel,slot,furnace,current.kind()==Kind.FUEL?1:0,owners);
        }finally{
            try{state.changed();SocietyServices.changed(level.getServer());}finally{state.reconstructionCommit=false;}
        }
    }
}
