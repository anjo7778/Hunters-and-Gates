package com.huntersandgates.society.commerce;

import com.huntersandgates.equipment.NpcArmorPreference;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.tournament.TournamentService;
import com.huntersandgates.tournament.TournamentSuppression;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.solocraft.entity.HunterEntity;
import static com.huntersandgates.society.commerce.CommerceState.*;

/** The existing commerce lot is authoritative. Native armor is a leased physical view. */
public final class OwnedArmor {
    private static final String TOKEN="huntersgates:commerce_armor_view";
    private static final List<EquipmentSlot> SLOTS=List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET);
    private record Access(MinecraftServer server,HunterSocietySavedData data,CommerceState state,SocietyHunterProfile profile){}
    private static String marker(EquipmentSlot slot){return TOKEN+"_"+slot.name();}
    public static boolean hasViewToken(ItemStack stack){
        if(stack==null||stack.isEmpty())return false;
        var custom=stack.get(DataComponents.CUSTOM_DATA);
        return custom!=null&&custom.copyTag().contains(TOKEN);
    }
    private static UUID token(ItemStack stack){
        if(stack.isEmpty())return null;
        var custom=stack.get(DataComponents.CUSTOM_DATA);
        if(custom==null)return null;
        var tag=custom.copyTag();return tag.hasUUID(TOKEN)?tag.getUUID(TOKEN):null;
    }
    public static boolean hasMarkedViews(HunterEntity hunter){
        for(var slot:SLOTS)if(hunter.getPersistentData().contains(marker(slot))||hasViewToken(hunter.getItemBySlot(slot)))return true;
        return false;
    }
    private static Access access(HunterEntity hunter){
        if(hunter==null||!(hunter.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return null;
        var server=level.getServer();var services=SocietyServices.state(server);
        if(services==null)return null;
        var data=HunterSocietySavedData.get(server.overworld());
        var profile=HunterPresenceManager.profileFor(data,hunter);
        return profile==null?null:new Access(server,data,services.commerce(),profile);
    }
    private static boolean currentPresence(Access a,HunterEntity hunter){
        return hunter.isAlive()&&hunter.getUUID().equals(a.profile.presenceEntityId)
            &&HunterPresenceManager.isSocietyCombatant(hunter)&&a.profile.status==HunterLifeStatus.ACTIVE;
    }
    private static boolean permitted(Access a,HunterEntity hunter){
        return currentPresence(a,hunter)&&!TournamentService.protectedEntity(hunter)&&!TournamentSuppression.limited(hunter);
    }
    private static ItemStack decode(Lot lot,Access a){
        return lot.stack.isEmpty()?ItemStack.EMPTY:ItemStack.parseOptional(a.server.registryAccess(),lot.stack);
    }
    private static void dirty(Access a){a.state.changed();a.data.setDirty();}
    private static Lot selected(Access a,EquipmentSlot slot){
        for(var lot:a.state.lots.values())if(lot.status==LotStatus.STORED&&lot.equipped
                &&lot.armorSlot.equals(slot.name())&&lot.owner.equals(Owner.hunter(a.profile.hunterId)))return lot;
        return null;
    }
    private static boolean lease(Access a,HunterEntity hunter,EquipmentSlot slot,Lot lot){
        return lot!=null&&lot.status==LotStatus.STORED&&lot.equipped&&lot.armorSlot.equals(slot.name())
            &&lot.owner.equals(Owner.hunter(a.profile.hunterId))&&hunter.getUUID().equals(lot.armorViewEntity);
    }
    private static void unselect(Lot lot){lot.equipped=false;lot.armorSlot="";lot.armorViewEntity=null;}
    private static ItemStack withoutToken(ItemStack actual,ItemStack original){
        var copy=actual.copy();var custom=copy.get(DataComponents.CUSTOM_DATA);
        if(custom!=null){
            var tag=custom.copyTag();tag.remove(TOKEN);
            if(tag.isEmpty()&&!original.has(DataComponents.CUSTOM_DATA))copy.remove(DataComponents.CUSTOM_DATA);
            else copy.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
        }
        return copy;
    }
    /** Capture only an authenticated slot and exact leased entity. A missing view is not recreated. */
    private static Lot capture(Access a,HunterEntity hunter,EquipmentSlot slot){
        if(hunter.isRemoved()||!(hunter.level() instanceof ServerLevel level)||level.getEntity(hunter.getUUID())!=hunter)return null;
        var persistent=hunter.getPersistentData();var key=marker(slot);
        var actual=hunter.getItemBySlot(slot);UUID physical=token(actual);
        UUID marked=persistent.hasUUID(key)?persistent.getUUID(key):null;
        if(marked==null&&physical==null)return null;
        UUID id=marked!=null?marked:physical;
        var lot=a.state.lots.get(id);
        if(!lease(a,hunter,slot,lot)){
            // A stale token cannot authorize a second physical copy.
            if(id.equals(physical))hunter.setItemSlot(slot,ItemStack.EMPTY);
            persistent.remove(key);return null;
        }
        var original=decode(lot,a);
        if(original.isEmpty())return null; // Missing registry: preserve saved data and lease for recovery.
        if(!id.equals(physical)||!actual.is(original.getItem())||actual.getCount()!=1){
            // Unknown replacement/disarm/break: the physical original is no
            // longer proved. Consume the owned lot rather than regenerate it.
            lot.stack=new CompoundTag();lot.status=LotStatus.CLAIMED;unselect(lot);
            persistent.remove(key);dirty(a);return null;
        }
        var snapshot=withoutToken(actual,original);
        var encoded=(CompoundTag)snapshot.save(a.server.registryAccess());
        if(!encoded.equals(lot.stack)){lot.stack=encoded;dirty(a);}
        persistent.putUUID(key,id);hunter.setDropChance(slot,0F);
        return lot;
    }
    public static void captureAll(HunterEntity hunter){
        if(!hasMarkedViews(hunter))return;
        var a=access(hunter);if(a==null)return;
        for(var slot:SLOTS)capture(a,hunter,slot);
    }
    /** Called before native save/discard or real death, never by a client packet. */
    public static void detach(HunterEntity hunter,boolean death){
        if(hunter.isRemoved()||!(hunter.level() instanceof ServerLevel level)||level.getEntity(hunter.getUUID())!=hunter)return;
        var a=access(hunter);if(a==null)return;
        for(var slot:SLOTS){
            var lot=capture(a,hunter,slot);
            if(lot==null){
                // An inactive selection with no physical lease has no copy to drop.
                if(death){
                    var stored=selected(a,slot);
                    if(stored!=null&&stored.armorViewEntity==null&&hunter.getUUID().equals(a.profile.presenceEntityId)){
                        unselect(stored);dirty(a);
                    }
                }
                continue;
            }
            hunter.setItemSlot(slot,ItemStack.EMPTY);hunter.getPersistentData().remove(marker(slot));
            lot.armorViewEntity=null;
            if(death)unselect(lot);
            dirty(a);
        }
    }
    /** Cancel native reconstruction only when the exact paid physical armor still exists. */
    public static boolean interceptNative(HunterEntity hunter,EquipmentSlot slot){
        if(!NpcArmorPreference.supportedSlot(slot)||(!hunter.getPersistentData().contains(marker(slot))
                &&!hasViewToken(hunter.getItemBySlot(slot))))return false;
        var a=access(hunter);
        return a!=null&&capture(a,hunter,slot)!=null;
    }
    private static boolean attach(Access a,HunterEntity hunter,EquipmentSlot slot,Lot lot){
        if(!permitted(a,hunter)||lot.armorViewEntity!=null||hasViewToken(hunter.getItemBySlot(slot)))return false;
        var exact=decode(lot,a);
        if(hasViewToken(exact)||!NpcArmorPreference.reviewedCandidate(exact,slot)||CommerceService.marketValue(exact,a.data)<=0)return false;
        if(!NpcArmorPreference.prefers(exact,hunter.getItemBySlot(slot),slot))return false;
        var current=selected(a,slot);if(current!=null&&current!=lot)return false;
        var view=exact.copy();CustomData.update(DataComponents.CUSTOM_DATA,view,t->t.putUUID(TOKEN,lot.id));
        lot.equipped=true;lot.armorSlot=slot.name();lot.armorViewEntity=hunter.getUUID();
        hunter.setItemSlot(slot,view);hunter.getPersistentData().putUUID(marker(slot),lot.id);hunter.setDropChance(slot,0F);
        dirty(a);return true;
    }
    /** Read-only demand check used by the existing persisted autonomous bid queue.
     * Unloaded or ambiguous armor cannot justify spending an NPC's native money. */
    static boolean wantsPurchase(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                 SocietyHunterProfile profile,ItemStack offered){
        if(profile.presenceEntityId==null||hasViewToken(offered)||!(offered.getItem() instanceof ArmorItem armor))return false;
        var slot=armor.getEquipmentSlot();
        if(!NpcArmorPreference.reviewedCandidate(offered,slot))return false;
        HunterEntity hunter=null;
        for(var level:server.getAllLevels()){
            var found=level.getEntity(profile.presenceEntityId);
            if(found instanceof HunterEntity h){hunter=h;break;}
        }
        if(hunter==null)return false;
        var a=access(hunter);
        if(a==null||a.data!=data||a.state!=state||a.profile!=profile||!permitted(a,hunter))return false;
        var worn=hunter.getItemBySlot(slot);
        var selected=selected(a,slot);
        if(selected!=null){
            // An unpaid duplicate or unresolved/sheathed lease is not evidence
            // of demand. Wait for the original physical armor to be restored.
            if(!lease(a,hunter,slot,selected)||!selected.id.equals(token(worn)))return false;
            var original=decode(selected,a);
            if(original.isEmpty()||!worn.is(original.getItem())||worn.getCount()!=1)return false;
        }else if(hasViewToken(worn)||hunter.getPersistentData().contains(marker(slot)))return false;
        var id=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(offered.getItem()).toString();
        if(com.nexshey.huntersociety.equipment.HunterEquipmentManager.isNaturallyBlocked(id)
                ||com.nexshey.huntersociety.equipment.HunterEquipmentManager.isRenderUnsafe(id)
                ||!NpcArmorPreference.prefers(offered,worn,slot)||CommerceService.marketValue(offered,data)<=0)return false;
        // The owner should try its existing suitable purchase before spending
        // again, even if the offered piece would score still higher.
        return CommerceService.preferredStoredArmor(hunter,slot).isEmpty();
    }

    /** One bounded owned-lot maintenance operation from the existing society scheduler. */
    static boolean maintain(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                            SocietyHunterProfile profile,Lot lot,long cycle){
        if(profile.presenceEntityId==null)return false;
        HunterEntity hunter=null;
        for(var level:server.getAllLevels()){
            var found=level.getEntity(profile.presenceEntityId);
            if(found instanceof HunterEntity h){hunter=h;break;}
        }
        if(hunter==null)return false;
        var a=access(hunter);
        if(a==null||a.data!=data||a.state!=state||a.profile!=profile||!permitted(a,hunter))return false;
        if(lot.status!=LotStatus.STORED||!lot.owner.equals(Owner.hunter(profile.hunterId)))return false;
        var exact=decode(lot,a);if(!(exact.getItem() instanceof ArmorItem armor))return false;
        var slot=armor.getEquipmentSlot();if(!NpcArmorPreference.reviewedCandidate(exact,slot))return false;
        if(lot.equipped){
            // A recorded but unresolved lease must not be recreated on a new entity.
            if(!lot.armorSlot.equals(slot.name())||lot.armorViewEntity!=null)return false;
            return attach(a,hunter,slot,lot);
        }
        var previous=selected(a,slot);
        if(previous!=null&&capture(a,hunter,slot)!=previous)return false;
        if(!CommerceService.preferredStoredArmor(hunter,slot).filter(lot.id::equals).isPresent())return false;
        // Verify the exact prospective replacement before detaching the prior
        // original. No state or item change on a rejected comparison.
        if(!NpcArmorPreference.prefers(exact,hunter.getItemBySlot(slot),slot)||hasViewToken(exact))return false;
        if(previous!=null){
            // Replace directly only after capturing the old lot's mutable wear.
            hunter.getPersistentData().remove(marker(slot));
            hunter.setItemSlot(slot,ItemStack.EMPTY);
            unselect(previous);previous.lastActionCycle=cycle;dirty(a);
        }
        return attach(a,hunter,slot,lot);
    }
    private OwnedArmor(){}
}
