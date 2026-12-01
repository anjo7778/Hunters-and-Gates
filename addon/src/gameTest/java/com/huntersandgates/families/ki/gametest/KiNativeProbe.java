package com.huntersandgates.families.ki.gametest;
import com.huntersandgates.families.ki.KiWave;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;

/** Native matrix owns hotbar/NPC invocation, useful damage, payment and cooldown assertions. */
public final class KiNativeProbe implements FamilyGameTestProbe {
    public String familyId() { return "ki"; }
    public boolean supports(PowerCatalog.Ability ability) { return ability.id().equals("ki_focused_lance") || ability.id().equals("ki_spiral_wave") || ability.id().equals("ki_pressure_ring"); }
    public Object capture(Context context) {
        if (context.ability().id().equals("ki_pressure_ring"))
            context.target().setPos(context.actor().position().add(0, 0, 3));
        return context.target().getHealth();
    }
    public int maximumObservationTicks(PowerCatalog.Ability ability) { return ability.id().equals("ki_focused_lance") ? 18 : 20; }
    public void verify(Context context, Object before) {
        if (context.ability().id().equals("ki_pressure_ring")) {
            context.helper().assertTrue(context.target().getHealth() < (Float) before,
                    "The real close-range pressure ring damages its in-range hostile through native admission");
            return;
        }
        var waves = context.helper().getLevel().getEntitiesOfClass(KiWave.class, context.actor().getBoundingBox().inflate(32),
                wave -> wave.ownedBy(context.actor()) && wave.sourceAbility().equals(context.ability().id()));
        context.helper().assertTrue(waves.size() == 1, "Native Ki invocation creates exactly one family-owned channel");
        context.helper().assertTrue(waves.getFirst().leaseValid() && waves.getFirst().hits() > 0
                && context.target().getHealth() < (Float) before, "A clipped native Ki trajectory confirms real hostile damage");
        context.helper().assertTrue(waves.getFirst().hits() <= (waves.getFirst().spiral() ? 8 : 3), "One channel retains its finite target budget");
    }
}
