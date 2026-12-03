package com.huntersandgates.society.raid;

import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.commerce.CommerceService;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.solocraft.entity.HunterEntity;
import static com.huntersandgates.society.raid.RaidHelperHealthHandoff.*;

/** Observe only the original native helper cleanup/spawn transactions.
 * No new bodies, movement, settlement, casualty resurrection or exit authorization. */
public final class NativeRaidHelperHandoff {
    public static final String KEY="huntersgates_raid_helper_handoff_v1";
    private NativeRaidHelperHandoff(){}
    private record Row(UUID profile,UUID body){}
    private record Pending(HunterEntity source,Health health){}
    public static final class Capture {
        private final Session session;
        private final List<Pending> rows;
        private boolean consumed;
        private Capture(Session session,List<Pending> rows){this.session=session;this.rows=List.copyOf(rows);}
    }

    private static Session session(ServerPlayer viewer,MinecraftServer server,CompoundTag tags){
        if(viewer==null||server==null||viewer.getServer()!=server||!server.isSameThread()
                ||tags!=viewer.getPersistentData()||!tags.hasUUID("hs_active_gate")
                ||!tags.contains("hs_active_gate_entered",Tag.TAG_BYTE)||tags.getByte("hs_active_gate_entered")!=1
                ||!tags.contains("hs_active_gate_started",Tag.TAG_LONG)
                ||!tags.contains("hs_active_gate_entered_at",Tag.TAG_LONG))return null;
        try{return new Session(viewer.getUUID(),tags.getUUID("hs_active_gate"),tags.getLong("hs_active_gate_started"),
                tags.getLong("hs_active_gate_entered_at"));}
        catch(IllegalArgumentException invalid){return null;}
    }

    private static List<Row> roster(CompoundTag tags){
        var assigned=tags.getList("hs_active_gate_helpers",Tag.TAG_COMPOUND);
        var physical=tags.getList("hs_active_gate_npcs",Tag.TAG_COMPOUND);
        if(assigned.isEmpty()||assigned.size()>MAX_HELPERS||physical.size()>MAX_HELPERS)return List.of();
        var allowed=new HashSet<UUID>();
        for(var item:assigned){
            if(!(item instanceof CompoundTag row)||!row.hasUUID("id")||!allowed.add(row.getUUID("id")))return List.of();
        }
        var profiles=new HashSet<UUID>();var bodies=new HashSet<UUID>();var rows=new ArrayList<Row>();
        for(var item:physical){
            if(!(item instanceof CompoundTag row)||!row.hasUUID("profile")
                    ||!allowed.contains(row.getUUID("profile"))||!profiles.add(row.getUUID("profile")))return List.of();
            if(row.contains("dead")&&!row.contains("dead",Tag.TAG_BYTE))return List.of();
            if(row.getBoolean("dead"))continue;
            if(!row.hasUUID("id")||!bodies.add(row.getUUID("id")))return List.of();
            rows.add(new Row(row.getUUID("profile"),row.getUUID("id")));
        }
        return List.copyOf(rows);
    }

    private static HunterEntity loaded(MinecraftServer server,UUID id){
        HunterEntity result=null;
        for(var level:server.getAllLevels()){
            Entity entity=level.getEntity(id);
            if(entity==null)continue;
            if(!(entity instanceof HunterEntity hunter)||result!=null)return null;
            result=hunter;
        }
        return result;
    }
    private static boolean anyLoaded(MinecraftServer server,UUID id){
        for(var level:server.getAllLevels())if(level.getEntity(id)!=null)return true;
        return false;
    }
    private static SocietyHunterProfile reviewed(ServerPlayer viewer,HunterSocietySavedData data,Row row,HunterEntity body){
        if(body==null||!body.isAlive()||body.isRemoved()||!row.body().equals(body.getUUID()))return null;
        var tags=body.getPersistentData();
        if(!tags.contains("hs_raid_helper",Tag.TAG_BYTE)||!tags.getBoolean("hs_raid_helper")
                ||!tags.hasUUID("hs_party_owner")||!viewer.getUUID().equals(tags.getUUID("hs_party_owner")))return null;
        var profile=HunterPresenceManager.profileFor(data,body);
        if(profile==null||!row.profile().equals(profile.hunterId)||data.getHunterProfile(row.profile())!=profile
                ||data.getPlayerProfile(row.profile())!=null||viewer.getServer().getPlayerList().getPlayer(row.profile())!=null
                ||profile.retirementRequested||profile.operationalState!=HunterOperationalState.RAIDING
                ||profile.status!=HunterLifeStatus.ACTIVE&&profile.status!=HunterLifeStatus.INJURED)return null;
        // A second live native presence for this character is not a proven handoff.
        if(profile.presenceEntityId!=null&&!profile.presenceEntityId.equals(body.getUUID())
                &&anyLoaded(viewer.getServer(),profile.presenceEntityId))return null;
        return profile;
    }

