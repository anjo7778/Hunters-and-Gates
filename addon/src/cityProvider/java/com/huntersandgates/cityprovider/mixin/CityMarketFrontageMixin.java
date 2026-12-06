package com.huntersandgates.cityprovider.mixin;

import com.huntersandgates.cityprovider.CityMarketFrontagePolicy;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.ArrayList;
import java.util.List;
import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Clipboard.Clipboard;
import me.daddychurchill.CityWorld.Plugins.ShapeProvider;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.PlatMap;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the native bounded matcher and placement; rejects only unsupported original-market admission. */
@Mixin(value=PlatMap.class,remap=false)
public abstract class CityMarketFrontageMixin {
    // Lazy-null fields: a Mixin initializer must not erase observations made during the target constructor.
    @Unique private List<CityMarketFrontagePolicy.Placement> huntersgates$markets;
    @Unique private RuntimeException huntersgates$marketFailure;
    @Shadow private boolean placeClipByDriveway(CityWorldGenerator generator,Odds odds,Clipboard clip){throw new AssertionError("Native shadow");}

    @WrapMethod(method="placeSpecificClip(Lme/daddychurchill/CityWorld/CityWorldGenerator;Lme/daddychurchill/CityWorld/Support/Odds;Lme/daddychurchill/CityWorld/Clipboard/Clipboard;)Z",require=1)
    private boolean huntersgates$requireFrontage(CityWorldGenerator generator,Odds odds,Clipboard clip,Operation<Boolean> original){
        if(!CityMarketFrontagePolicy.applies(clip))return original.call(generator,odds,clip);
        if(huntersgates$marketFailure!=null)throw huntersgates$marketFailure;
        int before=huntersgates$markets==null?0:huntersgates$markets.size();
        try{
            boolean placed=placeClipByDriveway(generator,odds,clip);
            int after=huntersgates$markets==null?0:huntersgates$markets.size();
            if(after!=before+(placed?1:0))throw new IllegalStateException("Native market placement result lacks its complete footprint witness");
            return placed; // No ordinary no-frontage fallback for this exact original asset.
        }catch(RuntimeException failure){huntersgates$marketFailure=failure;throw failure;}
    }

    @WrapOperation(method="placeClipByDriveway",at=@At(value="INVOKE",target="Lme/daddychurchill/CityWorld/Support/PlatMap;isNaturalLots(IIII)Z",remap=false),require=1,allow=1,remap=false)
    private boolean huntersgates$wholeFootprint(PlatMap map,int x,int z,int width,int length,Operation<Boolean> original,
            @Local(argsOnly=true) CityWorldGenerator generator,@Local(argsOnly=true) Clipboard clip){
        return original.call(map,x,z,width,length)&&(!CityMarketFrontagePolicy.applies(clip)
                ||CityMarketFrontagePolicy.permitsFootprint(map,generator,x,z,width,length));
    }

    @WrapOperation(method="placeClipByDriveway",at=@At(value="INVOKE",target="Lme/daddychurchill/CityWorld/Support/PlatMap;isExistingRoad(II)Z",remap=false),require=4,allow=4,remap=false)
    private boolean huntersgates$actualRoad(PlatMap map,int x,int z,Operation<Boolean> original,@Local(argsOnly=true) Clipboard clip){
        return original.call(map,x,z)&&(!CityMarketFrontagePolicy.applies(clip)||CityMarketFrontagePolicy.nativeRoad(map,x,z));
    }

    @WrapOperation(method="placeClipByDriveway",at=@At(value="INVOKE",target="Lme/daddychurchill/CityWorld/Support/PlatMap;placeSpecificClip(Lme/daddychurchill/CityWorld/CityWorldGenerator;Lme/daddychurchill/CityWorld/Support/Odds;Lme/daddychurchill/CityWorld/Clipboard/Clipboard;IILnet/minecraft/world/level/block/Rotation;Lnet/minecraft/world/level/block/Mirror;)V",remap=false),require=1,allow=1,remap=false)
    private void huntersgates$observeNativePlacement(PlatMap map,CityWorldGenerator generator,Odds odds,Clipboard clip,int x,int z,
            Rotation rotation,Mirror mirror,Operation<Void> original){
        if(!CityMarketFrontagePolicy.applies(clip)){original.call(map,generator,odds,clip,x,z,rotation,mirror);return;}
        int width=clip.footprintChunkX(rotation),length=clip.footprintChunkZ(rotation);
        if(map!=(Object)this||!map.isNaturalLots(x,z,width,length)||!map.isBuildableLots(x,z,width,length)
                ||!map.footprintInBiome(generator,clip,x,z,width,length)
                ||!CityMarketFrontagePolicy.permitsFootprint(map,generator,x,z,width,length))
            throw new IllegalStateException("Native selected market footprint is no longer admissible");
        original.call(map,generator,odds,clip,x,z,rotation,mirror);
        var observed=CityMarketFrontagePolicy.observePlacement(map,clip,x,z,rotation);
        if(huntersgates$markets==null)huntersgates$markets=new ArrayList<>();
        huntersgates$markets.add(observed);
    }

    // Both the early wilderness return and normal return are outside ShapeProvider.populateLots's catch.
    @Inject(method="<init>(Lme/daddychurchill/CityWorld/CityWorldGenerator;Lme/daddychurchill/CityWorld/Plugins/ShapeProvider;II)V",
            at=@At("RETURN"),require=2,allow=2,remap=false)
    private void huntersgates$beforePlanPublication(CityWorldGenerator generator,ShapeProvider shape,int originX,int originZ,CallbackInfo ci){
        if(huntersgates$marketFailure!=null)
            throw new IllegalStateException("Original market admission failed before native plan publication",huntersgates$marketFailure);
        if(huntersgates$markets!=null)for(var market:huntersgates$markets)market.requireIntact((PlatMap)(Object)this);
    }
}
