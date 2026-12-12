package com.huntersandgates.mixin.client;

import com.huntersandgates.families.sans.ranged.RangedSkillDescriptions;
import com.huntersandgates.monarch.input.client.MonarchInputClient;
import net.minecraft.resources.ResourceLocation;
import net.solocraft.api.skill.HunterAbility;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Client presentation only, on the inspected pinned native record accessors.
 * The registered identity and learned name are never replaced. */
@Mixin(value=HunterAbility.class,remap=false)
public abstract class RangedSkillDescriptionsMixin {
    @Shadow public abstract ResourceLocation id();
    private java.util.Optional<RangedSkillDescriptions.Text> huntersgates$rangedText(){
        return MonarchInputClient.rangedPresentation()&&id().getNamespace().equals("huntersgates")
                ? RangedSkillDescriptions.forRoot(id().getPath()) : java.util.Optional.empty();
    }
    @Inject(method="summary()Ljava/lang/String;",at=@At("HEAD"),cancellable=true,remap=false)
    private void huntersgates$rangedSummary(CallbackInfoReturnable<String> result){
        huntersgates$rangedText().map(RangedSkillDescriptions.Text::summary).ifPresent(result::setReturnValue);
    }
    @Inject(method="detail()Ljava/lang/String;",at=@At("HEAD"),cancellable=true,remap=false)
    private void huntersgates$rangedDetail(CallbackInfoReturnable<String> result){
        huntersgates$rangedText().map(RangedSkillDescriptions.Text::detail).ifPresent(result::setReturnValue);
    }
}
