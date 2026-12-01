package com.huntersandgates.families.sealing.gametest;

import com.huntersandgates.families.sealing.SealArrayController;
import com.huntersandgates.families.sealing.SealReadingController;
import com.huntersandgates.platform.*;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
import java.util.*;

public final class SealingNativeProbe implements FamilyGameTestProbe {
    private final Map<net.minecraft.world.entity.LivingEntity, SealDuelFixture> duels = new WeakHashMap<>();
    private static final class Before {
        final float targetHealth;
        final SealDuelFixture duel;
        boolean counterObserved;
        Before(float targetHealth, SealDuelFixture duel) { this.targetHealth = targetHealth; this.duel = duel; }
    }
    public String familyId() { return "sealing"; }
    public boolean supports(PowerCatalog.Ability ability) { return ability.steps().stream().anyMatch(s -> s.text("handler", "").startsWith("sealing:")); }
    public boolean opposingPlayers(PowerCatalog.Ability ability) { return duel(ability); }
    public void cleanup(Context context) { var source=duels.remove(context.actor());if(source!=null)source.close(); }
    private boolean duel(PowerCatalog.Ability ability) { return ability.id().equals("sealing_seal_reading") || ability.id().equals("sealing_counter_sigil"); }
    public void beforePreparation(Context context) {
        if (!duel(context.ability())) return;
        var old = duels.remove(context.actor()); if (old != null) old.close();
        duels.put(context.actor(), new SealDuelFixture(context));
    }
    public void beforeCast(Context context) {
        if (duel(context.ability())) {
            var source = duels.get(context.actor()); source.finalGeometry();
            if (context.ability().id().equals("sealing_counter_sigil")) {
                var reads = context.helper().getLevel().getEntitiesOfClass(SealReadingController.class,
                        context.actor().getBoundingBox().inflate(12), r -> r.ownedBy(context.actor()));
                context.helper().assertTrue(reads.size() == 1 && reads.getFirst().readyFor(context.actor()),
                        "A real reading survives native readiness without resetting its source: count=" + reads.size()
                                + " source_removed=" + source.array.isRemoved() + " source_live=" + source.array.hasLiveExpression()
                                + (reads.isEmpty() ? "" : " read_age=" + reads.getFirst().controllerAge()));
            }
        }
    }
    public List<Prerequisite> prerequisites(PowerCatalog.Ability ability) {
        return ability.id().equals("sealing_counter_sigil") ? List.of(new Prerequisite("sealing_seal_reading", 30)) : List.of();
    }
    public Object capture(Context context) { return new Before(context.target().getHealth(), duels.get(context.actor())); }
    public int maximumObservationTicks(PowerCatalog.Ability ability) { return 30; }
    public void afterCast(Context context, Object before) {
        if (!context.ability().id().equals("sealing_counter_sigil")) return;
        var prior = (Before) before;
        context.helper().runAfterDelay(3, () -> {
            if (prior.duel == null || prior.duel.actor.isRemoved()) return;
            prior.counterObserved = prior.duel.array.isRemoved() && PowerOperations.controlled(prior.duel.caster, "suppress")
                    && context.helper().getLevel().getEntitiesOfClass(SealReadingController.class,
                            context.actor().getBoundingBox().inflate(12), read -> read.ownedBy(context.actor())).isEmpty();
            context.helper().assertTrue(prior.counterObserved, "The finite counter is observed while its real suppression is live");
        });
    }
    public void verify(Context context, Object before) {
        var prior = (Before) before;
        if (duel(context.ability())) {
            var source = prior.duel;
            try {
                context.helper().assertTrue(source != null && source.preparationPaid > 0, "The source was prepared through an actual independent native payment");
                var readings = context.helper().getLevel().getEntitiesOfClass(SealReadingController.class,
                        context.actor().getBoundingBox().inflate(12), read -> read.ownedBy(context.actor()));
                if (context.ability().id().equals("sealing_seal_reading")) {
                    context.helper().assertTrue(readings.size() == 1 && readings.getFirst().fundedActive() && readings.getFirst().hasRoot()
                            && readings.getFirst().readyFor(context.actor())
                            && readings.getFirst().observedArray() == source.array && readings.getFirst().root().equals(source.array.nodes().getFirst()),
                            "The paid native reading observes the exact live opposing array and its real root");
                } else {
                    context.helper().assertTrue(prior.counterObserved && readings.isEmpty() && source.array.isRemoved()
                                    && !PowerOperations.controlled(source.caster, "suppress"),
                            "The observed counter consumes the reading, ends that array and expires without leaking suppression");
                }
                context.helper().assertTrue(context.target().getHealth() == prior.targetHealth, "Reading and countering invent no damage to satisfy mastery");
            } finally { duels.remove(context.actor()); if (source != null) source.close(); }
            return;
        }
        var fields = context.helper().getLevel().getEntitiesOfClass(SealArrayController.class,
                context.actor().getBoundingBox().inflate(12), f -> f.ownedBy(context.actor()) && f.sourceAbility().equals(context.ability().id()));
        context.helper().assertTrue(fields.size() == 1, "Native Sealing creates one owned controller");
        var field = fields.getFirst();
        context.helper().assertTrue(field.leaseValid() && field.nodes().size() == context.ability().steps().getFirst().integer("node_count", 0), "All authored nodes retain their canonical source lease");
        context.helper().assertTrue(context.target().getHealth() == prior.targetHealth, "Sealing does not invent damage for support mastery");
        if (!field.mode().equals("prepared")) {
            context.helper().assertTrue(field.confirmedBindings() == 1 && PowerOperations.controlled(context.target(), field.mode().equals("living") ? "suppress" : "root"), "A real eligible target is bound once through the native control owner");
        }
    }
}
