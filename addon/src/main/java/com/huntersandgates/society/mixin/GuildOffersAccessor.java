package com.huntersandgates.society.mixin;

import com.nexshey.huntersociety.data.HunterRecruitmentOffer;
import java.util.Map;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Native exposes a read-only offer collection; only closed extension-owned receipts are pruned through this owner. */
@Pseudo
@Mixin(targets="com.nexshey.huntersociety.data.HunterSocietySavedData",remap=false)
public interface GuildOffersAccessor {
    @Accessor("hunterRecruitmentOffers")
    Map<UUID,HunterRecruitmentOffer> huntersgates$recruitmentOffers();
}
