package com.huntersandgates.society.raid;

import com.huntersandgates.power.PowerCombat;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;

/** Physical, non-forced transport of critically wounded LIVING helpers.
 * Native movement, targeting, exit, injury, death and outcome owners stay authoritative. */
public final class NativeRaidRescue {
    public static final String KEY="huntersgates_raid_rescue_carrier_v1";
    private static final ThreadLocal<Scope> ACTIVE=new ThreadLocal<>();
    private NativeRaidRescue(){}

    public static final class Scope{
        private final ServerPlayer viewer;
        private int queries;
        private boolean empty;
        private Scope(ServerPlayer viewer){this.viewer=viewer;}
    }
    public static Scope begin(ServerPlayer viewer,long now){
        if(viewer==null||viewer.getServer()==null||!viewer.getServer().isSameThread()
                ||now<0||now%5!=0||ACTIVE.get()!=null)return null;
        var scope=new Scope(viewer);ACTIVE.set(scope);return scope;
    }
    /** Capture the ORIGINAL native assault query, before optional regroup/target changes.
     * A deliberately suppressed pursuit is not evidence that a room is quiet. */
    public static void observed(ServerPlayer viewer,double radius,List<LivingEntity> candidates){
        var scope=ACTIVE.get();
        if(scope==null||scope.viewer!=viewer||radius!=28.0)return;
        scope.queries++;
        scope.empty=candidates!=null&&candidates.isEmpty();
    }
    public static void finish(Scope scope,boolean returned){
        if(scope==null||ACTIVE.get()!=scope)return;
        ACTIVE.remove();
        if(returned)tick(scope.viewer,scope.queries==1&&scope.empty);
    }

    private static int hp(HunterEntity body){
        float max=body.getMaxHealth(),health=body.getHealth();
        return body.isAlive()&&Float.isFinite(max)&&max>0&&Float.isFinite(health)&&health>0
                ?Math.clamp(Math.round(100*health/max),1,100):0;
    }
    private static boolean owned(ServerPlayer viewer,HunterEntity body){
        var tags=body.getPersistentData();
        return tags.getBoolean("hs_raid_helper")&&tags.hasUUID("hs_party_owner")
                &&viewer.getUUID().equals(tags.getUUID("hs_party_owner"));
    }
    private static CompoundTag marker(ServerPlayer viewer,HunterEntity patient,HunterEntity carrier){
        var data=viewer.getPersistentData();var tag=new CompoundTag();
        tag.putUUID("owner",viewer.getUUID());tag.putUUID("patient",patient.getUUID());tag.putUUID("carrier",carrier.getUUID());
        tag.putUUID("gate",data.getUUID("hs_active_gate"));tag.putLong("started",data.getLong("hs_active_gate_started"));
        tag.putLong("entered",data.getLong("hs_active_gate_entered_at"));
        return tag;
    }
    /** Only detach an actual same-owner pair bearing our exact body evidence; never detach a foreign vehicle. */
    private static boolean release(ServerPlayer viewer,HunterEntity patient){
        var data=patient.getPersistentData();
        if(!data.contains(KEY,Tag.TAG_COMPOUND)||!owned(viewer,patient))return false;
        var proof=data.getCompound(KEY);
        if(!proof.hasUUID("owner")||!proof.hasUUID("patient")||!proof.hasUUID("carrier")
                ||!viewer.getUUID().equals(proof.getUUID("owner"))||!patient.getUUID().equals(proof.getUUID("patient")))return false;
        if(patient.getVehicle() instanceof HunterEntity carrier
                &&proof.getUUID("carrier").equals(carrier.getUUID())&&owned(viewer,carrier)){
            patient.stopRiding();
        }else if(patient.isPassenger())return false;
        data.remove(KEY);return true;
    }

