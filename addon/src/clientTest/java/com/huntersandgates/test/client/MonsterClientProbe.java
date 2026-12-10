package com.huntersandgates.test.client;

import com.huntersandgates.client.MonsterGuardRenderer;
import com.huntersandgates.client.MonsterSettlementRenderer;
import com.huntersandgates.client.MonsterRenderAudit;
import com.huntersandgates.monster.*;
import com.huntersandgates.monster.intelligence.MonsterIntelligenceRuntime;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Disposable rendered fixtures plus production owner-command and actual world rejoin verification. */
public final class MonsterClientProbe {
    private static final Map<String,Object> EVIDENCE=new LinkedHashMap<>();
    private static final Set<MonsterSocietyState.Species> FRAMED=EnumSet.noneOf(MonsterSocietyState.Species.class);
    private static final Set<UUID> SUBMITTED=new HashSet<>();
    private static volatile UUID guardId,coreId;
    private static volatile MonsterSocietyState.Species shown;
    private static volatile boolean shownExceptional;
    private static MonsterGuardEntity guard;
    private static MonsterSettlementEntity core;
    private static UUID savedIndividual,savedLease;
    private static MonsterSocietyState.Region savedHome;
    private static float savedHealth;
    private static UUID learnedOpponent;
    private static String learnedCue;
    private static long savedExposures;
    private MonsterClientProbe(){}
    public static Map<String,Object> evidence(){return Map.copyOf(EVIDENCE);}
    public static void prepareSpecies(ServerPlayer player,MonsterSocietyState.Species species){
        require(player.server.isSameThread(),"Monster fixture requires server thread");cleanupGallery(player);
        var level=player.serverLevel();var home=MonsterSocietyState.Region.atBlock(0,8);
        var fixture=new MonsterSocietyState(level.getSeed(),0);fixture.found(home,species,0);
        while(fixture.completedDay()<21)fixture.advance(21,32);
        // Undead/demon have finite recruitment and may not grow enough naturally from a zero-remains fixture.
        var settlement=fixture.settlement(home).orElseGet(()->new MonsterCampaigns.Settlement(UUID.randomUUID(),home,1,21,80,80,-1));
        var colony=fixture.colony(home).orElseThrow();
        var lease=fixture.reservePresence(home).orElseGet(()->{
            var fresh=new MonsterSocietyState(level.getSeed(),0);fresh.found(home,species,0);return fresh.reservePresence(home).orElseThrow();
        });
        guard=MonsterGuardEntity.create(level,lease);guard.setNoAi(true);guard.setNoGravity(true);guard.setPos(3.5,81,8.5);guard.setYRot(180);
        core=MonsterSettlementEntity.create(level,colony,settlement);core.setNoGravity(true);core.setPos(-2.5,81,9.5);core.setYRot(180);
        require(level.addFreshEntity(guard)&&level.addFreshEntity(core),"Actual colony render fixtures joined");
        guardId=guard.getUUID();coreId=core.getUUID();shownExceptional=false;shown=species;
        player.connection.teleport(.5,81,.5,0,0);player.setDeltaMovement(Vec3.ZERO);
        EVIDENCE.put("gallery_fixture","Explicit test-only native guard and living core per species; these are not fabricated gate events.");
    }
    public static void prepareExceptional(ServerPlayer player){
        cleanupGallery(player);var level=player.serverLevel();
        var fixture=new MonsterSocietyState(0,0);fixture.found(new MonsterSocietyState.Region(0,0),MonsterSocietyState.Species.INSECTOID,0);
        while(fixture.completedDay()<120)fixture.advance(120,32);
        var colony=fixture.colonies().stream().filter(c->fixture.elite(c.region()).filter(MonsterSocietyState.Elite::alive).isPresent()
                &&fixture.castes(c.region()).exceptional()>0&&c.stock()>0).findFirst().orElseThrow();
        MonsterPresences.Lease lease=null;
        for(int i=0;i<3;i++){
            lease=fixture.reservePresence(colony.region()).orElseThrow();
            if(lease.role()==MonsterPresences.Role.EXCEPTIONAL)break;
            fixture.cancelPresence(colony.region(),lease.id());
        }
        require(lease!=null&&lease.role()==MonsterPresences.Role.EXCEPTIONAL,"A naturally emerged rare individual supplies the render fixture");
        guard=MonsterGuardEntity.create(level,lease);guard.individualId(fixture.elite(colony.region()).orElseThrow().id());
        guard.setNoAi(true);guard.setNoGravity(true);guard.setPos(3.5,81,8.5);guard.setYRot(180);
        core=MonsterSettlementEntity.create(level,colony,fixture.settlement(colony.region()).orElseThrow());
        core.setNoGravity(true);core.setPos(-2.5,81,9.5);core.setYRot(180);
        require(level.addFreshEntity(guard)&&level.addFreshEntity(core),"The real registered exceptional render fixture joined");
        guardId=guard.getUUID();coreId=core.getUUID();shownExceptional=true;shown=colony.species();
        player.connection.teleport(.5,81,.5,0,0);player.setDeltaMovement(Vec3.ZERO);
    }
    public static boolean clientReady(){
        var mc=Minecraft.getInstance();if(mc.level==null||shown==null)return false;
        var g=find(guardId);var c=find(coreId);
        return g instanceof MonsterGuardEntity living&&c instanceof MonsterSettlementEntity leader&&living.species()==shown&&leader.species()==shown
                &&(living.role()==MonsterPresences.Role.EXCEPTIONAL)==shownExceptional
                &&mc.getEntityRenderDispatcher().getRenderer(living) instanceof MonsterGuardRenderer
                &&mc.getEntityRenderDispatcher().getRenderer(leader) instanceof MonsterSettlementRenderer;
    }
    public static void frame(Frustum frustum){
        if(!clientReady())return;
        // The server can remove the previous gallery during this client render callback.
        UUID renderedGuard=guardId,renderedCore=coreId;var species=shown;
        var g=find(renderedGuard);var c=find(renderedCore);
        if(g==null||c==null||species==null)return;
        if(frustum.isVisible(g.getBoundingBoxForCulling())&&frustum.isVisible(c.getBoundingBoxForCulling())
                &&MonsterRenderAudit.rendered(renderedGuard)&&MonsterRenderAudit.rendered(renderedCore)){
            FRAMED.add(species);SUBMITTED.add(renderedGuard);SUBMITTED.add(renderedCore);
        }
    }
    public static boolean frameReady(){return shown!=null&&SUBMITTED.contains(guardId)&&SUBMITTED.contains(coreId)&&clientReady();}
    public static void observeGallery(){
        require(FRAMED.size()==MonsterSocietyState.Species.values().length,"All eight synchronized species and cores must enter rendered world frames");
        EVIDENCE.put("rendered_species",FRAMED.stream().map(Enum::name).toList());EVIDENCE.put("distinct_species_models",true);
    }
    public static void observeExceptionalGallery(){
        require(shownExceptional&&frameReady(),"The actual synchronized exceptional crowned model entered a real world frame");
        EVIDENCE.put("exceptional_model_rendered",true);
    }
    private static Entity find(UUID id){
        var level=Minecraft.getInstance().level;if(level==null||id==null)return null;
        for(var entity:level.entitiesForRendering())if(entity.getUUID().equals(id))return entity;
        return null;
    }
    public static void cleanupGallery(ServerPlayer player){
        if(guard!=null){guard.discard();guard=null;}if(core!=null){core.discard();core=null;}
        guardId=null;coreId=null;shown=null;
    }
    public static void preparePersistence(ServerPlayer player){
        cleanupGallery(player);player.connection.teleport(.5,81,.5,0,0);
        var level=player.serverLevel();
        savedHome=MonsterSocietyState.Region.atBlock(0,0);
        int found=command(player,"hgmobs found orc");
        require(found==1,"Actual integrated owner command must found the debug colony");
        int projected=command(player,"hgmobs project");
        require(projected==1,"Actual integrated owner command must project an existing guard");
        var saved=MonsterSocietyServer.existingData(player.server);var state=saved.state();
        var lease=state.presence(savedHome).orElseThrow();savedLease=lease.id();
        var entity=player.serverLevel().getEntity(savedLease);
        require(entity instanceof MonsterGuardEntity,"Owner command must create the registered native guard");
        var sentry=(MonsterGuardEntity)entity;sentry.setNoAi(true);
        var attacker=net.minecraft.world.entity.EntityType.HUSK.create(level);
        require(attacker!=null,"Native cognition persistence attacker exists");
        attacker.setNoAi(true);attacker.setNoGravity(true);attacker.setPos(sentry.position().add(0,0,2));
        sentry.setYRot(0);sentry.setYHeadRot(0);sentry.setXRot(0);
        require(level.addFreshEntity(attacker)&&MonsterIntelligenceRuntime.canSee(sentry,attacker),
                "The survivor actually sees the native attacker before damage");
        learnedOpponent=attacker.getUUID();var damage=level.damageSources().mobAttack(attacker);learnedCue=damage.getMsgId();
        try{require(sentry.hurt(damage,7),"Native damage must be accepted for cognition persistence");}
        finally{attacker.discard();}
        require(sentry.getHealth()>0&&sentry.getHealth()<sentry.getMaxHealth(),"Native damage must injure the production projected guard");
        MonsterGuardRuntime.tick(player.server,saved);
        savedHealth=state.presenceHealth(savedHome);savedIndividual=state.presenceVitals(savedHome).orElseThrow().individualId();
        require(rememberedHit(player),"Actual native damage must create the survivor's own knowledge before save");
        require(savedHealth<1,"Production lifecycle must persist real injury before saving");saved.setDirty();
        EVIDENCE.put("owner_found_command",true);EVIDENCE.put("owner_projection_command",true);EVIDENCE.put("saved_health_fraction",savedHealth);
        EVIDENCE.put("intelligence_native_damage",true);
    }
    public static void beforeSave(ServerPlayer player){
        var saved=MonsterSocietyServer.existingData(player.server);require(saved!=null&&savedHome!=null,"Monster persistence fixture is initialized");
        // The generic smoke may reset player coordinates after the projection; a release is allowed, healing is not.
        require(saved.state().presenceVitals(savedHome).orElseThrow().individualId().equals(savedIndividual)
                &&Math.abs(saved.state().presenceHealth(savedHome)-savedHealth)<.002F,"The fixture healed or replaced its guard before world closure");
        require(rememberedHit(player),"The original witnessed attack is still known before world closure");
        var intelligence=MonsterIntelligenceRuntime.data(player.serverLevel());
        savedExposures=intelligence.find(savedIndividual).orElseThrow().learnedExposures();
        intelligence.setDirty();EVIDENCE.put("intelligence_saved_exposures",savedExposures);
        saved.setDirty();
    }
    public static void afterReconnect(ServerPlayer player){
        var saved=MonsterSocietyServer.existingData(player.server);require(saved!=null,"The actual ecology SavedData survived world closure");
        var state=saved.state();
        require(player.serverLevel().getEntity(savedLease)==null&&state.presence(savedHome).isEmpty(),"NoSave body disappeared and its lease recovered once");
        require(state.presenceVitals(savedHome).orElseThrow().individualId().equals(savedIndividual)
                &&Math.abs(state.presenceHealth(savedHome)-savedHealth)<.002F,"The sentry identity and injury survived actual disk save and rejoin");
        require(rememberedHit(player)&&MonsterIntelligenceRuntime.data(player.serverLevel()).find(savedIndividual)
                .orElseThrow().learnedExposures()==savedExposures,"Actual world rejoin preserves native cognition and exposure receipts");
        player.connection.teleport(.5,81,.5,0,0);
        require(command(player,"hgmobs project")==1,"Owner can reproject the saved sentry");
        var next=state.presence(savedHome).orElseThrow();var entity=(MonsterGuardEntity)player.serverLevel().getEntity(next.id());
        require(entity!=null&&!next.id().equals(savedLease)&&Math.abs(entity.getHealth()/entity.getMaxHealth()-savedHealth)<.002F,
                "Actual rejoin reprojects the same wounded survivor through a fresh native lease");
        require(MonsterIntelligenceRuntime.identity(entity).equals(savedIndividual)
                &&MonsterIntelligenceRuntime.mind(entity).orElseThrow().learnedExposures()==savedExposures&&rememberedHit(player),
                "Reprojection uses the saved individual mind rather than cloning learning under the new body lease");
        entity.setNoAi(true);MonsterGuardRuntime.finish(state,entity);entity.discard();saved.setDirty();
        EVIDENCE.put("save_rejoin_verified",true);EVIDENCE.put("same_survivor_identity",true);EVIDENCE.put("injury_retained_after_reprojection",true);
        EVIDENCE.put("intelligence_same_mind_after_rejoin",true);EVIDENCE.put("intelligence_knowledge_after_reprojection",true);
    }
    private static boolean rememberedHit(ServerPlayer player){
        var data=MonsterIntelligenceRuntime.data(player.serverLevel());long now=player.server.overworld().getGameTime();
        return data.find(savedIndividual).flatMap(mind->mind.knowledge(learnedOpponent,learnedCue,now,data.settings()))
                .filter(fact->fact.hits()==1&&fact.sourceId().equals(savedIndividual)).isPresent();
    }
    private static void require(boolean value,String reason){if(!value)throw new IllegalStateException(reason);}
    private static int command(ServerPlayer player,String command){
        try{return player.server.getCommands().getDispatcher().execute(command,player.createCommandSourceStack());}
        catch(com.mojang.brigadier.exceptions.CommandSyntaxException failure){throw new IllegalStateException("Owner command rejected",failure);}
    }
}
