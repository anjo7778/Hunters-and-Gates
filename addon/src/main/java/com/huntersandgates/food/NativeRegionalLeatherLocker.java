package com.huntersandgates.food;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.CityLifeState.FoodIntakeReceipt;
import com.huntersandgates.citylife.CityLifeState.NativeLeatherRelease;
import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.food.economy.RegionalLeatherHandoff;
import com.huntersandgates.society.commerce.WorkshopSaveCheckpoint;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** Native endpoint for the isolated handoff; not registered as a runtime
 * caller. Exact original recovery template mapping is required and is
 * unavailable until the separate city-recovery stack is reconciled.
 * Pending native markers fail closed, including after callback interruption. */
final class NativeRegionalLeatherLocker {
    private NativeRegionalLeatherLocker(){}
    private static final String KEY="hg_regional_leather_release";
    private static final Set<String> POLICIES=Set.of("modern_furnished_v8_regional_manufacturing",
            "modern_furnished_v9_regional_extraction","modern_furnished_v10_regional_forestry",
            "modern_furnished_v11_regional_smelting","modern_furnished_v12_regional_ore","modern_furnished_v13_regional_cane");

    static BarrelBlockEntity locker(ServerLevel level,CityLifeState city,String destination){
        if(level==null||city==null||level!=level.getServer().overworld()||!level.getServer().isSameThread())return null;
        var plan=InfrastructureServer.planFor(level).orElse(null);
        var f=plan==null?null:plan.facility(destination).orElse(null);var p=city.property(destination);
        if(f==null||!plan.fingerprint().equals(city.infrastructureFingerprint())||!POLICIES.contains(f.templateId())
                ||!f.kind().name().equals("GOVERNMENT")||!InfrastructureServer.isReady(level,destination)
                ||p==null||p.country()!=f.countryId()||p.city()!=f.cityId()||!p.kind().equals("GOVERNMENT")
                ||!p.owner().equals(CityLifeState.Owner.publicOwner(p.country()))||p.locked()||p.listed()||p.renter()!=null)return null;
        var pos=new BlockPos(f.footprint().minX()+4,f.groundY()+1,f.footprint().maxZ()-3);
        var expected=ModernFacilityTemplates.block(f,pos.getX(),pos.getY(),pos.getZ());
        if(expected==null||!expected.is(Blocks.BARREL)||!level.hasChunkAt(pos)||!level.getBlockState(pos).is(Blocks.BARREL)
                ||!(level.getBlockEntity(pos) instanceof BarrelBlockEntity barrel)||barrel.isRemoved()
                ||barrel.getType()!=BlockEntityType.BARREL||barrel.getContainerSize()!=27)return null;
        var tag=barrel.saveWithoutMetadata(level.registryAccess());
        return tag.contains("LootTable")||tag.contains("LootTableSeed")||tag.contains("CustomName")
                ||!tag.getString("Lock").isEmpty()?null:barrel;
    }
    private static Position position(BarrelBlockEntity b){
        var p=b.getBlockPos();return new Position(p.getX(),p.getY(),p.getZ());
    }
    private static CompoundTag receipt(FoodIntakeReceipt r){
        var tag=new CompoundTag();tag.putLong("sequence",r.shipmentSequence());tag.putString("source",r.source());
        tag.putString("destination",r.destination());tag.putInt("quantity",r.quantity());tag.putLong("payment",r.payment());return tag;
    }
    private static CompoundTag marker(RegionalLeatherHandoff.Locker identity,boolean pending){
        var tag=new CompoundTag();tag.putInt("schema",1);tag.putUUID("locker",identity.identity());
        tag.putString("infrastructure",identity.infrastructure());tag.putString("destination",identity.destination());
        tag.putBoolean("pending",pending);
        if(identity.applied()!=null)tag.put("receipt",receipt(identity.applied()));
        return tag;
    }
    private static RegionalLeatherHandoff.Locker parse(CompoundTag tag,Position pos){
        try{
            if(!tag.hasUUID("locker")||tag.getInt("schema")!=1||tag.getBoolean("pending"))return null;
            FoodIntakeReceipt r=null;
            if(tag.contains("receipt",Tag.TAG_COMPOUND)){
                var value=tag.getCompound("receipt");
                r=new FoodIntakeReceipt(value.getLong("sequence"),value.getString("source"),value.getString("destination"),
                        CityLifeState.Good.REGIONAL_LEATHER,value.getInt("quantity"),value.getLong("payment"));
            }
            var result=new RegionalLeatherHandoff.Locker(tag.getUUID("locker"),pos,tag.getString("infrastructure"),
                    tag.getString("destination"),r);
            return marker(result,false).equals(tag)?result:null;
        }catch(RuntimeException bad){return null;}
    }
    static RegionalLeatherHandoff.Locker live(BarrelBlockEntity barrel){
        var data=barrel.getPersistentData();
        return data.contains(KEY,Tag.TAG_COMPOUND)?parse(data.getCompound(KEY),position(barrel)):null;
    }
    /** Locate the actual native persistent-data envelope from its live
     * serialized marker, rather than assuming a loader-specific NBT name. */
    private static String envelope(ServerLevel level,BarrelBlockEntity barrel){
        var full=barrel.saveWithFullMetadata(level.registryAccess());var actual=barrel.getPersistentData().get(KEY);
        if(actual==null)return null;
        String found=null;
        for(String key:full.getAllKeys())if(full.contains(key,Tag.TAG_COMPOUND)
                &&actual.equals(full.getCompound(key).get(KEY))){
            if(found!=null)return null;found=key;
        }
        return found;
    }
    static RegionalLeatherHandoff.Locker saved(ServerLevel level,BarrelBlockEntity barrel){
        String key=envelope(level,barrel);
        var disk=WorkshopSaveCheckpoint.readRegionalLocker(level,barrel).orElse(null);
        if(key==null||disk==null||!disk.getString("id").equals("minecraft:barrel")||!disk.contains(key,Tag.TAG_COMPOUND)
                ||!disk.getCompound(key).contains(KEY,Tag.TAG_COMPOUND))return null;
        return parse(disk.getCompound(key).getCompound(KEY),position(barrel));
    }
    /** A new identity is only created for the first handoff when the existing
     * saved native locker exactly equals its unmarked live owner. An initial
     * checkpoint failure may retry the same unapplied identity against that
     * exact original snapshot. Never re-enroll a replaced/lost locker or
     * retry a pending insertion marker. */
    static boolean initialize(ServerLevel level,CityLifeState city,FoodIntakeReceipt receipt,BarrelBlockEntity barrel){
        if(receipt==null||!receipt.good().regionalMaterial())return false;
        var business=city.business(receipt.destination());
        if(business==null||business.nativeLeatherRelease()!=null||!receipt.equals(business.lastFoodIntake())
                ||business.stock().getOrDefault(receipt.good(),0)!=receipt.quantity()
                ||locker(level,city,receipt.destination())!=barrel)return false;
        var disk=WorkshopSaveCheckpoint.readRegionalLocker(level,barrel).orElse(null);
        if(disk==null)return false;
        var snapshot=barrel.saveWithFullMetadata(level.registryAccess());var identity=live(barrel);
        if(identity==null){
            if(barrel.getPersistentData().contains(KEY)||!disk.equals(snapshot))return false;
            identity=new RegionalLeatherHandoff.Locker(UUID.randomUUID(),position(barrel),city.infrastructureFingerprint(),receipt.destination(),null);
            barrel.getPersistentData().put(KEY,marker(identity,false));barrel.setChanged();
        }else if(!identity.position().equals(position(barrel))||!identity.infrastructure().equals(city.infrastructureFingerprint())
                ||!identity.destination().equals(receipt.destination())
                ||!unchangedBeforeEnrollment(snapshot,disk,envelope(level,barrel),identity))return false;
        return WorkshopSaveCheckpoint.regionalLocker(level,barrel)&&identity.equals(saved(level,barrel));
    }
    /** Read-only retry proof for an initial identity save, before any city
     * intent or native item insertion. Removing only the exact unapplied
     * marker must recover the complete independently saved original NBT. */
    static boolean unchangedBeforeEnrollment(CompoundTag live,CompoundTag saved,String envelope,RegionalLeatherHandoff.Locker identity){
        if(live==null||saved==null||envelope==null||identity==null||identity.applied()!=null
                ||!live.contains(envelope,Tag.TAG_COMPOUND)
                ||!marker(identity,false).equals(live.getCompound(envelope).get(KEY))
                ||saved.contains(envelope)&&(!saved.contains(envelope,Tag.TAG_COMPOUND)||saved.getCompound(envelope).contains(KEY)))return false;
        var unmarked=live.copy();unmarked.getCompound(envelope).remove(KEY);
        // Native serialization may omit an otherwise empty persistent-data
        // envelope. Preserve an explicitly saved empty envelope if present.
        if(unmarked.getCompound(envelope).isEmpty()&&!saved.contains(envelope))unmarked.remove(envelope);
        return unmarked.equals(saved);
    }
    /** Called only after the handoff coordinator proves APPLY_NATIVE using
     * the exact saved intent and the same original native marker. A
     * conservative pending marker is written before the native setter;
     * ambiguous callbacks or interrupted writes never grant a second item. */
    static boolean apply(ServerLevel level,CityLifeState city,NativeLeatherRelease intent,BarrelBlockEntity barrel){
        var r=intent.receipt();var identity=live(barrel);
        if(intent.completed()||identity==null||!identity.equals(saved(level,barrel))
                ||!intent.equals(city.business(r.destination()).nativeLeatherRelease())
                ||locker(level,city,r.destination())!=barrel||!identity.identity().equals(intent.locker())
                ||!identity.position().equals(intent.position())||!Objects.equals(identity.applied(),intent.previous()))return false;
        int slot=-1;ItemStack expected=ItemStack.EMPTY;
        for(int i=0;i<barrel.getContainerSize();i++){
            var current=barrel.getItem(i);
            if(!current.isEmpty()&&ItemStack.isSameItemSameComponents(current,new ItemStack(Items.LEATHER))
                    &&current.getCount()<=current.getMaxStackSize()-r.quantity()){
                slot=i;expected=current.copyWithCount(current.getCount()+r.quantity());break;
            }
        }
        if(slot<0)for(int i=0;i<barrel.getContainerSize();i++)if(barrel.getItem(i).isEmpty()){
            slot=i;expected=new ItemStack(Items.LEATHER,r.quantity());break;
        }
        if(slot<0)return false;
        var before=barrel.getItem(slot).copy();
        var data=barrel.getPersistentData();
        data.put(KEY,marker(identity,true));barrel.setChanged();
        // Persist the non-replayable pending state before any item write.
        // An interrupted/ambiguous setter may require operator recovery;
        // it cannot be interpreted as an untouched original destination.
        if(!WorkshopSaveCheckpoint.regionalLocker(level,barrel))return false;
        if(locker(level,city,r.destination())!=barrel||!marker(identity,true).equals(data.getCompound(KEY))
                ||!ItemStack.matches(barrel.getItem(slot),before))return false;
        barrel.setItem(slot,expected.copy());
        if(locker(level,city,r.destination())!=barrel||!marker(identity,true).equals(data.getCompound(KEY))
                ||!ItemStack.matches(barrel.getItem(slot),expected))return false;
        var applied=new RegionalLeatherHandoff.Locker(identity.identity(),identity.position(),identity.infrastructure(),identity.destination(),r);
        data.put(KEY,marker(applied,false));barrel.setChanged();
        return true; // The caller must independently checkpoint and read back.
    }
}
