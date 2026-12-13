package com.huntersandgates.monarch;

import com.huntersandgates.classes.HunterClassAccess;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.policy.PowerSelection;
import com.huntersandgates.release.Alpha1Profile;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.solocraft.api.HunterMana;
import net.solocraft.api.vessel.Vessel;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.init.SololevelingModGameRules;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.JobChangeQuestManager;
import net.solocraft.util.VesselClaimSavedData;
import net.solocraft.util.VesselManager;
import net.solocraft.util.VesselProgressionManager;

/** Alternative to the Shadow quest, not another Vessel slot. The marker only
 * distinguishes the native JOB mirror from a completed quest. It never
 * authorizes a skill, restores ownership, grants XP or proves a stage. */
public final class NaturalMonarchChoice {
    static final List<String> PATHS=List.of("destruction","frost","evolution","plague","iron_body","creation","void");
    private static final String KEY="huntersgates:independent_vessel_v1";
    private static final String PERSISTED="PlayerPersisted";
    private static final ThreadLocal<Choice> CURRENT=new ThreadLocal<>();
    private static final class Choice {
        final ServerPlayer owner;
        final Vessel vessel;
        boolean consumed;
        Choice(ServerPlayer owner,Vessel vessel){this.owner=owner;this.vessel=vessel;}
    }
    private NaturalMonarchChoice(){}

    static boolean enabled(ServerPlayer p){
        return p!=null&&p.server.isSameThread()&&Alpha1Profile.monarchsDevelopment()
                &&PowerPolicyServer.healthy(p.server)&&PowerPolicyServer.sharedProgressionVersion(p.server)==1
                &&MonarchWorldSettings.active(p.server);
    }
    public static boolean independent(ServerPlayer p){
        if(p==null||!p.server.isSameThread()||!Alpha1Profile.monarchsDevelopment())return false;
        var scope=CURRENT.get();
        if(scope!=null&&scope.owner==p)return true;
        var record=p.getPersistentData().getCompound(PERSISTED).getCompound(KEY);
        if(!record.hasUUID("owner")||!p.getUUID().equals(record.getUUID("owner")))return false;
        return MonarchNativeAccess.definition(p).filter(d->PATHS.contains(d.id())
                &&d.nativeVesselId().equals(record.getString("vessel"))).isPresent();
    }
    static String denial(ServerPlayer p,String id){
        if(!enabled(p)||!PATHS.contains(id))return "This path is unavailable in this world.";
        if(!MonarchEndgameQualification.rewardActor(p)||p.gameMode.getGameModeForPlayer()!=GameType.SURVIVAL
                ||p.server.getPlayerList().getPlayer(p.getUUID())!=p||p.serverLevel().getEntity(p.getUUID())!=p
                ||HunterMana.isFree(p)||!JobChangeQuestManager.isOverworld(p)||NativeHunterAccess.isInDungeon(p)
                ||p.getPersistentData().getBoolean("slr_command_vessel_selection_authorized"))
            return "Choose in the Overworld as your living Survival character.";
        var data=p.getPersistentData();
        if(data.contains(PERSISTED)&&!data.contains(PERSISTED,Tag.TAG_COMPOUND)
                ||data.getCompound(PERSISTED).contains(KEY)||!MonarchNativeAccess.claimOwnerAvailable(p.server)
                ||MonarchNativeAccess.hasAnyClaim(p.server,p.getUUID())||VesselRegistry.of(p).isPresent())
            return "An existing Vessel, claim or unresolved character record must be preserved.";
        var state=p.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElse(null);
        int minimum=Math.max(100,p.level().getGameRules().getInt(SololevelingModGameRules.SOLO_LEVELING_JOB_CHANGE_LEVEL));
        if(state==null||!NativeHunterAccess.isSystemPlayer(p)||HunterClassAccess.role(p).isEmpty()
                ||!Double.isFinite(state.Level)||state.Level<minimum||NativeHunterAccess.level(p)<minimum)
            return "Requires a native hunter class and System level "+minimum+".";
        if(state.JOB!=0||state.vesselIdentity==null||!state.vesselIdentity.isBlank()||state.vesselType==null
                ||!state.vesselType.isBlank()||state.jobtimer!=JobChangeQuestManager.STATE_IDLE
                ||state.JobChange_timer!=0||state.jobadvpoint!=0||JobChangeQuestManager.isFinished(p)
                ||JobChangeQuestManager.isSelectionPending(p)||JobChangeQuestManager.activeAttemptId(p)!=null
                ||JobChangeQuestManager.retryDelayTicks(p)>0)
            return "Your existing Job, trial or pending selection takes precedence.";
        var path=MonarchRoster.byId(id).orElseThrow();
        var vessel=MonarchNativeAccess.vessel(path).orElse(null);
        if(vessel==null||vessel.kind()!=Vessel.Kind.MONARCH||!Alpha1Profile.permitsNewAdvancement(id)
                ||!MonarchTechniques.npcReady(id)||!PowerSelection.baseEligible(PowerPolicyServer.policy(p.server),
                PowerCatalog.get(),path.familyId(),false)||MonarchNativeAccess.claimKey(path).isEmpty())
            return "The world policy or native kit does not allow that path.";
        if(!PowerPolicyServer.roomForPath(p,id))return "Independent history storage unavailable.";
        var denial=MonarchNativeAccess.selectionDenial(p,vessel.kind().legacyType(),VesselRegistry.storedIdentity(vessel));
        if(denial.isPresent())return denial.get();
        int limit=VesselManager.vesselLimit(p);
        return limit>0&&VesselClaimSavedData.get(p.serverLevel()).count(MonarchNativeAccess.claimKey(path).orElseThrow())>=limit
                ?"The native Vessel limit has been reached.":"";
    }

