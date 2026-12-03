package com.huntersandgates.society.commerce;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/** Dynamic protection of native inventory handles, including cached handles
 * obtained before a saved reservation exists. Simulations do not move stock.
 * No privileged write path is exposed in this pre-transfer checkpoint. */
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
