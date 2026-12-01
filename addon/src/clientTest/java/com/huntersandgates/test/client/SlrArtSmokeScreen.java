package com.huntersandgates.test.client;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.platform.NativeImage;

/** Test-only view of the six actual SLR resource IDs before/after optional overrides. */
final class SlrArtSmokeScreen extends Screen {
    record Sample(ResourceLocation id,String label,int w,int h){}
    private static final List<String> STEMS=List.of("icon_magicmissiles","icon_shadowstep","icon_telekinesis","icon_swordbeam","icon_slashfury","icon_groundslam");
    private static final List<String> LABELS=List.of("Magic missiles","Shadow step","Telekinesis","Sword beam","Slash fury","Ground slam");
    private static final List<String> FORGE_STEMS=List.of("forge_side","gem_cutting_station_side","mana_anvil_side","mana_pylon_base_side");
    private static final List<String> FORGE_LABELS=List.of("Graphite forge housing","Precision cutter housing","Dark mana anvil steel","Pylon base alloy");
    private final List<Sample> samples=new ArrayList<>();
    private final boolean forge;
    private int drawn;
    SlrArtSmokeScreen(){this(false);}
    SlrArtSmokeScreen(boolean forge){super(Component.literal(forge?"Native Forgeworks artwork fixture":"Native SLR artwork fixture"));this.forge=forge;}
    int drawn(){return drawn;}
    @Override protected void init(){
        samples.clear();
        var stems=forge?FORGE_STEMS:STEMS;
        var labels=forge?FORGE_LABELS:LABELS;
        for(int i=0;i<stems.size();i++){
            var id=ResourceLocation.fromNamespaceAndPath(forge?"slrforge":"sololeveling",(forge?"textures/block/":"textures/screens/")+stems.get(i)+".png");
            var resource=minecraft.getResourceManager().getResource(id).orElseThrow();
            try(var stream=resource.open();var image=NativeImage.read(stream)){
                samples.add(new Sample(id,labels.get(i),image.getWidth(),image.getHeight()));
            }catch(IOException error){throw new IllegalStateException("Cannot load native SLR icon "+id,error);}
        }
    }
    @Override public void renderBackground(GuiGraphics g,int mouseX,int mouseY,float partial){}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial){
        g.fill(0,0,width,height,0xFF101826);
        drawn=0;
        int cell=Math.min(104,(width-20)/3),heightCell=Math.min(90,(height-40)/2);
        if(cell<64||heightCell<55)return;
        int left=(width-3*cell)/2,top=(height-2*heightCell)/2+6;
        g.drawCenteredString(font,forge?"FORGEWORKS RESOURCE IDS / MATERIAL FIXTURE":"ORIGINAL SLR RESOURCE IDS / ARTWORK FIXTURE",width/2,8,0xFFE1E9F6);
        for(var s:samples){
            int x=left+drawn%3*cell,y=top+drawn/3*heightCell;
            g.fill(x+2,y+2,x+cell-2,y+heightCell-2,0xFF1A2839);
            g.renderOutline(x+2,y+2,cell-4,heightCell-4,0xFF40546B);
            int size=Math.min(48,heightCell-22);
            int w=Math.max(1,(int)Math.round(size*(double)s.w()/Math.max(s.w(),s.h())));
            int h=Math.max(1,(int)Math.round(size*(double)s.h()/Math.max(s.w(),s.h())));
            g.setColor(1,1,1,1);
            g.blit(s.id(),x+(cell-w)/2,y+4,w,h,0f,0f,s.w(),s.h(),s.w(),s.h());
            g.drawCenteredString(font,font.plainSubstrByWidth(s.label(),cell-8),x+cell/2,y+heightCell-13,0xFFE1E9F6);
            drawn++;
        }
        super.render(g,mouseX,mouseY,partial);
        g.flush();
    }
}
