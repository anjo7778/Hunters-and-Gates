package com.huntersandgates.families.sans.clienttest.mixin;

import com.huntersandgates.families.sans.JudgmentTrialStore;
import java.util.function.Supplier;
import net.neoforged.neoforge.attachment.AttachmentType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Test source set only; never packaged in the production addon. */
@Mixin(value=JudgmentTrialStore.class,remap=false)
public interface JudgmentStoreClientTestAccess {
    @Accessor("STATE") static Supplier<AttachmentType<String>> state() { throw new AssertionError(); }
}
