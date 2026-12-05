package com.huntersandgates.families.sans.gametest.mixin;

import java.util.Collection;
import net.minecraft.gametest.framework.GameTestRegistry;
import net.minecraft.gametest.framework.TestFunction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Opt-in native selection; both integrated selectors share the same interpretation. */
@Mixin(GameTestRegistry.class)
public abstract class JudgmentGameTestSelectionMixin {
    @Inject(method="getAllTestFunctions",at=@At("RETURN"),cancellable=true)
    private static void selectNativeTests(CallbackInfoReturnable<Collection<TestFunction>> result){
        String filter=System.getProperty("huntersgates.gameTestFilter","").trim();
        if(filter.isEmpty())return;
        var pattern=com.huntersandgates.test.support.NativeTestFilter.pattern(filter);
        var selected=result.getReturnValue().stream().filter(test->pattern.matcher(test.testName()).find()).toList();
        if(selected.isEmpty())throw new IllegalArgumentException("No native GameTest matches "+filter);
        result.setReturnValue(selected);
    }
}
