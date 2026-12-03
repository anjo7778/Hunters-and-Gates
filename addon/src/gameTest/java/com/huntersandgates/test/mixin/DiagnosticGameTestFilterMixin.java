package com.huntersandgates.test.mixin;

import java.util.Collection;
import net.minecraft.gametest.framework.GameTestRegistry;
import net.minecraft.gametest.framework.TestFunction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Test-mod-only diagnostic selection. Ordinary and CI runs retain every registered native test. */
@Mixin(GameTestRegistry.class)
public abstract class DiagnosticGameTestFilterMixin {
    @Inject(method="getAllTestFunctions",at=@At("RETURN"),cancellable=true)
    private static void hg$selectDiagnosticTests(CallbackInfoReturnable<Collection<TestFunction>> callback) {
        String expression=System.getProperty("huntersgates.gameTestFilter", "");
        if(Boolean.getBoolean("huntersgates.godAcquisition")) {
            // A first discovery consumes a world-unique ledger. Its explicit
            // always-fresh run must execute exactly this required generated
            // test, never zero cases or the ordinary controlled custody suite.
            String identity="huntersgates:god_native_acquisition";
            if(!expression.equals("^huntersgates:god_native_acquisition$"))
                throw new IllegalArgumentException("God acquisition requires its fixed native test identity");
            var selected=callback.getReturnValue().stream().filter(t->t.testName().equals(identity)).toList();
            if(selected.size()!=1||!selected.getFirst().required())
                throw new IllegalArgumentException("God acquisition must register exactly one required native test: "+selected.size());
            com.mojang.logging.LogUtils.getLogger().info("HG_GOD_ACQUISITION_SELECTION: one required fresh-world native test: {}",identity);
            callback.setReturnValue(selected);
            return;
        }
        if(expression.isEmpty())return;
        // The exact required Phase 6 list now has 22 named cases. Retain a
        // finite test-only bound while admitting the expanded literal filter.
        if(expression.length()>4096)throw new IllegalArgumentException("Diagnostic GameTest filter is too large");
        var pattern=java.util.regex.Pattern.compile(expression,java.util.regex.Pattern.CASE_INSENSITIVE);
        var selected=callback.getReturnValue().stream().filter(t->pattern.matcher(t.testName()).find()).toList();
        if(selected.isEmpty())throw new IllegalArgumentException("Diagnostic GameTest filter selected no native tests: "+expression);
        com.mojang.logging.LogUtils.getLogger().warn("HG_DIAGNOSTIC_ONLY: {} of {} native tests selected by {}; this is not a full acceptance run",
                selected.size(),callback.getReturnValue().size(),expression);
        callback.setReturnValue(selected);
    }
}
