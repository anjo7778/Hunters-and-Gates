package com.huntersandgates.monarch.input.client;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.families.sans.ranged.*;
import com.huntersandgates.monarch.input.*;
import com.huntersandgates.monarch.input.MonarchInputArbiter.*;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Native client intent owner. Network state displays choices only; the
 * native server revalidates every session, revision, skill and paid action. */
@EventBusSubscriber(modid=HuntersGates.ID,value=Dist.CLIENT)
public final class MonarchInputClient {
    private static MonarchControlStatePacket.State state;
    private static RangedPreferences preferences;
    private static ClientPacketListener connection;
    private static MonarchInputArbiter arbiter=new MonarchInputArbiter(MonarchInputClient::intent,MonarchInputClient::nextSequence);
    private static MonarchWheelScreen wheel;
    private static Action wheelAction;
    private static long tick,sequence;
    private MonarchInputClient(){}
    static void receive(MonarchControlStatePacket.State next){
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.getConnection()==null||!mc.player.getUUID().equals(next.owner())||!next.family().equals("sans"))return;
        boolean replaced=state==null||connection!=mc.getConnection()||!state.session().equals(next.session());
        if(replaced){cancel();connection=mc.getConnection();sequence=0;arbiter=new MonarchInputArbiter(MonarchInputClient::intent,MonarchInputClient::nextSequence);}
        state=next;preferences=null;
        if(next.status()==MonarchControlStatePacket.Status.READY)try{preferences=RangedPreferences.decode(TagParser.parseTag(next.settings())).orElse(null);}
        catch(com.mojang.brigadier.exceptions.CommandSyntaxException invalid){preferences=null;}
        if(preferences==null)cancel();
    }
    private static boolean current(){
        var mc=Minecraft.getInstance();return state!=null&&preferences!=null&&state.status()==MonarchControlStatePacket.Status.READY
                &&mc.getConnection()==connection&&mc.player!=null&&mc.player.isAlive()&&mc.player.getUUID().equals(state.owner())
                &&mc.level!=null&&!mc.player.isSpectator();
    }
    static void openSettings(UUID session){
        var mc=Minecraft.getInstance();if(!current()||!state.session().equals(session)||mc.screen!=null&&!(mc.screen instanceof RangedSettingsScreen))return;
        cancel();mc.setScreen(new RangedSettingsScreen(session));
    }
    static Optional<RangedPreferences> settings(UUID session){return current()&&state.session().equals(session)?Optional.of(preferences):Optional.empty();}
    public static boolean motionSession(UUID nonce,UUID owner){return hudSession(nonce,owner);}
    public static boolean motionEpoch(UUID nonce,UUID owner){
        var mc=Minecraft.getInstance();return state!=null&&connection==mc.getConnection()&&mc.player!=null
                &&mc.player.getUUID().equals(owner)&&state.owner().equals(owner)&&state.session().equals(nonce);
    }
    static boolean hudSession(UUID nonce,UUID owner){return current()&&state.session().equals(nonce)&&state.owner().equals(owner);}
    static boolean edit(UUID session,int field,long value){
        if(!current()||!state.session().equals(session)||!channel(MonarchControlPacket.Choice.TYPE.id())||!channel(MonarchControlPacket.Input.TYPE.id()))return false;
        final Action action;
        try{
            if(field>=6){var setting=RangedManualFields.fromWire(field);setting.apply(preferences,value);action=setting.action;}
            else{if(field<0)return false;var setting=RangedWheelFields.values()[field];setting.apply(preferences,value);action=setting.action;}
        }catch(IllegalArgumentException invalid){return false;}
        if((state.editableFields()&(1<<RangedWheelFields.forAction(action).ordinal()))==0)return false;
        var original=preferences;long gesture=nextSequence();
        PacketDistributor.sendToServer(new MonarchControlPacket.Input(session,gesture,action.position,Kind.OPEN_WHEEL.ordinal(),gesture));
        PacketDistributor.sendToServer(new MonarchControlPacket.Choice(session,nextSequence(),action.position,gesture,original.revision(),field,value));return true;
    }
    private static boolean channel(net.minecraft.resources.ResourceLocation id){return connection!=null&&connection.hasChannel(id);}
    private static long nextSequence(){if(sequence==Long.MAX_VALUE)throw new IllegalStateException("Native input sequence exhausted");return ++sequence;}
    private static void send(Intent intent){
        if(state==null||!channel(MonarchControlPacket.Input.TYPE.id()))return;
        PacketDistributor.sendToServer(new MonarchControlPacket.Input(state.session(),nextSequence(),intent.action().position,intent.kind().ordinal(),intent.gesture()));
    }
    private static void intent(Intent intent){
        // Screens own wheel completion. An arbiter release can never also
        // produce a tap or a second settings message.
        if(intent.kind()==Kind.SAVE_WHEEL&&wheel!=null&&wheelAction==intent.action())return;
        send(intent);
        if(intent.kind()==Kind.OPEN_WHEEL&&current())openWheel(intent);
    }
    private static String label(String name){
        var words=name.toLowerCase(Locale.ROOT).replace('_',' ');return Character.toUpperCase(words.charAt(0))+words.substring(1);
    }
    private static void openWheel(Intent intent){
        var mc=Minecraft.getInstance();if(mc.screen!=null||wheel!=null)return;
        final var original=state;final var saved=preferences;final var field=RangedWheelFields.forAction(intent.action());
        boolean editable=(original.editableFields()&(1<<field.ordinal()))!=0;
        var choices=new ArrayList<MonarchWheelScreen.Choice>();
        for(int value=0;value<field.size();value++)choices.add(new MonarchWheelScreen.Choice(value,Component.literal(label(field.label(value))),editable,Component.literal("This redesigned action is not available yet.")));
        var key=MonarchKeyBindings.mapping(intent.action()).getKey();wheelAction=intent.action();
        wheel=new MonarchWheelScreen(Component.literal(label(field.name())),intent.action(),key,choices,field.selected(saved),
                ()->current()&&state.session().equals(original.session()),()->true,outcome->{
            wheel=null;wheelAction=null;
            if(outcome.reason()==MonarchWheelScreen.Reason.RELEASED&&outcome.requestedChoice().isPresent()&&current()
                    &&state.session().equals(original.session())&&channel(MonarchControlPacket.Choice.TYPE.id()))
                PacketDistributor.sendToServer(new MonarchControlPacket.Choice(original.session(),nextSequence(),intent.action().position,intent.gesture(),
                        saved.revision(),field.ordinal(),outcome.requestedChoice().getAsInt()));
            else send(new Intent(intent.action(),Kind.CANCEL,intent.gesture()));
            arbiter.suppressUntilRelease(intent.action());
        });
        mc.setScreen(wheel);
    }
    private static boolean physical(Action action){
        var mc=Minecraft.getInstance();var key=MonarchKeyBindings.mapping(action).getKey();
        if(key.getType()==InputConstants.Type.MOUSE)return GLFW.glfwGetMouseButton(mc.getWindow().getWindow(),key.getValue())==GLFW.GLFW_PRESS;
        if(key.getType()==InputConstants.Type.KEYSYM&&key.getValue()>=0)return InputConstants.isKeyDown(mc.getWindow().getWindow(),key.getValue());
        return MonarchKeyBindings.mapping(action).isDown();
    }
    private static void cancel(){
        arbiter.cancel();var old=wheel;wheel=null;wheelAction=null;
        if(old!=null)old.onClose();
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();if(tick==Long.MAX_VALUE){cancel();return;}tick++;
        if(connection!=null&&(mc.getConnection()!=connection||mc.player==null||state!=null&&!mc.player.getUUID().equals(state.owner()))){
            cancel();state=null;preferences=null;connection=null;sequence=0;arbiter=new MonarchInputArbiter(MonarchInputClient::intent,MonarchInputClient::nextSequence);
        }
        boolean allowed=current()&&mc.isWindowActive()&&(mc.screen==null||mc.screen==wheel);
        if(wheel!=null&&allowed&&wheelAction!=null&&!physical(wheelAction))wheel.physicalReleased();
        if(wheel!=null)wheel.tick();
        allowed=current()&&mc.isWindowActive()&&(mc.screen==null||mc.screen==wheel);
        for(var action:Action.values()){
            var mapping=MonarchKeyBindings.mapping(action);while(mapping.consumeClick()){} // The physical edge, not repeat clicks, owns the gesture.
            arbiter.update(action,mc.isWindowActive()&&physical(action),tick,allowed);
        }
    }
}
