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
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.solocraft.entity.HunterEntity;

/** Optional preference inside the pinned native findRaidTarget query. No new targets,
 * scans, movement, resource transactions or bodyguard reassignment. */
public final class NativeRaidAssault {
    private static final int MAX_HELPERS=8;
    private NativeRaidAssault(){}

    public static List<LivingEntity> prefer(ServerLevel level,ServerPlayer viewer,double radius,List<LivingEntity> nativeCandidates){
        if(radius!=28.0||level==null||viewer==null||viewer.level()!=level||!level.getServer().isSameThread()
                ||nativeCandidates==null||nativeCandidates.isEmpty()||nativeCandidates.size()>RaidAssaultPriority.MAX_CANDIDATES)
            return nativeCandidates;
        var data=HunterSocietySavedData.get(level.getServer().overworld());
        if(!NativeTacticalReadiness.enabled(level.getServer(),data))return nativeCandidates;
        var scoped=NativeRaidRecon.scoped(viewer,level.getGameTime());
        if(scoped==null)return nativeCandidates;
        var roster=viewer.getPersistentData().getList("hs_active_gate_npcs",Tag.TAG_COMPOUND);
        // The pinned native squad tick reserves its first two sorted live slots
        // for bodyguards when it has at least four members. Unsupported or
        // incomplete rosters keep native selection.
        if(roster.size()<4||roster.size()>MAX_HELPERS)return nativeCandidates;
        var helpers=new TreeMap<Integer,HunterEntity>();
        var identities=new HashSet<UUID>();
        var conditions=new HashMap<UUID,Integer>();
        for(var raw:roster){
            if(!(raw instanceof net.minecraft.nbt.CompoundTag row)||!row.hasUUID("id")
                    ||!row.hasUUID("profile")||row.getBoolean("dead"))return nativeCandidates;
            if(!(level.getEntity(row.getUUID("id")) instanceof HunterEntity hunter)||!hunter.isAlive()
                    ||hunter.isRemoved()||hunter.isNoAi()||hunter.distanceToSqr(viewer)>1156
                    ||!scoped.access().includes(hunter,false))return nativeCandidates;
            var tags=hunter.getPersistentData();
            var profile=HunterPresenceManager.profileFor(data,hunter);
            if(!tags.getBoolean("hs_raid_helper")||!tags.hasUUID("hs_party_owner")
                    ||!viewer.getUUID().equals(tags.getUUID("hs_party_owner"))
                    ||!tags.contains("hs_raid_slot",Tag.TAG_INT)||tags.getInt("hs_raid_slot")<0
                    ||profile==null||!row.getUUID("profile").equals(profile.hunterId)
                    ||!identities.add(profile.hunterId)||data.getHunterProfile(profile.hunterId)!=profile
                    ||data.getPlayerProfile(profile.hunterId)!=null||profile.status!=HunterLifeStatus.ACTIVE
                    ||profile.retirementRequested||helpers.putIfAbsent(tags.getInt("hs_raid_slot"),hunter)!=null)
                return nativeCandidates;
            conditions.put(hunter.getUUID(),profile.combatFatigue);
        }
        var assault=helpers.values().stream().skip(2).toList();
        LivingEntity nearest=null;double distance=Double.MAX_VALUE;
        var byId=new HashMap<UUID,LivingEntity>();
        var samples=new ArrayList<RaidAssaultPriority.Target>();
        for(var target:nativeCandidates){
            if(target==null||byId.putIfAbsent(target.getUUID(),target)!=null)return nativeCandidates;
            double squared=target.distanceToSqr(viewer);
            if(!Double.isFinite(squared)||squared<0)return nativeCandidates;
            // Preserve the original nearest rule (including first-in-list ties).
            if(squared<distance){distance=squared;nearest=target;}
            int health=healthPercent(target);
            boolean reviewed=health>0&&target.isAlive()&&!target.isRemoved()&&target.level()==level
                    &&level.getEntity(target.getUUID())==target&&squared<=radius*radius
                    &&scoped.access().includes(target,true)
                    &&!(target instanceof Player)&&!(target instanceof HunterEntity)
                    &&!HunterVisibilityManager.isConcealed(target);
            int urgency=0,focus=0;
            if(reviewed){
                if(target instanceof Mob mob){
                    LivingEntity victim=mob.getTarget();
                    if(victim==viewer||helpers.containsValue(victim)){
                        int hp=healthPercent(victim);
                        if(hp>0)urgency=hp<=35?2:1;
                    }
                }
                for(var hunter:assault)if(hunter.getTarget()==target)focus++;
            }
            int threat=urgency>0?ObservedRaidThreat.nativeThreatPercent(
                    DungeonExpansionCompatibility.mobThreatMultiplier(target)):100;
            samples.add(new RaidAssaultPriority.Target(target.getUUID(),squared,reviewed,urgency,focus,
                    Math.max(1,health),threat));
        }
        if(nearest==null)return nativeCandidates;
        // The pinned native findRaidTarget returns null for an empty list.
        // In tickRaidSquad this uses its existing assault follow branch.
        // Do not create a path, cancel an action, or modify bodyguard selection.
        if(deferNewPursuit(viewer,helpers.values(),assault,conditions,samples,byId,
                NativeRaidRetreatOrder.active(viewer,scoped)))return List.of();
        UUID chosen=RaidAssaultPriority.prefer(samples,nearest.getUUID());
        if(chosen==null)return nativeCandidates;
        var preferred=byId.get(chosen);
        // Check both actual alternatives against all participating assault
        // Hunters. At most twelve loaded LOS checks, no new world scan.
        for(var hunter:assault)
            if(!visibleHostile(hunter,nearest)||!visibleHostile(hunter,preferred))return nativeCandidates;
        return List.of(preferred);
    }

