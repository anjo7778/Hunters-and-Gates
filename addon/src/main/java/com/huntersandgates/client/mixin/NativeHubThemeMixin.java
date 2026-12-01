package com.huntersandgates.client.mixin;

import com.huntersandgates.client.settings.NativeTabletShell;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Only the native Hub render's scoped presentation is recolored.
 * Target leaf overloads to avoid applying the palette twice.
 */
@Mixin(GuiGraphics.class)
public abstract class NativeHubThemeMixin {
    @ModifyVariable(method="fill(Lnet/minecraft/client/renderer/RenderType;IIIIII)V",
            at=@At("HEAD"),argsOnly=true,ordinal=5)
    private int huntersgates$surface(int color){return NativeTabletShell.surfaceColor(color);}

    @ModifyVariable(method="fillGradient(Lcom/mojang/blaze3d/vertex/VertexConsumer;IIIIIII)V",
            at=@At("HEAD"),argsOnly=true,ordinal=5)
    private int huntersgates$gradientTop(int color){return NativeTabletShell.surfaceColor(color);}

    @ModifyVariable(method="fillGradient(Lcom/mojang/blaze3d/vertex/VertexConsumer;IIIIIII)V",
            at=@At("HEAD"),argsOnly=true,ordinal=6)
    private int huntersgates$gradientBottom(int color){return NativeTabletShell.surfaceColor(color);}

    @ModifyVariable(method="drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)I",
            at=@At("HEAD"),argsOnly=true,ordinal=2)
    private int huntersgates$stringColor(int color){return NativeTabletShell.labelColor(color);}

    @ModifyVariable(method="drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)I",
            at=@At("HEAD"),argsOnly=true,ordinal=2)
    private int huntersgates$sequenceColor(int color){return NativeTabletShell.labelColor(color);}
}
