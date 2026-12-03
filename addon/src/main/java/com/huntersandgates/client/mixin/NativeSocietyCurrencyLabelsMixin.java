package com.huntersandgates.client.mixin;

import com.huntersandgates.society.WorldCurrencyLabels;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pinned SLHS public shop/guild labels. Private System screens and native NBT keys are untouched. */
@Pseudo
@Mixin(targets="com.nexshey.huntersociety.client.HunterSocietyHubScreen",remap=false)
public abstract class NativeSocietyCurrencyLabelsMixin {
    @ModifyConstant(method={"renderOverview","renderFinances","amountModalHint","amountModalDescription"},
            constant={@Constant(stringValue="Available Gold"),@Constant(stringValue="Your SLR Gold"),
                    @Constant(stringValue="Personal SLR Gold"),@Constant(stringValue="Deposit Gold"),
                    @Constant(stringValue="Withdraw Gold"),@Constant(stringValue="Gold to deposit"),
                    @Constant(stringValue="Gold to withdraw"),
                    @Constant(stringValue="Offer Gold to acquire this Gate's operating and mining rights from the current guild."),
                    @Constant(stringValue="Move personal SLR Gold into the Guild Treasury. Guild operations and market deals spend from this account."),
                    @Constant(stringValue="Move Gold from the Guild Treasury back to your personal SLR balance. Only the Guild Master can withdraw."),
                    @Constant(stringValue="Sell stored Mana Crystals at SLR's normal Gold conversion value. Proceeds go directly to Guild Treasury.")},require=11)
    private String huntersgates$publicCurrencyLabel(String original) {
        return WorldCurrencyLabels.nativeLabel(original);
    }

    @ModifyConstant(method="<clinit>",constant=@Constant(stringValue="Available Funds (SLR Gold)"),require=1)
    private static String huntersgates$debugCurrencyLabel(String original) {
        return WorldCurrencyLabels.nativeLabel(original);
    }

    @Inject(method="money(J)Ljava/lang/String;",at=@At("RETURN"),cancellable=true,require=1)
    private static void huntersgates$publicCurrencyUnit(long amount,CallbackInfoReturnable<String> callback) {
        callback.setReturnValue(callback.getReturnValue()+" Cr");
    }
}
