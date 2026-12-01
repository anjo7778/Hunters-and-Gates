package com.huntersandgates.client.settings;

import com.huntersandgates.HuntersGates;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.lwjgl.glfw.GLFW;

/**
 * A presentation-only device frame for the pinned native Hub. Retain the actual
 * Screen instance, dimensions, widgets, rendering and native packet receiver.
 * Only a bound session is decorated. No native action or account state is copied.
 */
@EventBusSubscriber(modid=HuntersGates.ID,value=Dist.CLIENT)
public final class NativeTabletShell {
    private static final String HUB="com.nexshey.huntersociety.client.HunterSocietyHubScreen";
    private static Screen nativeScreen;
    private static HunterTabletScreen home;
    private static boolean fullSize,rendering,drewFrame;
    private static final NativeHubPalette.Scope PALETTE=new NativeHubPalette.Scope();
    private static final Set<Integer> FORWARDED=new HashSet<>();

    private NativeTabletShell(){}
    static boolean open(HunterTabletScreen parent,Screen hub){
        var mc=Minecraft.getInstance();
        if(mc.screen!=parent||mc.level==null||mc.player==null||hub==null||!hub.getClass().getName().equals(HUB))return false;
        nativeScreen=hub;home=parent;fullSize=false;drewFrame=false;PALETTE.reset();FORWARDED.clear();
        mc.setScreen(hub);
        if(mc.screen!=hub){detach();return false;}
        return true;
    }
    private static void detach(){nativeScreen=null;home=null;fullSize=false;drewFrame=false;PALETTE.reset();FORWARDED.clear();}
    public static boolean attached(Screen screen){return screen!=null&&screen==nativeScreen&&home!=null;}
    public static NativeHubViewport viewport(Screen screen){return NativeHubViewport.fit(screen.width,screen.height);}
    public static boolean framed(Screen screen){return attached(screen)&&!fullSize&&viewport(screen).framed();}
    public static boolean hasRenderedFrame(Screen screen){return framed(screen)&&drewFrame;}
    public static int themedSurfaceCount(Screen screen){return hasRenderedFrame(screen)?PALETTE.surfaces():0;}
    public static int themedLabelCount(Screen screen){return hasRenderedFrame(screen)?PALETTE.labels():0;}
    // All production draws and the headless isolation tests use this same gate.
    public static int surfaceColor(int color){return PALETTE.surface(color);}
    public static int labelColor(int color){return PALETTE.label(color);}
    private static void sound(){Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK,1f));}
    private static void goHome(){
        var parent=home;
        if(parent==null)return;
        detach();
        Minecraft.getInstance().setScreen(parent);
    }
    private static void toggleFull(){fullSize=!fullSize;drewFrame=false;PALETTE.reset();FORWARDED.clear();}
    @SubscribeEvent
    public static void closing(ScreenEvent.Opening event){
        if(attached(Minecraft.getInstance().screen)&&event.getNewScreen()!=nativeScreen)detach();
    }
    @SubscribeEvent
    public static void disconnect(ClientPlayerNetworkEvent.LoggingOut event){detach();}
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void render(ScreenEvent.Render.Pre event){
        var screen=event.getScreen();
        if(rendering||!framed(screen))return;
        var g=event.getGuiGraphics();var v=viewport(screen);
        event.setCanceled(true);
        CivicTheme.bezel(g,1,1,screen.width-2,screen.height-2);
        g.flush();
        rendering=true;
        PALETTE.begin();
        g.pose().pushPose();
        try {
            g.pose().translate(v.x(),v.y(),0);
            g.pose().scale((float)v.scale(),(float)v.scale(),1f);
            int mx=v.contains(event.getMouseX(),event.getMouseY())?(int)v.nativeX(event.getMouseX()):-10000;
            int my=v.contains(event.getMouseX(),event.getMouseY())?(int)v.nativeY(event.getMouseY()):-10000;
            screen.renderWithTooltip(g,mx,my,event.getPartialTick());
            g.flush();
        }finally{
            PALETTE.end();
            rendering=false;
            g.pose().popPose();
        }
        // Reserve header and footer outside the native viewport. Do not cover
        // any native table cells, hover targets, modal controls or tooltips.
        drawChrome(g,v,event.getMouseX(),event.getMouseY());
        drewFrame=true;
    }
    private static void drawChrome(GuiGraphics g,NativeHubViewport v,int mouseX,int mouseY){
        var font=Minecraft.getInstance().font;
        int w=v.width(),h=v.height();
        CivicTheme.panel(g,9,5,w-18,17,false);
        CivicTheme.icon(g,0,14,7,12);
        CivicTheme.line(g,font,"HUNTER TABLET  /  NATIVE SOCIETY NETWORK",30,10,w-46,CivicTheme.TEXT);
        CivicTheme.panel(g,9,h-23,w-18,21,false);
        drawControl(g,v.homeX(),v.homeY(),v.homeWidth(),v.controlHeight(),"Tablet home",v.homeHit(mouseX,mouseY));
        drawControl(g,v.fullX(),v.homeY(),v.homeWidth(),v.controlHeight(),"Full size",v.fullHit(mouseX,mouseY));
        int mid=v.homeX()+v.homeWidth()+6;
        String hint=w>=540?"Native controls retained  •  Alt+Home: home  •  Alt+F: size":"Alt+Home / Alt+F";
        CivicTheme.line(g,font,hint,mid,h-17,v.fullX()-mid-6,CivicTheme.MUTED);
    }
    private static void drawControl(GuiGraphics g,int x,int y,int w,int h,String text,boolean hover){
        CivicTheme.panel(g,x,y,w,h,hover);
        var f=Minecraft.getInstance().font;
        String clipped=CivicTheme.clip(f,text,w-8);
        g.drawString(f,clipped,x+(w-f.width(clipped))/2,y+(h-f.lineHeight)/2+1,CivicTheme.TEXT,false);
    }
    @SubscribeEvent
    public static void press(ScreenEvent.MouseButtonPressed.Pre event){
        var screen=event.getScreen();if(!framed(screen))return;
        var v=viewport(screen);double x=event.getMouseX(),y=event.getMouseY();
        event.setCanceled(true);
        if(event.getButton()==0&&v.homeHit(x,y)){sound();goHome();return;}
        if(event.getButton()==0&&v.fullHit(x,y)){sound();toggleFull();return;}
        if(v.contains(x,y)){
            FORWARDED.add(event.getButton());
            screen.mouseClicked(v.nativeX(x),v.nativeY(y),event.getButton());
        }
    }
    @SubscribeEvent
    public static void release(ScreenEvent.MouseButtonReleased.Pre event){
        var screen=event.getScreen();if(!framed(screen))return;
        event.setCanceled(true);
        if(FORWARDED.remove(event.getButton())){
            var v=viewport(screen);
            screen.mouseReleased(v.nativeX(event.getMouseX()),v.nativeY(event.getMouseY()),event.getButton());
        }
    }
    @SubscribeEvent
    public static void drag(ScreenEvent.MouseDragged.Pre event){
        var screen=event.getScreen();if(!framed(screen))return;
        event.setCanceled(true);
        if(FORWARDED.contains(event.getMouseButton())){
            var v=viewport(screen);
            screen.mouseDragged(v.nativeX(event.getMouseX()),v.nativeY(event.getMouseY()),event.getMouseButton(),
                    event.getDragX()/v.scale(),event.getDragY()/v.scale());
        }
    }
    @SubscribeEvent
    public static void scroll(ScreenEvent.MouseScrolled.Pre event){
        var screen=event.getScreen();if(!framed(screen))return;
        event.setCanceled(true);
        var v=viewport(screen);
        if(v.contains(event.getMouseX(),event.getMouseY()))screen.mouseScrolled(v.nativeX(event.getMouseX()),
                v.nativeY(event.getMouseY()),event.getScrollDeltaX(),event.getScrollDeltaY());
    }
    @SubscribeEvent
    public static void key(ScreenEvent.KeyPressed.Pre event){
        if(!attached(event.getScreen())||(event.getModifiers()&GLFW.GLFW_MOD_ALT)==0)return;
        if(event.getKeyCode()==GLFW.GLFW_KEY_HOME){event.setCanceled(true);sound();goHome();}
        else if(event.getKeyCode()==GLFW.GLFW_KEY_F){event.setCanceled(true);sound();toggleFull();}
    }
}
