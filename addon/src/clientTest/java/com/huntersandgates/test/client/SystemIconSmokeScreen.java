package com.huntersandgates.test.client;

import com.huntersandgates.appearance.PowerIconCatalog;
import com.huntersandgates.client.appearance.SystemIcons;
import com.huntersandgates.platform.PowerCatalog;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.List;

/** Disposable test-only artwork fixture. No skill actions or unlocks. */
final class SystemIconSmokeScreen extends Screen {
    record Sample(int x,int y,int size){}
    private final List<Sample> samples=new ArrayList<>();
    private int count;
    private final boolean standalone;
    SystemIconSmokeScreen(){this(false);}
    SystemIconSmokeScreen(boolean standalone){super(Component.literal("System icon artwork fixture"));this.standalone=standalone;}
    List<Sample> samples(){return List.copyOf(samples);}
    int count(){return count;}
    // These screens draw their own backdrop. Screen.render invokes the
    // vanilla background/blur before its widgets; do not blur our own art.
    @Override public void renderBackground(GuiGraphics graphics,int mouseX,int mouseY,float partialTick) {}

    @Override public boolean isPauseScreen(){return false;}
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial){
        g.fill(0,0,width,height,0xFF090F18);
        samples.clear();count=0;
        int size=Math.min(27,Math.min((width-32)/5-8,(height-40)/5-8));
        if(size<12)return;
        int spacing=size+8;
        int left=(width-5*spacing)/2+4,top=(height-5*spacing)/2+6;
        g.drawCenteredString(font,standalone?"STANDALONE SKILL ART / TEST FIXTURE":"SYSTEM ARTWORK / TEST FIXTURE",width/2,6,0xFFE1E9F6);
        if(standalone){
            for(var id:NativeSlsIconSmoke.IDS){
                var ability=PowerCatalog.get().abilities().get(id);
                var location=NativeSlsIconSmoke.resolve(ability.name());
                if(!location.equals(SystemIcons.nativeSkillTexture(ability.name()).orElseThrow()))
                    throw new IllegalStateException("Native resolver did not return the contributed artwork");
                int x=left+count%5*spacing,y=top+count/5*spacing;
                g.fill(x-2,y-2,x+size+2,y+size+2,0xFF152233);
                g.renderOutline(x-2,y-2,size+4,size+4,0xFF40546B);
                g.setColor(1,1,1,1);
                g.blit(location,x,y,size,size,0f,0f,32,32,32,32);
                samples.add(new Sample(x,y,size));count++;
            }
            super.render(g,mouseX,mouseY,partial);
            g.flush();
            return;
        }
        for(var icon:PowerIconCatalog.Icon.values()){
            int x=left+icon.ordinal()%5*spacing,y=top+icon.ordinal()/5*spacing;
            g.fill(x-2,y-2,x+size+2,y+size+2,0xFF152233);
            g.renderOutline(x-2,y-2,size+4,size+4,0xFF40546B);
            SystemIcons.draw(g,icon,x,y,size,0xFFFFFFFF);
            samples.add(new Sample(x,y,size));count++;
        }
        super.render(g,mouseX,mouseY,partial);
        g.flush();
    }
}
