package com.huntersandgates.client.appearance;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;

/** Optional bridge between the independent Sans and local HD-avatar features.
 * A handled null texture means the authored eye is closed or has no visible
 * pixels; callers must not draw a conventional flare in that case.
 */
public final class PaintedEyeBridge {
    public record Result(boolean handled,ResourceLocation texture) {}
    @FunctionalInterface public interface Provider {
        Result query(AbstractClientPlayer player,boolean left);
    }
    private static final Result FALLBACK=new Result(false,null);
    private static Provider provider;
    private PaintedEyeBridge(){}
    public static void install(Provider value){provider=value;}
    public static Result query(AbstractClientPlayer player,boolean left){
        return provider==null?FALLBACK:provider.query(player,left);
    }
}