    record LivingHelper(HunterEntity body,int slot,int fatigue) {}

    /** Exact loaded native helper roster for local rescue; partial or ambiguous rosters remain native-only. */
    static List<LivingHelper> livingParty(ServerPlayer viewer,NativeRaidInstance.Access access){
        if(viewer==null||access==null)return List.of();
        var tags=viewer.getPersistentData();var server=viewer.getServer();
        if(session(viewer,server,tags)==null||server.overworld()==null)return List.of();
        var rows=roster(tags);
        if(rows.size()<4||rows.size()>8||rows.size()!=tags.getList("hs_active_gate_npcs",Tag.TAG_COMPOUND).size()
                ||rows.size()!=tags.getList("hs_active_gate_helpers",Tag.TAG_COMPOUND).size())return List.of();
        var data=HunterSocietySavedData.get(server.overworld());
        var helpers=new TreeMap<Integer,LivingHelper>();
        for(var row:rows){
            var body=loaded(server,row.body());var p=reviewed(viewer,data,row,body);
            if(p==null||body.level()!=viewer.level()||body.isNoAi()||body.distanceToSqr(viewer)>256
                    ||!access.includes(body,false)||p.combatFatigue<0||p.combatFatigue>100
                    ||!body.getPersistentData().contains("hs_raid_slot",Tag.TAG_INT))return List.of();
            var runtime=body.getPersistentData();
            // The initialized loaded native AI owns current fatigue. A saved profile
            // can lag behind it while a physical helper is still in combat.
            if(runtime.contains(HunterCombatAIManager.TAG_AI_INITIALIZED)
                    &&!runtime.contains(HunterCombatAIManager.TAG_AI_INITIALIZED,Tag.TAG_BYTE))return List.of();
            int fatigue=p.combatFatigue;
            if(runtime.getBoolean(HunterCombatAIManager.TAG_AI_INITIALIZED)){
                if(!runtime.contains(HunterCombatAIManager.TAG_FATIGUE,Tag.TAG_INT))return List.of();
                fatigue=runtime.getInt(HunterCombatAIManager.TAG_FATIGUE);
                if(fatigue<0||fatigue>100)return List.of();
            }
            int slot=runtime.getInt("hs_raid_slot");
            if(slot<0||helpers.putIfAbsent(slot,new LivingHelper(body,slot,fatigue))!=null)return List.of();
        }
        return List.copyOf(helpers.values());
    }

