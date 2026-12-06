package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.city.infrastructure.MunicipalPowerFixtures;
import com.huntersandgates.city.infrastructure.MunicipalWaterFixtures;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** The original public facility barrel is the worksite's material inventory.
 * No stock is created from a treasury payment. Versioned utility and approved
 * full-block structural cells use this contract; other repairs retain theirs. */
public final class MunicipalRepairSupply {
    record Required(Item item,BlockState replacement){}
    record Input(BlockPos locker,BarrelBlockEntity barrel,int slot,Required required){}
    private MunicipalRepairSupply(){}

    private static Block expected(InfrastructurePlan.Facility f,BlockPos pos){
        if(!f.municipalMaterialRepairPilot())return null;
        for(var cell:MunicipalPowerFixtures.cells(f))if(cell.position().equals(pos))return cell.block();
        for(var cell:MunicipalWaterFixtures.cells(f))if(cell.position().equals(pos))return cell.block();
        return structuralCell(f,pos);
    }
    /** Only the saved new template's simple full-block structural cells.
     * No door half, waterlogged block, storage, furnishings or arbitrary player block. */
    static Block structuralCell(InfrastructurePlan.Facility f,BlockPos pos){
        if(!f.municipalStructuralRepairPilot()||pos.getY()<f.groundY())return null;
        var original=ModernFacilityTemplates.block(f,pos.getX(),pos.getY(),pos.getZ());
        if(original==null||original.isAir()||original.hasBlockEntity()||!original.getFluidState().isEmpty()
                ||!RepairMaterialPolicy.structural(BuiltInRegistries.BLOCK.getKey(original.getBlock()).toString()))return null;
        return original.getBlock();
    }
    static boolean required(InfrastructurePlan.Facility f,BlockPos pos){return expected(f,pos)!=null;}
    static Required requiredItem(InfrastructurePlan.Facility f,BlockPos pos,BlockState original){
        Block expected=expected(f,pos);
        if(expected==null)return null;
        // A cauldron item does not contain water. A destroyed cistern is
        // reconstructed dry and needs an actual separate refill.
        if(expected==Blocks.WATER_CAULDRON&&(original.is(Blocks.WATER_CAULDRON)||original.is(Blocks.CAULDRON)))
            return new Required(Items.CAULDRON,Blocks.CAULDRON.defaultBlockState());
        if(!original.is(expected)||original.hasBlockEntity()||!original.getFluidState().isEmpty()||expected.asItem()==Items.AIR)return null;
        return new Required(expected.asItem(),original);
    }
    public static BlockPos locker(InfrastructurePlan.Facility f){
        var box=f.footprint();
        return f.municipalRepairSupplier()?new BlockPos(box.minX()+6,f.groundY()+1,box.minZ()+12)
                :new BlockPos(box.minX()+4,f.groundY()+1,box.maxZ()-3);
    }
    static BarrelBlockEntity storage(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility f){
        var plan=InfrastructureServer.planFor(level).orElse(null);
        var property=state.property(f.id());
        if(!MunicipalPowerService.bound(state,plan)||!(f.municipalMaterialRepairPilot()||f.municipalRepairSupplier())
                ||plan.facility(f.id()).filter(f::equals).isEmpty()||!InfrastructureServer.isReady(level,f.id())
                ||property==null||!property.owner().equals(CityLifeState.Owner.publicOwner(f.countryId()))
                ||property.country()!=f.countryId()||property.city()!=f.cityId()||!property.kind().equals(f.kind().name())
                ||property.locked()||property.renter()!=null)return null;
        BlockPos pos=locker(f);
        var expected=ModernFacilityTemplates.block(f,pos.getX(),pos.getY(),pos.getZ());
        if(expected==null||!expected.is(Blocks.BARREL)||!level.hasChunkAt(pos)||!level.getBlockState(pos).is(Blocks.BARREL))return null;
        return level.getBlockEntity(pos) instanceof BarrelBlockEntity barrel&&!barrel.isRemoved()?barrel:null;
    }
    static boolean matches(ItemStack stack,Item item){
        return !stack.isEmpty()&&ItemStack.isSameItemSameComponents(stack,new ItemStack(item));
    }
    static Input prepare(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility f,BlockPos pos,BlockState original){
        Required required=requiredItem(f,pos,original);
        if(required==null)return null;
        BarrelBlockEntity barrel=storage(level,state,f);
        if(barrel==null)return null;
        for(int slot=0;slot<barrel.getContainerSize();slot++)
            if(matches(barrel.getItem(slot),required.item()))return new Input(locker(f),barrel,slot,required);
        return null;
    }
    /** Reserve exactly one ordinary native item before the real world write.
     * All operations run on the server thread. Failed writes return that item,
     * preferring its original slot, without overwriting a changed stack. */
    static boolean consumeForWrite(ServerLevel level,Input input,BooleanSupplier write){
        return consumeForWrite(level,input,ItemStack.EMPTY,write);
    }
    /** A native recipe remainder, such as a bucket, must fit before work.
     * Ordinary block repairs continue to use the no-remainder overload. */
    static boolean consumeForWrite(ServerLevel level,Input input,ItemStack remainder,BooleanSupplier write){
        if(input==null||!level.getServer().isSameThread()||!level.hasChunkAt(input.locker())
                ||level.getBlockEntity(input.locker())!=input.barrel()
                ||!matches(input.barrel().getItem(input.slot()),input.required().item()))return false;
        if(!remainder.isEmpty()){
            var after=MunicipalRawSupply.snapshot(input.barrel());var held=after.get(input.slot());
            after.set(input.slot(),held.getCount()==1?ItemStack.EMPTY:held.copyWithCount(held.getCount()-1));
            if(!MunicipalRawSupply.insert(after,remainder))return false;
        }
        ItemStack reserved=input.barrel().removeItem(input.slot(),1);
        if(reserved.isEmpty())return false;
        boolean completed=false;
        try{
            if(!matches(reserved,input.required().item())||reserved.getCount()!=1)return false;
            completed=write.getAsBoolean();return completed;
        }finally{
            if(!completed)refund(level,input,reserved);
            else if(!remainder.isEmpty())refund(level,input,remainder.copy());
            if(!input.barrel().isRemoved())input.barrel().setChanged();
        }
    }
    private static void refund(ServerLevel level,Input input,ItemStack item){
        var barrel=input.barrel();
        if(!barrel.isRemoved()&&level.hasChunkAt(input.locker())&&level.getBlockEntity(input.locker())==barrel){
            for(int offset=0;offset<barrel.getContainerSize();offset++){
                int slot=(input.slot()+offset)%barrel.getContainerSize();
                var existing=barrel.getItem(slot);
                if(existing.isEmpty()){barrel.setItem(slot,item);return;}
                if(ItemStack.isSameItemSameComponents(existing,item)&&existing.getCount()+item.getCount()<=existing.getMaxStackSize()){
                    existing.grow(item.getCount());barrel.setChanged();return;
                }
            }
        }
        // A synchronous callback displaced the original container/slot. Keep
        // the exact returned item in the already loaded worksite, not a new stock count.
        var p=input.locker();
        var dropped=new ItemEntity(level,p.getX()+.5,p.getY()+1,p.getZ()+.5,item);
        if(!level.addFreshEntity(dropped))throw new IllegalStateException("Could not return reserved repair material");
    }
    /** Insert exactly one ordinary item, preserving every unrelated slot. */
    static boolean insert(BarrelBlockEntity barrel,ItemStack item){
        if(barrel==null||barrel.isRemoved()||item.isEmpty()||item.getCount()!=1)return false;
        for(int slot=0;slot<barrel.getContainerSize();slot++){
            var stack=barrel.getItem(slot);
            if(ItemStack.isSameItemSameComponents(stack,item)&&stack.getCount()<stack.getMaxStackSize()){
                stack.grow(1);barrel.setChanged();return true;
            }
        }
        for(int slot=0;slot<barrel.getContainerSize();slot++)if(barrel.getItem(slot).isEmpty()){
            barrel.setItem(slot,item);barrel.setChanged();return true;
        }
        return false;
    }
    static String materialStatus(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility f,BlockPos pos,BlockState original){
        var required=requiredItem(f,pos,original);
        if(required==null)return "Original block state has no supported material-backed repair.";
        String item=BuiltInRegistries.ITEM.getKey(required.item()).toString();
        var locker=locker(f);
        return (prepare(level,state,f,pos,original)==null?"Awaiting ":"Available: ")+item+" ×1; public supply barrel "+locker.getX()+", "+locker.getY()+", "+locker.getZ()+"."+(required.replacement().is(Blocks.CAULDRON)?" Refill the repaired cistern separately.":"");
    }
}
