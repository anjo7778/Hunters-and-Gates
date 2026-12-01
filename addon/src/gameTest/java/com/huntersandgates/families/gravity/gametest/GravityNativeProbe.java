package com.huntersandgates.families.gravity.gametest;

import com.huntersandgates.families.gravity.GravityField;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import java.util.List;
import java.util.UUID;

/** Observes real native player/NPC casts; never manufactures outcomes or pays for a cast. */
public final class GravityNativeProbe implements FamilyGameTestProbe {
    private record Before(Vec3 position, float health, boolean noPhysics, boolean noGravity, boolean noAi) {}
    private record Prepared(UUID allocation, int exchanges, List<GravityField.Anchor> anchors) {}
    @Override public String familyId() { return "gravity"; }
    @Override public boolean supports(PowerCatalog.Ability ability) {
        return ability.family().equals("gravity") && ability.steps().stream()
                .anyMatch(step -> step.type() == PowerCatalog.Operator.EXTENSION && step.text("handler", "").startsWith("gravity:"));
    }
    @Override public List<Prerequisite> prerequisites(PowerCatalog.Ability ability) {
        return ability.id().equals("gravity_axis_exchange") ? List.of(new Prerequisite("gravity_three_field_conjunction", 30)) : List.of();
    }
    @Override public Object capture(Context context) {
        if (context.ability().id().equals("gravity_axis_exchange")) {
            var fields = context.helper().getLevel().getEntitiesOfClass(GravityField.class,
                    context.actor().getBoundingBox().inflate(24), field -> field.ownedBy(context.actor()) && field.exchangeReady());
            context.helper().assertTrue(fields.size() == 1 && fields.getFirst().forceChanges() > 0,
                    "A real paid prerequisite retains its charged field and admitted movement before Axis Exchange");
            var field = fields.getFirst();
            return new Prepared(field.getUUID(), field.exchanges(), field.anchors());
        }
        var target = context.target();
        return new Before(target.position(), target.getHealth(), target.noPhysics, target.isNoGravity(),
                target instanceof Mob mob && mob.isNoAi());
    }
    @Override public int maximumObservationTicks(PowerCatalog.Ability ability) {
        if (ability.id().equals("gravity_axis_exchange")) return 3;
        return ability.steps().stream().anyMatch(step -> step.text("mode", "").equals("slam")) ? 75 : 50;
    }
    @Override public void verify(Context context, Object captured) {
        if (captured instanceof Prepared before) {
            var fields = context.helper().getLevel().getEntitiesOfClass(GravityField.class,
                    context.actor().getBoundingBox().inflate(32), field -> field.ownedBy(context.actor()));
            context.helper().assertTrue(fields.size() == 1 && fields.getFirst().getUUID().equals(before.allocation()),
                    "Axis Exchange changes the actual paid preparation instead of creating another allocation");
            var field = fields.getFirst();
            context.helper().assertTrue(field.exchanges() == before.exchanges() + 1 && field.leaseValid()
                    && field.exchangeSource().equals(context.ability().id()), "One paid dependent cast rotates exactly once with canonical source credit");
            for (int i = 0; i < 3; i++) context.helper().assertTrue(
                    field.anchors().get(i).axis() != before.anchors().get(i).axis()
                    && field.anchors().get(i).position().equals(before.anchors().get(i).position()),
                    "Each existing anchor changes role while retaining its physical position");
            return;
        }
        Before before = (Before) captured;
        var fields = context.helper().getLevel().getEntitiesOfClass(GravityField.class,
                context.actor().getBoundingBox().inflate(32), field -> field.ownedBy(context.actor())
                        && field.sourceAbility().equals(context.ability().id()));
        context.helper().assertTrue(fields.size() == 1, "A real native cast admits one scoped Gravity controller");
        var field = fields.getFirst();
        int expected = context.ability().steps().getFirst().integer("node_count", 1);
        context.helper().assertTrue(field.anchors().size() == expected && field.leaseValid()
                && field.sourceFamily().equals("gravity"), "Logical field anchors retain the canonical native source and shared budget");
        context.helper().assertTrue(field.forceChanges() > 0 && field.observedMovement(context.target().getUUID()) > .1,
                "Both native player and NPC casts have observed actual target displacement: " + context.ability().id() + " " + field.diagnostic());
        context.helper().assertTrue(context.target().noPhysics == before.noPhysics()
                && context.target().isNoGravity() == before.noGravity()
                && (!(context.target() instanceof Mob mob) || mob.isNoAi() == before.noAi()),
                "Gravity does not take ownership of native AI, collision or gravity flags");
        if (field.mode().equals("slam")) context.helper().assertTrue(field.groundedSlams() == 1
                        && context.target().getHealth() < before.health(),
                "Falling Star produces one observed native ground impact before attributed damage/knockback");
        if (field.mode().equals("singularity")) context.helper().assertTrue(field.impacts() > 0
                        && context.target().getHealth() < before.health(),
                "Controlled Singularity damages actual core exposure through the native shared hit budget");
        if (field.mode().equals("sovereign")) context.helper().assertTrue(field.steeringSteps() > 0,
                "The sustained stance steers actual logical anchors through checked corridors");
    }
}
