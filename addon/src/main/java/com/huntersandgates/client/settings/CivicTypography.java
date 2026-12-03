package com.huntersandgates.client.settings;

import com.huntersandgates.client.mixin.CivicFontAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.resources.ResourceLocation;

/** Scoped fonts: never replace Minecraft.font or mutate the native HUD font. */
public final class CivicTypography {
    private static final ResourceLocation DEFAULT=ResourceLocation.withDefaultNamespace("default");
    private static Font nativeFont,body,power,rank;
    private CivicTypography(){}
    private static Font scoped(Font original,String name){
        var id=ResourceLocation.fromNamespaceAndPath("huntersgates",name);
        if(!(original instanceof CivicFontAccessor access))return original;
        var sets=access.huntersgates$getFonts();
        return new Font(key->{
            if(DEFAULT.equals(key)){
                var set=sets.apply(id);
                if(id.equals(set.name()))return set;
            }
            return sets.apply(key);
        },true);
    }
    private static void ensure(){
        Font current=Minecraft.getInstance().font;
        if(current==nativeFont&&body!=null)return;
        nativeFont=current;body=scoped(current,"inter");power=scoped(current,"rajdhani");rank=scoped(current,"orbitron");
    }
    public static Font body(){ensure();return body;}
    public static Font power(){ensure();return power;}
    public static Font rank(){ensure();return rank;}
    /** Diagnostic for the rendered test; distinguish a missing resource from a font wrapper. */
    public static boolean loaded(String name){
        Font original=Minecraft.getInstance().font;
        if(!(original instanceof CivicFontAccessor access))return false;
        var id=ResourceLocation.fromNamespaceAndPath("huntersgates",name);
        return id.equals(access.huntersgates$getFonts().apply(id).name());
    }
}
