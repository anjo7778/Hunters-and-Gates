package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.progression.UncappedProgressionRules;
import com.huntersandgates.progression.UncappedStatChannels;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** One manual ultimate, one joint reservation and one prepaid native cast.
 * Does not call another root, change saved Gaster/Bone choices or auto-repeat. */
final class RangedGatePlanning {
    static final int RANGE=64,LIFETIME=64;
    private RangedGatePlanning(){}
    static boolean qualified(ServerPlayer owner){
        return RangedManifestPlanning.hallQualified(owner) || JudgmentAwakening.awakened(owner)
                && RangedSovereignResistance.active(owner)
                && JudgmentDevelopment.current(owner)==RangedDevelopmentLimits.PARTIAL_AUTHORITY;
    }
    record Prepared(ServerPlayer owner,RangedCombatRuntime runtime,RangedBlasterGeometryPlan.Plan geometry,
                    JudgmentGateLayout.Layout layout,List<RangedBoneProgram.Bone> bones,RangedManaPlanner.WorkQuote resource){
        Prepared{bones=List.copyOf(bones);}
        boolean currentObservation(ServerPlayer actor){
            return actor==owner&&qualified(owner)&&runtime.live()&&geometry.currentObservation(owner);
        }
        boolean currentActivation(ServerPlayer actor){
            if(!currentObservation(actor)||!geometry.currentActivation(actor))return false;
            for(var bone:bones){
                var trace=RangedLoadedBeamTrace.clip(owner,bone.origin(),bone.tipAt(0),bone.kind().radius*2).trace().orElse(null);
                if(trace==null||trace.obstructed())return false;
            }
            return true;
        }
        double beam(RangedBlasterGeometryPlan.Node node){
            return UncappedStatChannels.legacyMagic(12,resource.numerical().outputRawIntelligence())
                    *(node.kind()==RangedBlasterGeometryPlan.Kind.TITAN?2.5:1);
        }
        double bone(RangedBoneProgram.Bone bone){
            return UncappedStatChannels.legacyMagic(6,resource.numerical().outputRawIntelligence())*bone.kind().damageMultiplier;
        }
        double total(){
            double sum=0;for(var n:geometry.nodes())sum+=beam(n);
            for(var b:bones)sum+=bone(b);return sum;
        }
    }
    static Optional<Prepared> prepare(ServerPlayer owner,RangedPreferences choices,RangedCombatRuntime runtime,
            RangedDevelopmentLimits stage,int emergency){
        if(!qualified(owner)||!runtime.live()||runtime.gate()!=null||choices.authority()!=RangedPreferences.Authority.GATE)return Optional.empty();
        var limits=RangedCombatRuntime.liveLimits(owner,stage);
        runtime.capacity().tick(owner.server.getTickCount());var used=runtime.capacity().occupied();
        int skulls=limits.blasters()-used.blasters(),rods=limits.bones()-used.bones();
        if(skulls<1||rods<3)return Optional.empty();
        var focus=runtime.focus().orElse(null);
        var observation=RangedCombatObservation.captureForAction(owner,48,focus,
                b->owner.serverLevel().getWorldBorder().isWithinBounds(b.getBoundingBox()),JudgmentGateLayout.CANDIDATES).orElse(null);
        if(observation==null||!observation.belongsTo(owner)||observation.targets().isEmpty())return Optional.empty();
        if(!RangedWorldWorkBudget.tryUse(owner,owner.getBoundingBox().inflate(48),32+6*observation.targets().size()))return Optional.empty();
        var pending=runtime.committedDamage();var seen=new ArrayList<JudgmentGateLayout.Contact>();
        for(var t:observation.targets()){
            var point=t.position();var body=owner.serverLevel().getEntity(t.id());
            double remaining=Math.max(0,(double)t.health()+t.absorption()-pending.getOrDefault(t.id(),0d));
            seen.add(new JudgmentGateLayout.Contact(t.id(),point.x,point.y,point.z,remaining,
                    body instanceof Mob m&&m.getTarget()==owner,t.focused()));
        }
        boolean wide=stage.ordinal()>=RangedDevelopmentLimits.ADVANCED.ordinal();
        var demands=runtime.manaDemands();
        for(int count=JudgmentGateLayout.ZONES;count>0;count--){
            var layout=JudgmentGateLayout.plan(seen,skulls,rods,wide,count).orElse(null);
            if(layout==null)return Optional.empty();
            var priced=RangedManaPlanner.work(owner,choices,runtime.capacity(),limits,RangedManaPlanner.Pool.UTILITY,
                    layout.weight(),0,1,emergency,demands,runtime.spending(),UncappedProgressionRules.Band.NOMINAL);
            var resource=priced.quote().orElse(null);
            if(resource==null){
                if(priced.denial()!=RangedManaPlanner.Denial.NO_PAYABLE_OUTPUT)return Optional.empty();
                count=layout.zones().size();continue;
            }
            var kinds=layout.zones().stream().map(z->z.titan()?RangedBlasterGeometryPlan.Kind.TITAN:RangedBlasterGeometryPlan.Kind.STANDARD).toList();
            var ids=layout.zones().stream().map(JudgmentGateLayout.Zone::target).toList();
            var geometry=RangedBlasterGeometryPlan.prepare(owner,observation,RangedPreferences.DEFAULT.gaster(),kinds,RANGE,ids,
                    new RangedBlasterGeometryPlan.Placement(null,true)).plan().orElse(null);
            if(geometry==null||geometry.weightedPoints()!=layout.blasters())return Optional.empty();
            var bones=new ArrayList<RangedBoneProgram.Bone>();
            for(var n:geometry.nodes()){
                var z=layout.zones().get(n.index());
                var delta=n.committedAim().subtract(n.origin());
                if(delta.lengthSqr()<1)return Optional.empty();
                // Three diverging lanes per zone. All lock to the original
                // direction before charge. There is no homing after payment.
                for(int lane=-1;lane<=1;lane++){
                    var kind=z.heavy()&&lane==0?RangedBoneProgram.Kind.HEAVY:RangedBoneProgram.Kind.STANDARD;
                    var dir=delta.normalize().yRot(lane*.21f);
                    int launch=z.fireTick()-10;
                    bones.add(new RangedBoneProgram.Bone(bones.size(),n.index(),kind,RangedBoneProgram.Color.WHITE,
                            n.originalTarget(),n.origin(),n.origin().add(dir.scale(8)),dir.scale(.85),launch,launch+18));
                }
            }
            if(bones.stream().mapToInt(b->b.kind().points).sum()!=layout.bones())return Optional.empty();
            var prepared=new Prepared(owner,runtime,geometry,layout,bones,resource);
            if(!Double.isFinite(prepared.total())||prepared.total()<=0||!prepared.currentObservation(owner)||!resource.current(owner,choices))return Optional.empty();
            return Optional.of(prepared);
        }
        return Optional.empty();
    }
}
