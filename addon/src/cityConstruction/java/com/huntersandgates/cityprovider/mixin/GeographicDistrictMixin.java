package com.huntersandgates.cityprovider.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.huntersandgates.worldgen.SettlementZoning;
import me.daddychurchill.CityWorld.Context.*;
import me.daddychurchill.CityWorld.Plugins.ShapeProvider_Vanilla;
import me.daddychurchill.CityWorld.Support.PlatMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Native contexts retain their original lot/park/spacing rules; each candidate platmap gets its own bounded context. */
@Mixin(value=ShapeProvider_Vanilla.class,remap=false)
public abstract class GeographicDistrictMixin {
    @ModifyReturnValue(method="getContext(Lme/daddychurchill/CityWorld/Support/PlatMap;)Lme/daddychurchill/CityWorld/Context/DataContext;",at=@At("RETURN"),require=1)
    private DataContext hg$settlementDistrict(DataContext original,PlatMap platmap){
        var generator=platmap.generator;
        var mask=((CityWorldConstructionMaskAccess)(Object)generator).hg$constructionMask();
        if(!(mask instanceof com.huntersandgates.cityprovider.GeographicConstructionPolicy policy)||!policy.geographic())return original;
        var site=generator.citySites.siteAt((platmap.originX+PlatMap.Width/2)*16,(platmap.originZ+PlatMap.Width/2)*16);
        if(site==null)return original;
        var zoning=SettlementZoning.forRadius(site.radius());DataContext context;
        if(original instanceof HighriseContext){
            context=switch(zoning.band()){
                case TOWN->new LowriseContext(generator);
                case CITY->new MidriseContext(generator);
                case LARGE_CITY->new HighriseContext(generator);
            };
        }else if(original instanceof MidriseContext){
            context=zoning.band()==SettlementZoning.Band.TOWN?new LowriseContext(generator):new MidriseContext(generator);
        }else if(original instanceof LowriseContext)context=new LowriseContext(generator);
        else return original; // Original nature, housing, civic and park contexts keep their native rules.
        context.maximumFloorsAbove=Math.min(context.maximumFloorsAbove,zoning.maximumFloors());
        return context;
    }
}
