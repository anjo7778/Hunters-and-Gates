package com.huntersandgates.families.beast_transformation.gametest;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;

public final class BeastNativeProbe implements FamilyGameTestProbe {
    private static final class Before { final float health; boolean rooted; Before(float health) { this.health = health; } }
    public String familyId() { return "beast_transformation"; }
    public boolean supports(PowerCatalog.Ability ability) { return ability.id().equals("beast_transformation_territorial_roar"); }
    public void beforeCast(Context context) {
        context.actor().setYRot(0); context.actor().setXRot(0);
        context.target().setPos(context.actor().position().add(0, 0, 3));
        context.target().setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
    }
    public Object capture(Context context) { return new Before(context.target().getHealth()); }
    public int maximumObservationTicks(PowerCatalog.Ability ability) { return 36; }
    public void afterCast(Context context, Object before) {
        context.helper().runAfterDelay(2, () -> {
            var snapshot = (Before) before; snapshot.rooted = PowerOperations.controlled(context.target(), "root");
            context.helper().assertTrue(snapshot.rooted && context.target().getHealth() == snapshot.health,
                    "A real native roar briefly binds the eligible threat without inventing damage");
        });
    }
    public void verify(Context context, Object before) {
        context.helper().assertTrue(((Before) before).rooted && !PowerOperations.controlled(context.target(), "root")
                        && context.target().getHealth() == ((Before) before).health,
                "Territorial Roar has an actual useful control outcome and restores movement after its finite duration");
    }
}
