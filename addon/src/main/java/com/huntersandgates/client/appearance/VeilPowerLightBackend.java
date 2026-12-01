package com.huntersandgates.client.appearance;

import com.huntersandgates.appearance.PowerLightBudget.Light;
import java.lang.reflect.Method;
import net.neoforged.fml.ModList;

/**
 * Optional client-only bridge to Veil 4.5.2's documented point-light API.
 * No optional mod types are linked by the base addon.
 * The current pinned Iris/Sodium stack is deliberately excluded.
 */
final class VeilPowerLightBackend {
    private static final String ROOT="foundry.veil.api.client.render.";
    private final Method renderer,getLightRenderer,addLight,position,radius,brightness,color,occlusion,valid,free,dirty;
    private final Class<?> point;

    static String incompatibility(){
        if(!ModList.get().isLoaded("veil"))return "Veil 4.5.2 is not installed.";
        String version=ModList.get().getModContainerById("veil").orElseThrow().getModInfo().getVersion().toString();
        if(!"4.5.2".equals(version))return "Unreviewed Veil version: "+version;
        if(ModList.get().isLoaded("iris")||ModList.get().isLoaded("sodium")||ModList.get().isLoaded("oculus"))
            return "This candidate is only for the isolated shader-free Veil profile.";
        return "";
    }
    VeilPowerLightBackend()throws ReflectiveOperationException{
        var system=Class.forName(ROOT+"VeilRenderSystem");
        var rendererClass=Class.forName(ROOT+"VeilRenderer");
        var base=Class.forName(ROOT+"light.data.LightData");
        point=Class.forName(ROOT+"light.data.PointLightData");
        var rendererType=Class.forName(ROOT+"light.renderer.LightRenderer");
        var handle=Class.forName(ROOT+"light.renderer.LightRenderHandle");
        renderer=system.getMethod("renderer");
        getLightRenderer=rendererClass.getMethod("getLightRenderer");
        addLight=rendererType.getMethod("addLight",base);
        position=point.getMethod("setPosition",double.class,double.class,double.class);
        radius=point.getMethod("setRadius",float.class);
        brightness=point.getMethod("setBrightness",float.class);
        color=point.getMethod("setColor",float.class,float.class,float.class);
        occlusion=point.getMethod("setOcclusionEnabled",boolean.class);
        valid=handle.getMethod("isValid");
        free=handle.getMethod("free");
        dirty=handle.getMethod("markDirty");
    }
    Object currentRenderer()throws ReflectiveOperationException{
        Object instance=renderer.invoke(null);
        return instance==null?null:getLightRenderer.invoke(instance);
    }
    record Owned(Object handle,Object data){}
    Owned create(Object current,Light value)throws ReflectiveOperationException{
        Object data=point.getConstructor().newInstance();
        occlusion.invoke(data,true);
        write(data,value);
        return new Owned(addLight.invoke(current,data),data);
    }
    boolean isValid(Owned owned)throws ReflectiveOperationException{
        return owned!=null&&owned.handle()!=null&&Boolean.TRUE.equals(valid.invoke(owned.handle()));
    }
    void update(Owned owned,Light value)throws ReflectiveOperationException{
        write(owned.data(),value);
        dirty.invoke(owned.handle());
    }
    void release(Owned owned)throws ReflectiveOperationException{
        if(isValid(owned))free.invoke(owned.handle());
    }
    private void write(Object data,Light value)throws ReflectiveOperationException{
        var p=value.position();
        position.invoke(data,p.x(),p.y(),p.z());
        radius.invoke(data,value.radius());
        brightness.invoke(data,value.brightness());
        int rgb=value.rgb();
        color.invoke(data,((rgb>>16)&255)/255f,((rgb>>8)&255)/255f,(rgb&255)/255f);
    }
}
