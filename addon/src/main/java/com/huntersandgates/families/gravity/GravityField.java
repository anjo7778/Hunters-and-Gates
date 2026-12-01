package com.huntersandgates.families.gravity;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.AutomationControls;
import com.huntersandgates.progression.PowerPreferences;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import static com.huntersandgates.families.gravity.GravityFieldMath.*;

/** One temporary leased controller; three logical field anchors never become independent entities. */
public final class GravityField extends LeasedFamilyController {
    private static final EntityDataAccessor<CompoundTag> FRAME = SynchedEntityData.defineId(GravityField.class, EntityDataSerializers.COMPOUND_TAG);
    private record ForceBudget(long tick, double amount, boolean manuallyMoved) {}
    private record Motion(Vec3 requested, Vec3 clipped) {}
    private static final Map<Level, Map<LivingEntity, ForceBudget>> FORCE = new WeakHashMap<>();
    public record Anchor(Vec3 position, Axis axis, float radius, int age) {}
    private GravityFieldSpec spec;
    private final List<Vec3> centers = new ArrayList<>(3);
    private final Map<UUID, Double> bases = new HashMap<>();
    private final Map<UUID, Vec3> origins = new HashMap<>();
    private final Map<UUID, Double> observedMovement = new HashMap<>();
    private final Set<UUID> lifted = new HashSet<>(), slammed = new HashSet<>();
    private int rotation, exchanges, lastExchange = -100, forceChanges, impacts, groundedSlams, blocked, paidUntil;
    private String exchangeSource = "";
    private int steeringSteps;
    private CompoundTag cached;
    private List<Anchor> visual = List.of();

