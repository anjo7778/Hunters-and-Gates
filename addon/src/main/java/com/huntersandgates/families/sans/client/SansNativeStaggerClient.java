package com.huntersandgates.families.sans.client;

import com.huntersandgates.families.sans.SansNativeStagger;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import yesman.epicfight.api.animation.AnimationPlayer;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

/** Server-authored playback for the exact native hit animation, including its link. */
final class SansNativeStaggerClient {
    private static final class Active {
        final ResourceLocation animation;final long start;AnimationPlayer player;
        Active(ResourceLocation animation,long start){this.animation=animation;this.start=start;}
    }
    private static final WeakHashMap<LivingEntity,Active> ACTIVE=new WeakHashMap<>();
    private SansNativeStaggerClient() {}
    static void install(){SansNativeStagger.installClient(SansNativeStaggerClient::receive,SansNativeStaggerClient::rate);}
    private static void receive(SansNativeStagger.Sync packet){
        var level=Minecraft.getInstance().level;if(level==null)return;
        var entity=level.getEntity(packet.entityId());
        if(entity instanceof LivingEntity living&&entity.getUUID().equals(packet.owner()))
            ACTIVE.put(living,new Active(packet.animation(),level.getGameTime()));
    }
    private static float rate(LivingEntityPatch<?> patch,AnimationPlayer player){
        var entity=patch.getOriginal();var active=ACTIVE.get(entity);if(active==null)return 1;
        long now=entity.level().getGameTime();
        if(!entity.isAlive()||entity.isRemoved()||now>=active.start+200){ACTIVE.remove(entity);return 1;}
        if(active.player!=null&&active.player!=player)return 1;
        var real=player.getRealAnimation();
        if(real==null||!active.animation.equals(real.registryName())){
            if(active.player==player||now>active.start+2)ACTIVE.remove(entity);return 1;
        }
        active.player=player;return 1/.85f;
    }
}
