package com.huntersandgates.client.mixin;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Screen.class)
public interface NativeScreenFontAccessor {
    @Accessor("font") Font huntersgates$getFont();
    @Accessor("font") void huntersgates$setFont(Font font);
}
