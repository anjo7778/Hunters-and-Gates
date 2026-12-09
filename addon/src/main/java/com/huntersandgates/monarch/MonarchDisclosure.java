package com.huntersandgates.monarch;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.solocraft.entity.HunterEntity;

/** Public projection only. No world announcements, automatic Association registration or power changes. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class MonarchDisclosure {
    public static final String UNDISCLOSED="No Monarch identity has been disclosed to you.";
    private MonarchDisclosure(){}
    public static PowerHolder holder(LivingEntity actor){
        if(actor==null||actor.getServer()==null||!actor.getServer().isSameThread()||actor.isRemoved()||!actor.isAlive())return null;
        if(actor instanceof ServerPlayer player)return PowerHolder.player(player.getUUID());
        if(actor instanceof HunterEntity hunter&&ModList.get().isLoaded("hunter_society")){
            var id=com.huntersandgates.society.NativeSocietyMonarchAccess.stableHunterId(hunter);
            if(id!=null)return PowerHolder.nativeHunter(id);
        }
        return null;
    }
    public static Optional<MonarchDisclosureState.Identity> identity(LivingEntity actor){
        var owner=holder(actor);
        return owner==null?Optional.empty():MonarchNativeAccess.identity(actor).map(id->new MonarchDisclosureState.Identity(owner,id));
    }
    public static boolean displayed(MinecraftServer server,PowerHolder holder,String monarch){
        if(holder==null||monarch==null||MonarchRoster.byId(monarch).isEmpty())return false;
        var data=MonarchDisclosureSavedData.get(server);
        return data.healthy()&&data.state().entry(new MonarchDisclosureState.Identity(holder,monarch)).revealed();
    }
    public static boolean known(MinecraftServer server,PowerHolder observer,PowerHolder owner,String monarch){
        if(observer==null||owner==null||monarch==null||MonarchRoster.byId(monarch).isEmpty())return false;
        if(observer.equals(owner))return true;
        var data=MonarchDisclosureSavedData.get(server);
        return data.healthy()&&data.state().knows(new MonarchDisclosureState.Identity(owner,monarch),observer);
    }
    public static Optional<String> choose(LivingEntity actor,boolean revealed,boolean manual){
        var id=identity(actor).orElse(null);
        if(id==null)return Optional.of("An earned Monarch identity is required; this choice never grants one.");
        var data=MonarchDisclosureSavedData.get(actor.getServer());
        if(!data.healthy())return Optional.of("Saved disclosure is unreadable and preserved; disclosure is paused.");
        data.update(data.state().choose(id,revealed,manual));
        if(revealed)observeNearby(actor);
        refresh(actor);return Optional.empty();
    }
    public static String ownStatus(LivingEntity actor){
        var id=identity(actor).orElse(null);
        if(id==null)return "No earned Monarch identity. Future awakening starts concealed.";
        var data=MonarchDisclosureSavedData.get(actor.getServer());
        if(!data.healthy())return "Identity concealed; saved disclosure is unreadable and preserved.";
        var entry=data.state().entry(id);
        return "Monarch identity: "+(entry.revealed()?"revealed":"concealed")+". Existing witnesses remember you; Authority and combat power are unchanged.";
    }
    public static boolean observe(LivingEntity observer,LivingEntity actor){
        var id=identity(actor).orElse(null);var witness=holder(observer);
        if(id==null||witness==null||observer.level()!=actor.level()||observer==actor||observer.isSpectator()
                ||actor.isSpectator()||actor.isInvisible()||observer.distanceToSqr(actor)>32*32
                ||!PowerCombat.hasLoadedLineOfSight(observer,actor))return false;
        var data=MonarchDisclosureSavedData.get(actor.getServer());
        if(!data.healthy())return false;
        var next=data.state().witness(id,witness);data.update(next);
        return next.knows(id,witness);
    }
    public static String inspect(ServerPlayer observer,LivingEntity actor){
        if(observer==null||actor==null||observer.level()!=actor.level()||!observer.isAlive()||!actor.isAlive()
                ||observer.isSpectator()||actor.isSpectator()||actor.isInvisible()||observer.distanceToSqr(actor)>12*12
                ||!PowerCombat.hasLoadedLineOfSight(observer,actor))return UNDISCLOSED;
        observe(observer,actor);
        var id=identity(actor).orElse(null);
        if(id==null||!known(actor.getServer(),holder(observer),id.holder(),id.monarch()))return UNDISCLOSED;
        var definition=MonarchRoster.byId(id.monarch()).orElseThrow();
        if(!displayed(actor.getServer(),id.holder(),id.monarch()))
            return definition.name()+" — previously witnessed identity; current Authority is concealed.";
        String stage=MonarchAuthorityTrials.completeQualified(actor)?"Complete Authority"
                :MonarchAuthorityTrials.partialQualified(actor)?"Partial Authority":"Authority has not been publicly demonstrated";
        return definition.name()+" — "+stage+".";
    }
    private static void observeNearby(LivingEntity actor){
        actor.level().getEntitiesOfClass(LivingEntity.class,actor.getBoundingBox().inflate(32),e->e!=actor&&e.isAlive()
                &&(e instanceof ServerPlayer||e instanceof HunterEntity)).stream()
                .sorted(Comparator.comparingDouble(actor::distanceToSqr)).limit(64).forEach(e->{
                    boolean knew=identity(actor).map(id->known(actor.getServer(),holder(e),id.holder(),id.monarch())).orElse(false);
                    if(observe(e,actor)&&!knew&&e instanceof ServerPlayer player)
                        player.sendSystemMessage(net.minecraft.network.chat.Component.literal(actor.getName().getString()
                                +" reveals their identity: "+MonarchRoster.byId(identity(actor).orElseThrow().monarch()).orElseThrow().name()+"."));
                });
    }
    private static void refresh(LivingEntity actor){
        if(actor instanceof HunterEntity hunter&&ModList.get().isLoaded("hunter_society"))
            com.huntersandgates.society.NativeSocietyMonarchAccess.refreshDisclosure(hunter);
    }
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.HIGHEST)
    public static void joined(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event){
        if(!event.getLevel().isClientSide&&event.getEntity() instanceof HunterEntity hunter&&ModList.get().isLoaded("hunter_society")){
            com.huntersandgates.society.NativeSocietyPresentationBridge.hideUnverifiedMonarchLabel(hunter);
            refresh(hunter);
        }
    }
    @SubscribeEvent public static void tracking(net.neoforged.neoforge.event.entity.player.PlayerEvent.StartTracking event){
        if(event.getEntity() instanceof ServerPlayer observer&&event.getTarget() instanceof LivingEntity actor)observe(observer,actor);
    }
    @SubscribeEvent public static void tick(EntityTickEvent.Post event){
        if(!(event.getEntity() instanceof LivingEntity actor)||actor.level().isClientSide||actor.tickCount%40!=0)return;
        if(!(actor instanceof ServerPlayer)&&!(actor instanceof HunterEntity))return;
        var id=identity(actor).orElse(null);if(id==null)return;
        if(actor instanceof HunterEntity hunter&&ModList.get().isLoaded("hunter_society"))
            com.huntersandgates.society.NativeSocietyMonarchAccess.considerDisclosure(hunter);
        if(displayed(actor.getServer(),id.holder(),id.monarch()))observeNearby(actor);
        refresh(actor);
    }
}
