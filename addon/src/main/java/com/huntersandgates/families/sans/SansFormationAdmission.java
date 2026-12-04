package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.entity.PowerFormationEntity;
import com.huntersandgates.formation.JudgmentAllocation;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Admission caps for new Sans formations. Existing finite casts keep their original rules. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class SansFormationAdmission {
    public static final int OWNER_BLASTERS=128,OWNER_SOURCES=4,SERVER_BLASTERS=1024;
    private record Reservation(UUID owner,UUID cast,int blasters) {}
    private static final Map<Entity,Reservation> RESERVED=new WeakHashMap<>();
    private SansFormationAdmission(){}

    /** Reserves capacity before native payment or reentrant world callbacks. A reservation grants no effects. */
    public static boolean reserve(LivingEntity owner,PowerEngine.StepLease lease,Entity source,int blasters){
        if(owner==null||lease==null||source==null||source.isRemoved()||source.level()!=owner.level()
                ||!(owner.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||lease.nativeCastIdentity()==null||!lease.planningValid(owner)||blasters<0||blasters>64
                ||!(source instanceof SansGasterController||source instanceof PowerFormationEntity||source instanceof PowerConstructEntity
                    ||source instanceof SansSpatialFieldController field&&field.mode()==SansSpatialFieldController.Mode.LAST_CORRIDOR))return false;
        var ability=PowerCatalog.get().abilities().get(lease.abilityId());
        if(ability==null||!ability.family().equals("sans"))return false;
        RESERVED.keySet().removeIf(Entity::isRemoved);
        var proposed=new Reservation(owner.getUUID(),lease.nativeCastIdentity(),blasters);
        var existing=RESERVED.get(source);
        if(existing!=null)return existing.equals(proposed);
        int ownerNodes=0,serverNodes=0;var sources=new HashSet<UUID>();
        for(var entry:RESERVED.entrySet()){
            if(!(entry.getKey().level() instanceof ServerLevel other)||other.getServer()!=level.getServer())continue;
            var value=entry.getValue();serverNodes+=value.blasters();
            if(value.owner().equals(owner.getUUID())){ownerNodes+=value.blasters();sources.add(value.cast());}
        }
        for(var live:PowerCombat.sharedConstructs(owner)){
            if(live==source||RESERVED.containsKey(live))continue;
            int nodes=legacyBlasters(live);serverNodes+=nodes;
            if(ownedBy(live,owner))ownerNodes+=nodes;
        }
        if(ownerNodes+blasters>OWNER_BLASTERS||serverNodes+blasters>SERVER_BLASTERS
                ||!sources.contains(proposed.cast())&&sources.size()>=OWNER_SOURCES)return false;
        RESERVED.put(source,proposed);return true;
    }
    private static int legacyBlasters(Entity source){
        if(source instanceof PowerConstructEntity single&&single.family().equals("sans")&&single.kind()==PowerConstructEntity.BLASTER)return 1;
        if(source instanceof PowerFormationEntity formation&&formation.family().equals("sans")&&formation.visualKind()==PowerConstructEntity.BLASTER)
            return formation.isAutonomous()?JudgmentAllocation.MAXIMUM:formation.nodeCount();
        return 0;
    }
    private static boolean ownedBy(Entity source,LivingEntity owner){
        return source instanceof PowerConstructEntity single&&single.ownedBy(owner)
                ||source instanceof PowerFormationEntity formation&&formation.ownedBy(owner);
    }
    public static void release(Entity source){RESERVED.remove(source);}
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){RESERVED.clear();}
}
