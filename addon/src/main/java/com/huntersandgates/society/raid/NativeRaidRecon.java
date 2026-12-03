package com.huntersandgates.society.raid;

import com.huntersandgates.power.PowerCombat;
import com.nexshey.huntersociety.combat.HunterThreatRules;
import com.nexshey.huntersociety.combat.HunterVisibilityManager;
import com.nexshey.huntersociety.compat.DungeonExpansionCompatibility;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.solocraft.entity.HunterEntity;
import static com.huntersandgates.society.raid.RaidReconLedger.*;

/** Observations from the native active raid-helper roster after its own target selection.
 * Only the owning player can read this current session's bounded report. No dungeon scan. */
public final class NativeRaidRecon {
    public static final String KEY="huntersgates_raid_recon_v1";
    private NativeRaidRecon(){}

    private static boolean thread(ServerPlayer viewer){
        return viewer!=null&&viewer.getServer()!=null&&viewer.getServer().isSameThread();
    }
    private static boolean awayFromOrigin(ServerPlayer viewer,CompoundTag data,double minimum){
        if(!viewer.level().dimension().equals(Level.OVERWORLD))return true;
        if(!data.contains("hs_active_gate_origin_x",Tag.TAG_DOUBLE)||!data.contains("hs_active_gate_origin_y",Tag.TAG_DOUBLE)
                ||!data.contains("hs_active_gate_origin_z",Tag.TAG_DOUBLE))return false;
        double dx=viewer.getX()-data.getDouble("hs_active_gate_origin_x"),
                dy=viewer.getY()-data.getDouble("hs_active_gate_origin_y"),
                dz=viewer.getZ()-data.getDouble("hs_active_gate_origin_z");
        double distance=dx*dx+dy*dy+dz*dz;
        return Double.isFinite(distance)&&distance>minimum;
    }
    private static Session session(ServerPlayer viewer,long now){
        if(!thread(viewer)||!viewer.isAlive()||viewer.isRemoved()||viewer.isSpectator())return null;
        var data=viewer.getPersistentData();
        if(!data.hasUUID("hs_active_gate")||!data.contains("hs_active_gate_entered",Tag.TAG_BYTE)
                ||data.getByte("hs_active_gate_entered")!=1
                ||!data.contains("hs_active_gate_started",Tag.TAG_LONG)||!data.contains("hs_active_gate_entered_at",Tag.TAG_LONG)
                ||!awayFromOrigin(viewer,data,256))return null;
        try{
            var s=new Session(viewer.getUUID(),data.getUUID("hs_active_gate"),data.getLong("hs_active_gate_started"),
                    data.getLong("hs_active_gate_entered_at"),viewer.level().dimension().location().toString());
            return now>=s.entered()?s:null;
        }catch(IllegalArgumentException invalid){return null;}
    }

    /** Called only after a new, normally returned native confirmation. Never adopt an old session. */
    public static void confirmed(ServerPlayer viewer,Entity gate,long now){
        var s=session(viewer,now);
        if(s==null||gate==null||!s.gate().equals(gate.getUUID())||s.entered()!=now
                ||!awayFromOrigin(viewer,viewer.getPersistentData(),1023))return;
        var proof=NativeRaidInstance.open(viewer,gate,s);
        if(proof==null)return;
        viewer.getPersistentData().remove(NativeRaidRetreatOrder.KEY);
        byte[] bytes=new RaidReconLedger(s).save();
        viewer.getPersistentData().put(NativeRaidInstance.KEY,proof);
        viewer.getPersistentData().putByteArray(KEY,bytes);
        NativeRaidTraversal.opened(viewer,proof,now);
    }

    record ScopedReport(RaidReconLedger ledger,NativeRaidInstance.Access access) {}

    static ScopedReport scoped(ServerPlayer viewer,long now){
        var s=session(viewer,now);
        if(s==null||!viewer.getPersistentData().contains(KEY,Tag.TAG_BYTE_ARRAY))return null;
        try{
            var ledger=RaidReconLedger.load(viewer.getPersistentData().getByteArray(KEY));
            if(!ledger.matches(s,now))return null;
            var access=NativeRaidInstance.read(viewer,s);
            return access==null?null:new ScopedReport(ledger,access);
        }catch(IllegalArgumentException invalid){return null;}
    }

    public static RaidReconLedger current(ServerPlayer viewer,long now){
        var report=scoped(viewer,now);return report==null?null:report.ledger();
    }

    /** Do not overwrite invalid saved bytes while the current occupation remains active. */
    public static void finished(ServerPlayer viewer){
        if(thread(viewer)&&!viewer.getPersistentData().hasUUID("hs_active_gate")){
            viewer.getPersistentData().remove(KEY);
            viewer.getPersistentData().remove(NativeRaidInstance.KEY);
            viewer.getPersistentData().remove(NativeRaidRetreatOrder.KEY);
            NativeRaidTraversal.finished(viewer);
            NativeRaidHelperHandoff.finished(viewer);
        }
    }

