package com.huntersandgates.test.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Read-only rendering of the integrated server's actual denied native admission receipt. */
final class NativeQualificationSmokeScreen extends Screen {
    final String ability,reason;private int frames;
    NativeQualificationSmokeScreen(String ability,String title,String reason){
        super(Component.literal(title));this.ability=ability;this.reason=reason;
    }
    int frames(){return frames;}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void render(GuiGraphics graphics,int mouseX,int mouseY,float partial){
        // Pinned Screen.render blurs the existing framebuffer before its widgets.
        // Run that background pass before drawing this opaque receipt foreground.
        super.render(graphics,mouseX,mouseY,partial);
        frames++;
        graphics.fillGradient(0,0,width,height,0xff071525,0xff163248);
        int left=Math.max(20,width/2-220),top=Math.max(20,height/2-85),line=0;
        graphics.drawCenteredString(font,title,width/2,top,0xffe6f4ff);
        graphics.drawCenteredString(font,"NATIVE QUALIFICATION UNAVAILABLE",width/2,top+22,0xffffd88a);
        for(var text:font.split(Component.literal(reason),Math.min(440,width-40)))
            graphics.drawString(font,text,left,top+48+(line++)*12,0xffd5e3ef,false);
        graphics.drawString(font,"Actual native cast rejected; no mana or cooldown was spent.",left,top+60+line*12,0xffb5d2c2,false);
        graphics.drawString(font,"Existing native job, rank and learned skill are preserved.",left,top+76+line*12,0xffb5d2c2,false);
        graphics.drawString(font,ability,left,top+100+line*12,0xff7f9bb0,false);
    }
}
