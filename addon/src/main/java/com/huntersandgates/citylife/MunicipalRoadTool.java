package com.huntersandgates.citylife;

import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Ownership metadata on an actual finite native tool, never a saved tool
 * inventory or authority to recreate an absent ItemStack. The caller must
 * move the real source stack to the original worker's native equipment. */
public final class MunicipalRoadTool {
    private static final String KEY="huntersgates_municipal_road_tool";
    private static final Set<String> FIELDS=Set.of("schema","infrastructure","supplier","propertyVersion","lease","dropChanceBits");
    public record Lease(String infrastructure,String supplier,long propertyVersion,UUID id,int dropChanceBits){
        public Lease{
            if(infrastructure==null||!infrastructure.matches("[a-f0-9]{64}")||supplier==null||supplier.isEmpty()||supplier.length()>128
                    ||propertyVersion<0||id==null||!Float.isFinite(Float.intBitsToFloat(dropChanceBits)))
                throw new IllegalArgumentException("Invalid native road tool ownership");
        }
    }
    private MunicipalRoadTool(){}
    public static boolean ordinary(ItemStack stack){
        if(stack==null||!stack.is(Items.IRON_PICKAXE)||stack.getCount()!=1||stack.getDamageValue()<0||stack.getDamageValue()>=stack.getMaxDamage())return false;
        var expected=new ItemStack(Items.IRON_PICKAXE);expected.setDamageValue(stack.getDamageValue());
        return ItemStack.matches(stack,expected);
    }
    public static Optional<Lease> ownership(ItemStack actual){
        if(actual==null||actual.isEmpty())return Optional.empty();
        var custom=actual.get(DataComponents.CUSTOM_DATA);if(custom==null)return Optional.empty();
        var outer=custom.copyTag();if(!outer.getAllKeys().equals(Set.of(KEY))||!outer.contains(KEY,Tag.TAG_COMPOUND))return Optional.empty();
        var tag=outer.getCompound(KEY);
        if(!tag.getAllKeys().equals(FIELDS)||!tag.contains("schema",Tag.TAG_INT)||tag.getInt("schema")!=1
                ||!tag.contains("infrastructure",Tag.TAG_STRING)||!tag.contains("supplier",Tag.TAG_STRING)
                ||!tag.contains("propertyVersion",Tag.TAG_LONG)||!tag.hasUUID("lease")||!tag.contains("dropChanceBits",Tag.TAG_INT))return Optional.empty();
        var plain=actual.copy();plain.remove(DataComponents.CUSTOM_DATA);if(!ordinary(plain))return Optional.empty();
        try{return Optional.of(new Lease(tag.getString("infrastructure"),tag.getString("supplier"),tag.getLong("propertyVersion"),tag.getUUID("lease"),tag.getInt("dropChanceBits")));}
        catch(IllegalArgumentException invalid){return Optional.empty();}
    }
    public static void mark(ItemStack actual,Lease lease){
        if(!ordinary(actual))throw new IllegalArgumentException("Only the actual ordinary source tool can be issued");
        var tag=new CompoundTag();tag.putInt("schema",1);tag.putString("infrastructure",lease.infrastructure());tag.putString("supplier",lease.supplier());
        tag.putLong("propertyVersion",lease.propertyVersion());tag.putUUID("lease",lease.id());tag.putInt("dropChanceBits",lease.dropChanceBits());
        var outer=new CompoundTag();outer.put(KEY,tag);actual.set(DataComponents.CUSTOM_DATA,CustomData.of(outer));
    }
    /** Strip only our exact lease from the real returning stack. Unknown
     * components are preserved by refusing the return rather than rewriting. */
    public static boolean release(ItemStack actual,Lease expected){
        if(ownership(actual).filter(expected::equals).isEmpty())return false;
        actual.remove(DataComponents.CUSTOM_DATA);return true;
    }
    /** Move one real issued source tool. The caller supplies its original
     * public worksite/property admission. An attempted native equipment
     * callback is never refunded by fabricating another tool in stock. The
     * returned lease must be retained even if equipment needs inspection. */
    public static Optional<Lease> issue(ServerLevel level,BarrelBlockEntity source,Villager worker,
            String infrastructure,String supplier,long propertyVersion,BooleanSupplier authorized){
        if(!level.getServer().isSameThread()||source==null||worker==null||authorized==null
                ||source.isRemoved()||source.getLevel()!=level||!worker.isAlive()||worker.isRemoved()||worker.isPassenger()
                ||worker.level()!=level||level.getEntity(worker.getUUID())!=worker||!worker.getMainHandItem().isEmpty())return Optional.empty();
        var pos=source.getBlockPos();
        if(level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)==null||level.getBlockEntity(pos)!=source
                ||worker.distanceToSqr(Vec3.atCenterOf(pos))>36||!CityRepairCrew.loadedBetween(level,worker.blockPosition(),pos)||!authorized.getAsBoolean())return Optional.empty();
        var hit=level.clip(new ClipContext(worker.getEyePosition(),Vec3.atCenterOf(pos),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,worker));
        if(hit.getType()!=HitResult.Type.MISS&&!hit.getBlockPos().equals(pos))return Optional.empty();
        var drops=worker.saveWithoutId(new CompoundTag()).getList("HandDropChances",Tag.TAG_FLOAT);
        if(drops.size()!=2||!Float.isFinite(drops.getFloat(0)))return Optional.empty();
        int slot=-1;for(int index=0;index<source.getContainerSize();index++)if(ordinary(source.getItem(index))){slot=index;break;}
        if(slot<0)return Optional.empty();
        var lease=new Lease(infrastructure,supplier,propertyVersion,UUID.randomUUID(),Float.floatToRawIntBits(drops.getFloat(0)));
        var actual=source.removeItemNoUpdate(slot);
        if(!ordinary(actual)){
            if(!actual.isEmpty()&&source.getItem(slot).isEmpty())source.setItem(slot,actual);
            source.setChanged();return Optional.empty();
        }
        mark(actual,lease);worker.setGuaranteedDrop(EquipmentSlot.MAINHAND);
        try{worker.setItemInHand(InteractionHand.MAIN_HAND,actual);}
        catch(RuntimeException failure){com.mojang.logging.LogUtils.getLogger().debug("Native municipal tool equipment needs inspection",failure);}
        finally{
            if(ownership(worker.getMainHandItem()).filter(lease::equals).isEmpty())worker.setDropChance(EquipmentSlot.MAINHAND,Float.intBitsToFloat(lease.dropChanceBits()));
            source.setChanged();
        }
        return Optional.of(lease);
    }
    /** Return the same worn native stack, after real attendance at its source.
     * Clearing equipment precedes native container callbacks; an uncertain
     * callback keeps the lease for inspection rather than issuing a refund. */
    public static boolean returnTo(ServerLevel level,BarrelBlockEntity source,Villager worker,
            Lease lease,BooleanSupplier authorized){
        if(!level.getServer().isSameThread()||source==null||worker==null||lease==null||authorized==null
                ||source.isRemoved()||source.getLevel()!=level||!worker.isAlive()||worker.isRemoved()||worker.isPassenger()
                ||worker.level()!=level||level.getEntity(worker.getUUID())!=worker
                ||ownership(worker.getMainHandItem()).filter(lease::equals).isEmpty())return false;
        var pos=source.getBlockPos();
        if(level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)==null||level.getBlockEntity(pos)!=source
                ||worker.distanceToSqr(Vec3.atCenterOf(pos))>36||!CityRepairCrew.loadedBetween(level,worker.blockPosition(),pos)
                ||!authorized.getAsBoolean())return false;
        var hit=level.clip(new ClipContext(worker.getEyePosition(),Vec3.atCenterOf(pos),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,worker));
        if(hit.getType()!=HitResult.Type.MISS&&!hit.getBlockPos().equals(pos))return false;
        int slot=-1;for(int index=0;index<source.getContainerSize();index++)if(source.getItem(index).isEmpty()){slot=index;break;}
        if(slot<0)return false;
        var actual=worker.getMainHandItem();
        try{worker.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);}
        catch(RuntimeException failure){com.mojang.logging.LogUtils.getLogger().debug("Native municipal tool removal needs inspection",failure);}
        if(ownership(worker.getMainHandItem()).filter(lease::equals).isPresent())return false;
        worker.setDropChance(EquipmentSlot.MAINHAND,Float.intBitsToFloat(lease.dropChanceBits()));
        try{source.setItem(slot,actual);}
        catch(RuntimeException failure){com.mojang.logging.LogUtils.getLogger().debug("Native municipal tool return needs inspection",failure);}
        finally{source.setChanged();}
        if(source.isRemoved()||level.getBlockEntity(pos)!=source||source.getItem(slot)!=actual
                ||!worker.getMainHandItem().isEmpty()||ownership(actual).filter(lease::equals).isEmpty())return false;
        return release(actual,lease);
    }

    /** Native durability, including actual breakage; no clock or mining
     * progress is granted here. Only the original equipped lease is worn. */
    public static boolean wear(ServerLevel level,Villager worker,Lease lease){
        if(!level.getServer().isSameThread()||worker==null||worker.level()!=level||!worker.isAlive()||worker.isRemoved()
                ||level.getEntity(worker.getUUID())!=worker||ownership(worker.getMainHandItem()).filter(lease::equals).isEmpty())return false;
        var actual=worker.getMainHandItem();actual.hurtAndBreak(1,worker,EquipmentSlot.MAINHAND);
        if(worker.getMainHandItem().isEmpty())worker.setDropChance(EquipmentSlot.MAINHAND,Float.intBitsToFloat(lease.dropChanceBits()));
        return true;
    }
}
