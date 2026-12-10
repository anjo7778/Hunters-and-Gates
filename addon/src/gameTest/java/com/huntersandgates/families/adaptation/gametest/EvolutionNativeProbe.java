package com.huntersandgates.families.adaptation.gametest;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.PolarBear;
import net.minecraft.world.entity.animal.Wolf;

public final class EvolutionNativeProbe implements FamilyGameTestProbe {
    public String familyId() { return "adaptation"; }
    public boolean supports(PowerCatalog.Ability ability) {
        return ability.id().equals("monarch_evolution_manifestation") || ability.id().equals("monarch_evolution_pack");
    }
    public Object capture(Context context) { return context.target().getHealth(); }
    public int maximumObservationTicks(PowerCatalog.Ability ability) { return ability.id().endsWith("pack") ? 65 : 20; }
    public void verify(Context context, Object before) {
        if (context.ability().id().endsWith("pack")) {
            var bodies = PowerRuntime.liveOwnedSummons(context.actor());
            context.helper().assertTrue(bodies.size() == 3 && bodies.stream().filter(Wolf.class::isInstance).count() == 2
                            && bodies.stream().filter(PolarBear.class::isInstance).count() == 1
                            && context.target().getHealth() < (Float) before,
                    "Earned lineage records deploy two actual wolves and one actual bear which help against a native hostile");
        } else {
            var id = ResourceLocation.fromNamespaceAndPath("huntersgates", context.ability().id());
            var armor = context.actor().getAttribute(Attributes.ARMOR).getModifier(id);
            var attack = context.actor().getAttribute(Attributes.ATTACK_DAMAGE).getModifier(id);
            var movement = context.actor().getAttribute(Attributes.MOVEMENT_SPEED).getModifier(id);
            context.helper().assertTrue(armor != null && armor.amount() == 10 && attack != null && Math.abs(attack.amount() - .5) < .0001
                            && movement != null && Math.abs(movement.amount() - .25) < .0001,
                    "The actual paid form applies separately learned carapace and predator traits to native attributes");
        }
    }
}
