package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.UncappedProgressionRules;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.api.AbilityCost;
import net.solocraft.api.HunterMana;

/** One original visible marked target, one native output quote. Preparation
 * neither spends Karma nor creates a native cast, damage or funding right. */
public final class RangedVerdictPlanning {
    public static final int RANGE=32,CHARGE_TICKS=12,LIFETIME_TICKS=40;
    public static final class Prepared {
        private final ServerPlayer owner;
        private final ServerLevel world;
        private final UUID session;
        private final PowerCatalog.Ability original;
        private final LivingEntity target;
        private final boolean focused;
        private final RangedKarma.Claim karma;
        private final RangedManaPlanner.WorkQuote resource;
        private final double maximumDamage;
        private Prepared(ServerPlayer owner,PowerCatalog.Ability original,LivingEntity target,boolean focused,
                RangedKarma.Claim karma,RangedManaPlanner.WorkQuote resource,double maximumDamage){
            this.owner=owner;this.original=original;this.target=target;this.focused=focused;this.karma=karma;this.resource=resource;
            this.maximumDamage=maximumDamage;world=owner.serverLevel();session=PowerCombat.castSession(owner);
        }
        public RangedManaPlanner.WorkQuote resource(){return resource;}
        public LivingEntity target(){return target;}
        public double maximumDamage(){return maximumDamage;}
        RangedKarma.Claim karma(){return karma;}
        public boolean retained(ServerPlayer actual){return actual==owner&&owner.serverLevel()==world
                &&PowerCombat.isCurrentSession(owner,session)&&RangedVerdictEligibility.available(owner,original);}
        public boolean currentObservation(ServerPlayer actual){return retained(actual)&&karma.current(owner)&&targetCurrent();}
        boolean targetCurrent(){return target.isAlive()&&!target.isRemoved()&&!target.isInvisible()&&target.level()==world
                &&world.getEntity(target.getUUID())==target&&world.isPositionEntityTicking(target.blockPosition())
                &&world.getWorldBorder().isWithinBounds(target.getBoundingBox())&&owner.distanceToSqr(target)<=RANGE*RANGE
                &&RangedHostility.allowed(owner,target,focused)&&PowerCombat.hasLoadedLineOfSight(owner,target);}
        double actualDamage(double consumedMarks){return Math.min(maximumDamage,RangedKarmaRules.verdict(consumedMarks,
                resource.numerical().outputRawIntelligence(),opposingSoul(target)));}
    }
    private RangedVerdictPlanning(){}
    static double opposingSoul(LivingEntity target){
        double value=Math.max(NativeHunterAccess.intelligence(target),NativeHunterAccess.strength(target)*.5);
        if(!Double.isFinite(value)||value<0||value>UncappedProgressionRules.MAX_EXACT_INTEGER_STAT)
            throw new IllegalArgumentException("Original finite native soul resistance required");
        return value;
    }
    public static Optional<Prepared> prepare(ServerPlayer owner,PowerCatalog.Ability original,RangedPreferences choices,
            RangedCombatRuntime runtime,RangedDevelopmentLimits development){
        if(!RangedVerdictEligibility.available(owner,original)||choices==null||runtime==null||!runtime.live()
                ||development==null||!RangedVerdictController.canAdmit(owner))return Optional.empty();
        var focus=runtime.focus().orElse(null);
        var observed=RangedCombatObservation.capture(owner,RANGE,focus,
                target->RangedKarma.observe(owner,target).isPresent(),RangedCombatObservation.MAX_TARGETS).orElse(null);
        if(observed==null||observed.targets().isEmpty()
                ||focus!=null&&observed.targets().stream().noneMatch(RangedCombatObservation.Target::focused))return Optional.empty();
        // A player focus is exact. Without it the ordinary bounded visible
        // observation supplies the nearest eligible original hostile body.
        var selected=observed.targets().getFirst();
        var target=observed.resolve(selected.id()).orElse(null);if(target==null)return Optional.empty();
        var karma=RangedKarma.claim(owner,target).orElse(null);if(karma==null||karma.maximum()<=0)return Optional.empty();
        int emergency=HunterMana.cost(owner,AbilityCost.LOW);
        if(emergency<1||HunterMana.isFree(owner))return Optional.empty();
        var resource=RangedManaPlanner.work(owner,choices,runtime.capacity(),RangedEarnedDevelopment.limits(owner,development),
                RangedManaPlanner.Pool.UTILITY,1,1,1,emergency,runtime.manaDemands(),runtime.spending(),UncappedProgressionRules.Band.HIGH)
                .quote().orElse(null);
        if(resource==null)return Optional.empty();
        double damage=RangedKarmaRules.verdict(karma.maximum(),resource.numerical().outputRawIntelligence(),opposingSoul(target));
        if(!Double.isFinite(damage)||damage<=0)return Optional.empty();
        var plan=new Prepared(owner,original,target,selected.focused(),karma,resource,damage);
        return plan.currentObservation(owner)?Optional.of(plan):Optional.empty();
    }
}
