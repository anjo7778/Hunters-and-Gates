package com.huntersandgates.client.settings;

import com.huntersandgates.society.network.SocietyDirectory.Section;
import com.huntersandgates.society.network.SocietyView.Page;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Compact section picker, using real native widgets and the same authoritative directory. */
final class SocietySectionScreen extends Screen {
    private final SocietyScreen parent;
    private final Page page;
    private final Section current;
    private int x,y,w,h;
    SocietySectionScreen(SocietyScreen parent,Page page,Section current){
        super(Component.literal("Choose section"));this.parent=parent;this.page=page;this.current=current;
    }
    @Override protected void init(){
        font=CivicTypography.body();
        var choices=Section.forPage(page);
        w=Math.min(320,width-24);h=64+choices.size()*23;
        x=(width-w)/2;y=Math.max(5,(height-h)/2);
        for(int i=0;i<choices.size();i++){
            Section choice=choices.get(i);
            var button=addRenderableWidget(CivicTheme.button(Component.literal(choice.label()),b->{
                if(minecraft==null)return;
                minecraft.setScreen(parent);parent.chooseSection(choice);
            }).bounds(x+10,y+30+i*23,w-20,20).selected(choice==current).build());
            button.active=choice!=current;
        }
        addRenderableWidget(CivicTheme.button(Component.literal("Cancel"),b->onClose()).bounds(x+10,y+h-28,w-20,20).build());
    }
    @Override public void renderBackground(GuiGraphics g,int mouseX,int mouseY,float partialTick){
        CivicTheme.background(g,width,height);CivicTheme.panel(g,x,y,w,h,false);
        CivicTheme.heading(g,font,page.label()+" / Choose section",x+10,y+10,w-20,1f,CivicTheme.TEXT);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){if(minecraft!=null)minecraft.setScreen(parent);}
}
