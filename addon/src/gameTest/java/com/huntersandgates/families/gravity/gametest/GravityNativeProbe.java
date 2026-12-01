package com.huntersandgates.families.gravity.gametest;

import com.huntersandgates.families.gravity.GravityField;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Observes real native player/NPC casts; never manufactures outcomes or pays for a cast. */
public final class GravityNativeProbe implements FamilyGameTestProbe {
    private record Before(Vec3 position, float health, boolean noPhysics, boolean noGravity, boolean noAi) {}
    @Override public String familyId() { return "gravity"; }
    @Override public boolean supports(PowerCatalog.Ability ability) {
        return ability.family().equals("gravity") && ability.steps().stream()
                .anyMatch(step -> step.type() == PowerCatalog.Operator.EXTENSION && step.text("handler", "").startsWith("gravity:"));
    }
    @Override public Object capture(Context context) {
        var target = context.target();
        return new Before(target.position(), target.getHealth(), target.noPhysics, target.isNoGravity(),
                target instanceof Mob mob && mob.isNoAi());
    }
    @Override public int maximumObservationTicks(PowerCatalog.Ability ability) {
        return ability.steps().stream().anyMatch(step -> step.text("mode", "").equals("slam")) ? 75 : 50;
    }
    @Override public void verify(Context context, Object captured) {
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
    }
}
