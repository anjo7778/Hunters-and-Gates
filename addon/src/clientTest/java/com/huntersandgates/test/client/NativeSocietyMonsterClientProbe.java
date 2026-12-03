package com.huntersandgates.test.client;

import com.huntersandgates.monster.MonsterSocietyServer;
import com.huntersandgates.monster.NativeMonsterGateBridge;
import com.huntersandgates.monster.NativeMonsterIncident;
import com.huntersandgates.monster.EmergencyDispatchQueue;
import com.huntersandgates.monster.IncidentOperationsService;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.solocraft.init.SololevelingModEntities;

/** Test-only native tag callback, public Association packet and visible report card. */
public final class NativeSocietyMonsterClientProbe {
    private static Mob escapee;
    private static UUID incident;
    private static boolean reported,shown,reviewDismissed,ownerRequestObserved,nativeRequestConsumed;
    private static Object nativeIncident;
    private static boolean droveFixtureResponse, responseSceneActive, responseSceneIsolated;
    private static int assigned,physical,withdrawn;
    private static boolean ownerRecallObserved,withdrawalHeld;
    private static String outcome="";
    private static final int RANK=5;
    private NativeSocietyMonsterClientProbe() {}
    public static String rowId() { return "outbreak-" + incident; }
    public static Map<String,Object> evidence() { return Map.ofEntries(
            Map.entry("native_escape_observed",reported),Map.entry("public_association_card_rendered",shown),
            Map.entry("dispatch_review_dismissed",reviewDismissed),Map.entry("owner_dispatch_packet",ownerRequestObserved),
            Map.entry("native_request_consumed",nativeRequestConsumed),Map.entry("dispatch_outcome",outcome),
            Map.entry("additional_hunters",assigned),Map.entry("physical_responders",physical),
            Map.entry("response_scene_isolated",responseSceneIsolated),Map.entry("owner_recall_packet",ownerRecallObserved),
            Map.entry("withdrawal_held_for_debrief",withdrawalHeld),Map.entry("withdrawn_hunters",withdrawn)); }
    public static void prepare(ServerPlayer player) {
        incident=UUID.randomUUID();responseSceneActive=true;responseSceneIsolated=false;
        escapee=SololevelingModEntities.GOBLIN_CLUB.get().create(player.serverLevel());
        if(escapee==null)throw new IllegalStateException("Missing pinned native escaped goblin");
        escapee.setNoAi(true);escapee.setNoGravity(true);escapee.setInvulnerable(true);
        escapee.setPos(player.getX(),player.getY(),player.getZ()+8);
        if(!player.serverLevel().addFreshEntity(escapee))throw new IllegalStateException("Native report fixture could not join");
        try {
            Class<?> manager=Class.forName("com.nexshey.huntersociety.gate.GateBreakResponseManager");
            Method tag=manager.getDeclaredMethod("tagEscapedMob",Mob.class,UUID.class,int.class,String.class,BlockPos.class);tag.setAccessible(true);
            tag.invoke(null,escapee,incident,RANK,"Rendered test breach",escapee.blockPosition());
            // Like the native GameTest, use the actual pinned native Incident
            // class in this isolated scene. It is not a second production roster.
            Class<?> type=Class.forName("com.nexshey.huntersociety.gate.GateBreakResponseManager$Incident");
            var ctor=type.getDeclaredConstructor(UUID.class,UUID.class,BlockPos.class,int.class,String.class,long.class);
            ctor.setAccessible(true);nativeIncident=ctor.newInstance(incident,incident,escapee.blockPosition(),RANK,
                    "Rendered test breach",player.serverLevel().getGameTime());
            // Observe the real native fixture before the player opens the UI;
            // there is no dispatch request or assigned Hunter at this point.
            NativeMonsterGateBridge.beginResponse(player.server,(NativeMonsterIncident)nativeIncident);
            NativeMonsterGateBridge.endResponse();
        } catch(ReflectiveOperationException failure){throw new IllegalStateException("Pinned native escape callback changed",failure);}
        reported=MonsterSocietyServer.crisisReports(player).stream().anyMatch(r->r.id().equals(incident));
        if(!reported)throw new IllegalStateException("A witnessed actual native escape must reach public Association reports");
    }
    public static void shown() { shown=true; }
    /** Exempt only real native actors with this exact fixture's response provenance.
     * The exemption ends before the separate Orc survival scene; it changes no game rules. */
    public static boolean protectsResponder(net.solocraft.entity.HunterEntity hunter){
        if(!responseSceneActive||incident==null)return false;
        var tag=hunter.getPersistentData();
        return tag.getBoolean(NativeMonsterGateBridge.RESPONDER)&&tag.hasUUID(NativeMonsterGateBridge.INCIDENT)
                &&incident.equals(tag.getUUID(NativeMonsterGateBridge.INCIDENT));
    }
    public static boolean responseSceneSettled(ServerPlayer player){
        var saved=MonsterSocietyServer.existingData(player.server);
        if(saved==null)return false;
        var ledger=saved.state().disasters();
        if(!ledger.incident(incident).map(i->i.nativeResolved()).orElse(false)||!ledger.canResolve(saved.state(),incident))return false;
        responseSceneActive=false;
        return true;
    }
    public static boolean responseSceneIsolated(ServerPlayer player){
        if(responseSceneActive)return false;
        // Observe the existing generic test-only background cleanup, rather
        // than deleting native responder profiles or altering their result.
        boolean clear=player.serverLevel().getEntitiesOfClass(net.solocraft.entity.HunterEntity.class,
                player.getBoundingBox().inflate(96),hunter->{
                    var tag=hunter.getPersistentData();
                    return tag.getBoolean(NativeMonsterGateBridge.RESPONDER)&&tag.hasUUID(NativeMonsterGateBridge.INCIDENT)
                            &&incident.equals(tag.getUUID(NativeMonsterGateBridge.INCIDENT));
                }).isEmpty();
        if(clear)responseSceneIsolated=true;
        return clear;
    }
    private static EmergencyDispatchQueue.View response(ServerPlayer player){
        return NativeMonsterGateBridge.responseView(player.server,incident);
    }
    private static void require(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
    /** Merely viewing the real native candidate projection must not enqueue an assignment. */
    public static void pickerUnchanged(ServerPlayer player){
        var current=response(player);
        require(current.status()==EmergencyDispatchQueue.Status.READY&&current.canRequest(),
                "Opening and closing the Hunter picker must leave the native queue ready");
    }
    /** A dismissed client confirmation must not have queued any native command. */
    public static void reviewDismissed(ServerPlayer player){
        var current=response(player);
        require(current.status()==EmergencyDispatchQueue.Status.READY&&current.canRequest(),
                "Dismissing the confirmation must leave the native request queue ready");
        reviewDismissed=true;
    }
    /** Only the real owner packet can queue this request; no direct test-only queue mutation. */
    public static void consumeOwnerRequest(ServerPlayer player){
        require(com.huntersandgates.country.CountryServer.canEdit(player),"The actual integrated owner must submit dispatch");
        var before=response(player);
        require(before.status()==EmergencyDispatchQueue.Status.QUEUED
                ||before.status()==EmergencyDispatchQueue.Status.DISPATCHED
                ||before.status()==EmergencyDispatchQueue.Status.NO_ADDITIONAL_TEAM,
                "The native queue never received an authenticated owner request");
        ownerRequestObserved=true;
        if(before.status()==EmergencyDispatchQueue.Status.QUEUED){
            // Drive the same pinned native method used by the real response
            // scheduler, after the client packet. Do not set a fabricated result.
            try{
                var manager=Class.forName("com.nexshey.huntersociety.gate.GateBreakResponseManager");
                Method ensure=manager.getDeclaredMethod("ensureResponse",net.minecraft.server.MinecraftServer.class,
                        HunterSocietySavedData.class,nativeIncident.getClass(),long.class);
                ensure.setAccessible(true);
                ensure.invoke(null,player.server,HunterSocietySavedData.get(player.server.overworld()),
                        nativeIncident,player.serverLevel().getGameTime());
                droveFixtureResponse=true;
                var operation=manager.getDeclaredMethod("ensureOperationRecord",HunterSocietySavedData.class,nativeIncident.getClass());
                operation.setAccessible(true);operation.invoke(null,HunterSocietySavedData.get(player.server.overworld()),nativeIncident);
            }catch(ReflectiveOperationException failure){throw new IllegalStateException("Pinned native response callback changed",failure);}
        }
        var after=response(player);
        require(after.status()==EmergencyDispatchQueue.Status.DISPATCHED
                ||after.status()==EmergencyDispatchQueue.Status.NO_ADDITIONAL_TEAM,
                "Native callback did not settle the actual owner command");
        require(!after.canRequest()&&!NativeMonsterGateBridge.cancelReinforcement(player.server,incident),
                "Completed native commands cannot be recalled or immediately replayed");
        nativeRequestConsumed=true;assigned=after.added();outcome=after.status().name();
        physical=IncidentOperationsService.loadedResponders(player.server.overworld(),
                HunterSocietySavedData.get(player.server.overworld()),incident,after.roster()).size();
        require((assigned>0)==(after.status()==EmergencyDispatchQueue.Status.DISPATCHED),
                "Dispatch receipt must reflect the actual additional roster assignments");
        require(physical>0,"The native command scene must contain actual loaded responder bodies for visual tracking");
    }
    /** The real client packet is the only source of the recall request.
     * If the earlier scene used the explicit native fixture, invoke that same
     * native callback; otherwise the actual scheduler owns consumption. */
    public static boolean consumeOwnerRecall(ServerPlayer player){
        require(com.huntersandgates.country.CountryServer.canEdit(player),"Only the integrated owner may recall");
        var current=response(player);
        if(current.status()==EmergencyDispatchQueue.Status.QUEUED&&droveFixtureResponse){
            try{
                var manager=Class.forName("com.nexshey.huntersociety.gate.GateBreakResponseManager");
                Method drive=manager.getDeclaredMethod("driveCombat",net.minecraft.server.MinecraftServer.class,
                        net.minecraft.server.level.ServerLevel.class,HunterSocietySavedData.class,nativeIncident.getClass(),java.util.List.class);
                drive.setAccessible(true);drive.invoke(null,player.server,player.server.overworld(),
                        HunterSocietySavedData.get(player.server.overworld()),nativeIncident,java.util.List.of(escapee));
            }catch(ReflectiveOperationException failure){throw new IllegalStateException("Pinned native withdrawal callback changed",failure);}
            current=response(player);
        }
        if(current.status()==EmergencyDispatchQueue.Status.QUEUED)return false;
        require(current.status()==EmergencyDispatchQueue.Status.WITHDRAWN&&current.withdrawn()>0,
                "The actual owner recall must withdraw at least one physical native responder");
        var saved=MonsterSocietyServer.existingData(player.server);
        require(saved!=null,"Native withdrawal requires the persistent incident");
        var record=saved.state().disasters().incident(incident).orElseThrow();
        var data=HunterSocietySavedData.get(player.server.overworld());
        int held=0;
        for(UUID id:record.responders()){
            var profile=data.getHunterProfile(id);
            var reservation=com.huntersandgates.monster.NativeWithdrawalService.reservation(profile);
            if(reservation==null||!incident.equals(reservation.incident()))continue;
            require(profile.presenceEntityId==null&&profile.presenceGroupId==null&&!profile.isAvailable()
                            &&!com.nexshey.huntersociety.presence.HunterPresenceManager.canMaterialize(profile),
                    "Withdrawn native identity must remain unavailable without a physical deployment");
            held++;
        }
        require(held==current.withdrawn()&&!record.nativeResolved(),"Recall must retain debrief participants without falsely clearing the breach");
        ownerRecallObserved=true;withdrawalHeld=true;withdrawn=held;return true;
    }
    public static void cleanup(ServerPlayer player) {
        if(escapee!=null) {
            escapee.setInvulnerable(false);escapee.hurt(player.damageSources().generic(),1_000_000);
            if(!escapee.isDeadOrDying())throw new IllegalStateException("Report fixture must have an actual confirmed defeat");
            escapee.discard();escapee=null;
        }
        NativeMonsterGateBridge.tick(player.server);
        if(nativeIncident!=null&&droveFixtureResponse){
            // Finish only the fixture response actually driven by this test.
            // If the real scheduler consumed the request, leave its own
            // incident/roster and ordinary clearance lifecycle to that owner.
            try{
                var manager=Class.forName("com.nexshey.huntersociety.gate.GateBreakResponseManager");
                Method resolve=manager.getDeclaredMethod("resolveIncident",net.minecraft.server.MinecraftServer.class,
                        HunterSocietySavedData.class,nativeIncident.getClass(),long.class);
                resolve.setAccessible(true);resolve.invoke(null,player.server,HunterSocietySavedData.get(player.server.overworld()),
                        nativeIncident,player.serverLevel().getGameTime());
            }catch(ReflectiveOperationException failure){throw new IllegalStateException("Pinned native response clearance changed",failure);}
        }
        nativeIncident=null;droveFixtureResponse=false;
    }
}
