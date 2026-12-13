package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.progression.RangedJudgmentBudget;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Map;
import java.util.Set;
import java.util.HashMap;

/** Finite, prepaid firing workload for one exact prepared Gaster batch.
 * Native admission/funding and the actual source still own every activation.
 * Advancing the server one tick never replays skipped wall-clock work. */
public final class RangedGasterEmissionProgram {
    public record Shot(int node,int pulse,int fireTick,int readableTicks,double damageShare,double sweepYaw){
        public Shot{
            if(node<0||node>=72||pulse<0||pulse>=3||fireTick<1||fireTick>1024||readableTicks<1||readableTicks>20
                    ||!Double.isFinite(damageShare)||damageShare<=0||damageShare>2
                    ||!Double.isFinite(sweepYaw)||Math.abs(sweepYaw)>15)
                throw new IllegalArgumentException("Invalid finite Gaster shot");
        }
    }
    public static final class Program {
        private final List<Shot> shots;
        private final List<Shot> originalShots;
        private final List<RangedBlasterGeometryPlan.Kind> kinds;
        private final double selectedRawOutput;
        private final int nativeEntryPrice,lastTick;
        private Program(List<Shot> shots,List<Shot> originalShots,List<RangedBlasterGeometryPlan.Kind> kinds,double selectedRawOutput,int nativeEntryPrice){
            this.shots=List.copyOf(shots);this.kinds=List.copyOf(kinds);this.selectedRawOutput=selectedRawOutput;this.nativeEntryPrice=nativeEntryPrice;
            this.originalShots=List.copyOf(originalShots);
            lastTick=shots.stream().mapToInt(s->s.fireTick()+s.readableTicks()+8).max().orElseThrow();
        }
        public List<Shot> shots(){return shots;}
        public double selectedRawOutput(){return selectedRawOutput;}
        public int nativeEntryPrice(){return nativeEntryPrice;}
        public int expiresAtTick(){return lastTick;}
        boolean accelerated(){return !shots.equals(originalShots);}
        /** Preserve every shot's stable index and every already attempted
         * emission. Only un-fired work returns to its original later schedule;
         * missed deadlines are still skipped by the same native tick equality.
         * This never changes price, damage, count, cooldown or shot ownership. */
        Program originalTiming(Set<Integer> emitted){
            if(!accelerated())return this;
            var retained=restoreOriginalTiming(shots,originalShots,emitted);
            return new Program(retained,retained,kinds,selectedRawOutput,nativeEntryPrice);
        }
        /** One selected-output curve for each scheduled pulse, once per paid cycle. */
        public float nativeDamage(Shot shot){
            if(!shots.contains(shot))throw new IllegalArgumentException("Shot belongs to another prepared program");
            return pulse(selectedRawOutput,kinds,shot);
        }
        public double totalNativeDamage(){return aggregate(selectedRawOutput,kinds,shots);}
    }
    private RangedGasterEmissionProgram(){}
    private static float pulse(double selected,List<RangedBlasterGeometryPlan.Kind> kinds,Shot shot){
        return RangedJudgmentBudget.gasterPulse(selected,
                kinds.get(shot.node())==RangedBlasterGeometryPlan.Kind.TITAN,shot.damageShare());
    }
    // Reuse for both entry exposure and a freshly paid continuation. The sum
    // includes only actual shot identities, never the number of visible frames.
    static double aggregate(double selected,List<RangedBlasterGeometryPlan.Kind> kinds,List<Shot> shots){
        if(kinds.isEmpty()||kinds.size()>72||shots.isEmpty()||shots.size()>3*kinds.size())
            throw new IllegalArgumentException("Invalid Gaster workload");
        double sum=0;
        for(var shot:shots){
            double next=sum+pulse(selected,kinds,shot);
            if(!Double.isFinite(next)||next>Float.MAX_VALUE||next<=sum)
                throw new IllegalArgumentException("Unrepresentable Gaster exposure");
            sum=next;
        }
        return sum;
    }
    public static Program prepare(RangedGasterPlanning.Prepared prepared){
        Objects.requireNonNull(prepared);
        var resource=prepared.resource().numerical();var nodes=prepared.geometry().nodes();
        if(nodes.isEmpty()||nodes.size()>72||resource.standard()+(long)resource.titan()!=nodes.size()
                ||resource.nativeManaCost()<1||!Double.isFinite(resource.outputRawIntelligence())||resource.outputRawIntelligence()<0
                ||prepared.charges().size()!=nodes.size())throw new IllegalArgumentException("Exact native-priced Gaster batch required");
        var kinds=nodes.stream().map(RangedBlasterGeometryPlan.Node::kind).toList();
        var shots=schedule(prepared.firing(),kinds,prepared.charges(),prepared.chargeIntensity());
        var originals=schedule(prepared.firing(),kinds,prepared.originalCharges());
        // Acceleration can change cross-node order. Align original deadlines
        // by(node,pulse), not sorted-list position, so fallback never repeats
        // a previously emitted shot or borrows another node's work.
        var aligned=alignOriginalTiming(shots,originals);
        return new Program(shots,aligned,kinds,resource.outputRawIntelligence(),resource.nativeManaCost());
    }
    /** Pure identities/timing only. Neither a prepared program nor these
     * arithmetic values can issue native effects without original funding. */
    static List<Shot> alignOriginalTiming(List<Shot> shots,List<Shot> originals){
        if(shots==null||originals==null||shots.isEmpty()||shots.size()>216||shots.size()!=originals.size())
            throw new IllegalArgumentException("Exact bounded original shot identities required");
        Map<Integer,Shot> originalByIdentity=new HashMap<>();
        for(var shot:originals)if(originalByIdentity.put(shot.node()*3+shot.pulse(),shot)!=null)
            throw new IllegalArgumentException("One original identity per finite Gaster shot required");
        var aligned=new ArrayList<Shot>(shots.size());
        for(var shot:shots){
            var original=originalByIdentity.remove(shot.node()*3+shot.pulse());
            if(original==null||original.fireTick()<shot.fireTick()||original.readableTicks()!=shot.readableTicks()
                    ||original.damageShare()!=shot.damageShare()||original.sweepYaw()!=shot.sweepYaw())
                throw new IllegalArgumentException("Acceleration cannot replace the original paid workload");
            aligned.add(original);
        }
        if(!originalByIdentity.isEmpty())throw new IllegalArgumentException("No original paid Gaster shot may be omitted");
        return List.copyOf(aligned);
    }
    static List<Shot> restoreOriginalTiming(List<Shot> shots,List<Shot> originals,Set<Integer> emitted){
        if(emitted==null||emitted.size()>shots.size()||emitted.stream().anyMatch(i->i==null||i<0||i>=shots.size()))
            throw new IllegalArgumentException("Bounded original emission indexes required");
        var aligned=alignOriginalTiming(shots,originals);var restored=new ArrayList<Shot>(shots.size());
        for(int i=0;i<shots.size();i++)restored.add(emitted.contains(i)?shots.get(i):aligned.get(i));
        return List.copyOf(restored);
    }
    /** Shared arithmetic only; no emission here can authorize a native hit. */
    static List<Shot> schedule(RangedPreferences.Firing mode,List<RangedBlasterGeometryPlan.Kind> kinds,List<RangedGasterPlanning.Charge> charges){
        return schedule(mode,kinds,charges,null);
    }
    static List<Shot> schedule(RangedPreferences.Firing mode,List<RangedBlasterGeometryPlan.Kind> kinds,List<RangedGasterPlanning.Charge> charges,
            RangedManifestationRules.Intensity intensity){
        if(mode==null||mode==RangedPreferences.Firing.AUTO||kinds==null||charges==null||kinds.isEmpty()||kinds.size()>72||charges.size()!=kinds.size())
            throw new IllegalArgumentException("Resolved bounded firing program required");
        if(mode==RangedPreferences.Firing.SINGLE&&kinds.size()!=1)
            throw new IllegalArgumentException("Single fire cannot silently become a multi-node batch");
        var shots=new ArrayList<Shot>();boolean[] seen=new boolean[kinds.size()];
        for(var charge:charges){
            int node=charge.node();
            if(node<0||node>=kinds.size()||seen[node]||kinds.get(node)==null
                    ||charge.firstFireInTicks()<RangedManifestationRules.gasterCharge(kinds.get(node).chargeTicks,kinds.get(node)==RangedBlasterGeometryPlan.Kind.TITAN,intensity))
                throw new IllegalArgumentException("Every real node must finish its paid charge");
            seen[node]=true;int first=charge.firstFireInTicks();
            switch(mode){
                case RAPID->{shots.add(new Shot(node,0,first,3,1,0));shots.add(new Shot(node,1,first+10,3,1,0));}
                case CONTINUOUS->{for(int pulse=0;pulse<3;pulse++)shots.add(new Shot(node,pulse,first+10*pulse,10,1,0));}
                case SWEEPING->{shots.add(new Shot(node,0,first,10,.75,-15));shots.add(new Shot(node,1,first+10,10,.75,15));}
                case CHARGED->shots.add(new Shot(node,0,first,8,2,0));
                default->shots.add(new Shot(node,0,first,4,1,0));
            }
        }
        shots.sort(Comparator.comparingInt(Shot::fireTick).thenComparingInt(Shot::node).thenComparingInt(Shot::pulse));
        return List.copyOf(shots);
    }
}
