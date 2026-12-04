package com.huntersandgates.test.mixin;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Literal properties avoid loading Society-dependent fixture classes here. */
public final class NativeOriginalLairRetentionPlugin implements IMixinConfigPlugin {
    public void onLoad(String name) {}
    public boolean shouldApplyMixin(String target, String mixin) {
        return Boolean.getBoolean("huntersgates.godAcquisition")
                || Boolean.getBoolean("huntersgates.npcAegisAcquisition");
    }
    public String getRefMapperConfig() { return null; }
    public void acceptTargets(Set<String> mine, Set<String> others) {}
    public List<String> getMixins() { return null; }
    public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
