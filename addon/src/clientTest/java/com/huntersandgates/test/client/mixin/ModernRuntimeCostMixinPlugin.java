package com.huntersandgates.test.client.mixin;

import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** The observer is absent from ordinary clients and optional-runtime absence profiles. */
public final class ModernRuntimeCostMixinPlugin implements IMixinConfigPlugin {
    private boolean enabled;
    private boolean automobility;
    private boolean mtr;
    private boolean simpleplanes;
    @Override public void onLoad(String packageName) {
        var mods = FMLLoader.getLoadingModList();
        enabled = Boolean.getBoolean("huntersgates.modernSmoke") && mods != null
                && mods.getMods().stream().anyMatch(mod -> "hunter_society".equals(mod.getModId()));
        automobility = mods != null && mods.getMods().stream().anyMatch(mod -> "automobility".equals(mod.getModId()));
        mtr = mods != null && mods.getMods().stream().anyMatch(mod -> "mtr".equals(mod.getModId()));
        simpleplanes = mods != null && mods.getMods().stream().anyMatch(mod -> "simpleplanes".equals(mod.getModId()));
    }
    @Override public boolean shouldApplyMixin(String target, String mixin) {
        return enabled && (!mixin.endsWith(".NativeGarageStorageObservationMixin") || automobility)
                && (!mixin.endsWith(".NativeFerryBoardingPoseObservationMixin") || mtr)
                && (!mixin.contains(".NativeBoarding") || mtr)
                && (!mixin.endsWith(".NativeAircraftCollectionObservationMixin") || simpleplanes);
    }
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
