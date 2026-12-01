package com.huntersandgates.client.appearance;

import com.huntersandgates.appearance.EquipmentAppearance;
import com.huntersandgates.appearance.PowerIconCatalog;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Standalone sample catalog. Does not assign properties to the displayed vanilla items. */
public final class EquipmentPreviewScreen extends Screen {
    public record Sample(String title,ItemStack item,EquipmentAppearance appearance){}
    private static final List<Sample> SAMPLES=List.of(
            new Sample("Fire blade",new ItemStack(Items.IRON_SWORD),EquipmentAppearance.of("weapon","legendary","steel","fire")),
            new Sample("Shadow blade",new ItemStack(Items.IRON_SWORD),EquipmentAppearance.of("weapon","legendary","obsidian","shadow")),
            new Sample("Frost armour",new ItemStack(Items.DIAMOND_CHESTPLATE),EquipmentAppearance.of("armor","epic","crystal","frost")),
            new Sample("Light accessory",new ItemStack(Items.AMETHYST_SHARD),EquipmentAppearance.of("accessory","unique","gold","light")));
    private int index,px,py,pw;
    private Button previous,next;
    public EquipmentPreviewScreen(){super(Component.literal("Equipment Visual Gallery"));}
    public Sample sample(){return SAMPLES.get(index);}
    @Override protected void init(){
        pw=Math.min(310,width-16);px=(width-pw)/2;py=Math.max(4,(height-162)/2);
        if(width>=240&&height>=178){
            previous=addRenderableWidget(Button.builder(Component.literal("Previous"),b->cycle(-1)).bounds(px+8,py+136,70,20).build());
            next=addRenderableWidget(Button.builder(Component.literal("Next"),b->cycle(1)).bounds(px+pw-78,py+136,70,20).build());
        }
        addRenderableWidget(Button.builder(Component.literal("Close"),b->onClose())
                .bounds(width/2-35,Math.max(0,Math.min(height-22,py+136)),70,20).build());
    }
    private void cycle(int delta){index=Math.floorMod(index+delta,SAMPLES.size());}
    // These screens draw their own backdrop. Screen.render invokes the
    // vanilla background/blur before its widgets; do not blur our own art.
    @Override public void renderBackground(GuiGraphics graphics,int mouseX,int mouseY,float partialTick) {}

    @Override public boolean isPauseScreen(){return false;}
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial){
        g.fill(0,0,width,height,0xD9080B12);
        if(width<240||height<178){
            g.drawCenteredString(font,"Reduce GUI scale to view samples",width/2,Math.max(8,height/2-18),0xFFE3EAF5);
            super.render(g,mouseX,mouseY,partial);return;
        }
        var s=sample();var a=s.appearance();
        int x=px,y=py,w=pw;
        g.fill(x,y,x+w,y+162,0xFF101827);
        g.renderOutline(x,y,w,162,0xFF40546B);
        g.fill(x+1,y+1,x+w-1,y+3,a.rarity().argb());
        SystemIcons.draw(g,PowerIconCatalog.equipment(a.kind()),x+8,y+6,16,a.rarity().argb());
        g.drawString(font,"EQUIPMENT VISUAL GALLERY",x+29,y+10,0xFFE3EAF5,false);
        g.drawString(font,s.title(),x+8,y+25,a.rarity().argb(),false);
        // A real unmodified vanilla item icon, with separate labeled material/effect swatches.
        g.fill(x+8,y+41,x+65,y+108,0xFF080D16);
        g.pose().pushPose();
        try{
            g.pose().translate(x+16,y+50,0);g.pose().scale(2.5f,2.5f,1);
            g.renderItem(s.item(),0,0);
        }finally{g.pose().popPose();}
        int row=y+43;
        for(var line:EquipmentTooltips.lines(a)){
            g.drawString(font,font.plainSubstrByWidth(line.getString(),w-86),x+78,row,
                    line.getStyle().getColor()==null?0xFFE3EAF5:0xFF000000|line.getStyle().getColor().getValue(),false);row+=14;
        }
        g.fill(x+79,y+88,x+99,y+104,a.materialTintArgb());
        g.renderOutline(x+79,y+88,20,16,0xFF718197);
        g.drawString(font,"Material",x+104,y+93,0xFFB9C8DB,false);
        int mx=x+w-35,my=y+86;
        g.setColor((a.element().argb()>>16&255)/255f,(a.element().argb()>>8&255)/255f,(a.element().argb()&255)/255f,1);
        try{g.blit(a.kind()==EquipmentAppearance.Kind.WEAPON?EquipmentVisualRenderer.RUNES:EquipmentVisualRenderer.SOCKET,
                mx,my,22,22,0f,0f,64,64,64,64);}
        finally{g.setColor(1,1,1,1);}
        g.drawString(font,"Sample icon; not assigned loot or stats.",x+8,y+117,0xFFA9B7CA,false);
        super.render(g,mouseX,mouseY,partial);
        if(mouseX>=x+8&&mouseX<x+65&&mouseY>=y+41&&mouseY<y+108)
            g.renderComponentTooltip(font,EquipmentTooltips.lines(a),mouseX,mouseY);
    }
}
