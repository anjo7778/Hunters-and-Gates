package com.huntersandgates.client.settings;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.NativeHunterAccess;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;

/**
 * Restyles only the draw sites of SLR 1.3.3's existing HUD, keeping the
 * native render event, visibility, placement, slots, cooldowns and actions.
 */
@EventBusSubscriber(modid=HuntersGates.ID,value=Dist.CLIENT)
public final class NativeCombatPresentation {
    private NativeCombatPresentation(){}
    private static final String NATIVE="sololeveling";
    private static final String BACKGROUND="textures/screens/icon_background.png";
    private static final String FRAME="textures/screens/icon_frame.png";
    private static int skillFrames,vitalBars,screenInits;
    private static int lastPage;
    private static Font lastHudFont;
    private static float lastHealth,lastMaximumHealth,lastMana,lastMaximumMana;
    /** Same-frame observations only; no historical or synthetic HUD success. */
    @SubscribeEvent public static void frameStart(RenderFrameEvent.Pre event){
        skillFrames=vitalBars=lastPage=0;lastHudFont=null;
        lastHealth=lastMaximumHealth=lastMana=lastMaximumMana=Float.NaN;
    }
    public static Font scopedFont(Minecraft mc){
        // Do not replace mc.font. Missing custom font -> original native font.
        return CivicTypography.loaded("inter")?CivicTypography.body():mc.font;
    }
    public static Font systemFont(Minecraft mc){
        return CivicTypography.loaded("inter")?CivicTypography.body():mc.font;
    }
    public static void initScreen(Screen screen){
        var mc=Minecraft.getInstance();
        ((com.huntersandgates.client.mixin.NativeScreenFontAccessor)screen).huntersgates$setFont(systemFont(mc));
        screenInits++;
    }
    public static boolean usesCivicFont(Screen screen){
        if(screen==null)return false;
        var mc=Minecraft.getInstance();
        return CivicTypography.loaded("inter")&&((com.huntersandgates.client.mixin.NativeScreenFontAccessor)screen)
                .huntersgates$getFont()==CivicTypography.body()&&CivicTypography.body()!=mc.font;
    }
    public static Font hudFont(Minecraft mc){
        lastHudFont=scopedFont(mc);
        return lastHudFont;
    }
    public static boolean customHudFontUsed(){
        return lastHudFont!=null&&lastHudFont!=Minecraft.getInstance().font&&CivicTypography.loaded("inter");
    }
    public static void panel(GuiGraphics g,int x,int y,int w,int h){
        CivicTheme.surface(g,x,y,w,h,0xe6142638,0xff304b60);
        if(w>4&&h>4)g.fill(x+1,y+1,x+w-1,y+2,CivicStyle.ACCENT);
    }
    public static void vitalBar(GuiGraphics g,Font font,String label,float value,float max,
                                int x,int y,int w,int h,int fillColor,int hotColor){
        if(w<4||h<4)return;
        CivicTheme.surface(g,x-1,y-1,w+2,h+2,0xff101e2e,CivicStyle.EDGE);
        int amount=NativeCombatLayout.fillPixels(value,max,w);
        if(amount>0){
            g.fill(x,y,x+amount,y+h,fillColor);
            g.fill(x,y,x+amount,y+1,hotColor);
        }
        String text=label+" "+NativeCombatLayout.amount(value)+"/"+NativeCombatLayout.amount(max);
        // Retain actual displayed native values; constrain the visual label
        // to the original bar instead of overlapping neighboring controls.
        String fitted=CivicTheme.clip(font,text,w-6);
        int textY=y+Math.max(0,(h-font.lineHeight)/2);
        g.fill(x+2,textY,x+Math.min(w-1,font.width(fitted)+6),Math.min(y+h,textY+font.lineHeight),0xd0101e2e);
        g.drawString(font,fitted,x+3,textY,CivicStyle.TEXT,false);
        if("HP".equals(label)){lastHealth=value;lastMaximumHealth=max;}
        if("MP".equals(label)){lastMana=value;lastMaximumMana=max;}
        vitalBars++;
    }
    /**
     * Only the original background and selected-slot frame textures are
     * replaced by first-party procedural chrome. Native icons and every
     * cooldown/locked cover are still drawn by the original blit.
     */
    public static boolean skillChrome(GuiGraphics g,ResourceLocation texture,int x,int y,float u,float v,
                                      int w,int h,int tw,int th){
        if(!NATIVE.equals(texture.getNamespace())||u!=0||v!=0||w!=tw||h!=th
                ||!NativeCombatLayout.skillStrip(g.guiWidth(),g.guiHeight()))return false;
        if(BACKGROUND.equals(texture.getPath())&&w==162&&h==22){
            g.flush();
            CivicTheme.surface(g,x,y,w,h,CivicStyle.PANEL,CivicStyle.EDGE);
            for(int i=1;i<8;i++)g.fill(x+i*20,y+1,x+i*20+1,y+h-1,CivicStyle.EDGE);
            var mc=Minecraft.getInstance();
            if(mc.player!=null&&NativeHunterAccess.isAvailable(mc.player)){
                lastPage=NativeHunterAccess.skillPage(mc.player);
                int chip=NativeCombatLayout.pageChipWidth(g.guiWidth());
                if(chip>=18){
                    int left=x-chip-3;
                    CivicTheme.surface(g,left,y+2,chip,h-4,CivicStyle.HEADER,CivicStyle.ACCENT);
                    Font font=hudFont(mc);
                    String page=NativeCombatLayout.pageLabel(lastPage);
                    g.drawString(font,page,left+(chip-font.width(page))/2,y+7,CivicStyle.TEXT,false);
                }
                skillFrames++;
            }
            g.flush();return true;
        }
        if(FRAME.equals(texture.getPath())&&w==22&&h==22){
            // Transparent center: retain the original icon and cooldown overlay.
            g.flush();int c=CivicStyle.ACCENT;
            g.fill(x,y,x+w,y+1,c);g.fill(x,y+h-1,x+w,y+h,c);
            g.fill(x,y+1,x+1,y+h-1,c);g.fill(x+w-1,y+1,x+w,y+h-1,c);
            g.flush();return true;
        }
        return false;
    }
    public static int skillLabel(GuiGraphics g,Font f,String value,int x,int y,int color,boolean shadow){
        if(NativeCombatLayout.skillStrip(g.guiWidth(),g.guiHeight())&&x==g.guiWidth()/2+74
                &&(y==g.guiHeight()-22||y==g.guiHeight()-12)){
            value=CivicTheme.clip(f,value,NativeCombatLayout.selectedLabelWidth(g.guiWidth()));
        }
        return g.drawString(f,value,x,y,color,shadow);
    }
    public static int skillFrames(){return skillFrames;}
    public static int vitalBars(){return vitalBars;}
    public static int screenInits(){return screenInits;}
    public static int lastPage(){return lastPage;}
    public static float health(){return lastHealth;}
    public static float maxHealth(){return lastMaximumHealth;}
    public static float mana(){return lastMana;}
    public static float maxMana(){return lastMaximumMana;}
}
