package com.huntersandgates.citylife;

import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Work ownership on actual native excavation items. Counts remain in the
 * original worker's native inventory; this class never creates stock or a
 * second saved material inventory. Caller admission owns the real worksite. */
public final class MunicipalRoadMaterial {
    private static final String KEY="huntersgates_municipal_road_material";
    public record Owner(UUID job,String infrastructure){
        public Owner{if(job==null||infrastructure==null||!infrastructure.matches("[a-f0-9]{64}"))throw new IllegalArgumentException("Invalid original road material owner");}
    }
    private MunicipalRoadMaterial(){}
    private static boolean ordinary(ItemStack actual){
        return actual!=null&&!actual.isEmpty()&&actual.getItem() instanceof BlockItem&&actual.getCount()<=actual.getMaxStackSize()
                &&ItemStack.isSameItemSameComponents(actual,new ItemStack(actual.getItem()));
    }
    public static void mark(ItemStack actual,Owner owner){
        if(!ordinary(actual))throw new IllegalArgumentException("Only actual ordinary native cover loot can be retained");
        var tag=new CompoundTag();tag.putInt("schema",1);tag.putUUID("job",owner.job());tag.putString("infrastructure",owner.infrastructure());
        var outer=new CompoundTag();outer.put(KEY,tag);actual.set(DataComponents.CUSTOM_DATA,CustomData.of(outer));
    }
    public static Optional<Owner> ownership(ItemStack actual){
        if(actual==null||actual.isEmpty())return Optional.empty();var custom=actual.get(DataComponents.CUSTOM_DATA);if(custom==null)return Optional.empty();
        var outer=custom.copyTag();if(!outer.getAllKeys().equals(Set.of(KEY))||!outer.contains(KEY,Tag.TAG_COMPOUND))return Optional.empty();
        var tag=outer.getCompound(KEY);
        if(!tag.getAllKeys().equals(Set.of("schema","job","infrastructure"))||!tag.contains("schema",Tag.TAG_INT)||tag.getInt("schema")!=1
                ||!tag.hasUUID("job")||!tag.contains("infrastructure",Tag.TAG_STRING))return Optional.empty();
        var plain=actual.copy();plain.remove(DataComponents.CUSTOM_DATA);if(!ordinary(plain))return Optional.empty();
        try{return Optional.of(new Owner(tag.getUUID("job"),tag.getString("infrastructure")));}catch(IllegalArgumentException invalid){return Optional.empty();}
    }
    public static int count(SimpleContainer inventory,Owner owner,Item item){
        int total=0;for(int slot=0;slot<inventory.getContainerSize();slot++){
            var stack=inventory.getItem(slot);if(stack.is(item)&&ownership(stack).filter(owner::equals).isPresent())total+=stack.getCount();
        }return total;
    }
    /** Preflight all native capacity. Success consumes the supplied actual
     * loot stack into native slots, including ordinary same-job stack merges. */
    public static boolean put(SimpleContainer inventory,ItemStack actual,Owner owner){
        if(ownership(actual).filter(owner::equals).isEmpty())return false;int space=0;
        for(int slot=0;slot<inventory.getContainerSize();slot++){
            var stack=inventory.getItem(slot);
            if(stack.isEmpty())space+=actual.getMaxStackSize();
            else if(ItemStack.isSameItemSameComponents(stack,actual))space+=Math.max(0,stack.getMaxStackSize()-stack.getCount());
        }
        if(space<actual.getCount())return false;
        for(int slot=0;slot<inventory.getContainerSize()&&!actual.isEmpty();slot++){
            var stack=inventory.getItem(slot);if(stack.isEmpty()||!ItemStack.isSameItemSameComponents(stack,actual))continue;
            int moved=Math.min(actual.getCount(),stack.getMaxStackSize()-stack.getCount());stack.grow(moved);actual.shrink(moved);
        }
        for(int slot=0;slot<inventory.getContainerSize()&&!actual.isEmpty();slot++)if(inventory.getItem(slot).isEmpty())
            inventory.setItem(slot,actual.split(Math.min(actual.getCount(),actual.getMaxStackSize())));
        inventory.setChanged();return actual.isEmpty();
    }
    /** Return unused actual recovered stacks at the original attended source.
     * The same stack moves from native inventory to a real empty native slot;
     * only its exact completed job marker is stripped after that native join. */
    public static boolean returnTo(net.minecraft.server.level.ServerLevel level,
            net.minecraft.world.level.block.entity.BarrelBlockEntity source,
            net.minecraft.world.entity.npc.Villager body,Owner owner,java.util.function.BooleanSupplier authorized){
        if(!level.getServer().isSameThread()||source==null||body==null||authorized==null||source.isRemoved()
                ||source.getLevel()!=level||body.level()!=level||!body.isAlive()||body.isRemoved()||body.isPassenger()
                ||level.getEntity(body.getUUID())!=body)return false;
        var position=source.getBlockPos();
        if(level.getChunkSource().getChunkNow(position.getX()>>4,position.getZ()>>4)==null
                ||level.getBlockEntity(position)!=source||body.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(position))>36
                ||!CityRepairCrew.loadedBetween(level,body.blockPosition(),position)||!authorized.getAsBoolean())return false;
        var hit=level.clip(new net.minecraft.world.level.ClipContext(body.getEyePosition(),net.minecraft.world.phys.Vec3.atCenterOf(position),
                net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,body));
        if(hit.getType()!=net.minecraft.world.phys.HitResult.Type.MISS&&!hit.getBlockPos().equals(position))return false;
        var inventory=body.getInventory();int needed=0,empty=0;
        for(int slot=0;slot<inventory.getContainerSize();slot++)if(ownership(inventory.getItem(slot)).filter(owner::equals).isPresent())needed++;
        for(int slot=0;slot<source.getContainerSize();slot++)if(source.getItem(slot).isEmpty())empty++;
        if(empty<needed)return false;
        for(int slot=0;slot<inventory.getContainerSize();slot++){
            if(ownership(inventory.getItem(slot)).filter(owner::equals).isEmpty())continue;
            int target=-1;for(int index=0;index<source.getContainerSize();index++)if(source.getItem(index).isEmpty()){target=index;break;}
            if(target<0||!authorized.getAsBoolean())return false;
            var actual=inventory.removeItemNoUpdate(slot);
            try{source.setItem(target,actual);}
            catch(RuntimeException failure){com.mojang.logging.LogUtils.getLogger().debug("Native recovered road material return needs inspection",failure);}
            finally{source.setChanged();inventory.setChanged();}
            if(source.isRemoved()||level.getBlockEntity(position)!=source||source.getItem(target)!=actual
                    ||!inventory.getItem(slot).isEmpty()||ownership(actual).filter(owner::equals).isEmpty())return false;
            actual.remove(DataComponents.CUSTOM_DATA);
        }
        return true;
    }

    /** Reserve only the exact job's native material before a world write.
     * An unavailable quantity leaves every slot unchanged. The caller owns
     * successful output until actual placement or an actual native return. */
    public static Optional<ItemStack> take(SimpleContainer inventory,Owner owner,Item item,int quantity){
        if(quantity<1||quantity>64||count(inventory,owner,item)<quantity)return Optional.empty();
        ItemStack result=ItemStack.EMPTY;int remaining=quantity;
        for(int slot=0;slot<inventory.getContainerSize()&&remaining>0;slot++){
            var stack=inventory.getItem(slot);if(!stack.is(item)||ownership(stack).filter(owner::equals).isEmpty())continue;
            var part=stack.split(Math.min(remaining,stack.getCount()));remaining-=part.getCount();
            if(result.isEmpty())result=part;else{result.grow(part.getCount());part.setCount(0);}
        }
        inventory.setChanged();return Optional.of(result);
    }
}