    /** Called before native helper cleanup, including cross-dimension body replacement. */
    public static void beforeCleanup(ServerPlayer viewer,CompoundTag tags){
        if(viewer==null||viewer.getServer()==null||!viewer.getServer().isSameThread()||tags!=viewer.getPersistentData())return;
        var rows=tags.getList("hs_active_gate_npcs",Tag.TAG_COMPOUND);
        if(rows.size()>50)return;
        for(var row:rows)if(row instanceof CompoundTag body&&body.hasUUID("id"))
            for(var level:viewer.getServer().getAllLevels()){
                Entity entity=level.getEntity(body.getUUID("id"));
                if(entity instanceof HunterEntity hunter)release(viewer,hunter);
            }
    }

    private static void tick(ServerPlayer viewer,boolean nativeQuiet){
        var level=viewer.serverLevel();var server=level.getServer();
        var data=HunterSocietySavedData.get(server.overworld());
        var scoped=NativeTacticalReadiness.enabled(server,data)?NativeRaidRecon.scoped(viewer,level.getGameTime()):null;
        var helpers=scoped==null?List.<NativeRaidHelperHandoff.LivingHelper>of():
                NativeRaidHelperHandoff.livingParty(viewer,scoped.access());
        if(!nativeQuiet||helpers.size()<4||helpers.size()>8
                ||helpers.stream().anyMatch(h->h.body().getTarget()!=null||hp(h.body())==0)){
            beforeCleanup(viewer,viewer.getPersistentData());return;
        }
        var assault=helpers.subList(2,helpers.size());
        var byId=new HashMap<UUID,NativeRaidHelperHandoff.LivingHelper>();
        for(var h:assault)byId.put(h.body().getUUID(),h);
        var touched=new HashSet<UUID>();
        for(var h:helpers){
            var patient=h.body();
            if(!patient.getPersistentData().contains(KEY))continue;
            if(!(patient.getVehicle() instanceof HunterEntity carrier)
                    ||!byId.containsKey(patient.getUUID())||!byId.containsKey(carrier.getUUID())
                    ||!patient.getPersistentData().contains(KEY,Tag.TAG_COMPOUND)
                    ||!patient.getPersistentData().getCompound(KEY).equals(marker(viewer,patient,carrier))
                    ||carrier.getPassengers().size()!=1
                    ||!RaidCasualtyTransport.continueCarry(hp(patient),hp(carrier),byId.get(carrier.getUUID()).fatigue(),
                            carrier.distanceToSqr(viewer),true)){
                if(patient.getVehicle()!=null)touched.add(patient.getVehicle().getUUID());
                touched.add(patient.getUUID());release(viewer,patient);
            }
        }
        var candidates=new ArrayList<RaidCasualtyTransport.Member>();
        for(var h:assault){
            var body=h.body();
            try{
                candidates.add(new RaidCasualtyTransport.Member(body.getUUID(),hp(body),h.fatigue(),body.getX(),body.getY(),
                        body.getZ(),body.distanceToSqr(viewer),!touched.contains(body.getUUID())
                                &&!body.isPassenger()&&body.getPassengers().isEmpty()&&!body.getPersistentData().contains(KEY)));
            }catch(IllegalArgumentException invalid){return;}
        }
        // Validate loaded visibility before matching, so an obstructed preferred
        // carrier cannot consume another patient's only eligible alternative.
        var pairs=RaidCasualtyTransport.select(candidates,true,(patient,carrier)->
                PowerCombat.hasLoadedLineOfSight(byId.get(carrier).body(),byId.get(patient).body()));
        for(var pair:pairs){
            var patient=byId.get(pair.casualty()).body();var carrier=byId.get(pair.carrier()).body();
            if(patient.getTarget()!=null||carrier.getTarget()!=null||patient.isPassenger()||carrier.isPassenger()
                    ||!patient.getPassengers().isEmpty()||!carrier.getPassengers().isEmpty()
                    ||!PowerCombat.hasLoadedLineOfSight(carrier,patient))continue;
            // Normal Minecraft mount eligibility and dismount positioning, no forced riding or teleport.
            if(patient.startRiding(carrier)&&patient.getVehicle()==carrier)
                patient.getPersistentData().put(KEY,marker(viewer,patient,carrier));
        }
    }
}
