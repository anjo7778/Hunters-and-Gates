package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEvolution;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.progression.PowerProgression;
import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Pending reservations and independently paid sources, sharing one owner-session scheduler. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class ColossusSessions {
    private static final Map<ServerPlayer,Session> ACTIVE=new IdentityHashMap<>();
    private static final class Session {
        final UUID generation;
        final ServerLevel level;
        final ColossusLeaseAnchor[] anchors=new ColossusLeaseAnchor[3];
        ColossusNativeRuntime runtime;
        ColossusMastery challenge;
        int selected=0;
        Session(ServerPlayer owner){generation=PowerCombat.castSession(owner);level=owner.serverLevel();}
    }
    private ColossusSessions(){}
    private static boolean thread(ServerPlayer owner){return owner!=null&&owner.getServer()!=null&&owner.getServer().isSameThread();}
    private static boolean valid(ServerPlayer owner,Session s){
        return thread(owner)&&owner.isAlive()&&!owner.isRemoved()&&!owner.isSpectator()&&owner.level()==s.level
                &&PowerCombat.isCurrentSession(owner,s.generation);
    }
    private static boolean transcendent(ServerPlayer owner){return PowerProgression.earned(owner,"sans")==PowerMastery.TRANSCENDENT;}
    public static int earnedLimit(ServerPlayer owner){
        if(!thread(owner)||!PowerCombat.eligible(owner,PowerFamily.SANS)
                ||!PowerEvolution.canUse(owner,PowerCatalog.get().abilities().get(ColossusSkillRules.ID))
                ||ColossusRecoveryStore.settings(owner).isEmpty())return 0;
        return ColossusRecoveryStore.roster(owner).map(r->r.limit(transcendent(owner))).orElse(0);
    }
    static boolean canAdmit(ServerPlayer owner){
        int limit=earnedLimit(owner);if(limit<=0)return false;
        Session s=ACTIVE.get(owner);if(s==null)return true;
        if(!valid(owner,s))return false;
        for(int slot=0;slot<limit;slot++)if(s.anchors[slot]==null)return true;
        return false;
    }
    /** Pure native preflight has already checked eligibility and cost; reserve before any entity-join callback. */
    static int reserve(ServerPlayer owner,ColossusLeaseAnchor anchor){
        if(anchor==null||!canAdmit(owner)||!anchor.ownedBy(owner))return -1;
        Session s=ACTIVE.computeIfAbsent(owner,Session::new);
        int limit=earnedLimit(owner);
        for(int slot=0;slot<limit;slot++)if(s.anchors[slot]==null){
            s.anchors[slot]=anchor;return slot;
        }
        return -1;
    }
    static boolean reserved(ServerPlayer owner,ColossusLeaseAnchor anchor){
        Session s=ACTIVE.get(owner);int slot=anchor.slot();
        return s!=null&&valid(owner,s)&&slot>=0&&slot<earnedLimit(owner)&&s.anchors[slot]==anchor&&!anchor.isRemoved();
    }
    static Optional<ColossusNativeRuntime> admit(ServerPlayer owner,ColossusLeaseAnchor anchor){
        if(!reserved(owner,anchor))return Optional.empty();
        Session s=ACTIVE.get(owner);int limit=earnedLimit(owner);
        if(s.runtime==null){
            var runtime=ColossusNativeRuntime.open(owner,anchor,limit,anchor.slot());
            if(runtime.isEmpty())return Optional.empty();s.runtime=runtime.get();
        }else if(!s.runtime.admit(anchor,limit,anchor.slot()))return Optional.empty();
        return Optional.of(s.runtime);
    }
    static boolean select(ServerPlayer owner,int slot){
        Session s=ACTIVE.get(owner);
        if(s==null||!valid(owner,s)||slot<0||slot>=earnedLimit(owner)||!active(s.anchors[slot]))return false;
        s.selected=slot;return true;
    }
    private static boolean active(ColossusLeaseAnchor anchor){return anchor!=null&&!anchor.isRemoved()&&anchor.fundedActive()&&anchor.leaseValid();}
    static int activeCount(ServerPlayer owner){
        Session s=ACTIVE.get(owner);if(s==null||!valid(owner,s))return 0;
        int count=0,limit=earnedLimit(owner);
        for(int i=0;i<limit;i++)if(active(s.anchors[i]))count++;
        return count;
    }
    static boolean selectNext(ServerPlayer owner,UUID expectedSource){
        var selected=current(owner).orElse(null);
        Session s=ACTIVE.get(owner);
        if(s==null||selected==null||!selected.getUUID().equals(expectedSource))return false;
        int limit=earnedLimit(owner);
        for(int offset=1;offset<limit;offset++){
            int next=(selected.slot()+offset)%limit;
            if(select(owner,next))return true;
        }
        return false;
    }
    static Optional<ColossusLeaseAnchor> current(ServerPlayer owner){
        Session s=ACTIVE.get(owner);
        if(s==null||!valid(owner,s))return Optional.empty();
        int limit=earnedLimit(owner);
        if(s.selected<limit&&active(s.anchors[s.selected]))return Optional.of(s.anchors[s.selected]);
        for(int i=0;i<limit;i++)if(active(s.anchors[i])){s.selected=i;return Optional.of(s.anchors[i]);}
        return Optional.empty();
    }
    static float health(ServerPlayer owner,ColossusLeaseAnchor source){return reserved(owner,source)?ColossusRecoveryStore.health(owner,source.slot()):0;}
    private static boolean ownsSlot(Session s,ColossusLeaseAnchor source){
        return s!=null&&source.slot()>=0&&source.slot()<3&&s.anchors[source.slot()]==source;
    }
    static void rememberHealth(ServerPlayer owner,ColossusLeaseAnchor source,float value){
        if(thread(owner)&&ownsSlot(ACTIVE.get(owner),source)&&Float.isFinite(value))
            ColossusRecoveryStore.observe(owner,source.slot(),Math.max(0,Math.min(1,value)));
    }
    static boolean reconstructed(ServerPlayer owner,ColossusLeaseAnchor source){
        return reserved(owner,source)&&ColossusRecoveryStore.reconstructed(owner,source.slot());
    }
    static void release(ServerPlayer owner,ColossusLeaseAnchor anchor){
        Session s=ACTIVE.get(owner);if(!ownsSlot(s,anchor))return;
        s.anchors[anchor.slot()]=null;
        if(s.runtime!=null)s.runtime.forget(anchor.getUUID());
        // A dismissed/replaced dragon does not preserve a recent-combat window for another body.
        if(s.challenge!=null&&anchor.slot()<s.challenge.stage())s.challenge=null;
    }
    private static ColossusMastery challenge(ServerPlayer owner,Session s){
        if(!valid(owner,s)||!transcendent(owner)){s.challenge=null;return null;}
        int limit=earnedLimit(owner);
        if(limit<1||limit>=3){s.challenge=null;return null;}
        if(s.challenge==null||s.challenge.stage()!=limit)s.challenge=new ColossusMastery(limit);
        return s.challenge;
    }
    static void confirmedHit(ServerPlayer owner,ColossusLeaseAnchor source,UUID target,double damage,long now){
        Session s=ACTIVE.get(owner);
        if(!reserved(owner,source)||!source.combatReady()||s.runtime==null)return;
        var proof=challenge(owner,s);
        if(proof!=null&&proof.strike(source.slot(),target,now,damage))certify(owner,s,proof);
    }
    static void paidUpkeep(ServerPlayer owner,ColossusNativeRuntime runtime,List<UUID> receipts,long now){
        if(receipts.isEmpty())return;Session s=ACTIVE.get(owner);
        if(s==null||s.runtime!=runtime||!valid(owner,s))return;
        var proof=challenge(owner,s);if(proof==null)return;
        var paid=new HashSet<Integer>();var ready=new HashSet<Integer>();
        for(int i=0;i<proof.stage();i++){
            var anchor=s.anchors[i];
            if(active(anchor)&&anchor.combatReady()){
                ready.add(i);if(receipts.contains(anchor.getUUID()))paid.add(i);
            }
        }
        if(proof.upkeep(paid,ready,now))certify(owner,s,proof);
    }
    private static void certify(ServerPlayer owner,Session s,ColossusMastery proof){
        if(proof.complete()&&ColossusRecoveryStore.certify(owner,proof)){
            s.challenge=null;
            owner.displayClientMessage(Component.literal("Colossus mastery earned — "+(proof.stage()+1)+" simultaneous summons unlocked."),false);
        }
    }
    static boolean positionAvailable(ServerPlayer owner,ColossusLeaseAnchor source,net.minecraft.world.phys.Vec3 position){
        Session s=ACTIVE.get(owner);if(s==null)return true;
        if(!valid(owner,s))return false;
        var box=ColossusBody.boundsAt(position);
        for(var other:s.anchors)if(other!=null&&other!=source&&!other.isRemoved()){
            var pending=other.pendingPosition();
            if(pending!=null&&box.intersects(ColossusBody.boundsAt(pending)))return false;
        }
        return true;
    }
    static String status(ServerPlayer owner){
        Session s=ACTIVE.get(owner);int limit=earnedLimit(owner);
        if(limit==0)return "Colossus locked or saved data unavailable.";
        int count=0;StringBuilder slots=new StringBuilder();
        for(int i=0;i<limit;i++){
            boolean live=s!=null&&active(s.anchors[i]);if(live)count++;
            if(i>0)slots.append(", ");
            slots.append(i+1).append(": ").append(live?"active ":"dormant ")
                    .append(Math.round(100*ColossusRecoveryStore.health(owner,i))).append("% HP");
        }
        var proof=s==null?null:s.challenge;
        String objective=limit==3?"All certificates earned.":!transcendent(owner)?"Earn Transcendent Sans mastery first.":proof==null
                ?(limit==1?"60 paid combat seconds, 10 hits, 3 targets.":"120 paid seconds per dragon, 20 hits, 5 targets.")
                :"Paid seconds "+proof.seconds(0)+(limit==2?"/"+proof.seconds(1):"")+" of "+proof.requiredSeconds()
                    +"; hits "+proof.hits()+"/"+proof.requiredHits()+"; targets "+proof.distinctTargets()+"/"+proof.requiredTargets()+".";
        return count+"/"+limit+" Colossi | "+slots+" | "+objective;
    }
    private static void close(ServerPlayer owner,Session s){
        if(s.runtime!=null)s.runtime.close();
        for(var anchor:s.anchors.clone())if(anchor!=null&&!anchor.isRemoved())anchor.discard();
        ACTIVE.remove(owner,s);
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        for(var owner:List.copyOf(ACTIVE.keySet())){
            Session s=ACTIVE.get(owner);
            if(s!=null&&owner.getServer()==event.getServer()&&!valid(owner,s))close(owner,s);
        }
    }
    @SubscribeEvent public static void stop(ServerStoppedEvent event){
        for(var owner:List.copyOf(ACTIVE.keySet()))if(owner.getServer()==event.getServer()){
            Session s=ACTIVE.get(owner);if(s!=null)close(owner,s);
        }
    }
}
