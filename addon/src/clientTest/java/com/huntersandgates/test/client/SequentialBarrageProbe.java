package com.huntersandgates.test.client;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.entity.PowerFormationEntity;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** Read-only evidence for one original paid Barrage and its genuinely drawn staggered beams. */
final class SequentialBarrageProbe {
    static final String ID="sans_blaster_barrage";
    private record Created(PowerFormationEntity entity,UUID invocation,UUID session) {}
    private record Binding(UUID controller,UUID owner,UUID event,Map<String,Object> values) {}
    private volatile ServerPlayer player;
    private volatile boolean serverArmed;
    private volatile Binding binding;
    private volatile String failure;
    private Created created;
    private NativeCastCommits.Subscription watch;
    private boolean clientArmed;
    private long armedFrame,lastObservedFrame,currentFrame=-1;
    private int callbacks;
    private final Map<Integer,Map<String,Object>> firstDraws=new TreeMap<>();
    private final Map<Integer,Map<String,Object>> frameDraws=new TreeMap<>();

    SequentialBarrageProbe(){NeoForge.EVENT_BUS.addListener(this::entityJoined);}

    void startServer(ServerPlayer owner,PowerCatalog.Ability ability){
        if(!owner.server.isSameThread()||serverArmed||binding!=null||!ID.equals(ability.id()))
            throw new IllegalStateException("Barrage observation must begin once on its real native owner");
        var step=ability.steps().getFirst();
        if(ability.steps().size()!=1||step.type()!=PowerCatalog.Operator.BEAM||!step.text("mode","").equals("sequential")
                ||step.integer("node_count",0)!=8||step.integer("charge_ticks",0)!=24
                ||step.integer("duration_ticks",0)!=16||step.integer("firing_gap",0)!=2)
            throw new IllegalStateException("Barrage observer does not match the original authored stagger");
        if(!owner.serverLevel().getEntitiesOfClass(PowerFormationEntity.class,owner.getBoundingBox().inflate(128),
                entity->entity.ownedBy(owner)&&ID.equals(entity.sourceAbility())&&!entity.isRemoved()).isEmpty())
            throw new IllegalStateException("A prior Barrage cannot supply the new native cast's evidence");
        player=owner;serverArmed=true;
        watch=NativeCastCommits.observe(owner,200,this::committed).orElseThrow(
                ()->new IllegalStateException("Cannot observe the original native Barrage invocation"));
    }

    void startClient(){
        healthy();
        if(clientArmed||!firstDraws.isEmpty())throw new IllegalStateException("Barrage draw observation cannot restart");
        clientArmed=true;armedFrame=FamilyRenderAudit.frame();lastObservedFrame=armedFrame;
        FamilyRenderAudit.observeFormationNodes(ID,this::submitted);
    }

    private void entityJoined(EntityJoinLevelEvent event){
        var owner=player;
        if(!serverArmed||owner==null||event.isCanceled()||event.getLevel()!=owner.serverLevel()
                ||!(event.getEntity() instanceof PowerFormationEntity entity)||!entity.ownedBy(owner)||!ID.equals(entity.sourceAbility()))return;
        UUID invocation=NativeCastCommits.currentInvocationIdentity(owner,ID);
        if(invocation==null||created!=null){reject("Barrage entity did not belong to one unique open native invocation");return;}
        created=new Created(entity,invocation,PowerCombat.castSession(owner));
    }

    private void committed(NativeCastCommits.Receipt receipt){
        if(!serverArmed||!ID.equals(receipt.abilityId()))return;
        var owner=player;var actual=created;
        if(binding!=null||actual==null||owner==null||!actual.entity().isAddedToLevel()||actual.entity().isRemoved()
                ||!actual.entity().ownedBy(owner)||actual.entity().nodeCount()!=8
                ||!actual.invocation().equals(receipt.eventId())||!actual.session().equals(receipt.castSession())
                ||!owner.getUUID().equals(receipt.actorId())||receipt.level()!=owner.serverLevel()
                ||!PowerCatalog.fingerprint().equals(receipt.catalogueFingerprint())||receipt.borrowed()
                ||receipt.paymentKind()!=NativeCastCommits.PaymentKind.PLAYER_MANA||receipt.paidAmount()<=0){
            reject("Barrage controller creation did not match its original completed native payment");return;
        }
        var step=receipt.ability().steps().getFirst();
        var data=new LinkedHashMap<String,Object>();
        data.put("schema",1);data.put("source_ability",ID);data.put("catalog_sha256",receipt.catalogueFingerprint());
        data.put("controller_uuid",actual.entity().getUUID().toString());data.put("owner_uuid",receipt.actorId().toString());
        data.put("native_event_uuid",receipt.eventId().toString());data.put("cast_session_uuid",receipt.castSession().toString());
        data.put("world",receipt.world().location().toString());data.put("native_cast_tick",receipt.tick());
        data.put("native_paid",receipt.paidAmount());data.put("payment_kind",receipt.paymentKind().name());data.put("borrowed",receipt.borrowed());
        data.put("expected_nodes",step.integer("node_count",0));data.put("mode",step.text("mode",""));
        data.put("charge_ticks",step.integer("charge_ticks",0));data.put("duration_ticks",step.integer("duration_ticks",0));
        data.put("firing_gap",step.integer("firing_gap",0));data.put("created_in_native_invocation",true);data.put("commit_observed",true);
        binding=new Binding(actual.entity().getUUID(),receipt.actorId(),receipt.eventId(),Map.copyOf(data));
        if(watch!=null){watch.close();watch=null;}
    }