    public static void observeSquad(ServerPlayer viewer,long now){
        if(now<0||now%20!=0)return;
        var scoped=scoped(viewer,now);
        if(scoped==null||scoped.ledger().capped())return;
        var ledger=scoped.ledger();
        var tags=viewer.getPersistentData();
        var roster=tags.getList("hs_active_gate_npcs",Tag.TAG_COMPOUND);
        if(roster.isEmpty()||roster.size()>50)return;
        var level=viewer.serverLevel();
        var data=HunterSocietySavedData.get(viewer.getServer().overworld());
        boolean changed=false;
        // Visit at most eight of the actual roster rows per observation.
        int start=(int)((now/20)%roster.size());
        for(int i=0;i<Math.min(8,roster.size())&&!ledger.capped();i++){
            var row=roster.getCompound((start+i)%roster.size());
            if(!row.hasUUID("id")||!row.hasUUID("profile")||row.getBoolean("dead"))continue;
            if(!(level.getEntity(row.getUUID("id")) instanceof HunterEntity hunter)||!hunter.isAlive()
                    ||hunter.isRemoved()||hunter.isNoAi()||hunter.distanceToSqr(viewer)>1156
                    ||!scoped.access().includes(hunter,false))continue;
            var ht=hunter.getPersistentData();
            if(!ht.getBoolean("hs_raid_helper")||!ht.hasUUID("hs_party_owner")
                    ||!viewer.getUUID().equals(ht.getUUID("hs_party_owner")))continue;
            var profile=HunterPresenceManager.profileFor(data,hunter);
            if(profile==null||!row.getUUID("profile").equals(profile.hunterId)
                    ||data.getHunterProfile(profile.hunterId)!=profile||data.getPlayerProfile(profile.hunterId)!=null
                    ||profile.status!=HunterLifeStatus.ACTIVE||profile.retirementRequested)continue;
            var target=hunter.getTarget();
            if(target==null||target instanceof HunterEntity||target instanceof Player||!target.isAlive()
                    ||target.isRemoved()||target.level()!=level||level.getEntity(target.getUUID())!=target
                    ||!scoped.access().includes(target,true)
                    ||hunter.distanceToSqr(target)>1024||target.distanceToSqr(viewer)>1156
                    ||GateEntryManager.areRaidAllies(hunter,target)||!HunterThreatRules.isHostile(hunter,target)
                    ||HunterVisibilityManager.isConcealed(target)||!PowerCombat.hasLoadedLineOfSight(hunter,target))continue;
            var sample=sighting(target,now);
            if(sample!=null)changed|=ledger.observe(ledger.session(),sample,now);
        }
        if(changed)tags.putByteArray(KEY,ledger.save());
    }

    private static Sighting sighting(LivingEntity target,long now){
        if(!Float.isFinite(target.getMaxHealth())||target.getMaxHealth()<=0)return null;
        var armor=target.getAttribute(Attributes.ARMOR);
        var attack=target.getAttribute(Attributes.ATTACK_DAMAGE);
        try{
            return new Sighting(target.getUUID(),BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).toString(),now,
                    Math.clamp(Math.round(target.getMaxHealth()),1,1_000_000),
                    attribute(armor==null?Double.NaN:armor.getValue(),100),
                    attribute(attack==null?Double.NaN:attack.getValue(),1_000_000),
                    target instanceof RangedAttackMob,ObservedRaidThreat.nativeThreatPercent(
                            DungeonExpansionCompatibility.mobThreatMultiplier(target)));
        }catch(IllegalArgumentException invalid){return null;}
    }
    private static int attribute(double value,int cap){
        return Double.isFinite(value)&&value>=0?(int)Math.round(Math.min(cap,value)):-1;
    }

    public static List<String> describe(ServerPlayer viewer){
        if(!thread(viewer))return List.of("No confirmed native raid session.");
        long now=viewer.serverLevel().getGameTime();
        var scoped=scoped(viewer,now);
        if(scoped==null)return List.of("No verified reconnaissance report for your current confirmed raid.");
        var ledger=scoped.ledger();
        var lines=new ArrayList<String>();
        var binding=scoped.access().binding();
        if(binding!=null){
            var arrival=binding.arrival();
            lines.add("Verified native arrival marker: "+arrival.x()+", "+arrival.y()+", "+arrival.z()+".");
            lines.add("Arrival only; not a certified safe path or an unlocked return portal.");
        }else lines.add("Ordinary native raid; generated instance membership not certified.");
        lines.addAll(NativeRaidHelperHandoff.describeMuster(viewer,scoped.access()));
        lines.add(NativeRaidRetreatOrder.describe(viewer,scoped));
        lines.add("Your squad has recorded "+ledger.sightings().size()+" distinct hostile sightings"
                +(ledger.capped()?" (report capacity reached).":"."));
        lines.add("First sightings only; not a count of remaining enemies or a verified dungeon layout.");
        var ordered=ledger.sightings().stream().sorted(Comparator.comparingInt(Sighting::nativeThreatPercent).reversed()
                .thenComparing(Comparator.comparingLong(Sighting::tick).reversed()).thenComparing(Sighting::entity)).limit(12).toList();
        for(var s:ordered)lines.add(s.type()+" · observed max health "+s.maxHealth()+" · armor "+known(s.armor())
                +" · attack attribute "+known(s.attack())+(s.ranged()?" · ranged-capable":"")
                +(s.nativeThreatPercent()>100?" · elevated native threat "+s.nativeThreatPercent()+"%":"")
                +" · "+((now-s.tick())/20)+"s ago");
        if(ledger.sightings().size()>ordered.size())lines.add("Showing up to 12 sightings, highest native threat first.");
        return List.copyOf(lines);
    }
    private static String known(int value){return value<0?"unknown":Integer.toString(value);}
}
