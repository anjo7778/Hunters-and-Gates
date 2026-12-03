package com.huntersandgates.client.appearance;

import com.huntersandgates.appearance.PowerIconCatalog;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Native GUI icon helper. Semantic text and colors remain independent. */
public final class SystemIcons {
    private SystemIcons(){}
    public static final ResourceLocation ATLAS=ResourceLocation.fromNamespaceAndPath("huntersgates","textures/appearance/ui/icons.png");
    /** Adapter-facing single-texture lookup; unknown/native donor skills use their original resolver. */
    public static java.util.Optional<ResourceLocation> nativeSkillTexture(String name){
        return PowerIconCatalog.nativeTexturePath(name)
                .map(path->ResourceLocation.fromNamespaceAndPath("huntersgates",path));
    }
    public static void draw(GuiGraphics graphics,PowerIconCatalog.Icon icon,int x,int y,int size,int argb){
        if(icon==null||size<=0||size>96)return;
        graphics.setColor((argb>>16&255)/255f,(argb>>8&255)/255f,(argb&255)/255f,(argb>>>24)/255f);
        try{
            graphics.blit(ATLAS,x,y,size,size,(float)icon.u(),(float)icon.v(),
                    PowerIconCatalog.CELL,PowerIconCatalog.CELL,PowerIconCatalog.ATLAS,PowerIconCatalog.ATLAS);
        }finally{graphics.setColor(1f,1f,1f,1f);}
    }
}
