package com.huntersandgates.families.chakra.gametest;

import com.huntersandgates.families.chakra.ChakraWeave;
import com.huntersandgates.platform.*;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;

/** Shared matrix owns real player/NPC invocation, payment and progression observations. */
public final class ChakraNativeProbe implements FamilyGameTestProbe {
    public String familyId() { return "chakra"; }
    public boolean supports(PowerCatalog.Ability ability) {
        return ability.id().equals("chakra_thread_net") || ability.id().equals("chakra_lattice")
                || ability.id().equals("chakra_spiral_palm") || ability.id().equals("chakra_clone");
    }
    private void placeContact(Context context) {
        if (context.ability().id().equals("chakra_spiral_palm"))
            context.target().setPos(context.actor().position().add(0, 0, 3));
    }
    public void beforePreparation(Context context) { placeContact(context); }
    public void beforeCast(Context context) { placeContact(context); }
    public Object capture(Context context) { return context.target().getHealth(); }
    public int maximumObservationTicks(PowerCatalog.Ability ability) { return 10; }
    public void verify(Context context, Object before) {
        if (context.ability().id().equals("chakra_clone")) {
            var clones = context.helper().getLevel().getEntitiesOfClass(com.huntersandgates.entity.PowerDecoyEntity.class,
                    context.actor().getBoundingBox().inflate(16), d -> d.ownerId().equals(context.actor().getUUID())
                            && d.sourceAbility().equals("chakra_clone"));
            context.helper().assertTrue(clones.size() == 1 && context.target() instanceof net.minecraft.world.entity.Mob mob
                    && mob.getTarget() == clones.getFirst(), "One paid native clone actually diverts the eligible hostile");
            return;
        }
        var weaves = context.helper().getLevel().getEntitiesOfClass(ChakraWeave.class,
                context.actor().getBoundingBox().inflate(24), w -> w.ownedBy(context.actor())
                        && w.sourceAbility().equals(context.ability().id()));
        context.helper().assertTrue(weaves.size() == 1 && weaves.getFirst().leaseValid(),
                "One native Chakra invocation owns one canonical controller");
        var weave = weaves.getFirst();
        if (weave.palm()) {
            context.helper().assertTrue(weave.hits() == 1 && context.target().getHealth() < (Float) before,
                    "Spiral Palm confirms one actual close hostile hit after windup");
        } else {
            context.helper().assertTrue(weave.bindings() > 0 && weave.bindings() <= (weave.lattice() ? 4 : 3)
                    && PowerOperations.controlled(context.target(), "tether"),
                    "Native Chakra threads establish finite useful source-owned restraints");
        }
    }
}
