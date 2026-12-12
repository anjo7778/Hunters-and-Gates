package com.huntersandgates.monarch.input.client;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.monarch.input.RangedHudPacket;
import com.mojang.brigadier.arguments.BoolArgumentType;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;

/** Optional supplementary owner display, never an input/cast controller. */
@EventBusSubscriber(modid=HuntersGates.ID,value=Dist.CLIENT)
public final class RangedCombatHud {
    static final int WIDTH=188,HEIGHT=110;
    private static RangedHudPacket latest;
    private static net.minecraft.client.multiplayer.ClientPacketListener connection;
    private static net.minecraft.client.multiplayer.ClientLevel world;
    private static net.minecraft.client.player.LocalPlayer body;
    private static long received;
    private static UUID layoutOwner;
    private static RangedHudLayout layout=RangedHudLayout.DEFAULT;
    public record Drawn(UUID owner,UUID session,int nativeTick,int blasters,int blasterLimit,int bones,int boneLimit,
                        int x,int y,int width,int height,double scale,double opacity,boolean autoHide,boolean activity){}
    private static Drawn lastDrawn;
    /** Last actual gameplay render only, never a synthetic presentation request. */
    public static Optional<Drawn> observation(){return current()&&layout().enabled()?Optional.ofNullable(lastDrawn):Optional.empty();}
    public static Optional<RangedHudPacket> receivedObservation(){return current()?Optional.of(latest):Optional.empty();}
    private RangedCombatHud(){}
    static Component text(String key,Object...args){return Component.translatable("gui.huntersgates.sans.hud."+key,args);}
    static Component onOff(boolean on){return Component.translatable(on?"options.on":"options.off");}
    static void receive(RangedHudPacket packet){
        var mc=Minecraft.getInstance();
        if(!MonarchInputClient.hudSession(packet.session(),packet.owner()))return;
        if(connection==mc.getConnection()&&latest!=null&&latest.session().equals(packet.session())&&packet.snapshot().nativeTick()<=latest.snapshot().nativeTick())return;
        if(latest==null||!latest.session().equals(packet.session())||world!=mc.level||body!=mc.player)lastDrawn=null;
        latest=packet;connection=mc.getConnection();world=mc.level;body=mc.player;received=System.nanoTime();
    }
    private static Path file(UUID owner){return Minecraft.getInstance().gameDirectory.toPath().resolve("config/huntersgates-sans-hud-"+owner+".txt");}
    static RangedHudLayout layout(){var mc=Minecraft.getInstance();if(mc.player!=null&&!mc.player.getUUID().equals(layoutOwner)){
        layoutOwner=mc.player.getUUID();layout=RangedHudLayout.load(file(layoutOwner));}return layout;}
    static boolean save(RangedHudLayout value){if(layoutOwner==null)return false;
        try{value.save(file(layoutOwner));layout=value;return true;}catch(java.io.IOException failure){return false;}}
    private static boolean current(){var mc=Minecraft.getInstance();return latest!=null&&connection==mc.getConnection()&&world==mc.level&&body==mc.player
            &&System.nanoTime()-received<=2_000_000_000L&&MonarchInputClient.hudSession(latest.session(),latest.owner());}
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){latest=null;lastDrawn=null;connection=null;world=null;body=null;received=0;layoutOwner=null;layout=RangedHudLayout.DEFAULT;}
    @SubscribeEvent public static void commands(RegisterClientCommandsEvent event){
        event.getDispatcher().register(Commands.literal("sanshud").executes(c->{var mc=Minecraft.getInstance();if(mc.player==null)return 0;layout();mc.tell(()->mc.setScreen(new RangedHudScreen()));return 1;})
                .then(Commands.literal("enabled").then(Commands.argument("value",BoolArgumentType.bool()).executes(c->{layout();boolean ok=save(new RangedHudLayout(BoolArgumentType.getBool(c,"value"),layout.autoHide(),layout.x(),layout.y(),layout.scale(),layout.opacity()));c.getSource().sendSystemMessage(text(ok?"saved":"save_failed"));return ok?1:0;}))));
    }
    @SubscribeEvent public static void render(RenderGuiEvent.Post event){
        var mc=Minecraft.getInstance();var choices=layout();
        lastDrawn=null;if(!choices.enabled()||!current()||mc.screen!=null||mc.options.hideGui||choices.autoHide()&&!latest.snapshot().activity())return;
        draw(event.getGuiGraphics(),choices,false);
    }
    static int left(RangedHudLayout l,int width){return (int)Math.round(Math.max(0,width-WIDTH*l.scale()-8)*l.x())+4;}
    static int top(RangedHudLayout l,int height){return (int)Math.round(Math.max(0,height-HEIGHT*l.scale()-8)*l.y())+4;}
    private static String number(double n){return String.format(Locale.ROOT,Math.abs(n)>=10000?"%.1e":"%.1f",n);}
    static void draw(GuiGraphics g,RangedHudLayout l,boolean editor){
        var mc=Minecraft.getInstance();int x=left(l,g.guiWidth()),y=top(l,g.guiHeight());
        if(WIDTH*l.scale()+8>g.guiWidth()||HEIGHT*l.scale()+8>g.guiHeight())return;
        var lines=new ArrayList<Component>();lines.add(text("title"));
        if(!current()){if(!editor)return;lines.add(text("unavailable"));lines.add(text("drag"));}
        else {var s=latest.snapshot();lines.add(text("capacity",s.blasters(),s.blasterLimit(),s.bones(),s.boneLimit()));
            lines.add(text("dodge",word(s.dodge()),s.recovery()));
            lines.add(text("gaster",word(s.formation())));lines.add(text("firing",word(s.firing()),word(s.type())));
            lines.add(text("bones",word(s.pattern())));
            lines.add(text("recovered",s.recoveryObserved()?number(s.recovered()):"?"));
            lines.add(text("net",s.netObserved()?number(s.net()):"?"));
            lines.add(s.focused()?text("focus",number(s.karma())):text("no_focus"));
            if(s.gateRecovery()>=0||s.verdictRecovery()>=0||s.hallTier()>0){
                String hall=s.hallTier()==0?"off":Integer.toString(s.hallTier());
                String gate=s.gateActive()?"on":timer(s.gateRecovery());
                lines.set(0,Component.literal("Hall "+hall+"  Gate "+gate+"  Verdict "+timer(s.verdictRecovery())));
            }
            String form=switch(ManifestSceneClient.ownerTier()){
                case 1->"Form low";case 2->"Form medium";case 3->"Form full";default->"Form inactive";};
            lines.add(Component.literal((s.eye()?"Eye active | ":"Eye passive | ")+form));}
        g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale((float)l.scale(),(float)l.scale(),1);
        int alpha=(int)Math.round(255*l.opacity());g.fill(0,0,WIDTH,HEIGHT,(alpha<<24)|0x071421);
        try{for(int i=0;i<lines.size();i++)g.drawString(mc.font,mc.font.plainSubstrByWidth(lines.get(i).getString(),WIDTH-12),6,5+i*10,(alpha<<24)|0xdceeff,false);}
        finally{g.pose().popPose();}
        if(!editor){var s=latest.snapshot();lastDrawn=new Drawn(latest.owner(),latest.session(),s.nativeTick(),s.blasters(),s.blasterLimit(),s.bones(),s.boneLimit(),
                x,y,(int)Math.ceil(WIDTH*l.scale()),(int)Math.ceil(HEIGHT*l.scale()),l.scale(),l.opacity(),l.autoHide(),s.activity());}
    }
    // A cleared clock is not proof of targeting, marks, stored mana or capacity.
    private static String timer(int ticks){return ticks<0?"-":ticks==0?"0":ticks>1980?"99+s":((ticks+19)/20)+"s";}
    private static String word(String s){return s.equals("READY")?"request ready":s.toLowerCase(Locale.ROOT).replace('_',' ');}
}
