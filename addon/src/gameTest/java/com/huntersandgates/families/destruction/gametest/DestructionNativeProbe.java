package com.huntersandgates.families.destruction.gametest;

import com.huntersandgates.bestiary.YoungDragonEntity;
import com.huntersandgates.families.destruction.DestructionBreath;
import com.huntersandgates.families.destruction.DestructionBreathRules;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Native paid casts must create real breath damage or the earned finite dragon bodies. */
public final class DestructionNativeProbe implements FamilyGameTestProbe {
    public String familyId() { return "destruction"; }
    public boolean supports(PowerCatalog.Ability ability) {
        return ability.id().equals("monarch_destruction_breath") || ability.id().equals("monarch_destruction_manifestation");
    }
    private final java.util.Map<java.util.UUID, java.util.Map<net.minecraft.core.BlockPos, net.minecraft.world.level.block.state.BlockState>> terrain = new java.util.HashMap<>();
    public void beforeCast(Context context) {
        if (!context.npc() || !context.ability().id().endsWith("breath")) return;
        // Preserve the original clear firing lane and real hurt immunity. Bound
        // incidental native approach with physical, non-occluding test terrain;
        // do not alter AI, target intent, resources or source timing.
        var at = context.actor().blockPosition();
        var blocks = terrain.computeIfAbsent(context.actor().getUUID(), ignored -> new java.util.LinkedHashMap<>());
        blocks.putIfAbsent(at, context.helper().getLevel().getBlockState(at));
        context.helper().getLevel().setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.COBWEB.defaultBlockState());
    }
    public void cleanup(Context context) {
        var blocks = terrain.remove(context.actor().getUUID());
        if (blocks != null) blocks.forEach((at, state) -> context.helper().getLevel().setBlockAndUpdate(at, state));
    }
    public Object capture(Context context) { return context.target().getHealth(); }
    public int maximumObservationTicks(PowerCatalog.Ability ability) { return ability.id().endsWith("breath") ? 70 : 65; }
    public void verify(Context context, Object before) {
        cleanup(context);
        if (context.ability().id().endsWith("breath")) {
            var sources = context.helper().getLevel().getEntitiesOfClass(DestructionBreath.class, context.actor().getBoundingBox().inflate(30),
                    source -> source.ownedBy(context.actor()) && source.sourceAbility().equals(context.ability().id()));
            boolean passed = sources.size() == 1 && sources.getFirst().leaseValid()
                            && sources.getFirst().volleys() == 3 && sources.getFirst().hits() > 0
                            && context.target().getHealth() < (Float) before;
            context.helper().assertTrue(passed,
                    "One genuinely paid native sovereign breath releases its three finite volleys and causes real damage"
                            + (passed ? "" : breathFailure(context, before, sources)));
        } else {
            var bodies = PowerRuntime.liveOwnedSummons(context.actor());
            context.helper().assertTrue(bodies.size() == 3 && bodies.stream().allMatch(body -> body instanceof YoungDragonEntity && ((YoungDragonEntity) body).isNoAi()),
                    "The three synthetic earned cohort certificates deploy exactly three real supervised native dragon bodies");
            var armor = context.actor().getAttribute(Attributes.ARMOR).getModifier(ResourceLocation.fromNamespaceAndPath("huntersgates", context.ability().id()));
            context.helper().assertTrue(armor != null && armor.amount() == 10 && context.target().getHealth() < (Float) before,
                    "The earned heart changes a real native form attribute and the finite dragon cohort performs useful combat");
        }
    }

    private static String breathFailure(Context context, Object before, List<DestructionBreath> sources) {
        try {
            var actor = context.actor(); var target = context.target();
            StringBuilder result = new StringBuilder(" [source_count=").append(sources.size())
                    .append(" test_tick=").append(context.helper().getTick())
                    .append(" world_tick=").append(context.helper().getLevel().getGameTime())
                    .append(" health=").append(before).append("->").append(target.getHealth())
                    .append(" target_iframes=").append(target.invulnerableTime)
                    .append(" target_removed=").append(target.isRemoved())
                    .append(" actor=").append(actor.position()).append(" target=").append(target.position())
                    .append(" distance=").append(actor.distanceTo(target))
                    .append(" los=").append(PowerCombat.hasLoadedLineOfSight(actor, target))
                    .append(" actor_speed=").append(actor.getAttributeValue(Attributes.MOVEMENT_SPEED));
            for (var source : sources.stream().limit(4).toList()) {
                result.append(" source={id=").append(source.getStringUUID()).append(" age=").append(source.controllerAge())
                        .append(" lease=").append(source.leaseValid()).append(" removed=").append(source.isRemoved())
                        .append(" volleys=").append(source.volleys()).append(" hits=").append(source.hits());
                try {
                    var field = DestructionBreath.class.getDeclaredField("direction"); field.setAccessible(true);
                    var direction = (net.minecraft.world.phys.Vec3) field.get(source);
                    var displacement = target.getEyePosition().subtract(actor.getEyePosition());
                    result.append(" locked_direction=").append(direction)
                            .append(" original_cone_covers=").append(DestructionBreathRules.covered(
                                    displacement.lengthSqr(), displacement.dot(direction)));
                } catch (ReflectiveOperationException failure) {
                    result.append(" direction_observation_error=").append(failure.getClass().getSimpleName());
                }
                result.append('}');
            }
            return result.append(']').toString();
        } catch (RuntimeException | LinkageError failure) {
            return " [failure_observation_unavailable=" + failure.getClass().getSimpleName() + "]";
        }
    }
}
