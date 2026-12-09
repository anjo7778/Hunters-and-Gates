package com.huntersandgates.transport.vehicle;

import io.github.foundationgames.automobility.automobile.attachment.FrontAttachmentType;
import io.github.foundationgames.automobility.automobile.attachment.front.AutopilotFrontAttachment;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import io.github.foundationgames.automobility.entity.HitboxEntity;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Bounded first-party driver inputs; all movement, suspension, collision and rendering are Automobility's. */
public final class CityAutopilotAttachment extends AutopilotFrontAttachment {
    private static final double MAX_TARGET_SPEED = .55;
    private static final double PEDESTRIAN_LOOKAHEAD_TICKS = 16, MAX_PEDESTRIAN_LOOKAHEAD = 8;
    private Vec3 target;
    private boolean stop = true;
    private double commandedTargetSpeed = MAX_TARGET_SPEED;
    private long commandUntil;
    private String stopReason = "no_command";
    private java.util.UUID blockingVehicle;
    public CityAutopilotAttachment(FrontAttachmentType<?> type, AutomobileEntity vehicle) { super(type, vehicle); }
    public void command(Vec3 destination, boolean stop) {
        command(destination, stop, MAX_TARGET_SPEED);
    }
    /** A final approach is another expiring native input command, not a saved
     * speed or new movement owner. Ordinary commands restore their own speed. */
    void approachTerminal(Vec3 destination) { command(destination, false, .12); }
    private void command(Vec3 destination, boolean stop, double targetSpeed) {
        if (!Double.isFinite(destination.x + destination.y + destination.z) || destination.distanceToSqr(automobile().position()) > 256*256) return;
        target = destination; this.stop = stop; commandedTargetSpeed = targetSpeed; commandUntil = world().getGameTime() + 20;
    }
    @Override public void provideAlternativeInputs(AutomobileEntity vehicle, AutomobileEntity.Input input, Entity passenger) {
        input.clearInputs();
        if (world().isClientSide()) return;
        Vec3 delta = target == null ? Vec3.ZERO : target.subtract(vehicle.position()).multiply(1,0,1);
        boolean blocked = target == null || stop || world().getGameTime() > commandUntil || delta.lengthSqr() < .25;
        stopReason = blocked ? target == null ? "no_command" : stop ? "commanded_stop"
                : world().getGameTime() > commandUntil ? "expired_command" : "at_target" : "clear";
        blockingVehicle = null;
        Vec3 forward = vehicle.getLookAngle().multiply(1,0,1).normalize();
        double stoppingDistance = 3 + Math.max(0,vehicle.getHSpeed())*9;
        // Sweep the actual native body, rather than a widened square around the reference point.
        // The old 1.2m lateral inflation overlapped the opposing lane and deadlocked two safe cars.
        var bodies = vehicle.hitboxes.stream().filter(h -> !h.isRemoved()).map(Entity::getBoundingBox).toList();
        if (bodies.isEmpty()) bodies = java.util.List.of(vehicle.getBoundingBox());
        traffic: for (var body : bodies) {
            var padded = body.inflate(.12, .1, .12);
            Vec3 movement = forward.scale(stoppingDistance);
            var swept = padded.expandTowards(movement);
            for (var hitbox : world().getEntitiesOfClass(HitboxEntity.class, swept)) {
                var other = hitbox.automobile();
                if (!hitbox.isRemoved() && other != null && !other.isRemoved()
                        && !other.getUUID().equals(vehicle.getUUID()) && !vehicle.isOneOfMyHitboxes(hitbox)
                        && intersectsSweep(padded, movement, hitbox.getBoundingBox())) {
                    blocked = true; blockingVehicle = other.getUUID(); stopReason = "vehicle:" + blockingVehicle; break traffic;
                }
            }
            // Keep human/animal protection in this same native-body sweep,
            // including turns and road space outside a marked crossing.
            // Retain the ordinary commanded braking horizon while slowing
            // down; shrinking it with speed would clear/reapply the same hold
            // and make the driver creep toward a stationary pedestrian.
            Vec3 livingMovement = forward.scale(3 + Math.max(MAX_TARGET_SPEED, Math.max(0, vehicle.getHSpeed())) * 9);
            // A walking person can enter this lane between the observation
            // and native braking. Test their observed horizontal motion in
            // the same relative sweep, including a person beside the rear
            // body. This changes driver inputs only; native collision,
            // acceleration and every pedestrian's movement remain native.
            var livingSweep = padded.expandTowards(livingMovement).inflate(MAX_PEDESTRIAN_LOOKAHEAD,0,MAX_PEDESTRIAN_LOOKAHEAD);
            for (var person : world().getEntitiesOfClass(LivingEntity.class, livingSweep,
                    living -> living.isAlive() && !living.isSpectator() && !living.isPassenger() && living != passenger)) {
                Vec3 personMovement=person.getDeltaMovement().multiply(1,0,1).scale(PEDESTRIAN_LOOKAHEAD_TICKS);
                if(personMovement.lengthSqr()>MAX_PEDESTRIAN_LOOKAHEAD*MAX_PEDESTRIAN_LOOKAHEAD)
                    personMovement=personMovement.normalize().scale(MAX_PEDESTRIAN_LOOKAHEAD);
                if (intersectsSweep(padded, livingMovement.subtract(personMovement), person.getBoundingBox())) {
                    blocked = true; stopReason = "pedestrian:" + person.getUUID(); break traffic;
                }
            }
        }
        if (blocked) { input.braking = vehicle.getHSpeed() > .02; return; }
        float desired = (float)Math.toDegrees(Math.atan2(-delta.x,delta.z));
        float error = Mth.wrapDegrees(desired-vehicle.getYRot());
        input.steering = Mth.clamp(error/38f,-1,1);
        double targetSpeed = Math.min(commandedTargetSpeed, Math.abs(error)>35 ? .20 : Math.abs(error)>15 ? .32 : MAX_TARGET_SPEED);
        input.accelerating = vehicle.getHSpeed() < targetSpeed;
        input.braking = vehicle.getHSpeed() > targetSpeed + .12;
        // Never request acceleration and braking together: native treats that as a stationary burnout.
        if (input.braking) input.accelerating=false;
    }
    /** The broad rectangle includes empty corners at a diagonal heading.
     * Translate the same padded native body continuously through its existing
     * braking distance; only an actual overlap along that sweep is an obstacle. */
    private static boolean intersectsSweep(AABB body, Vec3 movement, AABB obstacle) {
        Vec3 center = body.getCenter();
        var expanded = obstacle.inflate(body.getXsize()/2, body.getYsize()/2, body.getZsize()/2);
        return expanded.contains(center) || expanded.clip(center, center.add(movement)).isPresent();
    }
    public String stopReason() { return stopReason; }
    public java.util.UUID blockingVehicle() { return blockingVehicle; }
    public String commandDescription() { return "target="+target+"/stop="+stop+"/until="+commandUntil+"/target_speed="+commandedTargetSpeed; }
    @Override public void tick() { super.tick(); updateTrackedAnimation(target == null || stop ? 2 : 1); }
    @Override public void writeNbt(CompoundTag tag, HolderLookup.Provider provider) {
        tag.putInt("city_driver_schema",1); // Do not persist a stale command; saved trips supply their next local heading.
    }
    @Override public void readNbt(CompoundTag tag, HolderLookup.Provider provider) { target=null;stop=true;commandedTargetSpeed=MAX_TARGET_SPEED;commandUntil=0;blockingVehicle=null;stopReason="no_command"; }
}