    /** Read exact assigned identities and actual loaded bodies; a missing row is never a cleared Hunter. */
    static RaidEvacuationMuster.Report muster(ServerPlayer viewer,NativeRaidInstance.Access access){
        if(viewer==null||access==null)return null;
        var tags=viewer.getPersistentData();var server=viewer.getServer();
        if(session(viewer,server,tags)==null||server.overworld()==null)return null;
        if(!(tags.get("hs_active_gate_helpers") instanceof ListTag assigned)
                ||assigned.size()>RaidEvacuationMuster.MAX_MEMBERS)return null;
        Tag rawPhysical=tags.get("hs_active_gate_npcs");
        if(rawPhysical!=null&&!(rawPhysical instanceof ListTag))return null;
        var physical=rawPhysical==null?new ListTag():(ListTag)rawPhysical;
        if(physical.size()>RaidEvacuationMuster.MAX_MEMBERS)return null;
        var identities=new ArrayList<UUID>();var allowed=new HashSet<UUID>();
        for(var item:assigned){
            if(!(item instanceof CompoundTag row)||!row.hasUUID("id")||!allowed.add(row.getUUID("id")))return null;
            identities.add(row.getUUID("id"));
        }
        var data=HunterSocietySavedData.get(server.overworld());
        var observations=new ArrayList<RaidEvacuationMuster.Observation>();
        var profiles=new HashSet<UUID>();var bodies=new HashSet<UUID>();
        for(var item:physical){
            if(!(item instanceof CompoundTag row)||!row.hasUUID("profile")
                    ||!allowed.contains(row.getUUID("profile"))||!profiles.add(row.getUUID("profile"))
                    ||row.contains("id")&&!row.hasUUID("id")
                    ||row.contains("dead")&&(!row.contains("dead",Tag.TAG_BYTE)
                    ||row.getByte("dead")!=0&&row.getByte("dead")!=1))return null;
            UUID profile=row.getUUID("profile"),id=row.hasUUID("id")?row.getUUID("id"):null;
            if(id!=null&&!bodies.add(id))return null;
            var status=RaidEvacuationMuster.Status.UNACCOUNTED;
            if(row.getBoolean("dead")){
                if(id==null||!anyLoaded(server,id))status=RaidEvacuationMuster.Status.NATIVE_REPORTED_DEAD;
            }else if(id!=null){
                var body=loaded(server,id);
                if(reviewed(viewer,data,new Row(profile,id),body)!=null&&body.level()==viewer.level()
                        &&!body.isNoAi()&&body.distanceToSqr(viewer)<=1156&&access.includes(body,false)){
                    var target=body.getTarget();
                    observations.add(RaidEvacuationMuster.living(profile,id,body.getHealth(),body.getMaxHealth(),
                            body.distanceToSqr(viewer),target!=null&&target.isAlive()&&!target.isRemoved()));
                    continue;
                }
            }
            observations.add(new RaidEvacuationMuster.Observation(profile,id,status,false,false));
        }
        return RaidEvacuationMuster.review(identities,observations);
    }

    static List<String> describeMuster(ServerPlayer viewer,NativeRaidInstance.Access access){
        var report=muster(viewer,access);
        if(report==null)return List.of("Squad evacuation roster unavailable or inconsistent.");
        if(report.assigned()==0)return List.of("No native NPC helpers assigned.");
        return List.of("Squad muster: "+report.assigned()+" assigned; "+report.gathered()+" gathered; "
                        +report.separated()+" separated; "+report.unaccounted()+" unaccounted; "
                        +report.nativeReportedDead()+" native-reported dead.",
                "Reviewed living helpers: "+report.critical()+" critical; "+report.engaged()+" engaged.",
                report.allGathered()?"All assigned NPCs are gathered within native follow range; exit safety is not verified."
                        :"The full assigned squad is not gathered; do not assume evacuation is complete.");
    }

    private static RaidHelperHealthHandoff existing(CompoundTag tags,Session session){
        if(!tags.contains(KEY))return new RaidHelperHealthHandoff(session);
        if(!tags.contains(KEY,Tag.TAG_BYTE_ARRAY))return null;
        try{
            var record=RaidHelperHealthHandoff.load(tags.getByteArray(KEY));
            return session.equals(record.session())?record:null;
        }catch(IllegalArgumentException invalid){return null;}
    }

