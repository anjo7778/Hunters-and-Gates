package com.huntersandgates.test.client.mixin;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Observers exist only in the explicitly selected disposable rendered clash test. */
public final class ClashFeedbackMixinPlugin implements IMixinConfigPlugin {
    public void onLoad(String mixinPackage) {}
    public String getRefMapperConfig() { return null; }
    public boolean shouldApplyMixin(String target, String mixin) {
        return Boolean.getBoolean("huntersgates.clashFeedbackClient")
                && (target.equals("com.huntersandgates.client.appearance.ClientCombatFeedback")
                        && mixin.equals("com.huntersandgates.test.client.mixin.CombatFeedbackObservationMixin")
                    || target.equals("com.huntersandgates.entity.PowerConstructEntity")
                        && mixin.equals("com.huntersandgates.test.client.mixin.ProjectileFlightObservationMixin"));
    }
    public void acceptTargets(Set<String> mine, Set<String> others) {}
    public List<String> getMixins() { return null; }
    public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