    // Only the matching native assign invocation can consume this stack-local intent.
    static boolean consume(ServerPlayer player,Vessel vessel){
        var scope=CURRENT.get();
        if(scope==null||scope.consumed||player!=scope.owner||vessel!=scope.vessel)return false;
        scope.consumed=true;
        return true;
    }
    static boolean choose(ServerPlayer p,String id){
        if(CURRENT.get()!=null||!denial(p,id).isEmpty())return false;
        var path=MonarchRoster.byId(id).orElseThrow();
        var vessel=MonarchNativeAccess.vessel(path).orElseThrow();
        var key=MonarchNativeAccess.claimKey(path).orElseThrow();
        var ledger=VesselClaimSavedData.get(p.serverLevel());
        var scope=new Choice(p,vessel);
        CURRENT.set(scope);
        try{
            boolean assigned;
            if(vessel.hasLegacyJobId()){
                assigned=VesselManager.assignPlayer(p,VesselManager.definitionForJob(vessel.legacyJobId()),true)
                        ==VesselManager.AssignmentResult.SUCCESS;
            }else{
                if(!MonarchVessels.contributed(vessel.id().toString())
                        ||!ledger.tryClaim(key,p.getUUID(),VesselManager.vesselLimit(p)))return false;
                assigned=VesselRegistry.assign(p,vessel);
            }
            if(!assigned||!scope.consumed||VesselRegistry.of(p).orElse(null)!=vessel
                    ||!MonarchNativeAccess.holdsClaim(p.server,p.getUUID(),key))return false;
            var saved=p.getPersistentData().getCompound(PERSISTED).copy();
            var row=new CompoundTag();
            row.putUUID("owner",p.getUUID());row.putString("vessel",vessel.id().toString());
            saved.put(KEY,row);p.getPersistentData().put(PERSISTED,saved);
            PowerPolicyServer.registerPath(p,id);
            VesselProgressionManager.reconcileEntitlements(p);
            HunterClassAccess.ensurePlayer(p);
            // The native login path adds its class-list sentinel. Use the same
            // formatter before the first save rather than accepting unequal lists.
            net.solocraft.procedures.ClassProgressionHelper.reconcileAliases(p);
            return true;
        }finally{
            CURRENT.remove();
            if(VesselRegistry.of(p).isEmpty()&&MonarchNativeAccess.holdsClaim(p.server,p.getUUID(),key))
                ledger.release(p.getUUID());
        }
    }
}