    /** Actual native transition or final cleanup: save existing native runtime and ownership before discard. */
    public static Capture prepare(ServerPlayer viewer,MinecraftServer server,CompoundTag tags,boolean transition){
        NativeRaidRescue.beforeCleanup(viewer,tags);
        var session=session(viewer,server,tags);
        if(session==null||server.overworld()==null)return null;
        var data=HunterSocietySavedData.get(server.overworld());
        var observations=new ArrayList<Pending>();
        for(var row:roster(tags)){
            var body=loaded(server,row.body());
            var profile=reviewed(viewer,data,row,body);
            if(profile==null)continue;
            var runtime=body.getPersistentData();
            if(runtime.contains(HunterCombatAIManager.TAG_AI_INITIALIZED,Tag.TAG_BYTE)
                    &&runtime.getBoolean(HunterCombatAIManager.TAG_AI_INITIALIZED)
                    &&runtime.contains(HunterCombatAIManager.TAG_FATIGUE,Tag.TAG_INT)){
                int actual=runtime.getInt(HunterCombatAIManager.TAG_FATIGUE);
                if(actual>=0&&actual<=100&&profile.combatFatigue!=actual){
                    // Pinned captureRuntime writes only the actual native fatigue, not body position.
                    HunterCombatAIManager.captureRuntime(profile,body);
                    data.setDirty();
                }
            }
            NativeRaidPresence.observe(body,profile);
            NativePowerStorage.captureLegacy(body);
            CommerceService.captureOwnedEquipment(body,false);
            if(transition)try{
                observations.add(new Pending(body,new Health(row.profile(),row.body(),body.getHealth(),body.getMaxHealth())));
            }catch(IllegalArgumentException invalid){/* No invented health for an invalid body. */}
        }
        return transition&&!observations.isEmpty()?new Capture(session,observations):null;
    }

    /** Publish the pending living-health snapshots only after native cleanup actually removes their bodies. */
    public static void committed(ServerPlayer viewer,Capture capture){
        if(viewer==null||capture==null)return;
        var tags=viewer.getPersistentData();
        var server=viewer.getServer();
        var current=session(viewer,server,tags);
        if(!capture.session.equals(current)||capture.consumed)return;
        capture.consumed=true;
        var pending=existing(tags,current);
        if(pending==null)return; // Preserve unreadable evidence, not a new eligible checkpoint.
        boolean changed=false;
        for(var row:capture.rows)
            if(row.source().isRemoved()&&!anyLoaded(server,row.health().body()))changed|=pending.remember(row.health());
        if(changed)tags.putByteArray(KEY,pending.save());
    }

    /** The original native spawn must first produce and register the exact replacement helper. */
    public static void restored(ServerPlayer viewer){
        if(viewer==null)return;
        var tags=viewer.getPersistentData();var server=viewer.getServer();
        var current=session(viewer,server,tags);
        if(current==null||!tags.contains(KEY)||server.overworld()==null)return;
        var pending=existing(tags,current);
        if(pending==null||pending.empty())return;
        var data=HunterSocietySavedData.get(server.overworld());
        boolean changed=false;
        for(var row:roster(tags)){
            var saved=pending.get(row.profile());
            if(saved==null||saved.body().equals(row.body())||anyLoaded(server,saved.body()))continue;
            var body=loaded(server,row.body());
            if(reviewed(viewer,data,row,body)==null)continue;
            float hp=body.getHealth(),max=body.getMaxHealth();
            if(!Float.isFinite(hp)||!Float.isFinite(max)||hp<=0||hp>max)continue;
            float capped=saved.cap(hp,max);
            if(capped<=0||capped>saved.health()||capped/(double)max>saved.health()/(double)saved.maxHealth()+1e-7)continue;
            if(capped<hp)body.setHealth(capped);
            if(body.isAlive()&&body.getHealth()<=capped)changed|=pending.consume(saved);
        }
        if(changed){
            if(pending.empty())tags.remove(KEY);
            else tags.putByteArray(KEY,pending.save());
        }
    }

    public static void fresh(ServerPlayer viewer,Entity gate,long now){
        if(viewer==null||gate==null)return;
        var tags=viewer.getPersistentData();
        var current=session(viewer,viewer.getServer(),tags);
        if(current!=null&&current.gate().equals(gate.getUUID())&&current.entered()==now)tags.remove(KEY);
    }
    public static void finished(ServerPlayer viewer){
        if(viewer!=null&&viewer.getServer()!=null&&viewer.getServer().isSameThread()
                &&!viewer.getPersistentData().hasUUID("hs_active_gate"))viewer.getPersistentData().remove(KEY);
    }
}
