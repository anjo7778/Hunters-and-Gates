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
    private String providerVersion;

    @Override
    public void onLoad(String mixinPackage) {
        LoadingModList mods = FMLLoader.getLoadingModList();
        providerVersion = mods == null ? null : mods.getMods().stream().filter(mod -> "cityworld".equals(mod.getModId()))
                .map(mod -> mod.getVersion().toString()).findFirst().orElse(null);
        supported = mods != null && mods.getMods().stream().anyMatch(mod ->
                LostCitiesCompatibility.MOD_ID.equals(mod.getModId())
                        && LostCitiesCompatibility.supports(mod.getVersion().toString()));
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (com.huntersandgates.worldgen.CityGenerationHookPolicy.providerLifecycle(providerVersion,targetClassName,mixinClassName))return true;
        if (!supported) return false;
        return switch (targetClassName) {
            case "mcjty.lostcities.worldgen.lost.City" ->
                    "com.huntersandgates.worldgen.lostcities.mixin.CityFactorMixin".equals(mixinClassName)
                    || "com.huntersandgates.worldgen.lostcities.mixin.ModernRoadCityReservationMixin".equals(mixinClassName);
            case "mcjty.lostcities.worldgen.lost.BuildingInfo" ->
                    "com.huntersandgates.worldgen.lostcities.mixin.ModernRoadCityGradeMixin".equals(mixinClassName);
            case "mcjty.lostcities.worldgen.lost.StructureAvoidance" ->
                    "com.huntersandgates.worldgen.lostcities.mixin.StructureAvoidanceMixin".equals(mixinClassName);
            case "mcjty.lostcities.worldgen.street.HierarchicalBridgePlanner" ->
                    "com.huntersandgates.worldgen.lostcities.mixin.DisabledPlannedBridgeMixin".equals(mixinClassName);
            case "net.minecraft.server.level.ChunkMap" ->
                    "com.huntersandgates.worldgen.lostcities.mixin.ChunkMapCityGenerationMixin".equals(mixinClassName);
            case "net.minecraft.server.level.ServerChunkCache" ->
                    "com.huntersandgates.worldgen.lostcities.mixin.ServerChunkCacheCityGenerationMixin".equals(mixinClassName);
            case "net.minecraft.server.level.GenerationChunkHolder" ->
                    "com.huntersandgates.worldgen.lostcities.mixin.GenerationChunkHolderCityGenerationMixin".equals(mixinClassName);
            case "mcjty.lostcities.worldgen.LostCityTerrainFeature" ->
                    "com.huntersandgates.worldgen.lostcities.mixin.CityConstructionVolumeMixin".equals(mixinClassName);
            case "net.minecraft.world.level.levelgen.placement.PlacedFeature" ->
                    "com.huntersandgates.worldgen.lostcities.mixin.CityPlacedFeatureMixin".equals(mixinClassName);
            case "net.minecraft.server.level.WorldGenRegion" ->
                    "com.huntersandgates.worldgen.lostcities.mixin.CityFeatureWriteProtectionMixin".equals(mixinClassName);
            case "mcjty.lostcities.setup.Config" ->
                    "com.huntersandgates.worldgen.lostcities.mixin.LostCitiesConfigAccessor".equals(mixinClassName);
            case "mcjty.lostcities.setup.ForgeEventHandlers" ->
                    "com.huntersandgates.worldgen.lostcities.mixin.LostCitiesServerStoppingMixin".equals(mixinClassName);
            case "net.minecraft.server.MinecraftServer" ->
                    "com.huntersandgates.worldgen.lostcities.mixin.MinecraftServerCityCleanupMixin".equals(mixinClassName);
            default -> false;
        };
    }

    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
    @Override public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
