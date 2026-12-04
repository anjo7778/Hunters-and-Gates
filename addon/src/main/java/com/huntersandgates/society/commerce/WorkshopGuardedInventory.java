package com.huntersandgates.society.commerce;

import com.huntersandgates.society.SocietyServices;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/** Dynamic protection of native inventory handles, including cached handles
 * obtained before a saved reservation exists. Simulations do not move stock.
 * No generic bypass or raw handler is exposed. Package-private insertion and extraction
 * are restricted to a persisted intent, exact native block and exact slot. */
public class WorkshopGuardedInventory implements IItemHandler {
    private static final ResourceLocation ANVIL=ResourceLocation.parse("slrforge:mana_anvil");
    private static final ResourceLocation PYLON=ResourceLocation.parse("slrforge:mana_pylon");
    private final BlockEntity owner;
    private final IItemHandler delegate;
    private WorkshopGuardedInventory(BlockEntity owner,IItemHandler delegate){
        this.owner=owner;this.delegate=delegate;
    }
    public static IItemHandler wrap(BlockEntity owner,IItemHandler delegate){
        if(delegate==null||delegate instanceof WorkshopGuardedInventory||owner==null)return delegate;
        var id=BuiltInRegistries.BLOCK.getKey(owner.getBlockState().getBlock());
        if(!ANVIL.equals(id)&&!PYLON.equals(id))return delegate;
        if(owner.getLevel()!=null&&owner.getLevel().isClientSide())return delegate;
        return delegate instanceof IItemHandlerModifiable modifiable
            ?new Modifiable(owner,modifiable):new WorkshopGuardedInventory(owner,delegate);
    }
    private boolean live(){
        if(owner.getLevel()==null||owner.isRemoved())return false;
        if(owner.getLevel().isClientSide())return true;
        if(!(owner.getLevel() instanceof ServerLevel level)||!level.getServer().isSameThread())return false;
        var pos=owner.getBlockPos();
        return level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)!=null
            &&level.getBlockEntity(pos)==owner;
    }
    private boolean protectedNow(){
        return owner.getLevel() instanceof ServerLevel level
            &&WorkshopAccess.denies(level,owner.getBlockPos(),false);
    }
    private boolean mayWrite(){return live()&&!protectedNow();}
    private static final class Modifiable extends WorkshopGuardedInventory implements IItemHandlerModifiable {
        private final IItemHandlerModifiable original;
        private Modifiable(BlockEntity owner,IItemHandlerModifiable original){super(owner,original);this.original=original;}
        @Override public void setStackInSlot(int slot,ItemStack stack){
            if(((WorkshopGuardedInventory)this).mayWrite())original.setStackInSlot(slot,stack);
        }
    }
    /** Called once per intended occupied slot by the unscheduled transfer
     * transaction. No arbitrary set, extraction, or Pylon writes. */
    boolean insertReserved(CommerceState state,WorkshopReservations.Job job,int slot,ItemStack stack){
        if(!live()||!(owner.getLevel() instanceof ServerLevel level)||stack.isEmpty()
                ||!owner.getBlockPos().equals(job.station())||!ANVIL.equals(BuiltInRegistries.BLOCK.getKey(owner.getBlockState().getBlock()))
                ||!WorkshopMachineCustody.marked(owner,job.id())||!WorkshopMachineCustody.marked(level,job)
                ||!WorkshopReservations.currentOriginals(state,job))return false;
        var services=SocietyServices.state(level.getServer());
        var transfer=state.workshopTransfers.get(job.id());
        if(services==null||services.commerce()!=state||transfer==null||transfer.phase()!=WorkshopTransfers.Phase.INTENT
                ||slot<0||slot>=delegate.getSlots()||!delegate.getStackInSlot(slot).isEmpty())return false;
        CompoundTag intended=transfer.insertion(slot);
        if(intended.isEmpty()||!ItemStack.matches(ItemStack.parseOptional(level.registryAccess(),intended),stack)
                ||!delegate.insertItem(slot,stack.copy(),true).isEmpty())return false;
        return delegate.insertItem(slot,stack.copy(),false).isEmpty()&&ItemStack.matches(delegate.getStackInSlot(slot),stack);
    }
    /** Only the current collection journal may remove an exact physical
     * output or the original reusable pattern. Never extract ingredients,
     * another job's items, or any Pylon inventory. */
    ItemStack extractReserved(CommerceState state,WorkshopReservations.Job job,int slot){
        if(!live()||!(owner.getLevel() instanceof ServerLevel level)
                ||!owner.getBlockPos().equals(job.station())
                ||!ANVIL.equals(BuiltInRegistries.BLOCK.getKey(owner.getBlockState().getBlock()))
                ||!WorkshopMachineCustody.marked(owner,job.id())||!WorkshopMachineCustody.marked(level,job)
                ||!WorkshopReservations.currentOriginals(state,job))return ItemStack.EMPTY;
        var services=SocietyServices.state(level.getServer());
        var transfer=state.workshopTransfers.get(job.id());
        if(services==null||services.commerce()!=state||transfer==null
                ||transfer.phase()!=WorkshopTransfers.Phase.COLLECTING
                ||slot<0||slot>=delegate.getSlots())return ItemStack.EMPTY;
        CompoundTag intended=slot==transfer.outputSlot()?transfer.expectedOutput():
            slot==transfer.patternSlot()?transfer.pattern():new CompoundTag();
        if(intended.isEmpty())return ItemStack.EMPTY;
        var expected=ItemStack.parseOptional(level.registryAccess(),intended);
        if(expected.isEmpty()||!ItemStack.matches(delegate.getStackInSlot(slot),expected)
                ||!ItemStack.matches(delegate.extractItem(slot,expected.getCount(),true),expected))return ItemStack.EMPTY;
        var actual=delegate.extractItem(slot,expected.getCount(),false);
        return ItemStack.matches(actual,expected)&&delegate.getStackInSlot(slot).isEmpty()?actual:ItemStack.EMPTY;
    }
    /** Only the persisted, reciprocal fuel intent may insert its one exact
     * original crystal. No arbitrary Pylon write or energy setter exists. */
    boolean insertFuel(CommerceState state,WorkshopFuel.Charge charge,ItemStack stack){
        if(!live()||!(owner.getLevel() instanceof ServerLevel level)||stack.isEmpty()||stack.getCount()!=1
                ||!owner.getBlockPos().equals(charge.pylon())||!PYLON.equals(BuiltInRegistries.BLOCK.getKey(owner.getBlockState().getBlock()))
                ||!WorkshopMachineCustody.fuelMarked(level,charge)||WorkshopMachineCustody.fuelWitness(level,charge)
                ||charge.phase()!=WorkshopFuel.Phase.INTENT||!WorkshopFuel.current(state,charge))return false;
        var services=SocietyServices.state(level.getServer());
        if(services==null||services.commerce()!=state||delegate.getSlots()!=1||!delegate.getStackInSlot(0).isEmpty())return false;
        var original=ItemStack.parseOptional(level.registryAccess(),state.lots.get(charge.lot()).stack);
        if(!com.huntersandgates.equipment.WorkshopSupplyCatalog.plain(original)
                ||!ItemStack.matches(original.copyWithCount(1),stack)
                ||!ItemStack.matches(ItemStack.parseOptional(level.registryAccess(),charge.unit()),stack)
                ||!delegate.insertItem(0,stack.copy(),true).isEmpty())return false;
        return delegate.insertItem(0,stack.copy(),false).isEmpty()&&ItemStack.matches(delegate.getStackInSlot(0),stack);
    }
    @Override public int getSlots(){return delegate.getSlots();}
    @Override public ItemStack getStackInSlot(int slot){
        if(!live())return ItemStack.EMPTY;
        // IItemHandler promises a non-modifiable view to the caller. Never
        // expose the underlying mutable stack through a cached handle.
        return delegate.getStackInSlot(slot).copy();
    }
    @Override public ItemStack insertItem(int slot,ItemStack stack,boolean simulate){
        if(!live()||!simulate&&protectedNow())return stack;
        return delegate.insertItem(slot,stack,simulate);
    }
    @Override public ItemStack extractItem(int slot,int amount,boolean simulate){
        if(!live()||!simulate&&protectedNow())return ItemStack.EMPTY;
        return delegate.extractItem(slot,amount,simulate);
    }
    @Override public int getSlotLimit(int slot){return delegate.getSlotLimit(slot);}
    @Override public boolean isItemValid(int slot,ItemStack stack){return live()&&delegate.isItemValid(slot,stack);}
}
