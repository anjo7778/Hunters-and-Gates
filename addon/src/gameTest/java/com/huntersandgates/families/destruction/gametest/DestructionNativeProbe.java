package com.huntersandgates.families.destruction.gametest;

import com.huntersandgates.bestiary.YoungDragonEntity;
import com.huntersandgates.families.destruction.DestructionBreath;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Native paid casts must create real breath damage or the earned finite dragon bodies. */
public final class DestructionNativeProbe implements FamilyGameTestProbe {
    public String familyId() { return "destruction"; }
    public boolean supports(PowerCatalog.Ability ability) {
        return ability.id().equals("monarch_destruction_breath") || ability.id().equals("monarch_destruction_manifestation");
    }
    public Object capture(Context context) { return context.target().getHealth(); }
    public int maximumObservationTicks(PowerCatalog.Ability ability) { return ability.id().endsWith("breath") ? 70 : 65; }
    public void verify(Context context, Object before) {
        if (context.ability().id().endsWith("breath")) {
            var sources = context.helper().getLevel().getEntitiesOfClass(DestructionBreath.class, context.actor().getBoundingBox().inflate(30),
                    source -> source.ownedBy(context.actor()) && source.sourceAbility().equals(context.ability().id()));
            context.helper().assertTrue(sources.size() == 1 && sources.getFirst().leaseValid()
                            && sources.getFirst().volleys() == 3 && sources.getFirst().hits() > 0
                            && context.target().getHealth() < (Float) before,
                    "One genuinely paid native sovereign breath releases its three finite volleys and causes real damage");
        } else {
            var bodies = PowerRuntime.liveOwnedSummons(context.actor());
            context.helper().assertTrue(bodies.size() == 3 && bodies.stream().allMatch(body -> body instanceof YoungDragonEntity && ((YoungDragonEntity) body).isNoAi()),
                    "The three synthetic earned cohort certificates deploy exactly three real supervised native dragon bodies");
            var armor = context.actor().getAttribute(Attributes.ARMOR).getModifier(ResourceLocation.fromNamespaceAndPath("huntersgates", context.ability().id()));
            context.helper().assertTrue(armor != null && armor.amount() == 10 && context.target().getHealth() < (Float) before,
                    "The earned heart changes a real native form attribute and the finite dragon cohort performs useful combat");
        }
    }
}
