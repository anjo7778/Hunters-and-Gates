package com.huntersandgates.society.mixin;

import com.huntersandgates.society.commerce.GuildOrganizationService;
import com.nexshey.huntersociety.data.HunterRecruitmentOffer;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.solocraft.guild.GuildData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Native acceptance rechecks office funding and regional policy before its authoritative payment path. */
@Pseudo
@Mixin(targets="com.nexshey.huntersociety.market.HunterRecruitmentContractManager",remap=false)
abstract class GuildBranchRecruitmentMixin {
    @Inject(method="interestScore",at=@At("HEAD"),cancellable=true,remap=false)
    private static void huntersgates$lawfulRegionalOffer(GuildData guild,SocietyHunterProfile hunter,HunterRecruitmentOffer offer,
                                                        HunterSocietySavedData data,long cycle,CallbackInfoReturnable<Integer> cir){
        var server=ServerLifecycleHooks.getCurrentServer();
        if(server!=null&&server.isSameThread()&&!GuildOrganizationService.permitsOffer(server,data,guild,hunter,offer,cycle))cir.setReturnValue(1);
    }
}
