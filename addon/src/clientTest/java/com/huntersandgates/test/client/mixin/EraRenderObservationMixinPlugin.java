package com.huntersandgates.test.client.mixin;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** No bytecode observation is installed outside the explicit baseline era fixture. */
public final class EraRenderObservationMixinPlugin implements IMixinConfigPlugin {
    @Override public void onLoad(String mixinPackage) {}
    @Override public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return Boolean.getBoolean("huntersgates.eraSmoke")
                && targetClassName.equals("net.minecraft.client.renderer.chunk.SectionRenderDispatcher$RenderSection$RebuildTask")
                && mixinClassName.equals("com.huntersandgates.test.client.mixin.EraSectionCompiledObservationMixin");
    }
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo info) {}
    @Override public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo info) {}
}
