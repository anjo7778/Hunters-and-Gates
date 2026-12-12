package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.LeasedFamilyController;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.UncappedProgressionRules;
import java.util.*;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.solocraft.api.AbilityCost;
import net.solocraft.api.HunterMana;

/** Actual loaded anchored territory and current native price. No terrain,
 * portal, damage, target control or native resource is changed by preparation. */
public final class RangedAuthorityPlanning {
    public record Quote(RangedManaPlanner.WorkQuote resource,List<LivingEntity> targets,JudgmentHallFootprint<LivingEntity> hall){
        public Quote{targets=List.copyOf(targets);if(targets.size()>RangedAuthorityRules.MAX_TARGETS)throw new IllegalArgumentException("Bounded original bodies required");}
    }
    public static final class Prepared {
        private final ServerPlayer owner;
        private final ServerLevel level;
        private final UUID session;
        private final PowerCatalog.Ability original;
        private final RangedAuthorityRules.Mode mode;
        private final Vec3 center;
        private final int radius;
        private final Quote quote;
        private Prepared(ServerPlayer owner,PowerCatalog.Ability original,RangedAuthorityRules.Mode mode,Vec3 center,int radius,Quote quote){
            this.owner=owner;this.original=original;this.mode=mode;this.center=center;this.radius=radius;this.quote=quote;
            level=owner.serverLevel();session=PowerCombat.castSession(owner);
        }
        public RangedAuthorityRules.Mode mode(){return mode;}
        public Vec3 center(){return center;}
        public int radius(){return radius;}
        public Quote quote(){return quote;}
        public RangedManaPlanner.WorkQuote resource(){return quote.resource();}
        /** The interval price depends on the observed original targets. A join
         * callback may move or replace them while the controller is dormant.
         * Never reselect here or tie later renewals to the original entry list. */
        boolean currentTargets(Quote interval){
            var hall=interval.hall();
            if(mode==RangedAuthorityRules.Mode.DOMAIN){
                if(hall==null)return false;
                for(var original:hall.originals())
                    if(!hall.covers(original,original.getX(),original.getY(),original.getZ()))return false;
            }
            return (mode!=RangedAuthorityRules.Mode.GATE||!interval.targets().isEmpty())
                    &&interval.targets().stream().allMatch(body->eligible(owner,body,center,radius));
        }
        public boolean currentObservation(ServerPlayer actual){
            return actual==owner&&owner.level()==level&&PowerCombat.isCurrentSession(owner,session)
                    &&RangedAuthorityEligibility.available(owner,original)&&contains(owner,center,radius)
                    &&loaded(owner,center,radius);
        }
    }
    private RangedAuthorityPlanning(){}
    public static Optional<Prepared> prepare(ServerPlayer owner,PowerCatalog.Ability original,RangedPreferences choices,
            RangedCombatRuntime runtime,RangedDevelopmentLimits development){
        if(!RangedAuthorityEligibility.available(owner,original))return Optional.empty();
        var mode=RangedAuthorityRules.mode(original.id()).orElseThrow();
        if(!RangedAuthorityController.canAdmit(owner,mode))return Optional.empty();
        int radius=RangedAuthorityRules.radius(mode,RangedLastJudgmentQualification.earnedStage(owner).orElse(null));
        Vec3 center=owner.position();
        return quote(owner,choices,runtime,development,mode,center,radius,null)
                .map(quote->new Prepared(owner,original,mode,center,radius,quote));
    }
    static Optional<Quote> quote(ServerPlayer owner,RangedPreferences choices,RangedCombatRuntime runtime,
            RangedDevelopmentLimits development,RangedAuthorityRules.Mode mode,Vec3 center,int radius,LeasedFamilyController originalSource){
        if(owner==null||choices==null||runtime==null||!runtime.live()||development==null||mode==null
                ||!contains(owner,center,radius)||!loaded(owner,center,radius))return Optional.empty();
        var query=RangedNativeEntities.query(owner,bounds(center,radius),128);
        if(query.denial()!=RangedNativeEntities.Denial.NONE||!query.complete())return Optional.empty();
        var targets=query.entities().stream().filter(e->e instanceof LivingEntity).map(e->(LivingEntity)e)
                .filter(body->eligible(owner,body,center,radius))
                .sorted(Comparator.comparingDouble((LivingEntity body)->owner.distanceToSqr(body)).thenComparing(LivingEntity::getUUID)).limit(RangedAuthorityRules.MAX_TARGETS).toList();
        if(mode==RangedAuthorityRules.Mode.GATE&&targets.isEmpty())return Optional.empty();
        int emergency=HunterMana.cost(owner,AbilityCost.LOW);
        if(emergency<1||HunterMana.isFree(owner))return Optional.empty();
        if(mode==RangedAuthorityRules.Mode.DOMAIN){
            // One native interval pays for the redesign's inner Hall and, if earned,
            // additional integrated territory. Outer contacts cannot use the inner angle.
            var anchor=new JudgmentHallFootprint.Anchor(center.x,center.y,center.z);
            int core=JudgmentHallFootprint.MAX_RADIUS;
            var inner=targets.stream().filter(body->anchor.contains(core,body.getX(),body.getY(),body.getZ()))
                    .limit(JudgmentHallFootprint.MAX_BODIES).toList();
            if(query.rootInspected()<inner.size())return Optional.empty();
            var limits=RangedEarnedDevelopment.limits(owner,development);
            var demands=runtime.manaDemands(originalSource);
            for(int tier=3;tier>=1;tier--){
                var hall=new JudgmentHallFootprint<>(anchor,core,tier,inner,query.rootInspected());
                int workload=RangedAuthorityRules.hallWork(hall,radius,targets.size());
                var result=RangedManaPlanner.motion(owner,choices,runtime.capacity(),limits,workload,emergency,runtime.spending(),demands);
                if(result.quote().isPresent())return Optional.of(new Quote(result.quote().get(),targets,hall));
                if(result.denial()!=RangedManaPlanner.Denial.MANUAL_UNAFFORDABLE
                        &&result.denial()!=RangedManaPlanner.Denial.NO_PAYABLE_OUTPUT)break;
            }
            return Optional.empty();
        }
        int weight=RangedAuthorityRules.weight(mode,radius,targets.size());
        var priced=RangedManaPlanner.work(owner,choices,runtime.capacity(),
                RangedEarnedDevelopment.limits(owner,development),
                RangedManaPlanner.Pool.UTILITY,weight,mode.output,1,emergency,runtime.manaDemands(originalSource),
                runtime.spending(),UncappedProgressionRules.Band.NOMINAL).quote();
        return priced.map(resource->new Quote(resource,targets,null));
    }
    static boolean eligible(ServerPlayer owner,LivingEntity body,Vec3 center,int radius){
        return body!=null&&body.level()==owner.serverLevel()&&body.isAlive()&&!body.isRemoved()
                &&owner.serverLevel().getEntity(body.getUUID())==body&&contains(body,center,radius)
                &&RangedHostility.allowed(owner,body,false)&&PowerCombat.hasLoadedLineOfSight(owner,body);
    }
    static AABB bounds(Vec3 center,int radius){return new AABB(center.x-radius,center.y-8,center.z-radius,center.x+radius,center.y+12,center.z+radius);}
    static boolean contains(LivingEntity body,Vec3 center,int radius){
        if(body==null||center==null||radius<1||radius>RangedAuthorityRules.MAX_RADIUS||!Double.isFinite(center.lengthSqr()))return false;
        double dx=body.getX()-center.x,dz=body.getZ()-center.z;
        return Double.isFinite(dx*dx+dz*dz)&&dx*dx+dz*dz<=radius*(double)radius
                &&body.getY()>=center.y-8&&body.getY()+body.getBbHeight()<=center.y+12;
    }
    static boolean loaded(ServerPlayer owner,Vec3 center,int radius){
        if(owner==null||!owner.server.isSameThread()||center==null||!Double.isFinite(center.lengthSqr())
                ||radius<1||radius>RangedAuthorityRules.MAX_RADIUS)return false;
        var level=owner.serverLevel();var bounds=bounds(center,radius);
        if(bounds.minY<level.getMinBuildHeight()||bounds.maxY>level.getMaxBuildHeight()||!level.getWorldBorder().isWithinBounds(bounds))return false;
        int minX=SectionPos.blockToSectionCoord((int)Math.floor(bounds.minX)),maxX=SectionPos.blockToSectionCoord((int)Math.floor(bounds.maxX));
        int minZ=SectionPos.blockToSectionCoord((int)Math.floor(bounds.minZ)),maxZ=SectionPos.blockToSectionCoord((int)Math.floor(bounds.maxZ));
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)if(level.getChunkSource().getChunkNow(x,z)==null)return false;
        return true;
    }
}
