package com.huntersandgates.families.sans.gametest.mixin;

import java.util.Collection;
import java.util.Arrays;
import java.util.Locale;
import net.minecraft.gametest.framework.GameTestRegistry;
import net.minecraft.gametest.framework.TestFunction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Opt-in comma-separated native test-name substrings. Unset runs the complete suite. */
@Mixin(GameTestRegistry.class)
public abstract class JudgmentGameTestSelectionMixin {
    @Inject(method="getAllTestFunctions",at=@At("RETURN"),cancellable=true)
    private static void selectNativeTests(CallbackInfoReturnable<Collection<TestFunction>> result){
        String filter=System.getProperty("huntersgates.gameTestFilter","").trim().toLowerCase(Locale.ROOT);
        if(filter.isEmpty())return;
        var terms=Arrays.stream(filter.split(",")).map(String::trim).filter(term->!term.isEmpty()).toList();
        var selected=result.getReturnValue().stream().filter(test->terms.stream()
                .anyMatch(term->test.testName().toLowerCase(Locale.ROOT).contains(term))).toList();
        if(selected.isEmpty())throw new IllegalArgumentException("No native GameTest matches "+filter);
        result.setReturnValue(selected);
    }
}
