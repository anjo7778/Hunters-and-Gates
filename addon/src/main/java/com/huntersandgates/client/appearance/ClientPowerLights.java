package com.huntersandgates.client.appearance;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.appearance.PowerLightBudget;
import com.huntersandgates.appearance.PowerLightBudget.Key;
import com.huntersandgates.appearance.PowerLightBudget.Light;
import com.huntersandgates.appearance.PowerLightBudget.Point;
import com.huntersandgates.appearance.SansAppearance;
import com.huntersandgates.appearance.VisualQuality;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.entity.PowerEffectEntity;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

/** Session-only opt-in real point lights, sourced from already synchronized effects. */
@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.GAME,value=Dist.CLIENT)
public final class ClientPowerLights {
    private static boolean enabled;
    private static VeilPowerLightBackend backend;
    private static ClientLevel level;
    private static Object renderer;
    private static final Map<Key,VeilPowerLightBackend.Owned> handles=new HashMap<>();
    // Avoid dirtying unchanged native light buffers on every client tick.
    // Moving sources, fades, new palettes and recreated handles still update.
    private static final Map<Key,Light> submitted=new HashMap<>();
    private ClientPowerLights(){}

    /** Read-only diagnostic for the currently bound native backend. */
    public static boolean isEnabled(){return enabled;}
    public static int validHandleCount(){
        if(backend==null)return handles.isEmpty()?0:-1;
        try{
            int count=0;
            for(var handle:handles.values())if(backend.isValid(handle))count++;
            return count;
        }catch(ReflectiveOperationException|LinkageError|RuntimeException error){return -1;}
    }

    public static String status(){
        return enabled?"Experimental Veil power lights on ("+handles.size()+" allocated).":
                "Power lights off. "+VeilPowerLightBackend.incompatibility();
    }
    /** Does not install any dependency or change the user's stored configuration. */
    public static String set(boolean on){
        if(!on){enabled=false;clear();backend=null;return status();}
        String blocked=VeilPowerLightBackend.incompatibility();
        if(!blocked.isEmpty())return blocked;
        try{
            if(backend==null)backend=new VeilPowerLightBackend();
            enabled=true;
            return status();
        }catch(ReflectiveOperationException|LinkageError error){
            enabled=false;clear();backend=null;
            LogUtils.getLogger().warn("Hunters & Gates: Veil light API unavailable",error);
            return "The reviewed Veil light API could not be bound. Power lights remain off.";
        }
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){
        enabled=false;clear();backend=null;
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();
        if(!enabled||backend==null||mc.level==null||mc.player==null){
            if(!handles.isEmpty())clear();
            return;
        }
        try{
            Object current=backend.currentRenderer();
            if(mc.level!=level||current!=renderer){clear();level=mc.level;renderer=current;}
            if(current==null)return;
            var quality=ClientVisualSettings.quality();
            if(PowerLightBudget.limit(quality)==0){clearHandles();return;}
            var wanted=PowerLightBudget.select(collect(mc.level,quality),point(mc.player.position()),quality);
            var keys=new HashSet<Key>();
            for(var value:wanted)keys.add(value.key());
            // Remove before allocating so the budget also applies during transitions.
            var iterator=handles.entrySet().iterator();
            while(iterator.hasNext()){
                var entry=iterator.next();
                if(!keys.contains(entry.getKey())||!backend.isValid(entry.getValue())){
                    backend.release(entry.getValue());submitted.remove(entry.getKey());iterator.remove();
                }
            }
            for(var value:wanted){
                var handle=handles.get(value.key());
                if(handle==null){
                    handle=backend.create(current,value);
                    if(!backend.isValid(handle)){backend.release(handle);throw new IllegalStateException("Veil returned an invalid light handle");}
                    handles.put(value.key(),handle);
                    submitted.put(value.key(),value);
                }else if(!value.equals(submitted.get(value.key()))){
                    backend.update(handle,value);
                    submitted.put(value.key(),value);
                }
            }
        }catch(ReflectiveOperationException|LinkageError|RuntimeException error){
            LogUtils.getLogger().warn("Hunters & Gates: disabling optional light backend",error);
            enabled=false;clear();backend=null;
        }
    }
    private static List<Light> collect(ClientLevel world,VisualQuality quality){
        var lights=new ArrayList<Light>();
        for(var entity:world.entitiesForRendering()){
            if(entity.isRemoved())continue;
            if(entity instanceof PowerConstructEntity construct){
                var appearance=construct.visualAppearance();
                float intensity=(float)appearance.intensity();
                if(construct.kind()==PowerConstructEntity.BLASTER){
                    Vec3 start=construct.position();
                    if(construct.beamLength()>0){
                        Vec3 end=start.add(construct.visualDirection().scale(construct.beamLength()));
                        lights.addAll(PowerLightBudget.beam(entity.getUUID(),point(start),point(end),
                                appearance.rgb(SansAppearance.Channel.BEAM_GLOW),intensity,quality));
                    }else if(construct.visualAge()<construct.visualChargeTicks()){
                        add(lights,entity.getUUID(),0,start,appearance.rgb(SansAppearance.Channel.CHARGE),
                                4f,.65f*intensity,2);
                    }
                }else if(construct.kind()==PowerConstructEntity.BONE){
                    add(lights,entity.getUUID(),0,entity.position(),
                            appearance.rgb(SansAppearance.Channel.BONE_GLOW),2.5f,.40f*intensity,1);
                }
            }else if(entity instanceof PowerEffectEntity effect&&effect.style()==PowerEffectEntity.SHORTCUT){
                if(effect.lifetime()<=0||effect.age()>=effect.lifetime())continue;
                int color=effect.soulArgb();
                float intensity=((color>>>24)&255)/255f;
                float fade=(float)Math.sin(Math.PI*effect.age()/effect.lifetime());
                add(lights,entity.getUUID(),0,entity.position(),color&0xFFFFFF,3.5f,intensity*fade,2);
                add(lights,entity.getUUID(),1,entity.position().add(effect.end()),color&0xFFFFFF,3.5f,intensity*fade,2);
            }
        }
        return lights;
    }
    private static Point point(Vec3 p){return new Point(p.x,p.y,p.z);}
    private static void add(List<Light> list,java.util.UUID id,int slot,Vec3 p,int rgb,float radius,float brightness,int priority){
        var light=new Light(new Key(id,slot),point(p),rgb,radius,brightness,priority);
        if(light.valid())list.add(light);
    }
    private static void clearHandles(){
        if(backend!=null)for(var owned:handles.values()){
            try{backend.release(owned);}catch(ReflectiveOperationException|LinkageError|RuntimeException error){
                LogUtils.getLogger().warn("Hunters & Gates: could not release optional light handle",error);
            }
        }
        handles.clear();
        submitted.clear();
    }
    private static void clear(){clearHandles();level=null;renderer=null;}
}
