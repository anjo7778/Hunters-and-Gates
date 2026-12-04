package com.huntersandgates.society.mixin;

import com.huntersandgates.citylife.CityLifeState.JourneyKind;
import com.huntersandgates.citylife.HunterCityTravel;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets="com.nexshey.huntersociety.gate.GateBreakResponseManager",remap=false)
public abstract class CityHunterEmergencyTravelMixin {
    @WrapOperation(method={"ensureResponse","maybeAddRareCanonResponder","driveCombat"},at=@At(value="INVOKE",
            target="Lcom/nexshey/huntersociety/presence/HunterPresenceManager;anchorProfileAt(Lnet/minecraft/server/MinecraftServer;Lcom/nexshey/huntersociety/data/SocietyHunterProfile;Lnet/minecraft/core/BlockPos;Ljava/util/UUID;)Z"))
    private static boolean hg$travelBeforeCombat(MinecraftServer server,SocietyHunterProfile profile,BlockPos target,UUID incident,Operation<Boolean> nativeAnchor){
        Boolean result=HunterCityTravel.request(server,profile,incident,target,JourneyKind.EMERGENCY);
        return result==null?nativeAnchor.call(server,profile,target,incident):result;
    }
}
