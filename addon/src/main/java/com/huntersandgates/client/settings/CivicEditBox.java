package com.huntersandgates.client.settings;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/**
 * Native text field with a dashboard outline. The vanilla widget owns its
 * background, padding, caret, selection, hint, scrolling and narration.
 * Never replace the field while rendering or change its editability here.
 */
final class CivicEditBox extends EditBox {
    CivicEditBox(Font font,int x,int y,int width,int height,Component label){
        super(font,x,y,width,height,label);
        setTextColor(CivicStyle.TEXT);
        setTextColorUneditable(CivicStyle.MUTED);
    }

    @Override public void renderWidget(GuiGraphics g,int mouseX,int mouseY,float delta){
        setTextColor(CivicStyle.inputText(active));
        super.renderWidget(g,mouseX,mouseY,delta);
        int x=getX(),y=getY(),w=getWidth(),h=getHeight();
        if(w<4||h<4)return;
        boolean hover=mouseX>=x&&mouseX<x+w&&mouseY>=y&&mouseY<y+h;
        int color=CivicStyle.inputEdge(active,isFocused(),hover);
        // Paint only the outermost pixels, never the text, caret or selection.
        g.fill(x,y,x+w,y+1,color);
        g.fill(x,y+h-1,x+w,y+h,color);
        g.fill(x,y+1,x+1,y+h-1,color);
        g.fill(x+w-1,y+1,x+w,y+h-1,color);
    }
}
