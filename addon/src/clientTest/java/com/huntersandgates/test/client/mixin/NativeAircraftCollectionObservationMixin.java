package com.huntersandgates.test.client.mixin;

import com.huntersandgates.transport.aircraft.SimplePlanesAdapter;
import com.huntersandgates.transport.service.PrivateAircraftService;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Test-client only: observe the original clearance decision and immediately
 * sample its loaded geometry on refusal. Never change the original result. */
@Mixin(value = PrivateAircraftService.class, remap = false)
public abstract class NativeAircraftCollectionObservationMixin {
    @WrapOperation(method = "collect", at = @At(value = "INVOKE",
            target = "Lcom/huntersandgates/transport/aircraft/SimplePlanesAdapter;clear(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;ZLnet/minecraft/world/entity/Entity;)Z"),
            require = 1, allow = 1)
    private static boolean hg$observeClearance(ServerLevel level, Vec3 position,
            boolean verticalDeparture, Entity ignored, Operation<Boolean> operation) {
        boolean result = operation.call(level, position, verticalDeparture, ignored);
        if (!result) {
            try {
                hg$sampleRefusal(level, position, verticalDeparture, ignored);
            } catch (RuntimeException failure) {
                com.mojang.logging.LogUtils.getLogger().warn("HG_NATIVE_AIRCRAFT_CLEARANCE observer failed", failure);
            }
        }
        return result;
    }

    @Unique
    private static void hg$sampleRefusal(ServerLevel level, Vec3 position,
            boolean verticalDeparture, Entity ignored) {
        var space = SimplePlanesAdapter.envelope(position);
        var min = BlockPos.containing(space.minX, space.minY, space.minZ);
        var max = BlockPos.containing(space.maxX, space.maxY, space.maxZ);
        List<String> unloaded = new ArrayList<>();
        for (int x = min.getX() >> 4; x <= max.getX() >> 4; x++)
            for (int z = min.getZ() >> 4; z <= max.getZ() >> 4; z++)
                if (!level.hasChunk(x, z)) unloaded.add(x + "," + z);
        // Never request block or entity queries through an unloaded endpoint.
        if (!unloaded.isEmpty()) {
            com.mojang.logging.LogUtils.getLogger().info(
                    "HG_NATIVE_AIRCRAFT_CLEARANCE original=false tick={} position={} vertical={} unloaded={}",
                    level.getGameTime(), position, verticalDeparture, unloaded);
            return;
        }
        boolean noCollision = level.noCollision(ignored, space);
        List<String> bodies = level.getEntities(ignored, space, Entity::isAlive).stream().limit(12)
                .map(entity -> entity.getType() + "/" + entity.getUUID() + "/" + entity.position()).toList();
        List<String> collisions = new ArrayList<>();
        for (var shape : level.getBlockCollisions(ignored, space)) {
            collisions.add(shape.toString());
            if (collisions.size() == 12) break;
        }
        List<String> missingFloor = new ArrayList<>();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            var floor = BlockPos.containing(position.x + x, position.y - .01, position.z + z);
            var state = level.getBlockState(floor);
            if (state.getCollisionShape(level, floor).isEmpty()) missingFloor.add(floor + "=" + state);
        }
        List<String> overhead = new ArrayList<>();
        if (verticalDeparture) {
            scan: for (int x = min.getX(); x <= max.getX(); x++)
                for (int z = min.getZ(); z <= max.getZ(); z++)
                    for (int y = max.getY() + 1; y <= Math.min(level.getMaxBuildHeight() - 1, position.y + 47); y++) {
                        var block = new BlockPos(x, y, z);
                        var state = level.getBlockState(block);
                        if (!state.getCollisionShape(level, block).isEmpty()) {
                            overhead.add(block + "=" + state);
                            if (overhead.size() == 12) break scan;
                        }
                    }
        }
        com.mojang.logging.LogUtils.getLogger().info(
                "HG_NATIVE_AIRCRAFT_CLEARANCE original=false tick={} position={} vertical={} envelope={} "
                        + "noCollision={} bodiesSample={} collisionShapesSample={} missingFloor={} overheadSample={}",
                level.getGameTime(), position, verticalDeparture, space, noCollision,
                bodies, collisions, missingFloor, overhead);
    }
}
