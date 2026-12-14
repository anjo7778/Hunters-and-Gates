package com.huntersandgates.families.sans.client.ranged;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.families.sans.ranged.RangedHudSnapshot;
import com.huntersandgates.monarch.input.client.MonarchInputClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/** Supplementary text only. Native HP/MP/level/stamina/slots stay with their
 * original HUD owners; unknown and expired observations never become zeros. */
@EventBusSubscriber(modid=HuntersGates.ID,value=Dist.CLIENT)
public final class RangedHudClient {
    public static final int WIDTH=238,HEIGHT=172;
    private static RangedHudSnapshot latest;
    private static long received;
    private static Object body,world,connection;
    private RangedHudClient(){}
    public static void receive(RangedHudSnapshot state){
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null||mc.getConnection()==null||!mc.player.getUUID().equals(state.owner())
                ||!mc.level.dimension().location().toString().equals(state.world()))return;
        if(body!=mc.player||world!=mc.level||connection!=mc.getConnection())clear();
        var controls=MonarchInputClient.currentControlState().orElse(null);
        if(!state.follows(latest))return;
        if(state.available()){
            if(!state.belongsTo(controls))return;
        }else if(latest==null||!state.session().equals(latest.session()))return;
        body=mc.player;world=mc.level;connection=mc.getConnection();
        latest=state;received=System.nanoTime();
    }
    public static RangedHudSnapshot observation(){
        var mc=Minecraft.getInstance();var controls=MonarchInputClient.currentControlState().orElse(null);
        if(latest==null||mc.player!=body||mc.level!=world||mc.getConnection()!=connection||mc.player==null||!mc.player.isAlive()
                ||!latest.available()||!latest.belongsTo(controls)
                ||System.nanoTime()-received>2_000_000_000L)return null;
        return latest;
    }
    private static void clear(){latest=null;received=0;body=null;world=null;connection=null;RangedLocalSoundtrack.stopImmediately();}
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){clear();}
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null||!mc.player.isAlive()||body!=null&&(body!=mc.player||world!=mc.level||connection!=mc.getConnection())){clear();return;}
        RangedLocalSoundtrack.update(observation());
    }
    @SubscribeEvent public static void render(RenderGuiEvent.Post event){
        var mc=Minecraft.getInstance();
        var state=observation();
        if(mc.options.hideGui||mc.screen!=null||state==null||!RangedPresentationConfig.get().hud().shows(state.activity()))return;
        renderPanel(event.getGuiGraphics(),RangedPresentationConfig.get().hud(),false);
    }
    public record Bounds(int x,int y,int width,int height){public boolean contains(double px,double py){return px>=x&&px<x+width&&py>=y&&py<y+height;}}
    public static Bounds bounds(int width,int height,RangedPresentationPreferences.Hud prefs){
        int w=Math.min(width,(int)Math.ceil(WIDTH*prefs.scale())),h=Math.min(height,(int)Math.ceil(HEIGHT*prefs.scale()));
        return new Bounds((int)Math.round(Math.max(0,width-w)*prefs.x()),(int)Math.round(Math.max(0,height-h)*prefs.y()),w,h);
    }
    static Component text(String key,Object... values){return Component.translatable("hud.huntersgates.sans."+key,values);}
    private static String word(String value){return Component.translatable("hud.huntersgates.sans.value."+value.toLowerCase(Locale.ROOT)).getString();}
    private static String hall(String state){
        return switch(state){
            case "ACTIVE_I","ACTIVE_II","ACTIVE_III" -> word("ACTIVE")+" "+state.substring("ACTIVE_".length());
            default -> word(state);
        };
    }
    private static String number(double value){return String.format(Locale.ROOT,Math.abs(value)<1000?"%.1f":"%.3g",value);}
    private static String signed(double value){return (value>0?"+":"")+number(value);}
    private static List<Component> lines(RangedHudSnapshot s){
        if(s==null)return List.of(text("waiting"));
        var rows=new ArrayList<Component>();
        rows.add(text("capacity",s.blasters(),s.blasterLimit(),s.bones(),s.boneLimit()));
        rows.add(text("choices",word(s.formation()),word(s.firing()),word(s.type())));
        rows.add(s.actualQuantity()>0?text("actual_choices",word(s.actualFormation()),word(s.actualFiring())):text("actual_unobserved"));
        if(s.actualQuantity()>0)rows.add(text("actual_type",word(s.actualType()),s.actualQuantity()));
        rows.add(text("bone_gravity",word(s.bonePattern()),word(s.gravity())));
        rows.add(text("spending",word(s.spending()),s.pending()));
        rows.add(s.netObserved()?text("mana_net",signed(s.netMana())):text("mana_net_unknown"));
        rows.add(s.recoveryObserved()?text("recovery",number(s.baseRecovery()),number(s.stageRecovery())):text("recovery_unknown"));
        rows.add(text("dodge",word(s.dodge()),s.dodgeTicks()>0?" "+number(s.dodgeTicks()/20.0)+"s":"",s.automaticDodge()?word("ON"):word("OFF")));
        rows.add(s.focusVisible()?text("focus",number(s.karma())):text("focus_unknown"));
        rows.add(text("manifestation",word(s.manifestation())));
        String hallState=hall(s.domain()),gateState=word(s.gate());
        var combined=text("authority",hallState,gateState);
        if(Minecraft.getInstance().font.width(combined)<=WIDTH-14)rows.add(combined);
        else{
            rows.add(text("hall_status",hallState));
            rows.add(text("gate_status",gateState));
        }
        rows.add(text("verdict",word(s.verdict())));
        rows.add(text("checks_remain"));
        return rows;
    }
    public static void renderPanel(GuiGraphics g,RangedPresentationPreferences.Hud prefs,boolean editing){
        var mc=Minecraft.getInstance();var bounds=bounds(g.guiWidth(),g.guiHeight(),prefs);
        float scale=(float)Math.min(prefs.scale(),Math.min(g.guiWidth()/(double)WIDTH,g.guiHeight()/(double)HEIGHT));
        if(scale<=0)return;
        int alpha=(int)Math.round(255*prefs.opacity()),muted=(alpha<<24)|0xa8c3d2,bright=(alpha<<24)|0xe1f4ff;
        g.pose().pushPose();g.pose().translate(bounds.x(),bounds.y(),0);g.pose().scale(scale,scale,1);
        g.fill(0,0,WIDTH,HEIGHT,((int)(220*prefs.opacity())<<24)|0x101c28);g.fill(0,0,2,HEIGHT,(alpha<<24)|0x60cde7);
        g.drawString(mc.font,text(editing?"layout_title":"title"),7,5,bright,false);
        var rows=lines(observation());
        for(int i=0;i<rows.size();i++)g.drawString(mc.font,mc.font.plainSubstrByWidth(rows.get(i).getString(),WIDTH-14),7,19+i*10,i==rows.size()-1?muted:bright,false);
        g.pose().popPose();
    }
}