    private static boolean deferNewPursuit(ServerPlayer viewer,Collection<HunterEntity> helpers,
            List<HunterEntity> assault,Map<UUID,Integer> fatigue,List<RaidAssaultPriority.Target> samples,
            Map<UUID,LivingEntity> byId,boolean withdraw){
        if(samples.size()>RaidRegroupPolicy.MAX_ENEMIES)return false;
        var conditions=new ArrayList<RaidRegroupPolicy.Hunter>();
        for(var hunter:assault){
            int hp=healthPercent(hunter),tired=fatigue.getOrDefault(hunter.getUUID(),-1);
            if(hp<1||tired<0||tired>100)return false;
            var current=hunter.getTarget();
            conditions.add(new RaidRegroupPolicy.Hunter(hunter.getUUID(),hp,tired,current!=null&&current.isAlive()));
        }
        var enemies=new ArrayList<RaidRegroupPolicy.Enemy>();
        for(var sample:samples){
            var target=byId.get(sample.id());
            // An unreviewed non-Mob or ranged/elevated threat is not known
            // to be a deferrable distant melee opponent. Any existing party
            // engagement, target focus or nearby body also preserves combat.
            boolean immediate=!(target instanceof Mob)||target instanceof RangedAttackMob
                    ||sample.urgency()>0||sample.focus()>0||target.distanceToSqr(viewer)<=64
                    ||ObservedRaidThreat.nativeThreatPercent(DungeonExpansionCompatibility.mobThreatMultiplier(target))>100;
            for(var helper:helpers)
                immediate|=target.distanceToSqr(helper)<=64||helper.getTarget()==target;
            enemies.add(new RaidRegroupPolicy.Enemy(sample.id(),sample.reviewed(),immediate));
        }
        if(!RaidRegroupPolicy.defer(conditions,enemies,withdraw))return false;
        // Only after all non-spatial checks pass, verify both identity and
        // visibility of every reviewed candidate for each assault member.
        // At most 4 * 6 checks. No additional native query or chunk loading.
        for(var hunter:assault)for(var target:byId.values())
            if(!visibleHostile(hunter,target))return false;
        return true;
    }

    private static boolean visibleHostile(HunterEntity hunter,LivingEntity target){
        return target!=null&&target.isAlive()&&!target.isRemoved()&&hunter.level()==target.level()
                &&hunter.distanceToSqr(target)<=1024&&!HunterVisibilityManager.isConcealed(target)
                &&!GateEntryManager.areRaidAllies(hunter,target)&&HunterThreatRules.isHostile(hunter,target)
                &&PowerCombat.hasLoadedLineOfSight(hunter,target);
    }
    private static int healthPercent(LivingEntity entity){
        if(entity==null||!entity.isAlive()||!Float.isFinite(entity.getHealth())
                ||!Float.isFinite(entity.getMaxHealth())||entity.getMaxHealth()<=0)return 0;
        return Math.clamp(Math.round(100*entity.getHealth()/entity.getMaxHealth()),1,100);
    }
}
