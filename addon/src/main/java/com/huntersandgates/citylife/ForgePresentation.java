package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.solocraft.entity.HunterEntity;

/** Pure presentation of completed native crafting. No weapon equips, attacks,
 * navigation, extra drops, inventory changes or remote entity materialization. */
public final class ForgePresentation {
    private record Sequence(UUID owner,String facility,long next,int remaining){}
    private static final Map<HunterEntity,Sequence> ACTIVE=new WeakHashMap<>();
    private ForgePresentation(){}
    private static String workplace(HunterEntity body,SocietyHunterProfile smith){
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
        return f.id();
    }
    public static void begin(MinecraftServer server,HunterSocietySavedData data,SocietyHunterProfile smith){
        if(smith.presenceEntityId==null)return;
        if(!(server.overworld().getEntity(smith.presenceEntityId) instanceof HunterEntity body)
                ||HunterPresenceManager.profileFor(data,body)!=smith)return;
        String facility=workplace(body,smith);if(facility==null)return;
        ACTIVE.put(body,new Sequence(smith.hunterId,facility,server.overworld().getGameTime(),3));
    }
    public static void tick(HunterEntity body){
        var sequence=ACTIVE.get(body);if(sequence==null)return;
        if(com.huntersandgates.society.commerce.WorkshopPresentation.ownsActivity(body)){ACTIVE.remove(body);return;}
        if(!(body.level() instanceof ServerLevel level)){ACTIVE.remove(body);return;}
        var data=SocietyServices.nativeData(level.getServer());
        var smith=data.getHunterProfile(sequence.owner());
        if(smith==null||HunterPresenceManager.profileFor(data,body)!=smith||!sequence.facility().equals(workplace(body,smith))){
            ACTIVE.remove(body);return;
        }
        long now=level.getGameTime();if(now<sequence.next())return;
        body.swing(InteractionHand.MAIN_HAND,true);
        level.sendParticles(ParticleTypes.CRIT,body.getX(),body.getY()+1,body.getZ(),5,.2,.15,.2,.08);
        level.playSound(null,body.blockPosition(),SoundEvents.ANVIL_USE,SoundSource.BLOCKS,.35f,1.1f);
        if(sequence.remaining()<=1||now>Long.MAX_VALUE-12)ACTIVE.remove(body);
        else ACTIVE.put(body,new Sequence(sequence.owner(),sequence.facility(),now+12,sequence.remaining()-1));
    }
    public static void stopped(MinecraftServer server){ACTIVE.keySet().removeIf(body->body.level() instanceof ServerLevel level&&level.getServer()==server);}
}
