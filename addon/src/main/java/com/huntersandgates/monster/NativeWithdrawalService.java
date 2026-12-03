package com.huntersandgates.monster;

import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.solocraft.entity.HunterEntity;

/** Withdraws actual living native participants using the native presence owner.
 * Held profiles remain historical participants until genuine native clearance,
 * including after saving. No outcome or injury is invented by the recall. */
public final class NativeWithdrawalService {
    public static final String KEY="huntersgatesWithdrawal";
    private static final ThreadLocal<ArrayDeque<UUID>> SETTLING=ThreadLocal.withInitial(ArrayDeque::new);
    private NativeWithdrawalService(){}
    private static NativeWithdrawalCarrier carrier(SocietyHunterProfile profile){
        return (Object)profile instanceof NativeWithdrawalCarrier c?c:null;
    }
    public static boolean held(SocietyHunterProfile profile){
        var c=carrier(profile);return c!=null&&c.hg$getWithdrawal()!=null;
    }
    public static WithdrawalReservation reservation(SocietyHunterProfile profile){
        var c=carrier(profile);if(c==null||!(c.hg$getWithdrawal() instanceof CompoundTag tag))return null;
        if(!tag.contains("schema",Tag.TAG_INT)||tag.getInt("schema")!=1||!tag.hasUUID("incident")
                ||!tag.contains("health",Tag.TAG_DOUBLE))return null;
        try{return new WithdrawalReservation(tag.getUUID("incident"),tag.getDouble("health"));}
        catch(IllegalArgumentException invalid){return null;}
    }
    private static void remember(SocietyHunterProfile profile,WithdrawalReservation value){
        var c=carrier(profile);if(c==null||held(profile))throw new IllegalStateException("Withdrawal profile unavailable");
        var tag=new CompoundTag();tag.putInt("schema",1);tag.putUUID("incident",value.incident());
        tag.putDouble("health",value.healthRatio());c.hg$setWithdrawal(tag);
    }
    private static HunterEntity body(ServerLevel level,HunterSocietySavedData data,UUID incident,SocietyHunterProfile profile){
        if(profile==null||carrier(profile)==null||held(profile)||profile.status==HunterLifeStatus.DEAD
                ||profile.status==HunterLifeStatus.RETIRED||!incident.equals(profile.presenceGroupId)||profile.presenceEntityId==null
                ||!profile.presenceAnchored)return null;
        if(!(level.getEntity(profile.presenceEntityId) instanceof HunterEntity hunter)||!hunter.isAlive()||hunter.isRemoved()
                ||!level.hasChunkAt(hunter.blockPosition())||HunterPresenceManager.profileFor(data,hunter)!=profile)return null;
        var tag=hunter.getPersistentData();
        if(!tag.getBoolean(NativeMonsterGateBridge.RESPONDER)||!tag.hasUUID(NativeMonsterGateBridge.INCIDENT)
                ||!incident.equals(tag.getUUID(NativeMonsterGateBridge.INCIDENT)))return null;
        if(!com.huntersandgates.society.network.IncidentOperationsView.validCoordinate(hunter.blockPosition().getX())
                ||!com.huntersandgates.society.network.IncidentOperationsView.validCoordinate(hunter.blockPosition().getZ()))return null;
        double ratio=hunter.getHealth()/hunter.getMaxHealth();
        return Double.isFinite(ratio)&&ratio>0&&ratio<=1?hunter:null;
    }
    /** Read-only exact physical identities; only historically recorded participants are eligible. */
    public static List<UUID> recallable(MinecraftServer server,UUID id,List<UUID> roster){
        if(server==null||id==null||!server.isSameThread())return List.of();
        var saved=MonsterSocietyServer.existingData(server);if(saved==null)return List.of();
        var incident=saved.state().disasters().incident(id).orElse(null);
        if(incident==null||!incident.detected()||incident.nativeResolved()||incident.rank()<1||incident.rank()>9
                ||saved.state().disasters().canResolve(saved.state(),id))return List.of();
        var data=HunterSocietySavedData.get(server.overworld());var result=new ArrayList<UUID>();
        for(UUID member:roster.stream().distinct().limit(EmergencyDispatchQueue.MAX_ROSTER).toList())
            if(incident.responders().contains(member)&&body(server.overworld(),data,id,data.getHunterProfile(member))!=null)result.add(member);
        return List.copyOf(result);
    }
    /** Revalidate the frozen identities inside the native response callback. */
    public static int consume(MinecraftServer server,HunterSocietySavedData data,NativeMonsterIncident view,List<UUID> frozen){
        if(view.hg$monsterResolved()||!server.isSameThread())return 0;
        UUID id=view.hg$monsterId();
        var allowed=recallable(server,id,view.hg$monsterResponders());
        int count=0;
        for(UUID member:frozen){
            if(!allowed.contains(member)||!view.hg$monsterHistoricalResponders().contains(member))continue;
            var profile=data.getHunterProfile(member);var hunter=body(server.overworld(),data,id,profile);
            if(hunter==null)continue;
            // Match the native responderHealthRatio calculation before its body is released.
            remember(profile,new WithdrawalReservation(id,hunter.getHealth()/hunter.getMaxHealth()));
            com.nexshey.huntersociety.combat.HunterCombatAIManager.captureRuntime(profile,hunter);
            hunter.setTarget(null);hunter.getNavigation().stop();hunter.setAggressive(false);
            HunterPresenceManager.clearProfile(server,profile); // native managed-entity cleanup + existing addon equipment hooks
            if(profile.presenceAnchored||profile.presenceEntityId!=null||profile.presenceGroupId!=null)
                throw new IllegalStateException("Native withdrawal did not release its presence");
            view.hg$monsterResponders().removeIf(member::equals);
            profile.operationalState=profile.status==HunterLifeStatus.INJURED||profile.injuryDaysRemaining>0?
                    HunterOperationalState.RECOVERING:HunterOperationalState.RETURNING;
            profile.lastOutcome="withdrawn_gate_break_pending_debrief";data.setDirty();count++;
        }
        return count;
    }
    /** Native reload rebuilds the active roster from presence groups. Restore only held
     * historical participants proved by the existing persistent ecology ledger. */
    public static void restoreHistory(MinecraftServer server,HunterSocietySavedData data,NativeMonsterIncident view){
        var saved=MonsterSocietyServer.existingData(server);if(saved==null)return;
        var incident=saved.state().disasters().incident(view.hg$monsterId()).orElse(null);if(incident==null)return;
        for(UUID member:incident.responders()){
            var profile=data.getHunterProfile(member);var reservation=reservation(profile);
            if(reservation==null||!reservation.incident().equals(view.hg$monsterId()))continue;
            view.hg$monsterResponders().removeIf(member::equals);
            if(!view.hg$monsterHistoricalResponders().contains(member))view.hg$monsterHistoricalResponders().add(member);
        }
    }
    public static void beginSettlement(UUID incident){SETTLING.get().push(incident);}
    public static void endSettlement(){
        var stack=SETTLING.get();if(!stack.isEmpty())stack.pop();if(stack.isEmpty())SETTLING.remove();
    }
    public static Double settlementHealth(SocietyHunterProfile profile){
        var reservation=reservation(profile);if(reservation==null)return null;
        UUID incident=SETTLING.get().peek();
        return reservation.incident().equals(incident)?reservation.healthRatio():null;
    }
    private static boolean release(HunterSocietySavedData data,UUID incident,SocietyHunterProfile profile){
        var reservation=reservation(profile);
        if(reservation==null||!reservation.incident().equals(incident)||profile.presenceAnchored
                ||profile.presenceEntityId!=null||profile.presenceGroupId!=null)return false;
        carrier(profile).hg$setWithdrawal(null);
        profile.releaseToIdleIfNotInjured();data.setDirty();return true;
    }
    /** Native release has already performed its 240-tick return lifecycle. */
    public static void afterNativeRelease(MinecraftServer server,HunterSocietySavedData data,NativeMonsterIncident view){
        var saved=MonsterSocietyServer.existingData(server);
        if(!view.hg$monsterResolved()||saved==null)return;
        var record=saved.state().disasters().incident(view.hg$monsterId()).orElse(null);
        if(record==null||!record.nativeResolved()||!saved.state().disasters().canResolve(saved.state(),record.id()))return;
        for(UUID member:record.responders())release(data,record.id(),data.getHunterProfile(member));
    }
    /** Rehydrate a lost native transient incident only when the original, open
     * operation and every historical participant can be identified without guessing.
     * The actual native scheduler still owns clearance, injury, reward and linger. */
    public static boolean recoverClearedIncident(MinecraftServer server,Map<UUID,Object> nativeIncidents,UUID id){
        if(server==null||id==null||!server.isSameThread()||nativeIncidents.containsKey(id))return false;
        var saved=MonsterSocietyServer.existingData(server);if(saved==null)return false;
        var ledger=saved.state().disasters();var record=ledger.incident(id).orElse(null);
        if(record==null||!record.detected()||record.nativeResolved()||record.members().isEmpty()
                ||!ledger.canResolve(saved.state(),id))return false;
        var level=server.overworld();var a=record.anchor();var origin=new BlockPos(a.x(),a.y(),a.z());
        if(!level.hasChunkAt(origin)||level.players().stream().noneMatch(p->p.isAlive()&&p.blockPosition().distSqr(origin)<=96d*96d)
                ||!NativeMonsterGateBridge.loadedThreats(level,id,List.of()).isEmpty())return false;
        var data=HunterSocietySavedData.get(level);var history=record.responders();
        var evidence=new ArrayList<WithdrawalRecoveryPlan.Participant>();
        for(UUID member:history){
            var profile=data.getHunterProfile(member);var state=WithdrawalRecoveryPlan.State.UNVERIFIED;
            if(profile!=null){
                var hold=reservation(profile);
                if(held(profile)){
                    if(hold!=null&&id.equals(hold.incident())&&!profile.presenceAnchored&&profile.presenceEntityId==null
                            &&profile.presenceGroupId==null&&profile.status!=HunterLifeStatus.RETIRED)
                        state=WithdrawalRecoveryPlan.State.HELD;
                }else if(profile.status==HunterLifeStatus.DEAD)state=WithdrawalRecoveryPlan.State.DEAD;
                else if(profile.status!=HunterLifeStatus.RETIRED&&id.equals(profile.presenceGroupId))
                    state=WithdrawalRecoveryPlan.State.ACTIVE;
            }
            evidence.add(new WithdrawalRecoveryPlan.Participant(member,state));
        }
        if(evidence.stream().noneMatch(p->p.state()==WithdrawalRecoveryPlan.State.HELD))return false;
        // Refuse truncated or inconsistent history rather than risk touching another assignment.
        if(data.allHunterProfiles().stream().anyMatch(p->p!=null&&id.equals(p.presenceGroupId)&&!history.contains(p.hunterId)))return false;
        var records=data.operationHistory().stream().filter(java.util.Objects::nonNull).toList();
        var operations=records.stream().map(o->new WithdrawalRecoveryPlan.Operation(o.id,o.gateId,o.gateRank,o.type,o.outcome,o.note)).toList();
        var plan=WithdrawalRecoveryPlan.recover(id,record.rank(),true,history,evidence,operations).orElse(null);
        if(plan==null)return false;
        var original=records.stream().filter(o->plan.operation().equals(o.id)).findFirst().orElseThrow();
        try{
            // The pinned package-private Incident constructor is the same native
            // constructor used for ordinary persisted-break discovery. The gate
            // UUID equals the incident UUID in that native contract.
            var type=Class.forName("com.nexshey.huntersociety.gate.GateBreakResponseManager$Incident");
            var ctor=type.getDeclaredConstructor(UUID.class,UUID.class,BlockPos.class,int.class,String.class,long.class);
            ctor.setAccessible(true);
            Object restored=ctor.newInstance(id,id,origin,record.rank(),original.gateName==null?record.name():original.gateName,level.getGameTime());
            if(!(restored instanceof NativeMonsterIncident view))return false;
            view.hg$monsterSetOperation(original.id);view.hg$monsterSetGuild(original.guildId);view.hg$monsterSetTeam(original.teamId);
            view.hg$monsterSetGuildName(original.guildName);view.hg$monsterSetTeamName(original.teamName);
            view.hg$monsterHistoricalResponders().addAll(plan.historical());
            view.hg$monsterResponders().addAll(plan.active());
            return nativeIncidents.putIfAbsent(id,restored)==null;
        }catch(ReflectiveOperationException|RuntimeException failure){
            com.mojang.logging.LogUtils.getLogger().warn("Cannot restore recorded emergency debrief {}",id,failure);
            return false;
        }
    }
    /** Run after the original native discovery/tick. Existing native incidents
     * always take precedence. Resume at most one missing cleared incident per pass. */
    public static void reconcileResolved(MinecraftServer server,Map<UUID,Object> nativeIncidents){
        if(server==null||!server.isSameThread()||server.overworld().getGameTime()%100!=0)return;
        var saved=MonsterSocietyServer.existingData(server);if(saved==null)return;
        var data=HunterSocietySavedData.get(server.overworld());var ledger=saved.state().disasters();
        boolean recovered=false;
        for(var incident:ledger.incidents()){
            if(nativeIncidents.containsKey(incident.id())||!ledger.canResolve(saved.state(),incident.id()))continue;
            if(incident.nativeResolved()){
                for(UUID member:incident.responders())release(data,incident.id(),data.getHunterProfile(member));
            }else if(!recovered)recovered=recoverClearedIncident(server,nativeIncidents,incident.id());
        }
    }
}
