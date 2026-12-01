package com.huntersandgates.test.client.mixin;

import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Diagnostics are absent outside explicit disposable city fixtures and the exact reviewed native version. */
public final class CityAuditMixinPlugin implements IMixinConfigPlugin {
    private boolean supported;

    @Override public void onLoad(String mixinPackage) {
        LoadingModList mods = FMLLoader.getLoadingModList();
        supported = (Boolean.getBoolean("huntersgates.cityAudit") || Boolean.getBoolean("huntersgates.citySmoke"))
                && mods != null && mods.getMods().stream().anyMatch(mod ->
                "lostcities".equals(mod.getModId()) && "1.21-8.4.8".equals(mod.getVersion().toString()));
    }

    @Override public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return supported && ("mcjty.lostcities.worldgen.LostCityTerrainFeature".equals(targetClassName)
                && "com.huntersandgates.test.client.mixin.NativeCityGenerationMixin".equals(mixinClassName)
                || "net.minecraft.server.level.WorldGenRegion".equals(targetClassName)
                && "com.huntersandgates.test.client.mixin.WorldGenRegionFeatureWriteMixin".equals(mixinClassName)
                || "com.huntersandgates.worldgen.CityFoundations".equals(targetClassName)
                && "com.huntersandgates.test.client.mixin.CityFoundationEvidenceMixin".equals(mixinClassName));
    }

    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
    @Override public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
