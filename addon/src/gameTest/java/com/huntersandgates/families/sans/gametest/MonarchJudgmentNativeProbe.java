package com.huntersandgates.families.sans.gametest;

import com.huntersandgates.entity.PowerFormationEntity;
import com.huntersandgates.families.sans.MonarchJudgmentDomain;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
import com.huntersandgates.test.monarch.MonarchLineageFixture;
import java.util.Locale;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

public final class MonarchJudgmentNativeProbe implements FamilyGameTestProbe {
    public String familyId() { return "sans"; }
    public boolean supports(PowerCatalog.Ability ability) {
        return ability.id().equals("monarch_judgment_domain") || ability.id().equals("monarch_judgment_manifestation");
    }
    public void beforeCast(Context context) {
        if (!context.ability().id().endsWith("domain")) return;
        // The shared large-kit arena normally separates these fixtures by five
        // blocks. Start this retaliation scene well inside its seven-block
        // boundary, leaving room for genuine native movement and hit knockback.
        // Nothing repositions either participant after the paid cast.
        context.target().setPos(context.actor().position().add(0, 0, 3));
        context.actor().setDeltaMovement(Vec3.ZERO);
        context.target().setDeltaMovement(Vec3.ZERO);
        context.helper().assertTrue(NativeHunterAccess.isValidTarget(context.actor(), context.target())
                        && PowerCombat.hasLoadedLineOfSight(context.actor(), context.target()),
                "The close Judgment scene starts with a visible native hostile");
    }
    private static final class Before {
        final float targetHealth;
        MonarchJudgmentDomain source;
        float actualHarm;
        int harmAge;
        double harmDistance;
        Before(float targetHealth) { this.targetHealth = targetHealth; }
    }
    public Object capture(Context context) { return new Before(context.target().getHealth()); }
    public void afterCast(Context context, Object before) {
        if (!context.ability().id().endsWith("domain")) return;
        var snapshot = (Before) before;
        var domains = context.helper().getLevel().getEntitiesOfClass(MonarchJudgmentDomain.class, context.actor().getBoundingBox().inflate(8),
                source -> source.ownedBy(context.actor()) && source.sourceAbility().equals(context.ability().id()));
        context.helper().assertTrue(domains.size() == 1 && domains.getFirst().leaseValid(),
                "The actual paid Judgment cast admits one live owned controller");
        snapshot.source = domains.getFirst();
        context.helper().runAfterDelay(4, () -> {
            snapshot.harmAge = snapshot.source.controllerAge();
            snapshot.harmDistance = context.actor().distanceTo(context.target());
            context.helper().assertTrue(snapshot.source.leaseValid() && snapshot.harmDistance <= 7
                            && NativeHunterAccess.isValidTarget(context.actor(), context.target())
                            && PowerCombat.hasLoadedLineOfSight(context.actor(), context.target()),
                    "The one actual hostile stimulus remains inside the paid Judgment field" + diagnostic(context, snapshot));
            snapshot.actualHarm = MonarchLineageFixture.hostileHit(context.actor(), context.target(), Math.min(2, context.actor().getHealth() / 8));
            context.helper().assertTrue(snapshot.actualHarm > 0 && context.actor().isAlive(),
                    "A bounded real native hostile hit supplies confirmed harm without killing the fixture" + diagnostic(context, snapshot));
        });
    }
    public int maximumObservationTicks(PowerCatalog.Ability ability) { return 28; }
    public void verify(Context context, Object before) {
        if (context.ability().id().endsWith("domain")) {
            var snapshot = (Before) before;
            var source = snapshot.source;
            context.helper().assertTrue(source != null && !source.isRemoved() && source.leaseValid() && source.controllerAge() >= 20
                            && source.discharges() > 0 && source.returned() > 0 && source.returned() <= 32
                            && snapshot.actualHarm > 0 && context.target().getHealth() < snapshot.targetHealth,
                    "The genuine paid Judgment field discharges a finite confirmed receipt into real native hostile damage" + diagnostic(context, snapshot));
        } else {
            var fields = context.helper().getLevel().getEntitiesOfClass(PowerFormationEntity.class, context.actor().getBoundingBox().inflate(20),
                    field -> field.ownedBy(context.actor()) && field.sourceAbility().equals(context.ability().id()));
            var armor = context.actor().getAttribute(Attributes.ARMOR).getModifier(ResourceLocation.fromNamespaceAndPath("huntersgates", context.ability().id()));
            context.helper().assertTrue(fields.size() == 1 && fields.getFirst().leaseValid() && fields.getFirst().nodeCount() == 8
                            && armor != null && armor.amount() == 8,
                    "The actual paid form owns eight finite bone-guard nodes and its learned native armor modifier");
        }
    }
    private static String diagnostic(Context context, Before before) {
        var source = before.source;
        return String.format(Locale.ROOT,
                " [tick=%d age=%d removed=%s lease=%s discharges=%d returned=%.3f harm=%.3f harmAge=%d harmDistance=%.2f distance=%.2f los=%s targetValid=%s ownerHealth=%.2f targetHealth=%.2f before=%.2f invulnerability=%d]",
                context.helper().getTick(), source == null ? -1 : source.controllerAge(), source == null || source.isRemoved(),
                source != null && source.leaseValid(), source == null ? -1 : source.discharges(), source == null ? -1 : source.returned(),
                before.actualHarm, before.harmAge, before.harmDistance, context.actor().distanceTo(context.target()),
                PowerCombat.hasLoadedLineOfSight(context.actor(), context.target()), NativeHunterAccess.isValidTarget(context.actor(), context.target()),
                context.actor().getHealth(), context.target().getHealth(), before.targetHealth, context.target().invulnerableTime);
    }
}
