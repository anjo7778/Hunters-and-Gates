package com.huntersandgates.society.mixin;

import com.huntersandgates.citylife.CityLifeState.JourneyKind;
import com.huntersandgates.citylife.HunterCityTravel;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="com.nexshey.huntersociety.hunter.IndependentHunterWorldRuntime",remap=false)
public abstract class CityHunterIndependentTravelMixin {
    @Inject(method="setAnchor",at=@At("HEAD"),cancellable=true)
    private static void hg$approachFromCity(ServerLevel level,Entity gate,SocietyHunterProfile profile,UUID group,double angle,double radius,long now,CallbackInfo callback){
        if(profile.operationalState!=HunterOperationalState.TRAVELING_TO_GATE&&profile.operationalState!=HunterOperationalState.TRAVELING)return;
        BlockPos target=BlockPos.containing(gate.getX()+Math.cos(angle)*radius,gate.getY(),gate.getZ()+Math.sin(angle)*radius);
        if(level.hasChunkAt(target))target=new BlockPos(target.getX(),level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,target.getX(),target.getZ()),target.getZ());
        if(HunterCityTravel.request(level.getServer(),profile,group,target,JourneyKind.INDEPENDENT_GATE)!=null)callback.cancel();
    }
    @WrapOperation(method="advanceGroups",at=@At(value="INVOKE",target="Lcom/nexshey/huntersociety/hunter/IndependentHunterWorldRuntime;maxDue(Ljava/util/List;)J"))
    private static long hg$arrivalBeforePreparation(List<SocietyHunterProfile> profiles,Operation<Long> nativeDue,@Local(argsOnly=true) ServerLevel level){
        return HunterCityTravel.pending(level,profiles)?Long.MAX_VALUE:nativeDue.call(profiles);
    }
    @Inject(method="groupNearGate",at=@At("HEAD"),cancellable=true)
    private static void hg$allMembersArrived(ServerLevel level,Entity gate,List<SocietyHunterProfile> profiles,double radius,CallbackInfoReturnable<Boolean> callback){
        if(HunterCityTravel.pending(level,profiles))callback.setReturnValue(false);
    }
    @Inject(method="navigatePhysicalMembers",at=@At("HEAD"),cancellable=true)
    private static void hg$preserveBoardingNavigation(ServerLevel level,Entity gate,List<SocietyHunterProfile> profiles,CallbackInfo callback){
        if(HunterCityTravel.pending(level,profiles))callback.cancel();
    }
}
