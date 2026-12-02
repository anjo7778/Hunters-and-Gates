package com.huntersandgates.worldgen.lostcities.mixin;

import com.huntersandgates.worldgen.WorldCityServer;
import com.huntersandgates.worldgen.lostcities.LostCitiesIntegration;
import mcjty.lostcities.worldgen.lost.BuildingInfo;
import mcjty.lostcities.worldgen.lost.Orientation;
import mcjty.lostcities.worldgen.street.PlannedBridgeInfo;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Native bridge planning searches endpoints before testing the configured chance.
 * A zero-chance owned profile cannot create a span; avoid its unused, distant
 * BuildingInfo lookups while a bounded coordinated transaction is being prepared.
 */
@Pseudo
@Mixin(targets = "mcjty.lostcities.worldgen.street.HierarchicalBridgePlanner", remap = false)
public abstract class DisabledPlannedBridgeMixin {
    @Inject(method = "getBridgeInfo(Lmcjty/lostcities/worldgen/lost/BuildingInfo;Lmcjty/lostcities/worldgen/lost/Orientation;)Lmcjty/lostcities/worldgen/street/PlannedBridgeInfo;",
            at = @At("HEAD"), cancellable = true, require = 1, allow = 1)
    private static void hg$skipDisabledCoordinatedBridge(BuildingInfo source, Orientation orientation,
                                                        CallbackInfoReturnable<PlannedBridgeInfo> callback) {
        if (source == null || !(source.profile.PLANNED_PRIMARY_BRIDGE_CHANCE <= 0)
                || !LostCitiesIntegration.PROFILE.equals(source.profile.getName())) return;
        var world = source.provider.getWorld();
        if (world == null) return;
        var level = world.getLevel();
        if (level != null && Level.OVERWORLD.equals(level.dimension())
                && WorldCityServer.coordinatedDomainsFor(level).isPresent()) callback.setReturnValue(null);
    }
}
