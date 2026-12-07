package com.huntersandgates.cityprovider.mixin;

import com.huntersandgates.cityprovider.CityMarketFrontagePolicy;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import me.daddychurchill.CityWorld.Clipboard.Clipboard;
import me.daddychurchill.CityWorld.Clipboard.PasteProvider.SchematicFamily;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Marks only the exact original market bytes parsed by the native schematic loader. */
@Mixin(value=Clipboard.class,remap=false)
public abstract class CityMarketClipboardMixin implements CityMarketFrontagePolicy.OwnedClipboard {
    @Unique private boolean huntersgates$ownedMarket;
    @Override public boolean huntersgates$isOwnedMarket(){return huntersgates$ownedMarket;}
    @Override public void huntersgates$markOwnedMarket(){huntersgates$ownedMarket=true;}

    @WrapMethod(method="load(Ljava/lang/String;Lme/daddychurchill/CityWorld/Clipboard/PasteProvider$SchematicFamily;Ljava/lang/String;Ljava/io/InputStream;Ljava/io/InputStream;)Lme/daddychurchill/CityWorld/Clipboard/Clipboard;",require=1)
    private static Clipboard huntersgates$originalMarket(String name,SchematicFamily family,String fileName,InputStream data,
            InputStream yml,Operation<Clipboard> original)throws IOException{
        if(!CityMarketFrontagePolicy.ownsSource(name,family,fileName))return original.call(name,family,fileName,data,yml);
        byte[] structure=CityMarketFrontagePolicy.verifiedBytes(data,false),sidecar=CityMarketFrontagePolicy.verifiedBytes(yml,true);
        Clipboard clip=original.call(name,family,fileName,new ByteArrayInputStream(structure),new ByteArrayInputStream(sidecar));
        ((CityMarketFrontagePolicy.OwnedClipboard)(Object)clip).huntersgates$markOwnedMarket();
        return clip;
    }
}
