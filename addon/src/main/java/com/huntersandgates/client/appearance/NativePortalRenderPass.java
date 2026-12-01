package com.huntersandgates.client.appearance;

import java.lang.reflect.Method;
import net.neoforged.fml.ModList;

/**
 * Optional Iris public API. A native shadow render must never populate the
 * world-visible portal collector. No link-time dependency on Iris or Sodium.
 */
final class NativePortalRenderPass {
    private NativePortalRenderPass(){}
    private static final class Iris {
        static final boolean PRESENT=ModList.get().isLoaded("iris");
        static final Access ACCESS=load();
        record Access(Object api,Method shadow){}
        private static Access load(){
            if(!PRESENT)return null;
            try{
                var type=Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                Object api=type.getMethod("getInstance").invoke(null);
                var method=type.getMethod("isRenderingShadowPass");
                return api!=null&&method.getReturnType()==boolean.class?new Access(api,method):null;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return null;}
        }
    }
    static boolean world(){
        if(!Iris.PRESENT)return true;
        var access=Iris.ACCESS;
        if(access==null)return false;
        try{return !Boolean.TRUE.equals(access.shadow().invoke(access.api()));}
        catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return false;}
    }
    static String diagnostic(){
        return !Iris.PRESENT?"ordinary":Iris.ACCESS==null?"iris-api-unavailable":world()?"iris-world":"iris-shadow-or-unavailable";
    }
}
