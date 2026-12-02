package com.huntersandgates.transport.vehicle;

import io.github.foundationgames.automobility.automobile.attachment.FrontAttachmentType;
import io.github.foundationgames.automobility.automobile.attachment.front.AutopilotFrontAttachment;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import io.github.foundationgames.automobility.entity.HitboxEntity;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Bounded first-party driver inputs; all movement, suspension, collision and rendering are Automobility's. */
public final class CityAutopilotAttachment extends AutopilotFrontAttachment {
    private Vec3 target;
    private boolean stop = true;
    private long commandUntil;
    private String stopReason = "no_command";
    public CityAutopilotAttachment(FrontAttachmentType<?> type, AutomobileEntity vehicle) { super(type, vehicle); }
    public void command(Vec3 destination, boolean stop) {
        if (!Double.isFinite(destination.x + destination.y + destination.z) || destination.distanceToSqr(automobile().position()) > 256*256) return;
        target = destination; this.stop = stop; commandUntil = world().getGameTime() + 20;
    }
    @Override public void provideAlternativeInputs(AutomobileEntity vehicle, AutomobileEntity.Input input, Entity passenger) {
        input.clearInputs();
        if (world().isClientSide()) return;
        Vec3 delta = target == null ? Vec3.ZERO : target.subtract(vehicle.position()).multiply(1,0,1);
        boolean blocked = target == null || stop || world().getGameTime() > commandUntil || delta.lengthSqr() < .25;
        stopReason = blocked ? target == null ? "no_command" : stop ? "commanded_stop"
                : world().getGameTime() > commandUntil ? "expired_command" : "at_target" : "clear";
        Vec3 forward = vehicle.getLookAngle().multiply(1,0,1).normalize();
        double stoppingDistance = 3 + Math.max(0,vehicle.getHSpeed())*9;
        // Sweep the actual native body, rather than a widened square around the reference point.
        // The old 1.2m lateral inflation overlapped the opposing lane and deadlocked two safe cars.
        var bodies = vehicle.hitboxes.stream().filter(h -> !h.isRemoved()).map(Entity::getBoundingBox).toList();
        if (bodies.isEmpty()) bodies = java.util.List.of(vehicle.getBoundingBox());
        traffic: for (var body : bodies) {
            var swept = body.inflate(.12, .1, .12).expandTowards(forward.scale(stoppingDistance));
            for (var hitbox : world().getEntitiesOfClass(HitboxEntity.class, swept)) {
                var other = hitbox.automobile();
                if (!hitbox.isRemoved() && other != null && !other.isRemoved()
                        && !other.getUUID().equals(vehicle.getUUID()) && !vehicle.isOneOfMyHitboxes(hitbox)) {
                    blocked = true; stopReason = "vehicle:" + other.getUUID(); break traffic;
                }
            }
        }
        if (blocked) { input.braking = vehicle.getHSpeed() > .02; return; }
        float desired = (float)Math.toDegrees(Math.atan2(-delta.x,delta.z));
        float error = Mth.wrapDegrees(desired-vehicle.getYRot());
        input.steering = Mth.clamp(error/38f,-1,1);
        double targetSpeed = Math.abs(error)>35 ? .20 : Math.abs(error)>15 ? .32 : .55;
        input.accelerating = vehicle.getHSpeed() < targetSpeed;
        input.braking = vehicle.getHSpeed() > targetSpeed + .12;
        // Never request acceleration and braking together: native treats that as a stationary burnout.
        if (input.braking) input.accelerating=false;
    }
    public String stopReason() { return stopReason; }
    @Override public void tick() { super.tick(); updateTrackedAnimation(target == null || stop ? 2 : 1); }
    @Override public void writeNbt(CompoundTag tag, HolderLookup.Provider provider) {
        tag.putInt("city_driver_schema",1); // Do not persist a stale command; saved trips supply their next local heading.
    }
    @Override public void readNbt(CompoundTag tag, HolderLookup.Provider provider) { target=null;stop=true;commandUntil=0; }
}
