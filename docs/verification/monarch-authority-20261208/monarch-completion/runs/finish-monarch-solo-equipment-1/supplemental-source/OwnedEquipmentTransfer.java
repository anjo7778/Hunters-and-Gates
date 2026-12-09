package com.huntersandgates.society.commerce;

import com.huntersandgates.society.*;
import com.nexshey.huntersociety.data.*;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EquipmentSlot;
import net.solocraft.entity.HunterEntity;
import static com.huntersandgates.society.commerce.CommerceState.*;

/** A callback-scoped handoff of existing owned equipment across one actual NPC body transfer.
 * Native clear-hands/clear-armor callbacks during cloning are not a disarm or a broken item.
 * The original lots remain authoritative; no saved balance, new item or durability is added. */
public final class OwnedEquipmentTransfer implements AutoCloseable {
    private static final ThreadLocal<OwnedEquipmentTransfer> CURRENT=new ThreadLocal<>();
    private final HunterEntity source;
    private final MinecraftServer server;
    private final HunterSocietySavedData data;
    private final CommerceState state;
    private final UUID owner,body;
    private final Map<EquipmentSlot,Lot> equipment=new EnumMap<>(EquipmentSlot.class);
    private final OwnedEquipmentTransfer previous;
    private boolean arrived,closed;
    private OwnedEquipmentTransfer(HunterEntity source){
        this.source=source;server=source.getServer();body=source.getUUID();previous=CURRENT.get();
        data=HunterSocietySavedData.get(server.overworld());var profile=HunterPresenceManager.profileFor(data,source);
        var services=SocietyServices.state(server);state=services==null?null:services.commerce();
        owner=profile!=null&&NativeSocietyMonarchAccess.soloHeld(profile)?profile.hunterId:null;
        if(owner!=null&&state!=null){
            OwnedArmor.captureAll(source);CommerceService.captureOwnedEquipment(source,false);
            for(var slot:List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET)){
                var lot=OwnedArmor.transferLot(source,slot);if(lot!=null)equipment.put(slot,lot);
            }
            var hand=CommerceService.transferLot(source);if(hand!=null)equipment.put(EquipmentSlot.MAINHAND,hand);
        }
        CURRENT.set(this);
    }
    public static OwnedEquipmentTransfer begin(HunterEntity source){
        if(source.getServer()==null||!source.getServer().isSameThread())throw new IllegalStateException("Equipment transfer belongs to its server thread");
        return new OwnedEquipmentTransfer(source);
    }
    /** Only the exact previously authenticated lot and same canonical physical UUID may defer a lifecycle clear. */
    static boolean defers(HunterEntity actor,EquipmentSlot slot,Lot lot){
        var transfer=CURRENT.get();
        if(transfer==null||transfer.closed||transfer.owner==null||actor.getServer()!=transfer.server
                ||!transfer.server.isSameThread()||!actor.getUUID().equals(transfer.body)||transfer.equipment.get(slot)!=lot
                ||lot==null||lot.status!=LotStatus.STORED||!lot.equipped||!lot.owner.equals(Owner.hunter(transfer.owner)))return false;
        var services=SocietyServices.state(transfer.server);var profile=transfer.data.getHunterProfile(transfer.owner);
        return services!=null&&services.commerce()==transfer.state&&transfer.state.lots.get(lot.id)==lot
                &&profile!=null&&NativeSocietyMonarchAccess.soloHeld(profile);
    }
    public void arrived(HunterEntity target){
        if(closed||CURRENT.get()!=this||target.getServer()!=server||!target.getUUID().equals(body)
                ||!target.isAlive()||target.isRemoved())throw new IllegalStateException("Original equipment destination changed");
        if(owner==null||equipment.isEmpty()){arrived=true;return;}
        var profile=HunterPresenceManager.profileFor(data,target);
        long liveBodies=0;for(var level:server.getAllLevels())if(level.getEntity(body) instanceof HunterEntity h&&h.isAlive()&&!h.isRemoved())liveBodies++;
        if(profile==null||!profile.hunterId.equals(owner)||!NativeSocietyMonarchAccess.soloHeld(profile)||liveBodies!=1
                ||target.level().getEntity(target.getId())!=target)throw new IllegalStateException("Original equipment requires one canonical destination body");
        for(var entry:equipment.entrySet()){
            boolean restored=entry.getKey()==EquipmentSlot.MAINHAND?CommerceService.restoreTransferView(target,entry.getValue())
                    :OwnedArmor.restoreTransferView(target,entry.getKey(),entry.getValue());
            if(!restored)throw new IllegalStateException("Original owned equipment changed during dimension transfer");
        }
        arrived=true;
    }
    @Override public void close(){
        if(closed)return;
        try{
            if(!arrived&&source.isAlive()&&!source.isRemoved()&&source.level().getEntity(source.getId())==source)arrived(source);
        }finally{closed=true;if(CURRENT.get()==this){if(previous==null)CURRENT.remove();else CURRENT.set(previous);}}
    }
}
