package com.huntersandgates.cityprovider.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.yucareux.tellus.world.data.elevation.TellusElevationSource;
import java.io.BufferedInputStream;
import java.io.InputStream;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Preserve Tellus's 8 MiB file guard, decoder and stream ownership. Buffer only the
 * already opened local elevation tile, never downloads, missing files or saved chunks. */
@Mixin(value=TellusElevationSource.class,remap=false)
public abstract class NationalElevationInputMixin {
    @ModifyExpressionValue(
            method="readCachedTerrainRaster(Ljava/nio/file/Path;)Lcom/yucareux/tellus/world/data/elevation/ShortRaster;",
            at=@At(value="INVOKE",target="Ljava/nio/file/Files;newInputStream(Ljava/nio/file/Path;[Ljava/nio/file/OpenOption;)Ljava/io/InputStream;"),
            require=1,allow=1)
    private static InputStream hg$bufferLocalElevation(InputStream file) {
        if (!Boolean.getBoolean("huntersgates.cityGeographicCandidate")
                || !"national".equals(System.getProperty("huntersgates.cityGeographicPlan","national")))
            return file;
        return new BufferedInputStream(file,8192);
    }
}
