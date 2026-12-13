package com.huntersandgates.test.client;

import com.huntersandgates.monarch.input.*;
import com.huntersandgates.monarch.input.client.MonarchInputClient;
import java.util.*;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/** Test-only bounded observations of actual input boundaries. Never dispatches
 * input, evaluates native admission, or changes an arbiter/session/clock. */
public final class SansOriginalInputTrace {
    private static final ArrayList<Map<String,Object>> client=new ArrayList<>(),server=new ArrayList<>();
    private static long clientOmitted,serverOmitted;
    private SansOriginalInputTrace(){}
    private static boolean selected(MonarchInputArbiter.Action action){return action==MonarchInputArbiter.Action.PRIMARY_CAST||action==MonarchInputArbiter.Action.UTILITY;}
    private static Object field(Object value,String name) throws ReflectiveOperationException {
        var f=value.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(value);
    }
    private static Object clientField(String name) throws ReflectiveOperationException {
        var f=MonarchInputClient.class.getDeclaredField(name);f.setAccessible(true);return f.get(null);
    }
    private static synchronized void append(boolean nativeSide,Map<String,Object> row){
        var rows=nativeSide?server:client;
        if(rows.size()==64){rows.remove(32);if(nativeSide)serverOmitted++;else clientOmitted++;}
        rows.add(Collections.unmodifiableMap(row));
    }
    private static boolean enabled(){return "true".equals(System.getenv("CI"))&&Boolean.getBoolean("huntersgates.sansRangedClient");}
    public static void update(Object arbiter,MonarchInputArbiter.Action action,boolean down,long tick,boolean allowed){
        if(!enabled()||!selected(action))return;
        try{
            if(clientField("arbiter")!=arbiter)return;
            var active=(Map<?,?>)field(arbiter,"active");
            if(!active.containsKey(action)||down&&allowed)return;
            capture(arbiter,"update",action,Map.of("original_down",down,"original_allowed",allowed,"original_update_tick",tick));
        }catch(ReflectiveOperationException failure){throw new IllegalStateException("Original input boundary API changed",failure);}
    }
    public static void cancel(Object arbiter){
        if(!enabled())return;
        try{
            if(clientField("arbiter")!=arbiter)return;
            var active=(Map<?,?>)field(arbiter,"active");
            if(active.keySet().stream().noneMatch(a->a instanceof MonarchInputArbiter.Action action&&selected(action)))return;
            capture(arbiter,"cancel",null,Map.of());
        }catch(ReflectiveOperationException failure){throw new IllegalStateException("Original cancellation API changed",failure);}
    }
    private static void capture(Object arbiter,String boundary,MonarchInputArbiter.Action action,Map<String,Object> extra) throws ReflectiveOperationException {
        var mc=Minecraft.getInstance();if(!mc.isSameThread()||mc.player==null||mc.level==null)return;
        var row=new LinkedHashMap<String,Object>();row.put("boundary",boundary);if(action!=null)row.put("action",action);
        row.putAll(extra);row.put("owner",mc.player.getUUID());row.put("body",System.identityHashCode(mc.player));row.put("body_tick",mc.player.tickCount);
        row.put("world",mc.level.dimension().location().toString());row.put("window_active",mc.isWindowActive());row.put("glfw_focused",GLFW.glfwGetWindowAttrib(mc.getWindow().getWindow(),GLFW.GLFW_FOCUSED));
        row.put("screen",mc.screen==null?"none":mc.screen.getClass().getName());row.put("overlay",mc.getOverlay()==null?"none":mc.getOverlay().getClass().getName());
        row.put("original_client_tick",clientField("tick"));row.put("original_client_sequence",clientField("sequence"));
        row.put("original_arbiter_last_tick",field(arbiter,"lastTick"));row.put("original_arbiter_sequence",field(arbiter,"sequence"));
        var state=(MonarchControlStatePacket.State)clientField("state");if(state!=null){row.put("original_session",state.session());row.put("original_status",state.status());}
        var held=new ArrayList<Map<String,Object>>();
        for(var entry:((Map<?,?>)field(arbiter,"active")).entrySet())if(entry.getKey() instanceof MonarchInputArbiter.Action a&&selected(a)){
            var p=entry.getValue();var h=new LinkedHashMap<String,Object>();h.put("action",a);
            for(String name:List.of("id","started","heartbeat","expanded","cancelled"))h.put(name,field(p,name));held.add(h);
        }
        row.put("original_active_presses",held);row.put("original_stack",StackWalker.getInstance().walk(frames->frames.limit(14).map(StackWalker.StackFrame::toString).toList()));append(false,row);
    }
    public static void receive(Object session,MonarchInputCommand input,long tick,boolean accepted){
        if(!enabled()||input==null||!selected(input.action()))return;
        var mc=Minecraft.getInstance();var nativeServer=mc.getSingleplayerServer();if(nativeServer==null||!nativeServer.isSameThread())return;
        try{
            var hosts=MonarchInputHost.class.getDeclaredField("ACTIVE");hosts.setAccessible(true);
            for(var entry:((Map<?,?>)hosts.get(null)).entrySet()){
                var host=entry.getValue();if(field(host,"input")!=session)continue;
                var p=(net.minecraft.server.level.ServerPlayer)entry.getKey();if(nativeServer.getPlayerList().getPlayer(p.getUUID())!=p)return;
                var row=new LinkedHashMap<String,Object>();row.put("boundary","original_session_return");row.put("owner",p.getUUID());row.put("body",System.identityHashCode(p));
                row.put("native_tick",tick);row.put("body_tick",p.tickCount);row.put("world",p.level().dimension().location().toString());row.put("command",input);row.put("accepted",accepted);
                for(String name:List.of("sequence","highestGesture","retired","lastTick","messageTick","messages"))row.put(name,field(session,name));
                if(input.action()==MonarchInputArbiter.Action.PRIMARY_CAST){
                    // Only read the existing host's observations. Calling
                    // current() would create or retire gameplay state here.
                    var active=com.huntersandgates.families.sans.ranged.RangedCombatRuntime.class.getDeclaredField("ACTIVE");
                    active.setAccessible(true);
                    var runtime=((Map<?,?>)active.get(null)).get(p);
                    row.put("existing_ranged_runtime",runtime!=null);
                    if(runtime!=null){
                        var preparation=field(runtime,"lastGasterPreparation");
                        if(preparation!=null)row.put("latest_actual_gaster_preparation",preparation);
                    }
                    var notices=com.huntersandgates.families.sans.ranged.RangedPlayerControls.class.getDeclaredField("NOTICES");
                    notices.setAccessible(true);
                    var notice=((Map<?,?>)notices.get(null)).get(p);
                    if(notice!=null)row.put("latest_actual_control_notice",Map.of("tick",field(notice,"tick"),"reason",field(notice,"reason")));
                    row.put("actual_server_position",p.position());row.put("actual_server_look",p.getLookAngle());
                }
                row.put("original_active_actions",List.copyOf(((Map<?,?>)field(session,"active")).keySet()));
                row.put("gesture_finished",((Set<?>)field(session,"finished")).contains(input.gesture()));row.put("original_inventory_menu",p.containerMenu==p.inventoryMenu);append(true,row);return;
            }
        }catch(ReflectiveOperationException failure){throw new IllegalStateException("Original session return API changed",failure);}
    }
    public static synchronized Map<String,Object> snapshot(){return Map.of("client",List.copyOf(client),"server",List.copyOf(server),"client_omitted",clientOmitted,"server_omitted",serverOmitted);}
}
