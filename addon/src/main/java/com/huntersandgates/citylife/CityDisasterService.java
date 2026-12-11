package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Real loaded incidents use the existing saved civic dispatch and clock; this service creates no disasters. */
public final class CityDisasterService {
    public static final String ACCIDENT = "huntersgates:road_accident";
    public static final String ACCIDENT_TICK = "huntersgates:road_accident_tick";
    private CityDisasterService() {}

    /** A native fire tick is evidence of an actual fire, except intentionally permanent hearth flames. */
    public static void observedFire(ServerLevel level, BlockPos pos) {
        if(com.huntersandgates.release.Alpha1Profile.reducedRuntime())return;
        if (!level.dimension().equals(Level.OVERWORLD) || !level.hasChunkAt(pos)
                || !level.getBlockState(pos).is(Blocks.FIRE) || level.getBlockState(pos.below()).is(Blocks.NETHERRACK)
                || level.getBlockState(pos.below()).is(Blocks.MAGMA_BLOCK)) return;
        var state = CityLifeService.state(level.getServer());
        var plan = InfrastructureServer.planFor(level).orElse(null);
        if (state == null || plan == null) return;
        var facility = plan.at(pos.getX(), pos.getY(), pos.getZ()).orElse(null);
        var property = facility == null ? null : state.property(facility.id());
        if (property == null || property.owner.kind() == OwnerKind.PLAYER || property.renter != null
                || !InfrastructureServer.isReady(level, facility.id())) return;
        boolean recorded = state.incidents.values().stream().anyMatch(i -> i.kind == IncidentKind.FIRE && !i.nativeResolved
                && i.status != IncidentStatus.CLOSED && Math.abs(i.position.x() - pos.getX()) <= 4
                && Math.abs(i.position.y() - pos.getY()) <= 2 && Math.abs(i.position.z() - pos.getZ()) <= 4);
        if (recorded) return;
        state.reportIncident(UUID.randomUUID(), IncidentKind.FIRE, facility.countryId(), facility.cityId(),
                "native-fire:" + pos.asLong(), position(pos), CityLifeService.cycle(level.getServer()));
        SocietyServices.changed(level.getServer());
    }

    /** Invoked only after the native vehicle engine reports a material collision. */
    public static UUID observedRoadAccident(ServerLevel level, Entity actualVehicle, UUID registration) {
        if(com.huntersandgates.release.Alpha1Profile.reducedRuntime())return null;
        if (!level.dimension().equals(Level.OVERWORLD) || actualVehicle == null || registration == null) return null;
        var state = CityLifeService.state(level.getServer());
        var plan = InfrastructureServer.planFor(level).orElse(null);
        if (state == null || plan == null) return null;
        if (actualVehicle.getPersistentData().hasUUID(ACCIDENT)) {
            UUID existing = actualVehicle.getPersistentData().getUUID(ACCIDENT);
            Incident current = state.incident(existing);
            if (current != null && !current.nativeResolved && current.status != IncidentStatus.CLOSED) return existing;
        }
        var closest = plan.facilities().stream().filter(f -> InfrastructureServer.isReady(level, f.id())
                        && f.entrance().distSqr(actualVehicle.blockPosition()) <= 256 * 256)
                .min(Comparator.comparingDouble(f -> f.entrance().distSqr(actualVehicle.blockPosition()))).orElse(null);
        if (closest == null) return null;
        UUID id = UUID.randomUUID();
        Incident incident = state.reportIncident(id, IncidentKind.ROAD_ACCIDENT, closest.countryId(), closest.cityId(),
                "native-vehicle:" + registration, position(actualVehicle.blockPosition()), CityLifeService.cycle(level.getServer()));
        if (incident == null) return null;
        actualVehicle.getPersistentData().putUUID(ACCIDENT, id);
        actualVehicle.getPersistentData().putLong(ACCIDENT_TICK, Math.max(0, level.getGameTime()));
        SocietyServices.changed(level.getServer()); return id;
    }

    /** Native clearance can precede the facilities needed for later civic care. */
    static void observeClearedRoadAccident(ServerLevel level, CityLifeState state, Incident incident) {
        if (incident.nativeResolved || incident.status == IncidentStatus.CLOSED) return;
        if (incident.kind == IncidentKind.ROAD_ACCIDENT && net.neoforged.fml.ModList.get().isLoaded("automobility")) {
            CityTrafficAccidents.observeCleared(level, state, incident);
        }
    }