    public GravityField(EntityType<? extends GravityField> type, Level level) { super(type, level); }
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder) { builder.define(FRAME, new CompoundTag()); }
    @Override protected boolean initialize(FamilyExecution execution) {
        spec = GravityFieldSpec.read(execution.step());
        var target = PowerTargets.aimed(execution.actor(), spec.range());
        if (target == null || !finite(target.position()) || !finite(target.getDeltaMovement()) || resistance(target) >= 1) return false;
        // A suspended singularity remains visible above the initial victim silhouette.
        // This is the actual force/exposure center, not an unrelated renderer offset.
        setPos(target.position().add(0, spec.mode().equals("singularity") ? 2.5 : .8, 0));
        Vec3 forward = PowerTargets.aim(execution.actor()).multiply(1, 0, 1);
        if (!finite(forward)) return false;
        for (int i = 0; i < spec.nodes(); i++) {
            var offset = anchor(i, spec.nodes(), point(forward));
            Vec3 center = position().add(offset.x(), offset.y(), offset.z());
            if (!validAnchor(execution, center)) return false;
            centers.add(center);
        }
        publish(0);
        return true;
    }

    @Override protected void serverTick(FamilyExecution execution, int age) {
        if (centers.stream().anyMatch(center -> !validAnchor(execution, center))) { discard(); return; }
        if (age < spec.charge()) { if (age % 2 == 0) publish(age); return; }
        var controls = PowerPreferences.controls(execution.actor(), "gravity").orElse(AutomationControls.DEFAULT);
        var targets = execution.hostiles(spec.range(), 16).stream().filter(target -> resistance(target) < 1
                && centers.stream().anyMatch(center -> center.distanceToSqr(target.position()) <= spec.radius() * spec.radius())).toList();
        boolean allowed = !spec.mode().equals("sovereign");
        if (!allowed && controls.offense() && !targets.isEmpty()) {
            if (age >= paidUntil && execution.upkeep(controls)) paidUntil = age + 20;
            allowed = age < paidUntil;
        }
        if (allowed && spec.mode().equals("sovereign") && controls.reposition()) steer(execution);
        if (allowed) for (var target : targets) apply(execution, target, age);
        if (age % 2 == 0) publish(age);
    }

    /** Move logical anchors together; acquired targets keep their original rise baseline. */
    private void steer(FamilyExecution execution) {
        var target=PowerTargets.aimed(execution.actor(),spec.range());
        if(target==null || !finite(target.position())) return;
        Vec3 center=Vec3.ZERO; for(var node:centers) center=center.add(node);
        center=center.scale(1.0/centers.size()); Vec3 delta=target.position().add(0,.8,0).subtract(center);
        if(!finite(delta) || delta.lengthSqr()<.0001) return;
        if(delta.length()>.1) delta=delta.normalize().scale(.1);
        var next=new ArrayList<Vec3>(centers.size());
        for(var node:centers) {
            Vec3 destination=node.add(delta);
            // At most .1 per tick, so a .25 bounded corridor sample includes every endpoint.
            AABB corridor=new AABB(node,destination).inflate(.15);
            if(!execution.valid() || !execution.loaded(corridor) || !validAnchor(execution,destination)
                    || PowerCombat.blockedEnd(execution.level(),execution.actor(),node,destination).distanceToSqr(destination)>.001) return;
            next.add(destination);
        }
        centers.clear(); centers.addAll(next); steeringSteps++;
    }

    private boolean validAnchor(FamilyExecution execution, Vec3 center) {
        return execution.loaded(new AABB(center.subtract(.15, .15, .15), center.add(.15, .15, .15)))
                && PowerCombat.blockedEnd(execution.level(), execution.actor(), execution.actor().getEyePosition(), center).distanceToSqr(center) < .001;
    }

    private void apply(FamilyExecution execution, LivingEntity target, int age) {
        if (isRemoved() || !execution.valid() || !NativeHunterAccess.isValidTarget(execution.actor(), target)
                || motionBound(target)
                || !finite(target.position()) || !finite(target.getDeltaMovement()) || resistance(target) >= 1
                || !bases.containsKey(target.getUUID()) && bases.size() >= 16) return;
        Vec3 center = centers.get(nearest(point(target.position()), centers.stream().map(GravityField::point).toList()));
        if (PowerCombat.blockedEnd(execution.level(), target, center, target.getEyePosition()).distanceToSqr(target.getEyePosition()) > .001) return;
        double base = bases.computeIfAbsent(target.getUUID(), key -> target.getY());
        Vec3 origin = origins.computeIfAbsent(target.getUUID(), key -> target.position());
        observePosition(target, origin);
        if (target.getY() - base >= .35) lifted.add(target.getUUID());
        Axis axis = axisFor(target.position());
        var requested = force(point(target.position().subtract(center)), axis, spec.strength(), resistance(target), target.getY() - base, MAX_LIFT);
        long now = execution.level().getGameTime();
        var budget = FORCE.computeIfAbsent(level(), key -> new WeakHashMap<>());
        budget.entrySet().removeIf(entry -> entry.getValue().tick() < now);
        var prior = budget.get(target);
        double used = prior != null && prior.tick() == now ? prior.amount() : 0;
        var admitted = requested.clamp(Math.max(0, MAX_ACCELERATION - used));
        boolean manual = target instanceof Mob mob && mob.isNoAi();
        if (target.getDeltaMovement().y > Math.max(0, base + MAX_LIFT - target.getY())) {
            Vec3 current = target.getDeltaMovement();
            target.setDeltaMovement(current.x, Math.max(0, base + MAX_LIFT - target.getY()), current.z);
            target.hurtMarked = true;
        }
        if (admitted.length() > .0001 && (budget.containsKey(target) || budget.size() < 256)
                && (!manual || prior == null || !prior.manuallyMoved())) {
            Vec3 velocity = vector(velocity(point(target.getDeltaMovement()), admitted));
            if (velocity.y > 0)
                velocity = new Vec3(velocity.x, Math.min(velocity.y, Math.max(0, base + MAX_LIFT - target.getY())), velocity.z);
            Motion safe = safeMotion(execution, target, velocity);
            if (safe != null && !isRemoved() && execution.valid() && !motionBound(target)
                    && NativeHunterAccess.isValidTarget(execution.actor(), target)) {
                // Reserve before native move can invoke landing/collision callbacks and revoke this source.
                budget.put(target, new ForceBudget(now, used + admitted.length(), manual));
                // NoAI skips native travel, but native collision still resolves this external force.
                // Retaining the requested downward component lets move report a real floor collision.
                if (manual) target.move(MoverType.SELF, safe.requested());
                observePosition(target, origin);
                if (isRemoved() || !execution.valid() || motionBound(target)
                        || !NativeHunterAccess.isValidTarget(execution.actor(),target)) return;
                target.setDeltaMovement(safe.clipped()); target.hurtMarked = true; forceChanges++;
            } else blocked++;
        }
        boolean slam = spec.mode().equals("slam") && age >= spec.charge() + 24
                && lifted.contains(target.getUUID()) && !slammed.contains(target.getUUID()) && target.onGround();
        boolean core = spec.mode().equals("singularity") && target.distanceToSqr(center) < 1.8 * 1.8 && age % 20 == 0;
        if ((slam || core) && execution.hit(target, spec.damage())) {
            impacts++;
            if (slam) { slammed.add(target.getUUID()); groundedSlams++; }
        }
    }

    private static boolean motionBound(LivingEntity target) {
        return target.noPhysics || target.isPassenger() || target.isVehicle()
                || PowerOperations.externalMotionBlocked(target);
    }

    /** Resolve the native floor/ceiling collision without allowing a wall-step outside the checked path. */
    private Motion safeMotion(FamilyExecution execution, LivingEntity target, Vec3 delta) {
        if (!Double.isFinite(delta.lengthSqr()) || delta.length() > MAX_SPEED + 1e-8) return null;
        AABB body = target.getBoundingBox();
        if (body.getXsize() > 8 || body.getYsize() > 8 || body.getZsize() > 8) return null;
        AABB queried = body.expandTowards(delta).inflate(1);
        if (!areaLoaded(execution, queried)) return null;
        if (!(target instanceof Mob mob && mob.isNoAi())) {
            // Native travel can retain an admitted impulse after a later step is denied.
            // Reserve the remaining lift corridor before introducing that momentum.
            double remaining=Math.max(0,bases.getOrDefault(target.getUUID(),target.getY())+MAX_LIFT-target.getY());
            AABB corridor=body.expandTowards(delta.scale(4)).expandTowards(0,remaining,0).inflate(.05);
            if(!areaLoaded(execution,corridor) || protectedBody(execution,target,corridor)) return null;
        }
        Vec3 clipped = Entity.collideBoundingBox(target, delta, body, execution.level(),
                execution.level().getEntityCollisions(target, body.expandTowards(delta)));
        if (Math.abs(clipped.x - delta.x) > 1e-7 || Math.abs(clipped.z - delta.z) > 1e-7) {
            // Ordinary Mob.move can step upward on lateral contact. Deny that unchecked route.
            return Math.abs(delta.y) > 1e-8 ? safeMotion(execution, target, delta.multiply(0, 1, 0)) : null;
        }
        AABB swept = body.expandTowards(clipped);
        // Deny moving a hostile body into any protected living participant, including the caster.
        if (protectedBody(execution,target,swept.inflate(.05))) return null;
        int steps = Math.max(1, (int) Math.ceil(clipped.length() / .25));
        for (int i = 1; i <= steps; i++) {
            AABB next = body.move(clipped.scale(i / (double) steps));
            if (!areaLoaded(execution, next)
                    || !PowerCombat.isLoadedAndUnobstructed(execution.level(), target, next.deflate(1e-7))
                    || execution.level().containsAnyLiquid(next)) return null;
        }
        return new Motion(delta, clipped);
    }

    private boolean protectedBody(FamilyExecution execution,LivingEntity target,AABB corridor) {
        return !execution.level().getEntitiesOfClass(LivingEntity.class,corridor,entity -> entity!=target
                && entity.isAlive() && !NativeHunterAccess.isValidTarget(execution.actor(),entity)
                && entity.getBoundingBox().intersects(corridor)).isEmpty();
    }

    private boolean areaLoaded(FamilyExecution execution, AABB box) {
        if (!finite(box.getMinPosition()) || !finite(box.getMaxPosition())
                || box.getXsize() > 16 || box.getYsize() > 16 || box.getZsize() > 16
                || !execution.level().getWorldBorder().isWithinBounds(box)
                || box.minY < execution.level().getMinBuildHeight() || box.maxY > execution.level().getMaxBuildHeight()) return false;
        int minX = (int) Math.floor(box.minX) >> 4, maxX = (int) Math.floor(Math.nextDown(box.maxX)) >> 4;
        int minZ = (int) Math.floor(box.minZ) >> 4, maxZ = (int) Math.floor(Math.nextDown(box.maxZ)) >> 4;
        for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++)
            if (execution.level().getChunkSource().getChunkNow(x, z) == null) return false;
        return true;
    }

    public Axis axisFor(Vec3 target) {
        int index = nearest(point(target), centers.stream().map(GravityField::point).toList());
        if (centers.size() == 3) return Axis.values()[(index + rotation) % 3];
        return switch (spec.mode()) {
            case "lift" -> Axis.LIFT;
            case "slam" -> controllerAge() >= spec.charge() + 24 ? Axis.SLAM : Axis.LIFT;
            default -> Axis.ATTRACT;
        };
    }
    public boolean exchangeReady() { return !isRemoved() && centers.size() == 3 && leaseValid() && controllerAge() >= spec.charge()
            && controllerAge() - lastExchange >= 10; }
    public boolean exchange(FamilyExecution action) {
        if (!exchangeReady() || !action.valid() || !ownedBy(action.actor()) || !action.family().equals("gravity")
                || !action.abilityId().equals("gravity_axis_exchange")
                || !action.step().text("handler", "").equals("gravity:exchange")) return false;
        rotation = (rotation + 1) % 3; lastExchange = controllerAge(); exchanges++;
        exchangeSource = action.abilityId(); publish(controllerAge()); return true;
    }
    public String exchangeSource() { return entityData.get(FRAME).getString("exchange_source"); }
    public boolean exchangeActive() { return entityData.get(FRAME).getBoolean("exchange_active"); }
    public int forceChanges() { return forceChanges; }
    public double observedMovement(UUID target) { return observedMovement.getOrDefault(target, 0.0); }
    private void observePosition(LivingEntity target, Vec3 origin) {
        observedMovement.merge(target.getUUID(), target.position().distanceTo(origin), Math::max);
    }
    public String diagnostic() {
        return "gravity[" + mode() + ",age=" + controllerAge() + ",forces=" + forceChanges
                + ",blocked=" + blocked + ",impacts=" + impacts + ",movement=" + observedMovement + "]";
    }
    public int impacts() { return impacts; }
    public int groundedSlams() { return groundedSlams; }
    public int blocked() { return blocked; }
    public int exchanges() { return exchanges; }
    public int steeringSteps() { return steeringSteps; }
    public String mode() { return entityData.get(FRAME).getString("mode"); }
    public List<Anchor> anchors() {
        var frame = entityData.get(FRAME);
        if (frame == cached) return visual;
        cached = frame;
        int[] values = frame.getIntArray("anchors");
        if (values.length != 6 && values.length != 18) return visual = List.of();
        var result = new ArrayList<Anchor>(3);
        for (int i = 0; i < values.length; i += 6) {
            if (values[i + 3] < 0 || values[i + 3] >= Axis.values().length || values[i + 4] <= 0 || values[i + 4] > 6 * 4096)
                return visual = List.of();
            result.add(new Anchor(position().add(values[i] / 4096., values[i + 1] / 4096., values[i + 2] / 4096.),
                    Axis.values()[values[i + 3]], values[i + 4] / 4096f, values[i + 5]));
        }
        return visual = List.copyOf(result);
    }
    private void publish(int age) {
        int[] values = new int[centers.size() * 6];
        for (int i = 0; i < centers.size(); i++) {
            Vec3 offset = centers.get(i).subtract(position()); int at = i * 6;
            values[at] = (int) Math.round(offset.x * 4096); values[at + 1] = (int) Math.round(offset.y * 4096);
            values[at + 2] = (int) Math.round(offset.z * 4096); values[at + 3] = centers.size() == 3 ? (i + rotation) % 3 : axisFor(centers.get(i)).ordinal();
            values[at + 4] = (int) Math.round(spec.radius() * 4096); values[at + 5] = age - spec.charge();
        }
        var frame = new CompoundTag(); frame.putString("mode", spec.mode()); frame.putIntArray("anchors", values);
        frame.putString("exchange_source", exchangeSource);
        frame.putBoolean("exchange_active", !exchangeSource.isEmpty() && age - lastExchange <= 18); entityData.set(FRAME, frame);
    }
    private static double resistance(LivingEntity target) {
        var attribute = target.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        return attribute == null ? 0 : nativeResistance(attribute.getValue());
    }
    private static boolean finite(Vec3 value) { return Double.isFinite(value.x) && Double.isFinite(value.y) && Double.isFinite(value.z); }
    private static Point point(Vec3 value) { return new Point(value.x, value.y, value.z); }
    private static Vec3 vector(Point value) { return new Vec3(value.x(), value.y(), value.z()); }
}
