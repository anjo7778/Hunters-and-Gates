package com.huntersandgates.families.sans.client;

import com.huntersandgates.families.sans.SansCastNetwork;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A six-tick shoulder slip and light settling beat. Feet stay at the real
 * destination. No interpolation of gameplay position, aim or camera. */
public final class SoulEvasionClient {
    private SoulEvasionClient(){}
    private record Cue(long start,float x,float z){}
    private static final WeakHashMap<Player,Cue> cues=new WeakHashMap<>();
    private static long clock;
    private static final DustParticleOptions GLINT=new DustParticleOptions(new Vector3f(.13f,.84f,1),.65f);
    public record Draw(int body,float age,float lean,float x,float z){}
    private static Draw last;
    public static Draw lastDraw(){return last;}
    static void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();
        if(mc.level==null){cues.clear();last=null;return;}
        if(mc.isPaused())return;
        ++clock;
        cues.entrySet().removeIf(e->clock-e.getValue().start()>=6||!available(e.getKey()));
    }
    private static boolean available(Player p){
        return p!=null&&p.level()==Minecraft.getInstance().level&&p.isAlive()&&!p.isRemoved()
                &&!p.isPassenger()&&!p.isFallFlying()&&!p.isSwimming()&&!p.isSleeping()&&p.hurtTime==0;
    }
    static void receive(SansCastNetwork.Slip cue){
        var mc=Minecraft.getInstance();
        if(mc.level==null||!(mc.level.getEntity(cue.entity()) instanceof Player p)
                ||p!=mc.player||!p.getUUID().equals(cue.actor())||!available(p)||p.isInvisible())return;
        cues.clear();
        cues.put(p,new Cue(clock,cue.x(),cue.z()));
        last=null;
        for(int i=0;i<7;i++){
            double along=.19+i*.143;
            mc.level.addParticle(GLINT,p.getX()-along*cue.x(),p.getY()+.42+(i*3%7)*.14,p.getZ()-along*cue.z(),
                    -.025*cue.x(),.003,-.025*cue.z());
        }
    }
    public static boolean apply(Entity body,float partial,PoseStack pose){
        if(!(body instanceof Player p)||p!=Minecraft.getInstance().player)return false;
        var cue=cues.get(p);
        if(cue==null||!available(p)||!Float.isFinite(partial))return false;
        float age=clock-cue.start()+Math.clamp(partial,0f,1f);
        if(age>=6)return false;
        // Torso trails the leading foot, catches up and settles slightly
        // beyond center. Each fresh step replaces the previous visual.
        float lean=-.225f*(float)Math.cos(age*.76)*(1-age/6);
        pose.pushPose();
        pose.translate(0,-.045f*Math.abs(lean)/.225f,0);
        pose.mulPose(new Quaternionf().rotationAxis(lean,cue.z(),0,-cue.x()));
        if(Boolean.getBoolean("huntersgates.sansRangedClient"))
            last=new Draw(p.getId(),age,lean,cue.x(),cue.z());
        return true;
    }
}