    public static void advance(ServerLevel level, CityLifeState state, Incident incident) {
        if (incident.nativeResolved || incident.status == IncidentStatus.CLOSED) return;
        if (incident.kind == IncidentKind.FIRE) {
            BlockPos center = block(incident.position);
            // Every inspected block is loaded; an unloaded area stays unresolved and obtains no tickets.
            for (int x = center.getX() - 4; x <= center.getX() + 4; x += 8)
                for (int z = center.getZ() - 4; z <= center.getZ() + 4; z += 8)
                    if (!level.hasChunkAt(new BlockPos(x, center.getY(), z))) return;
            BlockPos fire = firstFire(level, center);
            if (fire == null) { resolve(level, state, incident); return; }
            for (UUID id : incident.workers) {
                Civilian worker = state.civilian(id);
                if (worker == null || worker.job != Job.FIREFIGHTER || worker.health <= 0 || worker.trip != null
                        || !worker.location.equals(incident.responder)) continue;
                var business = state.business(worker.workplace);
                if (business == null || business.job != Job.FIREFIGHTER || !business.employees.contains(worker.id)
                        || business.cash >= CityLifeState.MAX_MONEY || state.publicBalance(incident.country) < 1) continue;
                Entity view = level.getEntity(id);
                boolean nearby = HunterCityTravel.nearPlayer(level, Vec3.atCenterOf(fire), 96);
                if (view instanceof Villager body && body.isAlive() && body.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG)) {
                    physicalResponse(level, state, worker, body);
                    if (body.distanceToSqr(Vec3.atCenterOf(fire)) > 6 * 6 || !visibleFire(level, body, fire)) continue;
                } else {
                    if (nearby || !walkUnseen(level, worker, fire)) continue;
                }
                if (level.getBlockState(fire).is(Blocks.FIRE) && level.setBlock(fire, Blocks.AIR.defaultBlockState(), 3)) {
                    state.publicFunds.put(incident.country, state.publicBalance(incident.country) - 1); business.cash++;
                    level.sendParticles(ParticleTypes.SPLASH, fire.getX() + .5, fire.getY() + .5, fire.getZ() + .5, 12, .2, .3, .2, .03);
                    level.playSound(null, fire, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, .7f, 1.4f);
                    state.changed(); SocietyServices.changed(level.getServer());
                }
                break; // One real worker action and one funded extinguishing operation per incident pass.
            }
        } else if (incident.kind == IncidentKind.ROAD_ACCIDENT && net.neoforged.fml.ModList.get().isLoaded("automobility")) {
            CityTrafficAccidents.advance(level, state, incident);
        }
    }

    /** Called before ordinary workplace wandering, preserving the existing real civilian identity. */
    public static boolean physicalResponse(ServerLevel level, CityLifeState state, Civilian worker, Villager body) {
        if (worker.routine != Routine.RESPONDING || worker.trip != null || worker.job != Job.FIREFIGHTER && worker.job != Job.POLICE) return false;
        Incident incident = state.incidents.values().stream().filter(i -> !i.nativeResolved
                && (i.kind == IncidentKind.FIRE && worker.job == Job.FIREFIGHTER || i.kind == IncidentKind.ROAD_ACCIDENT && worker.job == Job.POLICE)
                && i.status != IncidentStatus.CLOSED && i.workers.contains(worker.id) && worker.location.equals(i.responder)).findFirst().orElse(null);
        if (incident == null) return false;
        BlockPos fire = incident.kind == IncidentKind.FIRE ? firstFire(level, block(incident.position)) : block(incident.position);
        if (fire == null) { body.getNavigation().stop(); return true; }
        worker.position = position(body.blockPosition());
        if (body.distanceToSqr(Vec3.atCenterOf(fire)) <= 6 * 6 && visibleFire(level, body, fire)) {
            body.getNavigation().stop(); body.getLookControl().setLookAt(fire.getX() + .5, fire.getY() + .5, fire.getZ() + .5); return true;
        }
        BlockPos approach = approach(level, fire, body);
        if (approach != null) HunterCityTravel.navigateTransit(level, body, approach);
        return true;
    }

    /** Shared public recovery authorization: finite conserved fee, actual attendance, and the caller's atomic native pickup. */
    public static boolean fundedPublicRecovery(ServerLevel level, UUID incidentId, String destination, long fee,
                                              java.util.function.BooleanSupplier pickup) {
        var state = CityLifeService.state(level.getServer()); var incident = state == null ? null : state.incident(incidentId);
        var facility = InfrastructureServer.facility(level, destination).orElse(null);
        if (incident == null || incident.kind != IncidentKind.ROAD_ACCIDENT || incident.nativeResolved
                || incident.status == IncidentStatus.CLOSED || fee < 1 || fee > 10_000 || pickup == null
                || facility == null || !java.util.Set.of(FacilityKind.GARAGE, FacilityKind.PARKING, FacilityKind.SERVICE_AREA).contains(facility.kind())
                || !InfrastructureServer.isReady(level, destination) || !level.hasChunkAt(facility.entrance())
                || state.publicBalance(incident.country) < fee) return false;
        Vec3 scene = Vec3.atCenterOf(block(incident.position));
        boolean attended = incident.workers.stream().map(state::civilian).filter(java.util.Objects::nonNull)
                .filter(c -> c.health > 0 && c.routine == Routine.RESPONDING && c.trip == null && c.job == Job.POLICE)
                .anyMatch(c -> {
                    Entity actual = level.getEntity(c.id);
                    return actual instanceof Villager && actual.isAlive() && actual.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG)
                            && actual.distanceToSqr(scene) <= 16 * 16;
                });
        if (!attended) return false;
        String provider = CityLifeService.nearest(state, facility.countryId(), facility.cityId(), java.util.Set.of("WORKSHOP"), "");
        var company = state.business(provider);
        if (company == null || company.cash > CityLifeState.MAX_MONEY - fee) return false;
        long funds = state.publicBalance(incident.country), cash = company.cash;
        state.publicFunds.put(incident.country, funds - fee); company.cash += fee;
        boolean accepted = false;
        try { accepted = pickup.getAsBoolean(); return accepted; }
        finally {
            if (!accepted) { state.publicFunds.put(incident.country, funds); company.cash = cash; }
            else { state.changed(); SocietyServices.changed(level.getServer()); }
        }
    }

    static void resolve(ServerLevel level, CityLifeState state, Incident incident) {
        state.resolveNativeIncident(incident.id);
        IncidentIntegrationEvents.release(level.getServer(), incident.id);
        SocietyServices.changed(level.getServer());
    }

    private static boolean walkUnseen(ServerLevel level, Civilian worker, BlockPos target) {
        var station = InfrastructureServer.facility(level, worker.location).orElse(null);
        if (station == null || !InfrastructureServer.isReady(level, station.id())) return false;
        Vec3 from = Vec3.atBottomCenterOf(worker.position == null ? station.entrance() : block(worker.position));
        Vec3 to = Vec3.atBottomCenterOf(target), delta = to.subtract(from);
        if (delta.lengthSqr() <= 36) return true;
        // Lightweight same-city travel advances at four blocks per existing one-second civic pass.
        Vec3 next = from.add(delta.normalize().scale(Math.min(4, delta.length())));
        if (!level.hasChunkAt(BlockPos.containing(next))) return false;
        worker.position = position(BlockPos.containing(next)); return false;
    }

    private static boolean visibleFire(ServerLevel level, Villager body, BlockPos fire) {
        var hit = level.clip(new ClipContext(body.getEyePosition(), Vec3.atCenterOf(fire), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, body));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(fire);
    }
    private static BlockPos approach(ServerLevel level, BlockPos fire, Villager body) {
        for (Direction direction : Direction.Plane.HORIZONTAL) for (int distance = 2; distance <= 4; distance++) {
            BlockPos point = fire.relative(direction, distance);
            if (!level.hasChunkAt(point) || !level.getBlockState(point.below()).isFaceSturdy(level, point.below(), Direction.UP)) continue;
            if (level.noCollision(body, new AABB(point.getX() + .2, point.getY(), point.getZ() + .2, point.getX() + .8, point.getY() + 1.95, point.getZ() + .8))) return point;
        }
        return null;
    }
    private static BlockPos firstFire(ServerLevel level, BlockPos center) {
        var state = CityLifeService.state(level.getServer());
        var plan = InfrastructureServer.planFor(level).orElse(null);
        if (state == null || plan == null) return null;
        for (int y = -2; y <= 2; y++) for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            BlockPos pos = center.offset(x, y, z);
            if (level.hasChunkAt(pos) && level.getBlockState(pos).is(Blocks.FIRE)
                    && !level.getBlockState(pos.below()).is(Blocks.NETHERRACK) && !level.getBlockState(pos.below()).is(Blocks.MAGMA_BLOCK)) {
                var facility = plan.at(pos.getX(), pos.getY(), pos.getZ()).orElse(null);
                var property = facility == null ? null : state.property(facility.id());
                if (property != null && property.owner.kind() != OwnerKind.PLAYER && property.renter == null
                        && InfrastructureServer.isReady(level, facility.id())) return pos;
            }
        }
        return null;
    }
    private static Position position(BlockPos pos) { return new Position(pos.getX(), pos.getY(), pos.getZ()); }
    private static BlockPos block(Position pos) { return new BlockPos(pos.x(), pos.y(), pos.z()); }
}
