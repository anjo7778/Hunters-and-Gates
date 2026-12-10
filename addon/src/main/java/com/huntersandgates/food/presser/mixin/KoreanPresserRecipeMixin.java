package com.huntersandgates.food.presser.mixin;

import com.huntersandgates.food.compat.PresserRecipeTable;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.ArrayList;
import java.util.List;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Exact Korean Delight 2.0.0-b1 table writer. Keep all original recipe
 * construction and order; the six native field reads in init (clear and
 * five adds) see a private list. Publish only after the original returns. */
@Pseudo
@Mixin(targets = "club.someoneice.koreanfood.common.PresserRecipe", remap = false)
public abstract class KoreanPresserRecipeMixin {
    @Shadow @Final @Mutable public static List<Object> RECIPES;
    @Unique private static final ThreadLocal<List<Object>> huntersgates$staged = new ThreadLocal<>();

    @Inject(method = "<clinit>", at = @At("RETURN"), require = 1, remap = false)
    private static void huntersgates$stableTable(CallbackInfo callback) {
        var table = new PresserRecipeTable<Object>();
        table.publish(RECIPES);
        RECIPES = table;
    }

    @WrapMethod(method = "init()V")
    private static void huntersgates$publishCompletedGeneration(Operation<Void> original) {
        if (!(RECIPES instanceof PresserRecipeTable<?>)) {
            throw new IllegalStateException("Pinned Korean presser table adapter was not installed");
        }
        @SuppressWarnings("unchecked")
        var table = (PresserRecipeTable<Object>) RECIPES;
        synchronized (table) {
            if (huntersgates$staged.get() != null) {
                throw new IllegalStateException("Recursive native presser initialization");
            }
            var staging = new ArrayList<Object>();
            huntersgates$staged.set(staging);
            try {
                original.call();
                table.publish(staging);
            } finally {
                huntersgates$staged.remove();
            }
        }
    }

    @Redirect(method = "init()V", at = @At(value = "FIELD",
            target = "Lclub/someoneice/koreanfood/common/PresserRecipe;RECIPES:Ljava/util/List;",
            opcode = Opcodes.GETSTATIC, remap = false),
            require = 6, expect = 6, allow = 6, remap = false)
    private static List<Object> huntersgates$privateNativeRebuild() {
        var staging = huntersgates$staged.get();
        if (staging == null) throw new IllegalStateException("Native presser writer escaped the rebuild boundary");
        return staging;
    }
}
