package com.huntersandgates.worldgen.lostcities.mixin;

import com.huntersandgates.worldgen.lostcities.LostCitiesCompatibility;
import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Keeps both absent and unreviewed Lost Cities versions outside the adapter. */
public final class LostCitiesMixinPlugin implements IMixinConfigPlugin {
    private boolean supported;

    @Override
    public void onLoad(String mixinPackage) {
        LoadingModList mods = FMLLoader.getLoadingModList();
        supported = mods != null && mods.getMods().stream().anyMatch(mod ->
                LostCitiesCompatibility.MOD_ID.equals(mod.getModId())
                        && LostCitiesCompatibility.supports(mod.getVersion().toString()));
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (!supported) return false;
        return switch (targetClassName) {
            case "mcjty.lostcities.worldgen.lost.City" ->
                    "com.huntersandgates.worldgen.lostcities.mixin.CityFactorMixin".equals(mixinClassName);
            case "mcjty.lostcities.worldgen.lost.StructureAvoidance" ->
                    "com.huntersandgates.worldgen.lostcities.mixin.StructureAvoidanceMixin".equals(mixinClassName);
            default -> false;
        };
    }

    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
    @Override public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
