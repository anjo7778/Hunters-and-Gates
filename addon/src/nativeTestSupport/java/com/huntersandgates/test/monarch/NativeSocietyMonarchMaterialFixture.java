package com.huntersandgates.test.monarch;

import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.commerce.CommerceState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.solocraft.entity.HunterEntity;

/** Optional test-only original-stack transfer; the live Society service owner is never replaced. */
public final class NativeSocietyMonarchMaterialFixture {
    private NativeSocietyMonarchMaterialFixture() {}
    @SuppressWarnings("unchecked")
    public static MonarchMaterialFixture.Stock transferInitialStock(HunterEntity hunter,ServerPlayer supplier,int slot)throws ReflectiveOperationException{
        var server=hunter.getServer();
        if(server==null||!server.isSameThread()||supplier.server!=server)throw new AssertionError("Original material transfer belongs to the native server thread");
        var data=HunterSocietySavedData.get(server.overworld());var profile=HunterPresenceManager.profileFor(data,hunter);
        var services=SocietyServices.state(server);
        if(profile==null||data.getHunterProfile(profile.hunterId)!=profile||services==null)throw new AssertionError("Actual saved Hunter material owner required");
        var state=services.commerce();var originals=supplier.getInventory().getItem(slot);
        if(!originals.is(Items.IRON_INGOT)||originals.getCount()!=3)throw new AssertionError("Exactly three real initial iron ingots must exist before transfer");
        var field=CommerceState.class.getDeclaredField("lots");field.setAccessible(true);
        var lots=(Map<UUID,CommerceState.Lot>)field.get(state);
        var lot=new CommerceState.Lot(UUID.randomUUID(),CommerceState.Owner.hunter(profile.hunterId),
                (CompoundTag)originals.save(server.registryAccess()),"HG TEST ONLY - original Creation material",Math.max(0,data.getSimulationCycle()));
        if(lots.putIfAbsent(lot.id,lot)!=null)throw new AssertionError("Disposable material lot identity collided");
        supplier.getInventory().setItem(slot,ItemStack.EMPTY);supplier.getInventory().setChanged();data.setDirty();
        return new MonarchMaterialFixture.Stock(){
            @Override public int remaining(){
                if(SocietyServices.state(server)!=services||services.commerce()!=state||lots.get(lot.id)!=lot)
                    throw new AssertionError("Original live commerce owner or exact test lot changed");
                var remainder=ItemStack.parseOptional(server.registryAccess(),lot.stack);
                return remainder.is(Items.IRON_INGOT)?remainder.getCount():0;
            }
            @Override public void close(){
                if(!lots.remove(lot.id,lot))throw new AssertionError("Only the original disposable material lot may be removed");
                data.setDirty();
            }
        };
    }
}
