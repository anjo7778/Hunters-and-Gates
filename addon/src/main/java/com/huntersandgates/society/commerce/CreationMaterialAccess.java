package com.huntersandgates.society.commerce;

import com.huntersandgates.monarch.MonarchMaterials;
import com.huntersandgates.monarch.MonarchNativeAccess;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.solocraft.entity.HunterEntity;

/** Creation consumes unreserved original Hunter-owned stock through the existing commerce owner. */
public final class CreationMaterialAccess {
    private record Use(CommerceState.Lot lot,CompoundTag original,CompoundTag remainder) {}
    private CreationMaterialAccess() {}

    public static void captureRepairs(HunterEntity hunter){
        // These existing owners copy wear changes back only to the exact original equipment lots.
        CommerceService.captureOwnedEquipment(hunter,false);
        OwnedArmor.captureAll(hunter);
    }

    public static Optional<MonarchMaterials.Payment> quote(HunterEntity hunter,int count){
        if(hunter==null||hunter.getServer()==null||!hunter.getServer().isSameThread()||count<1||count>2
                ||!HunterPresenceManager.isSocietyCombatant(hunter)
                ||MonarchNativeAccess.identity(hunter).filter("creation"::equals).isEmpty())return Optional.empty();
        var server=hunter.getServer();
        var data=HunterSocietySavedData.get(server.overworld());
        var profile=HunterPresenceManager.profileFor(data,hunter);
        var services=SocietyServices.state(server);
        if(profile==null||data.getHunterProfile(profile.hunterId)!=profile||services==null)return Optional.empty();
        var state=services.commerce();var owner=CommerceState.Owner.hunter(profile.hunterId);
        int country=currentCountry(hunter);
        var selected=new ArrayList<Use>();int remaining=count;
        for(var lot:state.lots.values()){
            if(remaining==0)break;
            if(!available(lot,owner,country))continue;
            var stack=ItemStack.parseOptional(server.registryAccess(),lot.stack);
            if(!stack.is(Items.IRON_INGOT))continue;
            int used=Math.min(remaining,stack.getCount());
            var rest=stack.copy();rest.shrink(used);
            var remainder=rest.isEmpty()?new CompoundTag():(CompoundTag)rest.save(server.registryAccess());
            selected.add(new Use(lot,lot.stack.copy(),remainder));remaining-=used;
        }
        if(remaining>0)return Optional.empty();
        var uses=List.copyOf(selected);
        return Optional.of(new MonarchMaterials.Payment(){
            private boolean used;
            @Override public boolean ready(){
                return !used&&server.isSameThread()&&hunter.isAlive()&&!hunter.isRemoved()
                        &&HunterSocietySavedData.get(server.overworld())==data
                        &&data.getHunterProfile(profile.hunterId)==profile
                        &&HunterPresenceManager.profileFor(data,hunter)==profile
                        &&SocietyServices.state(server)==services&&services.commerce()==state
                        &&MonarchNativeAccess.identity(hunter).filter("creation"::equals).isPresent()
                        &&uses.stream().allMatch(u->state.lots.get(u.lot().id)==u.lot()
                            &&available(u.lot(),owner,currentCountry(hunter))&&u.original().equals(u.lot().stack));
            }
            @Override public boolean spend(){
                if(!ready())return false;
                used=true;
                for(var use:uses){
                    use.lot().stack=use.remainder().copy();
                    if(use.lot().stack.isEmpty())use.lot().status=CommerceState.LotStatus.CLAIMED;
                    use.lot().lastActionCycle=Math.max(0,data.getSimulationCycle());
                }
                state.changed();data.setDirty();return true;
            }
        });
    }

    private static int currentCountry(HunterEntity hunter){
        if(!hunter.level().dimension().equals(Level.OVERWORLD))return -1;
        var saved=CountryServer.data(hunter.getServer());
        return saved.healthy()?saved.state().countryAt(hunter.getX(),hunter.getZ()):-1;
    }

    private static boolean available(CommerceState.Lot lot,CommerceState.Owner owner,int country){
        // No workshop, freight, equipment, auction or unique-item reservation is borrowed.
        // Recovered dungeon source lots keep their existing settlement/replay owner.
        return lot.owner.equals(owner)&&lot.status==CommerceState.LotStatus.STORED&&!lot.equipped
                &&(lot.stockCountry<0||country>=0&&lot.stockCountry==country)
                &&lot.armorSlot.isEmpty()&&lot.armorViewEntity==null&&lot.accessorySlot.isEmpty()
                &&lot.workshopFor==null&&lot.refining==null&&lot.refiningFor==null&&lot.freight==null
                &&lot.bidder==null&&!lot.regionalBid&&lot.pressShop.isEmpty()
                &&!lot.uniqueAegis&&!lot.dutyArmament&&lot.dungeonMaterialSource==null;
    }
}