    private void submitted(FamilyRenderAudit.FormationDraw draw){
        if(!clientArmed)return;
        var actual=binding;
        // A foreign owner's source never contributes even if its ability name matches.
        if(actual==null||!actual.owner().equals(draw.owner())||!ID.equals(draw.source()))return;
        if(!actual.controller().equals(draw.controller())){reject("Another formation cannot complete the original Barrage's draw evidence");return;}
        if(++callbacks>4096||draw.count()!=8||draw.index()<0||draw.index()>=8||draw.charge()!=24
                ||draw.age()<24||draw.age()>=40||draw.frame()<=armedFrame||draw.vertices()<1||draw.vertices()>100000
                ||!Float.isFinite(draw.length())||draw.length()<=0||draw.length()>32.01f){
            reject("Submitted Barrage node disagreed with the finite authored beam or observation bounds");return;
        }
        var row=new LinkedHashMap<String,Object>();
        row.put("index",draw.index());row.put("controller_uuid",actual.controller().toString());row.put("owner_uuid",actual.owner().toString());
        row.put("native_event_uuid",actual.event().toString());row.put("source_ability",ID);row.put("audit_frame",draw.frame());
        row.put("local_age",draw.age());row.put("formation_age",draw.age()+draw.index()*2);row.put("charge_ticks",draw.charge());
        row.put("beam_length",draw.length());row.put("submitted_vertices",draw.vertices());
        var immutable=Map.copyOf(row);
        firstDraws.putIfAbsent(draw.index(),immutable);
        if(currentFrame!=draw.frame()){currentFrame=draw.frame();frameDraws.clear();}
        frameDraws.putIfAbsent(draw.index(),immutable);lastObservedFrame=draw.frame();
    }

    boolean nativeCommitted(){healthy();return binding!=null;}
    Map<String,Object> nativeReceipt(){healthy();var actual=binding;return actual==null?Map.of():actual.values();}
    boolean complete(){healthy();return binding!=null&&firstDraws.size()==8;}
    boolean frameReady(int drawnNodes,int firingNodes){
        healthy();return binding!=null&&currentFrame==FamilyRenderAudit.frame()&&drawnNodes==8
                &&firingNodes>0&&firingNodes<=8&&frameDraws.size()==firingNodes;
    }
    Map<String,Object> frameEvidence(){
        healthy();var actual=binding;
        if(actual==null||currentFrame!=FamilyRenderAudit.frame()||frameDraws.isEmpty())
            throw new IllegalStateException("Barrage capture requires real submitted beams in this exact frame");
        var result=new LinkedHashMap<String,Object>();
        result.put("controller_uuid",actual.controller().toString());result.put("owner_uuid",actual.owner().toString());
        result.put("native_event_uuid",actual.event().toString());result.put("source_ability",ID);
        result.put("catalog_sha256",actual.values().get("catalog_sha256"));result.put("audit_frame",currentFrame);
        result.put("nodes",List.copyOf(frameDraws.values()));return Map.copyOf(result);
    }
    Map<String,Object> evidence(){
        var actual=binding;if(actual==null)return Map.of();
        var result=new LinkedHashMap<>(actual.values());
        result.put("armed_frame",armedFrame);result.put("last_observed_frame",lastObservedFrame);
        result.put("complete",failure==null&&firstDraws.size()==8);result.put("nodes",List.copyOf(firstDraws.values()));
        return Map.copyOf(result);
    }
    void finishClient(){
        if(!complete())throw new IllegalStateException("The original Barrage did not submit every authored beam node");
        clientArmed=false;serverArmed=false;FamilyRenderAudit.observeFormationNodes(null,null);
    }
    void cleanup(Minecraft minecraft){
        clientArmed=false;serverArmed=false;FamilyRenderAudit.observeFormationNodes(null,null);
        var server=minecraft.getSingleplayerServer();
        if(server!=null)server.execute(()->{if(watch!=null){watch.close();watch=null;}});
    }
    private void healthy(){if(failure!=null)throw new IllegalStateException(failure);}
    private void reject(String message){if(failure==null)failure=message;}
}
