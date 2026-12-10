package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.DevelopmentBlueprint;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.properties.BedPart;

/** Admission for one original worker's unfinished worksite, not a replacement
 * villager schedule, home allocator or sleep implementation. */
public final class CityWorksiteSleep {
    private CityWorksiteSleep() {}

    /** SleepInBed calls this before native bed alignment or sleeping state. */
    public static boolean mayStart(ServerLevel level, LivingEntity entity) {
        if (!(entity instanceof Villager body)) return true;
        var home = body.getBrain().getMemory(MemoryModuleType.HOME).orElse(null);
        return !unfinishedWorksiteHome(level, body, home);
    }

    /** Retire only this native body's own unauthorized HOME before REST can
     * turn it into a new walk target. Native POI release retains the original
     * ticket owner; no other memories, path, activity, pose or clock are set. */
    static void beforeTick(Entity entity) {
        if (!(entity instanceof Villager body) || !(body.level() instanceof ServerLevel level)
                || body.isSleeping()) return;
        var home = body.getBrain().getMemory(MemoryModuleType.HOME).orElse(null);
        if (!unfinishedWorksiteHome(level, body, home)) return;
        body.releasePoi(MemoryModuleType.HOME);
        // Do not erase a different home installed by another native callback.
        if (body.getBrain().getMemory(MemoryModuleType.HOME).filter(home::equals).isPresent())
            body.getBrain().eraseMemory(MemoryModuleType.HOME);
    }

    private static boolean unfinishedWorksiteHome(ServerLevel level, Villager body, GlobalPos home) {
        if (home == null || home.dimension() != level.dimension() || !level.getServer().isSameThread()
                || body.level() != level || !body.isAlive() || body.isRemoved() || body.isPassenger() || body.isSleeping()
                || !body.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG)
                || level.getEntity(body.getUUID()) != body || !level.hasChunkAt(home.pos())) return false;
        var state = CityLifeService.state(level.getServer());
        var plan = InfrastructureServer.planFor(level).orElse(null);
        if (!MunicipalPowerService.bound(state, plan)) return false;
        var worker = state.civilian(body.getUUID());
        if (worker == null || worker.health <= 0 || worker.job != CityLifeState.Job.ENGINEER
                || worker.routine != CityLifeState.Routine.WORKING || worker.trip != null || !worker.destination.isEmpty()) return false;
        var company = state.business(worker.workplace);
        if (company == null || !company.employees.contains(worker.id)) return false;
        for (var project : state.developments()) {
            if (project.commissioned || !worker.id.equals(project.worker) || !project.supplier.equals(company.facility)
                    || !worker.location.equals(project.supplier) && !worker.location.equals(project.anchor)) continue;
            var facility = plan.facility(project.facility).orElse(null);
            if (facility == null || !facility.municipalDevelopmentLot()
                    || !facility.usableBounds().contains(home.pos().getX() + .5, home.pos().getY(), home.pos().getZ() + .5)
                    || state.property(facility.id()) != null) continue;
            var steps = DevelopmentBlueprint.steps(facility);
            if (project.steps != steps.size() || project.cursor < 0 || project.cursor > steps.size()
                    || project.escrow < steps.size() - project.cursor) continue;
            // Only a real, already-paid original bed head belongs to this
            // unfinished project. Foreign beds and ordinary homes are native.
            var actual = level.getBlockState(home.pos());
            for (int i = 0; i < project.cursor; i++) for (var cell : steps.get(i).cells())
                if (cell.position().equals(home.pos()) && cell.state().getBlock() instanceof BedBlock
                        && cell.state().getValue(BedBlock.PART) == BedPart.HEAD
                        && DevelopmentBlueprint.matches(actual, cell.state())) return true;
        }
        return false;
    }
}
