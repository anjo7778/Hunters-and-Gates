package com.huntersandgates.test.client;

import com.huntersandgates.monster.MonsterSocietyServer;
import com.huntersandgates.monster.NativeMonsterGateBridge;
import com.huntersandgates.monster.NativeMonsterIncident;
import com.huntersandgates.monster.EmergencyDispatchQueue;
import com.huntersandgates.monster.IncidentOperationsService;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.nexshey.huntersociety.data.GuildStrategy;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.SocietyGuildProfile;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import java.util.LinkedHashMap;
import net.solocraft.guild.GuildData;
import java.util.ArrayList;
import java.util.List;
import net.solocraft.guild.GuildHunter;
import net.solocraft.guild.GuildSavedData;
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
    private static boolean responseSceneActive, responseSceneIsolated;
    private static boolean schedulerOwnedIncident, nativeDebriefReleased;
    private static final List<UUID> recalledIdentities=new ArrayList<>();
    private static int assigned,physical,withdrawn;
    private static boolean ownerRecallObserved,withdrawalHeld;
    private static boolean pickerPositiveProjection,pickerReviewDismissed;
    private static UUID pickerFixtureGuild,initialFixtureGuild;
    private static final List<UUID> pickerFixtureHunters=new ArrayList<>();
    private static final Map<SocietyGuildProfile,Integer> backgroundRecovery=new LinkedHashMap<>();
    private static boolean controlledPrimary,backgroundRestored;
    private static long initialRosterPower,requiredRosterPower;
    private static int initialRosterSize,positiveCandidateCount;
    private static String outcome="";
    private static final int RANK=5;
    private NativeSocietyMonsterClientProbe() {}
    public static String rowId() { return "outbreak-" + incident; }
    public static UUID incidentId() { return incident; }
    public static Map<String,Object> evidence() { return Map.ofEntries(
            Map.entry("native_escape_observed",reported),Map.entry("public_association_card_rendered",shown),
            Map.entry("dispatch_review_dismissed",reviewDismissed),Map.entry("owner_dispatch_packet",ownerRequestObserved),
            Map.entry("native_request_consumed",nativeRequestConsumed),Map.entry("dispatch_outcome",outcome),
            Map.entry("additional_hunters",assigned),Map.entry("physical_responders",physical),
            Map.entry("response_scene_isolated",responseSceneIsolated),Map.entry("owner_recall_packet",ownerRecallObserved),
            Map.entry("withdrawal_held_for_debrief",withdrawalHeld),Map.entry("withdrawn_hunters",withdrawn),
            Map.entry("picker_positive_native_projection",pickerPositiveProjection),
            Map.entry("picker_review_dismissed",pickerReviewDismissed),
            Map.entry("scheduler_owned_incident",schedulerOwnedIncident),
            Map.entry("native_debrief_released",nativeDebriefReleased),
            Map.entry("picker_controlled_primary",controlledPrimary),
            Map.entry("picker_background_restored",backgroundRestored),
            Map.entry("picker_initial_roster",initialRosterSize),
            Map.entry("picker_initial_power",initialRosterPower),
            Map.entry("picker_required_power",requiredRosterPower),
            Map.entry("picker_native_candidate_count",positiveCandidateCount)); }
    public static void prepare(ServerPlayer player) {
        incident=UUID.randomUUID();responseSceneActive=true;responseSceneIsolated=false;
        escapee=SololevelingModEntities.GOBLIN_CLUB.get().create(player.serverLevel());
        if(escapee==null)throw new IllegalStateException("Missing pinned native escaped goblin");
        escapee.setNoAi(true);escapee.setNoGravity(true);escapee.setInvulnerable(true);
        escapee.setPos(player.getX(),player.getY(),player.getZ()+8);
        preparePrimaryUnit(player);
        if(!player.serverLevel().addFreshEntity(escapee))throw new IllegalStateException("Native report fixture could not join");
        try {
            Class<?> manager=Class.forName("com.nexshey.huntersociety.gate.GateBreakResponseManager");
            Method tag=manager.getDeclaredMethod("tagEscapedMob",Mob.class,UUID.class,int.class,String.class,BlockPos.class);tag.setAccessible(true);
            tag.invoke(null,escapee,incident,RANK,"Rendered test breach",escapee.blockPosition());
            // The real native scheduler owns incident discovery, the active
            // roster and every command callback. Never construct a second
            // Incident for the same live breach in an integrated world.
        } catch(ReflectiveOperationException failure){throw new IllegalStateException("Pinned native escape callback changed",failure);}
        reported=MonsterSocietyServer.crisisReports(player).stream().anyMatch(r->r.id().equals(incident));
        if(!reported)throw new IllegalStateException("A witnessed actual native escape must reach public Association reports");
    }
    /**
     * The earlier positive picker was dependent on whichever guild happened
     * to answer the breach. An already sufficient native roster must not
     * expose more candidates. Prepare a real disposable local unit before
     * the escape, using the same recovery/profile setup as the regional
     * GameTest. Never modify a selected responder's power after deployment.
     */
    private static void preparePrimaryUnit(ServerPlayer player){
        require(player.server.isSameThread()&&initialFixtureGuild==null&&backgroundRecovery.isEmpty(),
                "Primary test unit must be prepared once on the integrated server");
        var saved=CountryServer.data(player.server);
        int country=saved.state().countryAt(escapee.getX(),escapee.getZ());
        require(saved.healthy()&&country>=0,"Primary fixture needs a real local country");
        var data=HunterSocietySavedData.get(player.server.overworld());
        for(var profile:data.allProfiles()){
            backgroundRecovery.put(profile,profile.recoveryDaysRemaining);
            profile.recoveryDaysRemaining=Math.max(profile.recoveryDaysRemaining,2);
        }
        requiredRosterPower=HunterProgressionRules.gateTeamPower(RANK);
        require(requiredRosterPower>7,"Pinned native breach requires positive unit strength");
        long baseline=Math.max(1L,Math.min(100L,requiredRosterPower/128L));
        var primary=createFixtureGuild(player,country,"initial");
        initialFixtureGuild=primary.id;
        var members=new ArrayList<UUID>();
        populateFixtureGuild(player,primary,7,baseline,members);
        long measured=rosterPower(data,members);
        require(measured>0&&measured<requiredRosterPower,
                "Prepared primary must be genuinely understrength before the escape: "+measured+"/"+requiredRosterPower);
        data.setDirty();
    }
    private static GuildData createFixtureGuild(ServerPlayer player,int country,String purpose){
        var level=player.server.overworld();
        var data=HunterSocietySavedData.get(level);
        var guilds=GuildSavedData.get(level);
        var guild=guilds.createGuild("HG "+purpose+" response "+UUID.randomUUID(),UUID.randomUUID(),"HG test");
        require(guild!=null,"Native disposable "+purpose+" guild creation failed");
        data.putProfile(new SocietyGuildProfile(guild.id,"hg_response_fixture",GuildStrategy.BALANCED,1000000,50));
        var saved=CountryServer.data(player.server);
        saved.state().registerGuild(guild.id,country);
        saved.setDirty();guilds.markDirty();data.setDirty();
        return guild;
    }
    private static void populateFixtureGuild(ServerPlayer player,GuildData guild,int count,long power,List<UUID> identities){
        var level=player.server.overworld();var data=HunterSocietySavedData.get(level);
        for(int i=0;i<count;i++){
            var profile=new SocietyHunterProfile(UUID.randomUUID(),guild.id,
                    "HG "+(guild.id.equals(initialFixtureGuild)?"Primary":"Reserve")+" Hunter "+(i+1),"S",i%3==0?"Healer":"Fighter");
            profile.createdCycle=data.getSimulationCycle();
            profile.level=65;profile.potential=50;profile.awakeningPower=power;profile.powerCeiling=power*2;
            profile.status=HunterLifeStatus.ACTIVE;profile.operationalState=HunterOperationalState.IDLE;
            data.putHunterProfile(profile);NativeSocietyGrowthBridge.enroll(profile);
            // Derive actual native power, not a made-up roster receipt.
            HunterProgressionRules.recalculatePower(profile);
            var member=new GuildHunter(profile.hunterId,profile.name,profile.rank,profile.hunterClass);
            member.status="idle";guild.hunters.add(member);guild.teams.getFirst().memberIds.add(profile.hunterId);
            identities.add(profile.hunterId);
        }
        data.setDirty();GuildSavedData.get(level).markDirty();
    }
    private static long rosterPower(HunterSocietySavedData data,List<UUID> identities){
        long total=0;
        for(UUID id:identities){
            var profile=data.getHunterProfile(id);
            if(profile==null||profile.status==HunterLifeStatus.DEAD)continue;
            long value=Math.max(1L,profile.power);
            total=value>Long.MAX_VALUE-total?Long.MAX_VALUE:total+value;
        }
        return total;
    }
    /** Inspect the existing pinned native scheduler map, never insert or edit it. */
    private static NativeMonsterIncident scheduledIncident(ServerPlayer player){
        require(player.server.isSameThread(),"Native incident inspection requires the server thread");
        try{
            var manager=Class.forName("com.nexshey.huntersociety.gate.GateBreakResponseManager");
            var field=manager.getDeclaredField("INCIDENTS");field.setAccessible(true);
            var incidents=(Map<?,?>)field.get(null);
            Object value=incidents.get(incident);
            if(value==null)return null;
            require(value instanceof NativeMonsterIncident,"Native incident lacks its registered mixin");
            var actual=(NativeMonsterIncident)value;
            require(incident.equals(actual.hg$monsterId()),"Scheduler map has a mismatched native incident identity");
            return actual;
        }catch(ReflectiveOperationException failure){throw new IllegalStateException("Pinned native scheduler map changed",failure);}
    }
    public static boolean awaitSchedulerResponse(ServerPlayer player){
        var actual=scheduledIncident(player);
        var current=response(player);
        if(actual==null||actual.hg$monsterResolved()||current.status()!=EmergencyDispatchQueue.Status.READY||!current.canRequest()
                ||current.roster().isEmpty())return false;
        var actualRoster=actual.hg$monsterResponders().stream().filter(java.util.Objects::nonNull)
                .distinct().sorted().limit(EmergencyDispatchQueue.MAX_ROSTER).toList();
        require(actualRoster.equals(current.roster()),"Live queue must observe the scheduler-owned native roster");
        require(initialFixtureGuild.equals(actual.hg$monsterGuild()),
                "Native scheduler did not select the prepared local primary guild");
        schedulerOwnedIncident=true;controlledPrimary=true;return true;
    }
    public static void shown() { shown=true; }
    public static UUID defeatForStory(ServerPlayer player) {
        if(escapee==null||!escapee.isAlive()||escapee.level()!=player.level())
            throw new IllegalStateException("Defense fixture must start with its actual original living escapee");
        UUID target=escapee.getUUID();
        // Explicit fixture damage, not a melee animation test. The real native LivingDeathEvent
        // must attribute the damage to the authenticated player and commit the native casualty.
        escapee.setInvulnerable(false);
        escapee.hurt(player.damageSources().playerAttack(player),1_000_000);
        if(!escapee.isDeadOrDying())throw new IllegalStateException("Player-attributed fixture damage did not defeat the original escapee");
        return target;
    }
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
        // The held identities must actually leave native debrief before the
        // independent persistence scene; no synthetic release or roster edit.
        var data=HunterSocietySavedData.get(player.server.overworld());
        for(UUID id:recalledIdentities){
            var profile=data.getHunterProfile(id);
            require(profile!=null,"Native historical responder disappeared before debrief release");
            if(com.huntersandgates.monster.NativeWithdrawalService.held(profile))return false;
        }
        require(!recalledIdentities.isEmpty(),"No actual recalled identities recorded");
        nativeDebriefReleased=true;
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
    /** Use the native projection; only if it has fewer than two candidates,
     * add ordinary disposable native profiles in the already loaded test world.
     * No candidate packet, authorization, roster or receipt is fabricated. */
    public static void preparePickerCandidates(ServerPlayer player){
        require(player.server.isSameThread()&&pickerFixtureGuild==null&&pickerFixtureHunters.isEmpty(),
                "Picker fixture must be prepared exactly once on the native server thread");
        var saved=MonsterSocietyServer.existingData(player.server);
        require(saved!=null,"The reported native breach must exist before preparing candidates");
        var record=saved.state().disasters().incident(incident).orElseThrow();
        var current=response(player);
        require(scheduledIncident(player)!=null&&current.status()==EmergencyDispatchQueue.Status.READY&&current.canRequest(),
                "Positive picker acceptance requires the scheduler-owned unconsumed native response");
        var actual=scheduledIncident(player);
        var data=HunterSocietySavedData.get(player.server.overworld());
        initialRosterSize=current.roster().size();
        initialRosterPower=rosterPower(data,current.roster());
        requiredRosterPower=HunterProgressionRules.gateTeamPower(record.rank());
        require(controlledPrimary&&initialFixtureGuild.equals(actual.hg$monsterGuild())
                        &&initialRosterSize>0&&initialRosterSize<NativeMonsterGateBridge.COALITION_LIMIT
                        &&initialRosterPower>0&&initialRosterPower<requiredRosterPower,
                "Positive native picker needs an understrength scheduler-owned primary, not fabricated eligibility: roster="
                        +initialRosterSize+" power="+initialRosterPower+"/"+requiredRosterPower);
        var choices=NativeMonsterGateBridge.reinforcementChoices(player.server,record);
        if(choices.size()<2){
            var countrySaved=CountryServer.data(player.server);
            int country=countrySaved.state().countryAt(escapee.getX(),escapee.getZ());
            require(countrySaved.healthy()&&country>=0,"The disposable breach must have a real registered country");
            var guild=createFixtureGuild(player,country,"reserve");pickerFixtureGuild=guild.id;
            populateFixtureGuild(player,guild,3,100,pickerFixtureHunters);
            choices=NativeMonsterGateBridge.reinforcementChoices(player.server,record);
        }
        positiveCandidateCount=choices.size();
        require(positiveCandidateCount>=2,"Actual native eligibility projection did not produce two selectable Hunters: roster="
                +initialRosterSize+" power="+initialRosterPower+"/"+requiredRosterPower
                +" reserve="+pickerFixtureHunters.size()+" choices="+positiveCandidateCount);
        pickerPositiveProjection=true;
    }
    /** Merely viewing and dismissing the exact targeted review must not enqueue an assignment. */
    public static void pickerUnchanged(ServerPlayer player){
        var current=response(player);
        require(current.status()==EmergencyDispatchQueue.Status.READY&&current.canRequest(),
                "Opening and closing the Hunter picker must leave the native queue ready");
        require(pickerPositiveProjection,"Positive native candidate projection was not verified");
        pickerReviewDismissed=true;
        if(pickerFixtureGuild!=null){
            var data=HunterSocietySavedData.get(player.server.overworld());
            var guilds=GuildSavedData.get(player.server.overworld());
            var record=MonsterSocietyServer.existingData(player.server).state().disasters().incident(incident).orElseThrow();
            // Refuse cleanup rather than erase a real native assignment or result.
            for(UUID id:pickerFixtureHunters){
                var profile=data.getHunterProfile(id);
                require(profile!=null&&!current.roster().contains(id)&&!record.responders().contains(id)
                                &&profile.presenceGroupId==null&&profile.raids==0&&profile.wins==0,
                        "A disposable picker candidate acquired actual native work; do not erase it");
            }
            for(UUID id:pickerFixtureHunters)HunterPresenceManager.clearProfile(player.server,data.getHunterProfile(id));
            data.allHunterProfiles().removeIf(profile->pickerFixtureHunters.contains(profile.hunterId));
            data.removeProfile(pickerFixtureGuild);data.removeGuildEconomyAccount(pickerFixtureGuild);
            guilds.deleteGuild(pickerFixtureGuild);data.setDirty();guilds.markDirty();
            pickerFixtureHunters.clear();pickerFixtureGuild=null;
        }
        // Restore ordinary native guild availability before the real generic
        // reinforcement command. Retain the primary unit's identities and
        // its genuine operation history through settlement and debrief.
        backgroundRecovery.forEach((profile,days)->profile.recoveryDaysRemaining=days);
        backgroundRecovery.clear();
        HunterSocietySavedData.get(player.server.overworld()).setDirty();
        backgroundRestored=true;
    }
    /** A dismissed client confirmation must not have queued any native command. */
    public static void reviewDismissed(ServerPlayer player){
        var current=response(player);
        require(current.status()==EmergencyDispatchQueue.Status.READY&&current.canRequest(),
                "Dismissing the confirmation must leave the native request queue ready");
        reviewDismissed=true;
    }
    /** Observe only the actual scheduled response; no reflected command-driving fallback. */
    public static boolean consumeOwnerRequest(ServerPlayer player){
        require(com.huntersandgates.country.CountryServer.canEdit(player),"The actual integrated owner must submit dispatch");
        require(scheduledIncident(player)!=null,"The real native scheduler must still own this breach");
        var after=response(player);
        if(after.status()==EmergencyDispatchQueue.Status.QUEUED)return false;
        require(after.status()==EmergencyDispatchQueue.Status.DISPATCHED
                ||after.status()==EmergencyDispatchQueue.Status.NO_ADDITIONAL_TEAM,
                "Scheduled native dispatch did not settle the owner command: "+after.status()+" roster="+after.roster().size());
        require(!after.canRequest()&&!NativeMonsterGateBridge.cancelReinforcement(player.server,incident),
                "Completed native commands cannot be recalled or immediately replayed");
        ownerRequestObserved=true;nativeRequestConsumed=true;assigned=after.added();outcome=after.status().name();
        physical=IncidentOperationsService.loadedResponders(player.server.overworld(),
                HunterSocietySavedData.get(player.server.overworld()),incident,after.roster()).size();
        require((assigned>0)==(after.status()==EmergencyDispatchQueue.Status.DISPATCHED),
                "Dispatch receipt must reflect the actual additional roster assignments");
        require(physical>0,"The native command scene must contain actual loaded responder bodies for visual tracking");
        return true;
    }
    /** The real scheduler, never a second fixture Incident, consumes the owner recall. */
    public static boolean consumeOwnerRecall(ServerPlayer player){
        require(com.huntersandgates.country.CountryServer.canEdit(player),"Only the integrated owner may recall");
        var actual=scheduledIncident(player);
        require(actual!=null,"The real native scheduler lost the active breach before recall");
        var current=response(player);
        if(current.status()==EmergencyDispatchQueue.Status.QUEUED)return false;
        require(current.status()==EmergencyDispatchQueue.Status.WITHDRAWN&&current.withdrawn()>0,
                "The actual owner recall must withdraw at least one physical native responder: status="+current.status()
                        +" queue roster="+current.roster().size()+" native roster="+actual.hg$monsterResponders().size()
                        +" native history="+actual.hg$monsterHistoricalResponders().size()+" currently eligible="
                        +com.huntersandgates.monster.NativeWithdrawalService.recallable(player.server,incident,current.roster()).size());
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
            require(actual.hg$monsterHistoricalResponders().contains(id)&&!actual.hg$monsterResponders().contains(id),
                    "Actual native incident must retain recalled history without active membership");
            recalledIdentities.add(id);held++;
        }
        require(held==current.withdrawn()&&!record.nativeResolved()&&!actual.hg$monsterResolved(),"Recall must retain debrief participants without falsely clearing the breach");
        ownerRecallObserved=true;withdrawalHeld=true;withdrawn=held;return true;
    }
    public static void cleanup(ServerPlayer player) {
        if(escapee!=null) {
            if(!escapee.isDeadOrDying())throw new IllegalStateException("No cleanup before the actual native defeat");
            escapee.discard();escapee=null;
        }
        NativeMonsterGateBridge.tick(player.server);
        // No direct resolveIncident/releaseResponders invocation. The
        // scheduler must observe actual defeat, settle, linger and release.
    }
}
