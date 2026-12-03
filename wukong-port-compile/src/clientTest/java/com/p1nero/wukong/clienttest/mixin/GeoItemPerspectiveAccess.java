package com.p1nero.wukong.clienttest.mixin;

import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import software.bernie.geckolib.renderer.GeoItemRenderer;

@Mixin(value=GeoItemRenderer.class,remap=false)
public interface GeoItemPerspectiveAccess {
    @Accessor("renderPerspective") ItemDisplayContext wukongTestPerspective();
}
