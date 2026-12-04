package com.huntersandgates.society.commerce;

import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.solocraft.entity.HunterEntity;
import static com.huntersandgates.society.commerce.WorkshopMotionPlan.Action;

/**
 * Read-only visible activity of real saved native workshop jobs. Existing
 * Hunter look/swing animation and ordinary server particle/sound packets.
 * Never changes equipment, AI goals, health, transaction or machine state.
 */
public final class WorkshopPresentation {
    private static final int MAX_PROBES=4;
    private record Site(UUID id,UUID hunter,String facility,String infrastructure,int country,BlockPos station,BlockPos pylon){}
    private static final class History {
        final Map<UUID,WorkshopMotionPlan.Pulse> pulses=new HashMap<>();
        int cursor;
    }
    private static final Map<MinecraftServer,History> ACTIVE=new WeakHashMap<>();
    private static CommerceState existing(MinecraftServer server){
        if(server==null||!server.isSameThread())return null;
        var carrier=(SocietyServicesCarrier)(Object)SocietyServices.nativeData(server);
        return carrier.hg$getQuarantinedServices()==null&&carrier.hg$getServices()!=null?carrier.hg$getServices().commerce():null;
    }
    /** Suppress the unrelated post-completion vanilla forge sequence when
     * the same real specialist has active native custody. */
    public static boolean ownsActivity(HunterEntity actor){
        if(!WorkshopScheduler.enabled()||actor==null||!(actor.level() instanceof ServerLevel level)
                ||level!=level.getServer().overworld()||!level.getServer().isSameThread())return false;
        var state=existing(level.getServer());if(state==null)return false;
        var profile=HunterPresenceManager.profileFor(SocietyServices.nativeData(level.getServer()),actor);
        return profile!=null&&actor.getUUID().equals(profile.presenceEntityId)&&WorkshopReservations.working(state,profile.hunterId);
    }
    /** Bounded observer over actual outstanding jobs, not all city entities.
     * No forced chunks, fake players, saved animation tokens or replayed work. */
    public static void tick(MinecraftServer server){
        if(!WorkshopScheduler.enabled()||!server.isSameThread())return;
        var level=server.overworld();long now=level.getGameTime();
        if(Math.floorMod(now,4)!=0)return;
        var state=existing(server);
        if(state==null||state.workshopJobs.isEmpty()&&state.workshopFuel.isEmpty()){
            ACTIVE.remove(server);return;
        }
        var history=ACTIVE.computeIfAbsent(server,ignored->new History());
        var sites=new ArrayList<Site>();
        for(var job:state.workshopJobs.values())sites.add(new Site(job.id(),job.hunter(),job.facility(),job.infrastructure(),
            job.country(),job.station(),job.pylon()));
        for(var fuel:state.workshopFuel.values())sites.add(new Site(fuel.id(),fuel.hunter(),fuel.facility(),fuel.infrastructure(),
            fuel.country(),fuel.station(),fuel.pylon()));
        var activeIds=new HashSet<UUID>();for(var site:sites)activeIds.add(site.id());
        history.pulses.keySet().retainAll(activeIds);
        var data=SocietyServices.nativeData(server);
        for(int i=0;i<Math.min(MAX_PROBES,sites.size());i++){
            var site=sites.get(Math.floorMod(history.cursor++,sites.size()));
            var profile=data.getHunterProfile(site.hunter());
            if(profile==null||profile.presenceEntityId==null
                    ||!(level.getEntity(profile.presenceEntityId) instanceof HunterEntity body)
                    ||!NpcWorkshopAdmission.eligibleWorker(body).filter(site.hunter()::equals).isPresent()
                    ||body.isUsingItem()||body.hurtTime>0||!body.getNavigation().isDone())continue;
            var bay=NpcWorkshopAdmission.assignedBay(body).orElse(null);
            if(bay==null||!bay.workplace().facility().equals(site.facility())
                    ||!bay.workplace().infrastructure().equals(site.infrastructure())
                    ||bay.workplace().country()!=site.country()||!bay.station().equals(site.station())
                    ||!bay.pylon().equals(site.pylon())||!WorkshopCityFurnishing.installed(level,state,bay))continue;
            var fuel=state.workshopFuel.get(site.id());var job=state.workshopJobs.get(site.id());
            Action action=fuel!=null?WorkshopFuelTransfer.presentation(level,fuel):
                job!=null&&body.getUUID().equals(job.presence())?WorkshopNativeTransfer.presentation(level,job):null;
            if(action==null)continue;
            boolean fueling=action==Action.LOAD_CRYSTAL||action==Action.CHARGED;
            var target=fueling?site.pylon():site.station();
            if(!canReach(body,level,target,fueling))continue;
            var pulse=WorkshopMotionPlan.next(history.pulses.get(site.id()),action,now);
            if(pulse.isEmpty())continue;
            // Record transient presentation cadence before broadcasting.
            history.pulses.put(site.id(),pulse.get());
            emit(body,level,target,action);
        }
    }
    private static boolean canReach(HunterEntity body,ServerLevel level,BlockPos target,boolean pylon){
        if(level.getChunkSource().getChunkNow(target.getX()>>4,target.getZ()>>4)==null
                ||body.distanceToSqr(target.getX()+.5,target.getY()+.5,target.getZ()+.5)>12.25D)return false;
        var eye=body.getEyePosition();var point=Vec3.atCenterOf(target);
        var origin=BlockPos.containing(eye);
        // A short ray may cross a chunk corner. Check the whole horizontal
        // rectangle is already loaded before asking vanilla to clip it.
        for(int cx=Math.min(origin.getX(),target.getX())>>4;cx<=Math.max(origin.getX(),target.getX())>>4;cx++)
            for(int cz=Math.min(origin.getZ(),target.getZ())>>4;cz<=Math.max(origin.getZ(),target.getZ())>>4;cz++)
                if(level.getChunkSource().getChunkNow(cx,cz)==null)return false;
        var hit=level.clip(new ClipContext(eye,point,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,body));
        return hit.getType()==HitResult.Type.MISS||hit.getBlockPos().equals(target)
            ||pylon&&hit.getBlockPos().equals(target.above());
    }
    /** Visual packet emission only. Existing native hand swing is reused;
     * no custom model, held-item replacement or attack is invoked. */
    private static void emit(HunterEntity body,ServerLevel level,BlockPos target,Action action){
        var point=Vec3.atCenterOf(target);
        body.getLookControl().setLookAt(point.x,point.y,point.z,45F,35F);
        if(action!=Action.CHARGED&&action!=Action.INSPECT)body.swing(InteractionHand.MAIN_HAND,true);
        switch(action){
            case LOAD_CRYSTAL,CHARGED -> {
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK,point.x,point.y+.45,point.z,6,.22,.2,.22,.025);
                level.playSound(null,target,SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.BLOCKS,.35F,action==Action.CHARGED?1.25F:.85F);
            }
            case SHAPE -> {
                level.sendParticles(ParticleTypes.CRIT,point.x,point.y+.45,point.z,6,.18,.12,.18,.06);
                level.playSound(null,target,SoundEvents.ANVIL_USE,SoundSource.BLOCKS,.4F,1.05F);
            }
            case ASSEMBLE -> {
                level.sendParticles(ParticleTypes.ENCHANT,point.x,point.y+.45,point.z,5,.18,.18,.18,.025);
                level.playSound(null,target,SoundEvents.ANVIL_USE,SoundSource.BLOCKS,.22F,1.3F);
            }
            case INSPECT -> level.sendParticles(ParticleTypes.END_ROD,point.x,point.y+.55,point.z,3,.13,.12,.13,.01);
            case COLLECT -> level.playSound(null,target,SoundEvents.ITEM_PICKUP,SoundSource.BLOCKS,.25F,1.1F);
        }
    }
    public static void stopped(MinecraftServer server){ACTIVE.remove(server);}
    private WorkshopPresentation(){}
}
