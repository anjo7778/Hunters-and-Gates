package com.huntersandgates.monarch;

import com.huntersandgates.classes.HunterClassAccess;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.policy.PowerSelection;
import com.huntersandgates.release.Alpha1Profile;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.solocraft.api.HunterMana;
import net.solocraft.api.vessel.Vessel;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.init.SololevelingModGameRules;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.JobChangeQuestManager;
import net.solocraft.util.VesselClaimSavedData;
import net.solocraft.util.VesselManager;

/** Alpha 2's built-in Monarch acquisition boundary. Native selection, claim,
 * identity and quest finish remain with SLR. There is no new award or resource
 * owner, and the release allowlist remains an independent prerequisite. */
public final class Alpha2NativeMonarchClaims {
    /** Exact pinned native identities. Ashborn's original first Job is excluded. */
    private enum Lineage {
        DESTRUCTION("destruction", "antares", 10),
        FROST("frost", "sillad", 3),
        EVOLUTION("evolution", "rakan", 9);
        final String rosterId, identity;
        final int job;
        final ResourceLocation id;
        Lineage(String rosterId, String identity, int job) {
            this.rosterId=rosterId;this.identity=identity;this.job=job;
            this.id=ResourceLocation.fromNamespaceAndPath("sololeveling",identity);
        }
        Vessel vessel(){return VesselRegistry.byId(id).orElse(null);}
        VesselManager.VesselDefinition definition(){return VesselManager.definitionForJob(job);}
        String key(){return "monarch:"+identity;}
        boolean registered(){
            var vessel=vessel();var definition=definition();
            return vessel!=null&&vessel.hasLegacyJobId()&&vessel.legacyJobId()==job
                    &&vessel.kind()==Vessel.Kind.MONARCH&&identity.equals(VesselRegistry.storedIdentity(vessel))
                    &&definition!=null&&definition.jobId()==job&&identity.equals(definition.identity())
                    &&Vessel.Kind.MONARCH.legacyType().equals(definition.type())&&key().equals(definition.key());
        }
    }
    private static final ThreadLocal<Selection> SELECTING=new ThreadLocal<>();
    private static final ThreadLocal<Restoration> RESTORING=new ThreadLocal<>();
    private static final class Selection {
        final ServerPlayer owner;final Lineage lineage;final boolean claimedBefore;
        boolean attempted,committed;
        Selection(ServerPlayer owner,Lineage lineage){
            this.owner=owner;this.lineage=lineage;
            this.claimedBefore=MonarchNativeAccess.hasAnyClaim(owner.server,owner.getUUID());
        }
    }
    private static final class Restoration {
        final ServerPlayer owner;final Lineage lineage;boolean attempted;
        Restoration(ServerPlayer owner,Lineage lineage){this.owner=owner;this.lineage=lineage;}
    }
    private Alpha2NativeMonarchClaims(){}

