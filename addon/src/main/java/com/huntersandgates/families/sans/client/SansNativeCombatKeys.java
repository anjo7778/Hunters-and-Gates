package com.huntersandgates.families.sans.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

/** Optional manual inputs; original Epic Fight dodge/guard bindings are never replaced. */
final class SansNativeCombatKeys {
    private static final KeyMapping REFLEX=new KeyMapping("key.huntersgates.sans_reflex",GLFW.GLFW_KEY_UNKNOWN,"key.categories.huntersgates.sans");
    private static final KeyMapping REVERSAL=new KeyMapping("key.huntersgates.sans_reversal",GLFW.GLFW_KEY_UNKNOWN,"key.categories.huntersgates.sans");
    private static final KeyMapping MENU=new KeyMapping("key.huntersgates.sans_menu",GLFW.GLFW_KEY_UNKNOWN,"key.categories.huntersgates.sans");
    private static final KeyMapping CONTROL=key("control");
    private static final KeyMapping RELEASE=key("release");
    private static final String[] DIRECTIONS={"push","pull","left","right","up","down"};
    private static final KeyMapping[] DIRECTION_KEYS={key("forward"),key("back"),key("left"),key("right"),key("up"),key("down")};
    private static ClientPacketListener connection;
    private static ClientLevel level;
    private static boolean holding,controlled;
    private static int tick,nextImpulse;
    private SansNativeCombatKeys() {}
    private static KeyMapping key(String action){return new KeyMapping("key.huntersgates.soul_"+action,GLFW.GLFW_KEY_UNKNOWN,"key.categories.huntersgates.soul");}
    static void register(RegisterKeyMappingsEvent event){
        event.register(REFLEX);event.register(REVERSAL);event.register(MENU);event.register(CONTROL);event.register(RELEASE);
        for(var key:DIRECTION_KEYS)event.register(key);
    }
    private static boolean clicked(KeyMapping key){boolean clicked=false;while(key.consumeClick())clicked=true;return clicked;}
    private static boolean playable(){
        var mc=Minecraft.getInstance();return mc.player!=null&&mc.level!=null&&mc.screen==null&&mc.isWindowActive();
    }
    private static void release(){
        if(controlled&&connection!=null&&connection.getConnection().isConnected())
            connection.sendCommand("huntersans marionette release");
        holding=false;controlled=false;nextImpulse=tick;
    }
    static void logout(ClientPlayerNetworkEvent.LoggingOut event){release();connection=null;level=null;}
    /** Only the held input layer consumes ordinary movement. Native attack, guard,
     * animation and server control decisions remain untouched. */
    static void movement(MovementInputUpdateEvent event){
        if(event.getEntity()!=Minecraft.getInstance().player||!playable()||!CONTROL.isDown())return;
        var input=event.getInput();input.leftImpulse=0;input.forwardImpulse=0;
        input.up=false;input.down=false;input.left=false;input.right=false;input.jumping=false;input.shiftKeyDown=false;
    }
    static void tick(ClientTickEvent.Post event){
        tick++;
        boolean reflex=clicked(REFLEX),reversal=clicked(REVERSAL),released=clicked(RELEASE),menu=clicked(MENU);
        clicked(CONTROL);for(var key:DIRECTION_KEYS)clicked(key);
        var mc=Minecraft.getInstance();
        if(!playable()){
            release();if(mc.player==null){connection=null;level=null;}return;
        }
        if(connection!=mc.player.connection||level!=mc.level){release();connection=mc.player.connection;level=mc.level;}
        if(menu){connection.sendCommand("huntersans menu");return;}
        if(released){
            // Explicit Release also works when the link was opened by a command,
            // hotbar or controller before the modifier was pressed.
            if(!controlled)connection.sendCommand("huntersans marionette release");
            release();return;
        }
        boolean down=CONTROL.isDown();
        if(down&&!holding){
            connection.sendCommand("huntersans marionette view");controlled=true;nextImpulse=tick;
        }
        holding=down;
        if(down){
            if(tick%20==0)mc.player.displayClientMessage(Component.translatable("message.huntersgates.soul_control_inputs",RELEASE.getTranslatedKeyMessage()),true);
            int selected=-1;
            for(int i=0;i<DIRECTION_KEYS.length;i++)if(DIRECTION_KEYS[i].isDown()){
                if(selected!=-1){selected=-2;break;}selected=i;
            }
            // One current held direction per native response interval. Conflicting
            // directions do nothing; no old click is queued for later execution.
            if(selected>=0&&tick>=nextImpulse){connection.sendCommand("huntersans marionette "+DIRECTIONS[selected]);nextImpulse=tick+15;}
        }
        // One selected manual response per input frame. The server retains all
        // resource, qualification, current-action and native cooldown decisions.
        if(reflex)connection.sendCommand("huntersans reflex");
        else if(reversal)connection.sendCommand("huntersans reversal");
    }
}
