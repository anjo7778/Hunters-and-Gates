package com.huntersandgates.monarch.input.client;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.families.sans.ranged.*;
import com.huntersandgates.monarch.input.*;
import com.huntersandgates.monarch.input.MonarchInputArbiter.*;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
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
    private static MonarchControlPreferences sharedPreferences;
    private static ClientPacketListener connection;
    private static LocalPlayer body;
    private static MonarchInputArbiter arbiter=new MonarchInputArbiter(MonarchInputClient::intent);
    private static MonarchWheelScreen wheel;
    private static Action wheelAction;
    private static long tick,sequence;
    private MonarchInputClient(){}
    /** A server-supplied adopted-profile observation for this exact client
     * connection. It changes descriptions only, never admission or skill names.
     * A container may suspend controls while its descriptions stay current. */
    public static boolean rangedPresentation(){
        var mc=Minecraft.getInstance();return state!=null&&connection!=null&&mc.getConnection()==connection
                &&mc.player!=null&&mc.player==body&&mc.level!=null&&mc.player.getUUID().equals(state.owner())&&state.family().equals("sans");
    }
    /** Read-only server observation for this exact live native client body and
     * connection. It contains choices, not telemetry or cast permissions. */
    public static Optional<MonarchControlStatePacket.State> currentControlState(){return current()?Optional.of(state):Optional.empty();}
    static void receive(MonarchControlStatePacket.State next){
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.getConnection()==null||!mc.player.getUUID().equals(next.owner()))return;
        var profile=MonarchControlProfile.byFamily(next.family()).orElse(null);
        if(profile==null){cancel();state=null;preferences=null;sharedPreferences=null;return;}
        boolean replaced=state==null||connection!=mc.getConnection()||body!=mc.player||!state.session().equals(next.session())||!state.family().equals(next.family());
        if(replaced){cancel();connection=mc.getConnection();body=mc.player;sequence=0;arbiter=new MonarchInputArbiter(MonarchInputClient::intent);}
        state=next;preferences=null;sharedPreferences=null;
        if(next.status()==MonarchControlStatePacket.Status.READY)try{
            var saved=TagParser.parseTag(next.settings());
            if(profile.ranged())preferences=RangedPreferences.decode(saved).orElse(null);
            else sharedPreferences=MonarchControlPreferences.decode(saved).filter(p->p.identity().equals(profile.id())).orElse(null);
        }catch(com.mojang.brigadier.exceptions.CommandSyntaxException invalid){preferences=null;sharedPreferences=null;}
        if(preferences==null&&sharedPreferences==null)cancel();
    }
    private static boolean current(){
        var mc=Minecraft.getInstance();return state!=null&&(preferences!=null||sharedPreferences!=null)&&state.status()==MonarchControlStatePacket.Status.READY
                &&mc.getConnection()==connection&&mc.player!=null&&mc.player==body&&mc.player.isAlive()&&mc.player.getUUID().equals(state.owner())
                &&mc.level!=null&&!mc.player.isSpectator();
    }
    static void openSettings(UUID session){
        var mc=Minecraft.getInstance();if(!current()||!state.session().equals(session)||mc.screen!=null&&!(mc.screen instanceof RangedSettingsScreen)&&!(mc.screen instanceof MonarchSettingsScreen))return;
        cancel();mc.setScreen(preferences!=null?new RangedSettingsScreen(session):new MonarchSettingsScreen(session));
    }
    static Optional<RangedPreferences> settings(UUID session){return current()&&state.session().equals(session)?Optional.ofNullable(preferences):Optional.empty();}
    static Optional<MonarchControlPreferences> sharedSettings(UUID session){return current()&&state.session().equals(session)?Optional.ofNullable(sharedPreferences):Optional.empty();}
    static boolean edit(UUID session,int field,long value){
        if(!current()||!state.session().equals(session)||!channel(MonarchControlPacket.Choice.TYPE.id())||!channel(MonarchControlPacket.Input.TYPE.id()))return false;
        final Action action;final int wheelField;final long revision;
        try{
            if(preferences!=null){
                if(field>=6){var setting=RangedManualFields.fromWire(field);setting.apply(preferences,value);action=setting.action;}
                else{if(field<0)return false;var setting=RangedWheelFields.values()[field];setting.apply(preferences,value);action=setting.action;}
                wheelField=RangedWheelFields.forAction(action).ordinal();revision=preferences.revision();
            }else{
                var setting=MonarchControlProfile.Field.fromWire(field);sharedPreferences.apply(setting,value);action=setting.action;
                wheelField=setting.ordinal();revision=sharedPreferences.revision();
            }
        }catch(IllegalArgumentException invalid){return false;}
        if((state.editableFields()&(1<<wheelField))==0)return false;
        long gesture=arbiter.newGesture();
        PacketDistributor.sendToServer(new MonarchControlPacket.Input(session,nextSequence(),action.position,Kind.OPEN_WHEEL.ordinal(),gesture));
        PacketDistributor.sendToServer(new MonarchControlPacket.Choice(session,nextSequence(),action.position,gesture,revision,field,value));return true;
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
        final var original=state;final int field,selected;final long revision;final String title;
        var choices=new ArrayList<MonarchWheelScreen.Choice>();
        if(preferences!=null){
            var setting=RangedWheelFields.forAction(intent.action());field=setting.ordinal();selected=setting.selected(preferences);revision=preferences.revision();title=label(setting.name());
            boolean editable=(original.editableFields()&(1<<field))!=0;
            for(int value=0;value<setting.size();value++)choices.add(new MonarchWheelScreen.Choice(value,Component.literal(label(setting.label(value))),editable,Component.literal("This redesigned action is not available yet.")));
        }else{
            var setting=MonarchControlProfile.Field.forAction(intent.action());field=setting.ordinal();selected=sharedPreferences.selected(setting);revision=sharedPreferences.revision();title=setting.title;
            var options=sharedPreferences.profile().choices(setting);boolean editable=(original.editableFields()&(1<<field))!=0;
            for(int value=0;value<options.size();value++)choices.add(new MonarchWheelScreen.Choice(value,Component.literal(options.get(value).label()),editable,Component.literal("Saved controls are unavailable.")));
        }
        var key=MonarchKeyBindings.mapping(intent.action()).getKey();wheelAction=intent.action();
        wheel=new MonarchWheelScreen(Component.literal(title),intent.action(),key,choices,selected,
                ()->current()&&state.session().equals(original.session())&&state.family().equals(original.family()),()->true,outcome->{
            wheel=null;wheelAction=null;
            if(outcome.reason()==MonarchWheelScreen.Reason.RELEASED&&outcome.requestedChoice().isPresent()&&current()
                    &&state.session().equals(original.session())&&channel(MonarchControlPacket.Choice.TYPE.id()))
                PacketDistributor.sendToServer(new MonarchControlPacket.Choice(original.session(),nextSequence(),intent.action().position,intent.gesture(),
                        revision,field,outcome.requestedChoice().getAsInt()));
            else send(new Intent(intent.action(),Kind.CANCEL,intent.gesture()));
            arbiter.suppressUntilRelease(intent.action());
        });
        if(sharedPreferences!=null)wheel.choiceHint(Component.literal("Skills must be unlocked before use."));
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
        if(connection!=null&&(mc.getConnection()!=connection||mc.player==null||mc.player!=body||state!=null&&!mc.player.getUUID().equals(state.owner()))){
            cancel();state=null;preferences=null;sharedPreferences=null;connection=null;body=null;sequence=0;arbiter=new MonarchInputArbiter(MonarchInputClient::intent);
        }
        boolean allowed=current()&&mc.isWindowActive()&&(mc.screen==null||mc.screen==wheel);
        if(wheel!=null&&allowed&&wheelAction!=null&&!physical(wheelAction))wheel.physicalReleased();
        if(wheel!=null)wheel.tick();
        allowed=current()&&mc.isWindowActive()&&(mc.screen==null||mc.screen==wheel);
        for(var action:Action.values()){
            var mapping=MonarchKeyBindings.mapping(action);while(mapping.consumeClick()){} // The physical edge, not repeat clicks, owns the gesture.
            boolean focused=mc.isWindowActive();
            arbiter.update(action,focused&&physical(action),tick,allowed,focused);
        }
    }
}
