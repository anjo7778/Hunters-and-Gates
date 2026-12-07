package com.huntersandgates.test.client;
import com.huntersandgates.integration.system.PinnedSystemRoute;
import com.huntersandgates.integration.system.SystemRouteOrder;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ScreenEvent;

/** Real loaded annotation and native key; never directly opens a new window. */
final class NativeSystemRouteOrderProbe{
    private final Minecraft mc;private final Map<String,Object> evidence=new LinkedHashMap<>();
    NativeSystemRouteOrderProbe(Minecraft mc){this.mc=mc;}
    static boolean requested(){return Boolean.getBoolean("huntersgates.slrSystemOrderTrial");}
    private static Path archive(String id){
        var file=ModList.get().getModFileById(id);
        if(file==null)throw new IllegalStateException("Missing native route dependency: "+id);
        return file.getFile().getFilePath();
    }
    private static SubscribeEvent annotation(String owner,String name)throws Exception{
        var type=Class.forName(owner.replace('/','.'),false,NativeSystemRouteOrderProbe.class.getClassLoader());
        var methods=Arrays.stream(type.getDeclaredMethods()).filter(m->m.getName().equals(name)&&m.getReturnType()==void.class
                &&Arrays.equals(m.getParameterTypes(),new Class<?>[]{ScreenEvent.Opening.class})).toList();
        if(methods.size()!=1)throw new IllegalStateException("Actual native handler missing: "+owner);
        var a=methods.getFirst().getAnnotation(SubscribeEvent.class);
        if(a==null||a.receiveCanceled())throw new IllegalStateException("Actual native annotation differs");
        return a;
    }
    void verifyOrder(){
        try{
            var p=PinnedSystemRoute.inspect(archive("sololeveling"),archive("sls"),archive("slrdungeons"));
            var s=annotation(SystemRouteOrder.SLS,p.sls().name());var d=annotation(SystemRouteOrder.DUNGEONS,p.dungeon().name());
            if(!s.priority().name().equals(p.sls().priority())||!d.priority().name().equals(p.replacement()))
                throw new IllegalStateException("Loaded subscriber order differs from the plan");
            evidence.put("sls_handler",p.sls().name());evidence.put("dungeon_handler",p.dungeon().name());
            evidence.put("original_priority",p.sls().priority());evidence.put("sls_priority",s.priority().name());
            evidence.put("dungeon_priority",d.priority().name());evidence.put("receive_canceled",false);
        }catch(Exception failure){throw new IllegalStateException("Exact native System order not established",failure);}
    }
    boolean statusOpen(){
        if(mc.player==null)return false;
        try{
            var manager=Class.forName("com.nexs.sls.client.hud.SystemHudManager").getMethod("get").invoke(null);
            var type=manager.getClass();
            return Boolean.TRUE.equals(type.getMethod("canUseSystem",LocalPlayer.class).invoke(manager,mc.player))
                    &&type.getMethod("findOpenWindow",Class.class).invoke(manager,Class.forName("com.nexs.sls.client.hud.StatusWindow"))!=null
                    &&Boolean.TRUE.equals(type.getMethod("shouldRender").invoke(manager))
                    &&(mc.screen==null||!mc.screen.getClass().getName().equals("fr.saruki.slrdungeons.client.status.StatusScreen"));
        }catch(ReflectiveOperationException failure){throw new IllegalStateException("Native status observation unavailable",failure);}
    }
    void verifyClosedBeforeInput(){
        if(mc.screen!=null||statusOpen())throw new IllegalStateException("Status window already open before native input");
        evidence.put("closed_before_key",true);
    }
    void recordKeyOutcome(String name){
        if(!"key.sololeveling.open_panel".equals(name)||!statusOpen()||!Boolean.TRUE.equals(evidence.get("closed_before_key")))
            throw new IllegalStateException("Native panel key did not open the original SLS status window");
        evidence.put("native_key",name);evidence.put("window","com.nexs.sls.client.hud.StatusWindow");
        evidence.put("native_eligibility",true);evidence.put("post_architect_unlock_proven",false);
        evidence.put("scope","loaded-annotation-and-native-key-eligible-fixture");
    }
    Map<String,Object> evidence(){return Map.copyOf(evidence);}
}
