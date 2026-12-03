package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.solocraft.entity.HunterEntity;

/** Pure presentation of completed native crafting. No weapon equips, attacks,
 * navigation, extra drops, inventory changes or remote entity materialization. */
public final class ForgePresentation {
    private static final double REACH_SQUARED=3.5*3.5;
    private record Sequence(UUID owner,String facility,BlockPos anvil,long next,int remaining){}
    private static final Map<HunterEntity,Sequence> ACTIVE=new WeakHashMap<>();
    private ForgePresentation(){}
    private static InfrastructurePlan.Facility workplace(HunterEntity body,SocietyHunterProfile smith){
        if(!(body.level() instanceof ServerLevel level)||level!=level.getServer().overworld()||!body.isAlive()
                ||body.isRemoved()||body.isPassenger()||body.getTarget()!=null||!level.hasChunkAt(body.blockPosition())
                ||smith.status!=HunterLifeStatus.ACTIVE||smith.retirementRequested||smith.injuryDaysRemaining>0||!smith.isOperationallyIdle())return null;
        var services=SocietyServices.state(level.getServer());
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(services==null||plan==null||!plan.fingerprint().equals(services.cityLife().infrastructureFingerprint()))return null;
        var life=services.life().person(smith.hunterId);
        if(life==null||!life.active()||life.dead()||life.career()!=LifeState.Career.BLACKSMITH)return null;
        var f=plan.at(body.getBlockX(),body.getBlockY(),body.getBlockZ()).orElse(null);
        if(f==null||!f.kind().name().equals("WORKSHOP")||!f.usableBounds().contains(body.position())
                ||f.countryId()!=life.country()||!InfrastructureServer.isReady(level,f.id())
                ||services.cityLife().business(f.id())==null||services.cityLife().property(f.id())==null)return null;
        return f;
    }
    /** A bounded scan of existing loaded chunk data only. Never generate a
     * workstation or inspect a neighboring facility to play an animation. */
    private static boolean reachableAnvil(ServerLevel level,HunterEntity body,InfrastructurePlan.Facility facility,BlockPos pos){
        Vec3 center=Vec3.atCenterOf(pos);
        if(!facility.usableBounds().contains(center)||body.getEyePosition().distanceToSqr(center)>REACH_SQUARED)return false;
        var chunk=level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        if(chunk==null)return false;
        var block=chunk.getBlockState(pos);
        return block.is(Blocks.ANVIL)||block.is(Blocks.CHIPPED_ANVIL)||block.is(Blocks.DAMAGED_ANVIL);
    }
    private static BlockPos nearestAnvil(ServerLevel level,HunterEntity body,InfrastructurePlan.Facility facility){
        BlockPos origin=body.blockPosition(),best=null;
        double distance=Double.POSITIVE_INFINITY;
        for(BlockPos pos:BlockPos.betweenClosed(origin.offset(-3,-1,-3),origin.offset(3,2,3))){
            if(!reachableAnvil(level,body,facility,pos))continue;
            double candidate=body.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos));
            if(candidate<distance){best=pos.immutable();distance=candidate;}
        }
        return best;
    }
    public static void begin(MinecraftServer server,HunterSocietySavedData data,SocietyHunterProfile smith){
        if(smith.presenceEntityId==null)return;
        if(!(server.overworld().getEntity(smith.presenceEntityId) instanceof HunterEntity body)
                ||HunterPresenceManager.profileFor(data,body)!=smith)return;
        var facility=workplace(body,smith);if(facility==null)return;
        var anvil=nearestAnvil(server.overworld(),body,facility);
        ACTIVE.put(body,new Sequence(smith.hunterId,facility.id(),anvil,server.overworld().getGameTime(),3));
    }
    public static void tick(HunterEntity body){
        var sequence=ACTIVE.get(body);if(sequence==null)return;
        if(!(body.level() instanceof ServerLevel level)){ACTIVE.remove(body);return;}
        var data=SocietyServices.nativeData(level.getServer());
        var smith=data.getHunterProfile(sequence.owner());
        var facility=smith==null||HunterPresenceManager.profileFor(data,body)!=smith?null:workplace(body,smith);
        if(facility==null||!sequence.facility().equals(facility.id())
                ||sequence.anvil()!=null&&!reachableAnvil(level,body,facility,sequence.anvil())){
            ACTIVE.remove(body);return;
        }
        long now=level.getGameTime();if(now<sequence.next())return;
        Vec3 spark=body.position().add(0,1,0);BlockPos sound=body.blockPosition();
        if(sequence.anvil()!=null){
            // Native look controller only; no navigation, forced movement, held
            // hammer replacement or combat animation is introduced.
            Vec3 target=Vec3.atCenterOf(sequence.anvil());
            body.getLookControl().setLookAt(target.x,target.y,target.z,30f,30f);
            spark=target.add(0,.55,0);sound=sequence.anvil();
        }
        body.swing(InteractionHand.MAIN_HAND,true);
        level.sendParticles(ParticleTypes.CRIT,spark.x,spark.y,spark.z,5,.2,.15,.2,.08);
        level.playSound(null,sound,SoundEvents.ANVIL_USE,SoundSource.BLOCKS,.35f,1.1f);
        if(sequence.remaining()<=1||now>Long.MAX_VALUE-12)ACTIVE.remove(body);
        else ACTIVE.put(body,new Sequence(sequence.owner(),sequence.facility(),sequence.anvil(),now+12,sequence.remaining()-1));
    }
    public static void stopped(MinecraftServer server){ACTIVE.keySet().removeIf(body->body.level() instanceof ServerLevel level&&level.getServer()==server);}
}
