package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.city.infrastructure.MunicipalPowerFixtures;
import com.huntersandgates.city.infrastructure.MunicipalWaterFixtures;
import com.huntersandgates.city.infrastructure.MunicipalWaterReservoir;
import java.util.ArrayList;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/** The original public facility barrel is the worksite's material inventory.
 * No stock is created from a treasury payment. Versioned utility and approved
 * structural-repair cohort use this contract; earlier policies retain theirs. */
public final class MunicipalRepairSupply {
    record Required(Item item,BlockState replacement,int count){
        Required(Item item,BlockState replacement){this(item,replacement,1);}
        Required{if(item==null||item==Items.AIR||replacement==null||count<1||count>2)throw new IllegalArgumentException("Invalid finite repair material");}
    }
    record Input(BlockPos locker,BarrelBlockEntity barrel,int slot,Required required){}
    private MunicipalRepairSupply(){}

    private static Block expected(InfrastructurePlan.Facility f,BlockPos pos){
        if(waterReservoir(f,pos))return Blocks.WATER_CAULDRON;
        if(!f.municipalMaterialRepairPilot())return null;
        for(var cell:MunicipalPowerFixtures.cells(f))if(cell.position().equals(pos))return cell.block();
        for(var cell:MunicipalWaterFixtures.cells(f))if(cell.position().equals(pos))return cell.block();
        return structuralCell(f,pos);
    }
    /** Finite source contents are never a treasury-backed replacement item.
     * Only these frozen original supplier cells gain the dry-container repair
     * contract; no other workshop material or legacy geometry is broadened. */
    static boolean waterReservoir(InfrastructurePlan.Facility f,BlockPos pos){
        return f!=null&&f.municipalWaterSupplier()&&MunicipalWaterReservoir.cells(f).contains(pos);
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
    /** Every recorded repair in the supplied structural cohort must resolve
     * a finite material. Unsupported records must never use the legacy branch. */
    static boolean required(InfrastructurePlan.Facility f,BlockPos pos){return f.municipalStructuralRepairPilot()||expected(f,pos)!=null||MunicipalWorkshopAssets.cell(f,pos);}
    static Required requiredItem(InfrastructurePlan.Facility f,BlockPos pos,BlockState original){
        if(MunicipalWorkshopAssets.cell(f,pos))return MunicipalWorkshopAssets.required(f,pos,original);
        if(original==null||original.isAir()||original.hasBlockEntity()||!original.getFluidState().isEmpty())return null;
        Block expected=expected(f,pos);
        if(expected==null&&!f.municipalStructuralRepairPilot())return null;
        if(!f.footprint().contains(pos.getX(),pos.getZ())||pos.getY()<f.minimumY()||pos.getY()>f.maximumY()
                ||com.huntersandgates.city.infrastructure.MunicipalOreYard.cell(f,pos)!=null)return null;
        // A cauldron item does not contain water. A destroyed cistern is
        // reconstructed dry and needs an actual separate refill.
        if((expected==Blocks.WATER_CAULDRON||f.municipalStructuralRepairPilot()&&original.is(Blocks.WATER_CAULDRON))
                &&(original.is(Blocks.WATER_CAULDRON)||original.is(Blocks.CAULDRON)))
            return new Required(Items.CAULDRON,Blocks.CAULDRON.defaultBlockState());
        if(expected!=null&&!MunicipalPowerFixtures.intact(original,expected))return null;
        var item=original.getBlock().asItem();
        if(!(item instanceof BlockItem blockItem)||blockItem.getBlock()!=original.getBlock()
                ||!BuiltInRegistries.ITEM.getKey(item).toString().equals(RepairMaterialPolicy.itemFor(BuiltInRegistries.BLOCK.getKey(original.getBlock()).toString())))return null;
        int count=original.getBlock() instanceof SlabBlock&&original.getValue(SlabBlock.TYPE)==SlabType.DOUBLE?2:1;
        return new Required(item,original,count);
    }
    public static BlockPos locker(InfrastructurePlan.Facility f){
        var box=f.footprint();
        return f.municipalRepairSupplier()?new BlockPos(box.minX()+6,f.groundY()+1,box.minZ()+12)
                :new BlockPos(box.minX()+4,f.groundY()+1,box.maxZ()-3);
    }
    /** Inspect serialized native metadata before any slot access. Reading
     * a randomizable container's slots can realize pending loot. A foreign
     * named, locked or loot-backed barrel is not managed reserve stock,
     * even when it happens to occupy the original public locker cell. */
    static boolean ordinaryContainer(ServerLevel level,BarrelBlockEntity barrel){
        if(barrel==null||barrel.isRemoved()||barrel.getType()!=BlockEntityType.BARREL
                ||barrel.getContainerSize()!=27)return false;
        var tag=barrel.saveWithoutMetadata(level.registryAccess());
        return !tag.contains("LootTable")&&!tag.contains("LootTableSeed")&&!tag.contains("CustomName")
                &&tag.getString("Lock").isEmpty();
    }
    static BarrelBlockEntity storage(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility f){
        var plan=InfrastructureServer.planFor(level).orElse(null);
        var property=state.property(f.id());
        if(!MunicipalPowerService.bound(state,plan)||!(f.municipalMaterialRepairPilot()||f.municipalRepairSupplier()||plan.municipalFreightOrigin(f)&&f.regionalRecoveryDonor())
                ||plan.facility(f.id()).filter(f::equals).isEmpty()||!InfrastructureServer.isReady(level,f.id())
                ||property==null||!property.owner().equals(CityLifeState.Owner.publicOwner(f.countryId()))
                ||property.country()!=f.countryId()||property.city()!=f.cityId()||!property.kind().equals(f.kind().name())
                ||property.locked()||property.renter()!=null)return null;
        BlockPos pos=locker(f);
        var expected=ModernFacilityTemplates.block(f,pos.getX(),pos.getY(),pos.getZ());
        if(expected==null||!expected.is(Blocks.BARREL)||!level.hasChunkAt(pos)||!level.getBlockState(pos).is(Blocks.BARREL))return null;
        return level.getBlockEntity(pos) instanceof BarrelBlockEntity barrel&&ordinaryContainer(level,barrel)?barrel:null;
    }
    static boolean matches(ItemStack stack,Item item){
        return !stack.isEmpty()&&ItemStack.isSameItemSameComponents(stack,new ItemStack(item));
    }
    static Input prepare(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility f,BlockPos pos,BlockState original){
        Required required=requiredItem(f,pos,original);
        if(required==null)return null;
        BarrelBlockEntity barrel=storage(level,state,f);
        if(barrel==null||MunicipalRawSupply.count(MunicipalRawSupply.snapshot(barrel),required.item())<required.count())return null;
        for(int slot=0;slot<barrel.getContainerSize();slot++)
            if(matches(barrel.getItem(slot),required.item()))return new Input(locker(f),barrel,slot,required);
        return null;
    }
    /** Reserve the exact ordinary native quantity before the real world write.
     * All operations run on the server thread. A failed legacy utility write
     * returns its item, preferring the original slot without overwriting stock. */
    static boolean consumeForWrite(ServerLevel level,Input input,BooleanSupplier write){
        return consumeForWrite(level,input,ItemStack.EMPTY,write);
    }
    /** The supplied cohort can leave a changed native fragment that cannot be
     * rolled back safely. That actual material keeps its input; failed work
     * still receives no fee or cursor credit. This transient outcome also
     * remains available when the native writer throws. */
    static boolean consumeForWrite(ServerLevel level,Input input,MunicipalRepairUnit.WriteAttempt write){
        return consumeForWrite(level,input,ItemStack.EMPTY,
                ()->write.write()==MunicipalRepairUnit.WriteOutcome.COMPLETED,
                ()->write.outcome()==MunicipalRepairUnit.WriteOutcome.ROLLED_BACK);
    }
    /** A native recipe remainder, such as a bucket, must fit before work.
     * Ordinary block repairs continue to use the no-remainder overload. */
    static boolean consumeForWrite(ServerLevel level,Input input,ItemStack remainder,BooleanSupplier write){
        return consumeForWrite(level,input,remainder,write,()->true);
    }
    private static boolean consumeForWrite(ServerLevel level,Input input,ItemStack remainder,BooleanSupplier write,BooleanSupplier refundFailure){
        return exchangeForWrite(level,input,remainder,write,refundFailure,()->false);
    }
    /** A callback failure may still leave the completed world state.
     * Return the verified container result instead of duplicating the
     * original material; unknown/conflicting states retain the reservation. */
    static boolean exchangeForWrite(ServerLevel level,Input input,ItemStack remainder,BooleanSupplier write,
                                    BooleanSupplier refundFailure,BooleanSupplier remainderOnFailure){
        return exchangeForWrite(level,input,remainder,write,refundFailure,remainderOnFailure,()->{});
    }
    /** The original work owner may retain a container-return receipt only
     * after that actual remainder reached native inventory or a native drop.
     * This also runs for a verified completed world write whose callback threw. */
    static boolean exchangeForWrite(ServerLevel level,Input input,ItemStack remainder,BooleanSupplier write,
                                    BooleanSupplier refundFailure,BooleanSupplier remainderOnFailure,Runnable remainderSettled){
        if(input==null||!level.getServer().isSameThread()||!level.hasChunkAt(input.locker())
                ||level.getBlockEntity(input.locker())!=input.barrel()
                ||!matches(input.barrel().getItem(input.slot()),input.required().item()))return false;
        var before=MunicipalRawSupply.snapshot(input.barrel());var after=new ArrayList<>(before);
        int left=input.required().count();
        for(int offset=0;offset<after.size()&&left>0;offset++){
            int slot=(input.slot()+offset)%after.size();var held=after.get(slot);
            if(!matches(held,input.required().item()))continue;
            int used=Math.min(left,held.getCount());left-=used;
            after.set(slot,used==held.getCount()?ItemStack.EMPTY:held.copyWithCount(held.getCount()-used));
        }
        if(left!=0)return false;
        if(!remainder.isEmpty()&&!MunicipalRawSupply.insert(new ArrayList<>(after),remainder))return false;
        if(!MunicipalRawSupply.unchanged(input.barrel(),before))return false;
        // Reserve the actual plain stacks without notifying a comparator in
        // the middle of a multi-slot removal. The native notification belongs
        // inside the same refund boundary as the world write. The saved
        // courier remains one item; a double slab can still take two trips.
        for(int slot=0;slot<before.size();slot++){
            int removed=before.get(slot).getCount()-after.get(slot).getCount();
            if(removed>0)input.barrel().getItem(slot).shrink(removed);
        }
        ItemStack reserved=new ItemStack(input.required().item(),input.required().count());
        boolean notified=false,completed=false;
        try{
            input.barrel().setChanged();notified=true;
            completed=write.getAsBoolean();return completed;
        }finally{
            if(notified&&(completed||!remainder.isEmpty()&&remainderOnFailure.getAsBoolean())){
                if(!remainder.isEmpty()){
                    refund(level,input,remainder.copy(),remainderSettled);
                }
            }else if(!notified||refundFailure.getAsBoolean())refund(level,input,reserved);
            if(!input.barrel().isRemoved())input.barrel().setChanged();
        }
    }
    private static void refund(ServerLevel level,Input input,ItemStack item){
        refund(level,input,item,()->{});
    }
    private static void refund(ServerLevel level,Input input,ItemStack item,Runnable settled){
        var barrel=input.barrel();
        if(!barrel.isRemoved()&&level.hasChunkAt(input.locker())&&level.getBlockEntity(input.locker())==barrel){
            for(int offset=0;offset<barrel.getContainerSize();offset++){
                int slot=(input.slot()+offset)%barrel.getContainerSize();
                var existing=barrel.getItem(slot);
                if(existing.isEmpty()){
                    // The original native slot setter installs before its
                    // comparator callback. Its actual container receipt must
                    // survive a callback exception after that installation.
                    try{barrel.setItem(slot,item);}finally{settled.run();}
                    return;
                }
                if(ItemStack.isSameItemSameComponents(existing,item)&&existing.getCount()+item.getCount()<=existing.getMaxStackSize()){
                    existing.grow(item.getCount());try{barrel.setChanged();}finally{settled.run();}return;
                }
            }
        }
        // A synchronous callback displaced the original container/slot. Keep
        // the exact returned item in the already loaded worksite, not a new stock count.
        var p=input.locker();
        var dropped=new ItemEntity(level,p.getX()+.5,p.getY()+1,p.getZ()+.5,item);
        boolean added=false;
        try{
            added=level.addFreshEntity(dropped);
            if(!added)throw new IllegalStateException("Could not return reserved repair material");
        }finally{if(added||level.getEntity(dropped.getUUID())==dropped)settled.run();}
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
        return (prepare(level,state,f,pos,original)==null?"Awaiting ":"Available: ")+item+" ×"+required.count()+"; public supply barrel "+locker.getX()+", "+locker.getY()+", "+locker.getZ()+"."+(required.replacement().is(Blocks.CAULDRON)?" Refill the repaired cistern separately.":"");
    }
}
