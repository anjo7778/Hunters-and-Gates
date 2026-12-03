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
    record Probe(float u,float v,int rgb){}
    record Sample(ResourceLocation id,String label,int w,int h,List<Probe> probes){}
    record Drawn(int x,int y,int w,int h,List<Probe> probes){}
    private final List<Drawn> drawnRegions=new ArrayList<>();
    List<Drawn> drawnRegions(){return List.copyOf(drawnRegions);}
    private static final List<String> STEMS=List.of("icon_magicmissiles","icon_shadowstep","icon_telekinesis","icon_swordbeam","icon_slashfury","icon_groundslam");
    private static final List<String> LABELS=List.of("Magic missiles","Shadow step","Telekinesis","Sword beam","Slash fury","Ground slam");
    private static final List<String> FORGE_STEMS=List.of("forge_side","gem_cutting_station_side","mana_anvil_side","mana_pylon_base_side");
    private static final List<String> FORGE_LABELS=List.of("Graphite forge housing","Precision cutter housing","Dark mana anvil steel","Pylon base alloy");
    private final List<Sample> samples=new ArrayList<>();
    private static final List<String> EPIC_STEMS=List.of("dodge/roll","dodge/step","guard/guard","guard/impact_guard","guard/parrying");
    private static final List<String> EPIC_LABELS=List.of("Roll","Step","Guard","Impact guard","Parrying");
    private static final List<String> WOM_STEMS=List.of("dodge/precise_roll","dodge/ender_step","guard/counter_attack","guard/perfect_bulwark","guard/vengeful_parry");
    private static final List<String> WOM_LABELS=List.of("Precise roll","Ender step","Counter attack","Perfect bulwark","Vengeful parry");
    private static final List<String> SOCIETY_STEMS=List.of("bras","supp","connect","clavier","souris","ecran");
    private static final List<String> SOCIETY_LABELS=List.of("Arm","Support","Connector","Keyboard (original)","Mouse (original)","Screen (original)");
    enum Gallery { SLR, FORGEWORKS, EPIC_FIGHT, WOM, SOCIETY }
    private final Gallery gallery;
    private int drawn;
    SlrArtSmokeScreen(){this(Gallery.SLR);}
    SlrArtSmokeScreen(boolean forge){this(forge?Gallery.FORGEWORKS:Gallery.SLR);}
    SlrArtSmokeScreen(Gallery gallery){super(Component.literal("Native resource artwork fixture"));this.gallery=gallery;}
    int drawn(){return drawn;}
    @Override protected void init(){
        samples.clear();
        var stems=switch(gallery){case SLR->STEMS;case FORGEWORKS->FORGE_STEMS;case EPIC_FIGHT->EPIC_STEMS;case WOM->WOM_STEMS;case SOCIETY->SOCIETY_STEMS;};
        var labels=switch(gallery){case SLR->LABELS;case FORGEWORKS->FORGE_LABELS;case EPIC_FIGHT->EPIC_LABELS;case WOM->WOM_LABELS;case SOCIETY->SOCIETY_LABELS;};
        String namespace=switch(gallery){case SLR->"sololeveling";case FORGEWORKS->"slrforge";case EPIC_FIGHT->"epicfight";case WOM->"wom";case SOCIETY->"hunter_society";};
        String prefix=switch(gallery){case SLR->"textures/screens/";case FORGEWORKS->"textures/block/";case EPIC_FIGHT,WOM->"textures/gui/skills/";case SOCIETY->"textures/block/computer/";};
        for(int i=0;i<stems.size();i++){
            var id=ResourceLocation.fromNamespaceAndPath(namespace,prefix+stems.get(i)+".png");
            var resource=minecraft.getResourceManager().getResource(id).orElseThrow();
            try(var stream=resource.open();var image=NativeImage.read(stream)){
                List<Probe> probes=new ArrayList<>();
                if(gallery==Gallery.SOCIETY){
                    for(int y=0;y<image.getHeight();y++)for(int x=0;x<image.getWidth();x++){
                        int rgba=image.getPixelRGBA(x,y);
                        int r=rgba&255,g=rgba>>8&255,b=rgba>>16&255;
                        int contrast=Math.max(Math.abs(r-160),Math.max(Math.abs(g-170),Math.abs(b-184)));
                        if((rgba>>>24)>=250&&contrast>=35)
                            probes.add(new Probe((x+.5f)/image.getWidth(),(y+.5f)/image.getHeight(),rgba&0xFFFFFF));
                    }
                    if(probes.size()<3)throw new IllegalStateException("Computer texture has no distinguishable opaque probes: "+id);
                    if(probes.size()>64){
                        List<Probe> bounded=new ArrayList<>();
                        for(int j=0;j<64;j++)bounded.add(probes.get(j*probes.size()/64));
                        probes=bounded;
                    }
                }
                samples.add(new Sample(id,labels.get(i),image.getWidth(),image.getHeight(),List.copyOf(probes)));
            }catch(IOException error){throw new IllegalStateException("Cannot load native SLR icon "+id,error);}
        }
    }
    @Override public void renderBackground(GuiGraphics g,int mouseX,int mouseY,float partial){}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial){
        g.fill(0,0,width,height,0xFF101826);
        drawn=0;
        drawnRegions.clear();
        int cell=Math.min(104,(width-20)/3),heightCell=Math.min(90,(height-40)/2);
        if(cell<64||heightCell<55)return;
        int left=(width-3*cell)/2,top=(height-2*heightCell)/2+6;
        g.drawCenteredString(font,switch(gallery){case SLR->"SLR RESOURCE IDS / ARTWORK FIXTURE";case FORGEWORKS->"FORGEWORKS MATERIAL FIXTURE";case EPIC_FIGHT->"EPIC FIGHT SKILL ARTWORK FIXTURE";case WOM->"WEAPONS OF MIRACLES SKILL ARTWORK FIXTURE";case SOCIETY->"GUILD COMPUTER MATERIAL FIXTURE";},width/2,8,0xFFE1E9F6);
        for(var s:samples){
            int x=left+drawn%3*cell,y=top+drawn/3*heightCell;
            g.fill(x+2,y+2,x+cell-2,y+heightCell-2,0xFF1A2839);
            g.renderOutline(x+2,y+2,cell-4,heightCell-4,0xFF40546B);
            int size=Math.min(48,heightCell-22);
            int w=Math.max(1,(int)Math.round(size*(double)s.w()/Math.max(s.w(),s.h())));
            int h=Math.max(1,(int)Math.round(size*(double)s.h()/Math.max(s.w(),s.h())));
            g.setColor(1,1,1,1);
            int tx=x+(cell-w)/2,ty=y+4;
            if(gallery==Gallery.SOCIETY){
                g.fill(tx-1,ty-1,tx+w+1,ty+h+1,0xFFA0AAB8);
                drawnRegions.add(new Drawn(tx,ty,w,h,s.probes()));
            }
            g.blit(s.id(),tx,ty,w,h,0f,0f,s.w(),s.h(),s.w(),s.h());
            g.drawCenteredString(font,font.plainSubstrByWidth(s.label(),cell-8),x+cell/2,y+heightCell-13,0xFFE1E9F6);
            drawn++;
        }
        super.render(g,mouseX,mouseY,partial);
        g.flush();
    }
}