    private static Lineage lineage(String identity){
        if(identity==null)return null;
        String normalized=identity.trim().toLowerCase(Locale.ROOT);
        for(var entry:Lineage.values())if(entry.identity.equals(normalized)||entry.id.toString().equals(normalized))return entry;
        return null;
    }
    private static Lineage lineage(int job){
        for(var entry:Lineage.values())if(entry.job==job)return entry;
        return null;
    }
    private static Lineage lineage(VesselManager.VesselDefinition definition){
        if(definition==null)return null;
        var identity=lineage(definition.identity());
        return identity!=null?identity:lineage(definition.jobId());
    }
    private static Lineage lineage(Vessel vessel){
        if(vessel==null)return null;
        var identity=lineage(vessel.id().toString());
        return identity!=null?identity:vessel.hasLegacyJobId()?lineage(vessel.legacyJobId()):null;
    }
    private static boolean guarded(){
        return Alpha1Profile.monarchsDevelopment()||SELECTING.get()!=null||RESTORING.get()!=null;
    }
    private static SololevelingModVariables.PlayerVariables state(ServerPlayer player){
        if(player==null||player.getServer()==null||!player.server.isSameThread())return null;
        var values=player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null);
        return values==null?null:values.orElse(null);
    }
    private static boolean vacant(ServerPlayer player){
        var saved=state(player);
        return saved!=null&&Double.isFinite(saved.JOB)&&saved.JOB==0&&saved.vesselIdentity!=null
                &&saved.vesselIdentity.isBlank()&&saved.vesselType!=null&&saved.vesselType.isBlank()
                &&VesselRegistry.of(player).isEmpty();
    }
    private static boolean ready(ServerPlayer player,Lineage lineage){
        if(lineage==null||player==null||player.getServer()==null||!player.server.isSameThread()
                ||!player.isAlive()||player.isRemoved()||player.isCreative()||player.isSpectator()
                ||HunterMana.isFree(player)||player.server.getPlayerList().getPlayer(player.getUUID())!=player
                ||player.serverLevel().getEntity(player.getUUID())!=player
                ||!PowerPolicyServer.healthy(player.server)||!MonarchWorldSettings.active(player.server)
                ||!lineage.registered()||!MonarchTechniques.npcReady(lineage.rosterId)
                ||!MonarchNativeAccess.claimOwnerAvailable(player.server)||!NativeHunterAccess.isSystemPlayer(player)
                ||HunterClassAccess.role(player).isEmpty()||NativeHunterAccess.level(player)<Math.max(100,
                    player.level().getGameRules().getInt(SololevelingModGameRules.SOLO_LEVELING_JOB_CHANGE_LEVEL))
                ||!vacant(player)||JobChangeQuestManager.isFinished(player)||!JobChangeQuestManager.isSelectionPending(player)
                ||JobChangeQuestManager.advancementPoints(player)<JobChangeQuestManager.requiredPoints(player)
                ||player.getPersistentData().getBoolean("slr_command_vessel_selection_authorized"))return false;
        var roster=MonarchRoster.byId(lineage.rosterId).orElseThrow();
        if(!PowerSelection.baseEligible(PowerPolicyServer.policy(player.server),PowerCatalog.get(),roster.familyId(),false)
                ||MonarchNativeAccess.hasAnyClaim(player.server,player.getUUID())
                    &&!MonarchNativeAccess.holdsClaim(player.server,player.getUUID(),lineage.key()))return false;
        return MonarchNativeAccess.selectionDenial(player,Vessel.Kind.MONARCH.legacyType(),lineage.identity).isEmpty();
    }

    /** Wrap the original selector only in Alpha 2. Legacy and Alpha 1 retain
     * their exact native behavior; four contributed paths keep their own owner. */
    public static void select(ServerPlayer player,String type,String identity,Runnable original){
        if(!Alpha1Profile.monarchsDevelopment()||lineage(identity)==null){original.run();return;}
        selectProtected(player,type,identity,original);
    }
    private static void selectProtected(ServerPlayer player,String type,String identity,Runnable original){
        var entry=lineage(identity);
        if(SELECTING.get()!=null||RESTORING.get()!=null||!ready(player,entry)
                ||!Vessel.Kind.MONARCH.legacyType().equalsIgnoreCase(type==null?"":type)){
            if(player!=null&&player.getServer()!=null&&player.server.isSameThread())
                player.sendSystemMessage(Component.literal("This class advancement requires a native hunter class, System level 100, earned native Job Change eligibility and an available original claim."));
            return;
        }
        var scope=new Selection(player,entry);SELECTING.set(scope);
        try{original.run();}
        finally{
            SELECTING.remove();
            // If native assignment aborted before any identity was written,
            // release only this call's newly reserved claim. Never roll back an
            // existing identity, previous claim or partially written character.
            if(!scope.committed&&!scope.claimedBefore&&vacant(player)
                    &&MonarchNativeAccess.holdsClaim(player.server,player.getUUID(),entry.key()))
                VesselClaimSavedData.get(player.serverLevel()).release(player.getUUID());
        }
    }

    /** The four-argument native method is the single owner for all built-in
     * overloads, including Antares. Its flags alone are not authorization. */
    public static VesselManager.AssignmentResult assign(ServerPlayer player,VesselManager.VesselDefinition definition,
            boolean enforceLimit,boolean grantEntitlements,Supplier<VesselManager.AssignmentResult> original){
        if(!guarded()||lineage(definition)==null)return original.get();
        return assignProtected(player,definition,enforceLimit,grantEntitlements,original);
    }
    private static VesselManager.AssignmentResult assignProtected(ServerPlayer player,VesselManager.VesselDefinition definition,
            boolean enforceLimit,boolean grantEntitlements,Supplier<VesselManager.AssignmentResult> original){
        var entry=lineage(definition);var selection=SELECTING.get();var restore=RESTORING.get();
        if(entry==null||!entry.registered()||definition!=entry.definition())return VesselManager.AssignmentResult.INVALID;
        if(selection==null&&restore==null&&enforceLimit&&!grantEntitlements
                &&NaturalMonarchChoice.consume(player,entry.vessel())){
            var result=original.get();
            return result==VesselManager.AssignmentResult.SUCCESS&&canonicalOwner(player,entry)
                    ?result:VesselManager.AssignmentResult.INVALID;
        }
        if(selection!=null&&restore==null){
            if(selection.owner!=player||selection.lineage!=entry||selection.attempted||!enforceLimit||grantEntitlements
                    ||!ready(player,entry))return VesselManager.AssignmentResult.INVALID;
            selection.attempted=true;
            var result=original.get();
            selection.committed=result==VesselManager.AssignmentResult.SUCCESS&&canonicalOwner(player,entry);
            return selection.committed?result:VesselManager.AssignmentResult.INVALID;
        }
        if(restore!=null&&selection==null&&restore.owner==player&&restore.lineage==entry&&!restore.attempted
                &&!enforceLimit&&!grantEntitlements&&canonicalOwner(player,entry)){
            restore.attempted=true;return original.get();
        }
        return VesselManager.AssignmentResult.INVALID;
    }

    /** Built-ins never need Registry.assign: their actual native selection and
     * reconciliation both use VesselManager. Refuse this independent lower path. */
    public static boolean assignRegistered(Entity actor,Vessel vessel,BooleanSupplier original){
        return guarded()&&lineage(vessel)!=null?false:original.getAsBoolean();
    }

    private static boolean canonicalOwner(ServerPlayer player,Lineage entry){
        var saved=state(player);
        return saved!=null&&entry!=null&&entry.registered()&&Double.isFinite(saved.JOB)&&saved.JOB==entry.job
                &&entry.identity.equals(saved.vesselIdentity)&&Vessel.Kind.MONARCH.legacyType().equals(saved.vesselType)
                &&VesselRegistry.of(player).orElse(null)==entry.vessel()
                &&MonarchNativeAccess.holdsClaim(player.server,player.getUUID(),entry.key());
    }
    public static void reconcile(ServerPlayer player,Runnable original){
        if(!Alpha1Profile.monarchsDevelopment()){original.run();return;}
        reconcileProtected(player,original);
    }
    private static void reconcileProtected(ServerPlayer player,Runnable original){
        var saved=state(player);
        var entry=saved==null?null:lineage(saved.vesselIdentity);
        if(entry==null&&saved!=null&&Double.isFinite(saved.JOB))entry=lineage((int)saved.JOB);
        if(entry==null){
            // Both raw identity and job may be unreadable while the native
            // ledger still owns this UUID. Native fallback would release that
            // claim; preserve the ambiguous record for its original owner.
            if(saved!=null)for(var protectedLineage:Lineage.values())
                if(MonarchNativeAccess.holdsClaim(player.server,player.getUUID(),protectedLineage.key()))return;
            original.run();return;
        }
        if(SELECTING.get()!=null||RESTORING.get()!=null||!canonicalOwner(player,entry))return;
        // An already-owned job does not re-earn levels, class/System, points or
        // vacancy on login/respawn. Exact raw native identity and its prior claim
        // authorize only this same native private reconciliation invocation.
        var scope=new Restoration(player,entry);RESTORING.set(scope);
        try{original.run();}finally{RESTORING.remove();}
    }
}
