package com.huntersandgates.test.client;

import java.lang.reflect.Method;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;

/** Test-only use of the actual pinned native System manager and render call sites. */
public final class NativeSlsWindowSmoke {
    private static final String MANAGER="com.nexs.sls.client.hud.SystemHudManager";
    private static final String SKILLS="com.nexs.sls.client.hud.SkillsWindow";
    private static final String PREFIX="huntersgates:textures/appearance/skills/";
    private static final Set<String> EXPECTED=Set.of(PREFIX+"bone_barrage.png",
            PREFIX+"shortcut.png",PREFIX+"gaster_blaster.png");
    private static final Set<String> drawn=new LinkedHashSet<>();
    private static final StackWalker WALKER=StackWalker.getInstance();
    private static boolean armed;
    private final Minecraft mc;
    private Object manager;
    private Class<?> managerType,skillsType;
    NativeSlsWindowSmoke(Minecraft mc){this.mc=mc;}
    private Object manager(){
        if(manager!=null)return manager;
        try{
            managerType=Class.forName(MANAGER);
            skillsType=Class.forName(SKILLS);
            manager=managerType.getMethod("get").invoke(null);
            return manager;
        }catch(ReflectiveOperationException error){throw new IllegalStateException("Native System manager unavailable",error);}
    }
    private Object invoke(String method,Class<?>[] types,Object... args){
        Object instance=manager();
        try{return managerType.getMethod(method,types).invoke(instance,args);}
        catch(ReflectiveOperationException error){throw new IllegalStateException("Native System manager call failed: "+method,error);}
    }
    public boolean allowed(){
        return Boolean.TRUE.equals(invoke("canUseSystem",new Class<?>[]{LocalPlayer.class},mc.player));
    }
    private Object openWindow(){
        manager();
        return invoke("findOpenWindow",new Class<?>[]{Class.class},skillsType);
    }
    public void open(){
        if(!allowed())throw new IllegalStateException("Native System eligibility is absent");
        invoke("closeAllWindows",new Class<?>[0]);
        drawn.clear();armed=true;
        invoke("openSkillsFromSlrPanel",new Class<?>[]{LocalPlayer.class},mc.player);
    }
    public boolean ready(){
        return armed&&openWindow()!=null&&Boolean.TRUE.equals(invoke("shouldRender",new Class<?>[0]))
                &&drawn.containsAll(EXPECTED);
    }
    public Map<String,Object> captureEvidence(){
        if(!ready())throw new IllegalStateException("Native equipped window has not drawn all three original Sans skill textures");
        return Map.of("window",SKILLS,"renderer_textures",drawn.stream().sorted().toList(),"native_access",allowed());
    }
    public void close(){
        armed=false;
        invoke("close",new Class<?>[0]);
        invoke("closeAllWindows",new Class<?>[0]);
    }
    public boolean closed(){return openWindow()==null;}
    /** Called only by a client-test Mixin at the native texture-quad submission. */
    public static void observe(ResourceLocation texture){
        if(!armed||texture==null||!EXPECTED.contains(texture.toString()))return;
        if(WALKER.walk(frames->frames.anyMatch(f->f.getClassName().equals(SKILLS)&&f.getMethodName().equals("render"))))
            drawn.add(texture.toString());
    }
}
