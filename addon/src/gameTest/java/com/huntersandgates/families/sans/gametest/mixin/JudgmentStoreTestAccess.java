package com.huntersandgates.families.sans.gametest.mixin;

import com.huntersandgates.families.sans.JudgmentTrialStore;
import java.util.function.Supplier;
import net.neoforged.neoforge.attachment.AttachmentType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = JudgmentTrialStore.class, remap = false)
public interface JudgmentStoreTestAccess {
    @Accessor("STATE") static Supplier<AttachmentType<String>> state() { throw new AssertionError(); }
}
