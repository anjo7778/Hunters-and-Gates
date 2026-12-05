package com.huntersandgates.monster;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A short original-navigation reposition after learned projectile danger. It never changes damage or speed attributes. */
final class MonsterAdaptationGoal extends Goal {
    private final MonsterGuardEntity guard;
    private long nextAttempt, until;
    private Path route;
    private LivingEntity target;
    private int attempts;

    MonsterAdaptationGoal(MonsterGuardEntity guard) {
        this.guard = guard;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override public boolean canUse() {
        long now = guard.level().getGameTime();
        if (now < nextAttempt || guard.retreating() || guard.isNoAi()) return false;
        nextAttempt = now > Long.MAX_VALUE - 40 ? Long.MAX_VALUE : now + 40;
        target = guard.getTarget();
        int observations = MonsterAdaptationRuntime.observations(guard, target);
        if (observations < 2 || target == null || guard.distanceToSqr(target) < 25
                || !MonsterTerrain.loadedArea(guard.level(), guard.blockPosition(), 32)) return false;
        Vec3 toward = target.position().subtract(guard.position()).multiply(1, 0, 1).normalize();
        if (toward.lengthSqr() < .5) return false;
        Vec3 lateral = new Vec3(-toward.z, 0, toward.x);
        int firstSide = ((guard.individualId().getLeastSignificantBits() ^ attempts++) & 1) == 0 ? 1 : -1;
        // Twelve bounded candidate positions. Every block read stays in already loaded terrain.
        for (int length : new int[] {3, 5}) for (int side : new int[] {firstSide, -firstSide})
            for (int dy : new int[] {0, 1, -1}) {
                Vec3 candidate = guard.position().add(lateral.scale(length * side)).subtract(toward.scale(1.5));
                BlockPos destination = BlockPos.containing(candidate).offset(0, dy, 0);
                if (!guard.isWithinRestriction(destination) || !MonsterTerrain.loadedArea(guard.level(), destination, 2)
                        || !guard.level().getWorldBorder().isWithinBounds(destination)
                        || !guard.level().getFluidState(destination).isEmpty()) continue;
                boolean cover = guard.level().clip(new ClipContext(target.getEyePosition(),
                        Vec3.atBottomCenterOf(destination).add(0, guard.getEyeHeight(), 0),
                        ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, guard)).getType() == HitResult.Type.BLOCK;
                if (!(MonsterAdaptation.seeksCover(guard.species()) && cover) && observations < 3) continue;
                var path = guard.getNavigation().createPath(destination, 0);
                if (path == null || !path.canReach() || path.getNodeCount() < 2 || !permitted(path)) continue;
                route = path;
                return true;
            }
        target = null;
        return false;
    }

    @Override public void start() {
        long now = guard.level().getGameTime();
        until = now > Long.MAX_VALUE - 20 ? Long.MAX_VALUE : now + 20;
        guard.adaptingRoute(guard.getNavigation().moveTo(route, 1.0));
    }
    @Override public boolean canContinueToUse() {
        return guard.adaptingRoute() && MonsterGuardRuntime.evolutionOwner(guard) != null
                && guard.level().getGameTime() < until && !guard.getNavigation().isDone()
                && guard.getNavigation().getPath() == route && permitted(route)
                && !guard.retreating() && guard.getTarget() == target && target != null && target.isAlive()
                && !target.isRemoved() && target.level() == guard.level();
    }
    @Override public void tick() {
        // A lost view may complete the already admitted short path, but reveals no new target position.
        if (MonsterAdaptationRuntime.visibleEnemy(guard, target)) guard.getLookControl().setLookAt(target, 30, 30);
    }
    @Override public void stop() {
        guard.adaptingRoute(false);
        if (guard.getNavigation().getPath() == route) guard.getNavigation().stop();
        route = null; target = null;
    }
    /** Native pathfinding may detour outside a Mob's home even when its final node is inside. */
    private boolean permitted(Path path) {
        if (path == null || path.getNodeCount() > 128) return false;
        for (int i = path.getNextNodeIndex(); i < path.getNodeCount(); i++) {
            var node = path.getNode(i); var position = new BlockPos(node.x, node.y, node.z);
            if (!guard.isWithinRestriction(position) || !guard.level().getWorldBorder().isWithinBounds(position)
                    || !MonsterTerrain.loadedArea(guard.level(), position, 2)) return false;
        }
        return true;
    }
}
