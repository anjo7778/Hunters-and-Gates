package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.progression.UncappedStatChannels;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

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
        private final List<RangedBlasterGeometryPlan.Kind> kinds;
        private final double selectedRawOutput;
        private final int nativeEntryPrice,lastTick;
        private Program(List<Shot> shots,List<RangedBlasterGeometryPlan.Kind> kinds,double selectedRawOutput,int nativeEntryPrice){
            this.shots=List.copyOf(shots);this.kinds=List.copyOf(kinds);this.selectedRawOutput=selectedRawOutput;this.nativeEntryPrice=nativeEntryPrice;
            lastTick=shots.stream().mapToInt(s->s.fireTick()+s.readableTicks()+8).max().orElseThrow();
        }
        public List<Shot> shots(){return shots;}
        public double selectedRawOutput(){return selectedRawOutput;}
        public int nativeEntryPrice(){return nativeEntryPrice;}
        public int expiresAtTick(){return lastTick;}
        /** This is the selected output's one original square-root curve.
         * The source must not add full actor INT or legacy stage multipliers.
         * A Titan uses the same curve at2.5x; no lower1024 cap can make it weaker
         * than its Standard counterpart at extreme native intelligence. */
        public float nativeDamage(Shot shot){
            if(!shots.contains(shot))throw new IllegalArgumentException("Shot belongs to another prepared program");
            double damage=UncappedStatChannels.legacyMagic(12,selectedRawOutput)
                    *(kinds.get(shot.node())==RangedBlasterGeometryPlan.Kind.TITAN?2.5:1)*shot.damageShare();
            if(!Double.isFinite(damage)||damage<=0)throw new IllegalStateException("Unrepresentable native Gaster output");
            return (float)Math.min(Float.MAX_VALUE,damage);
        }
    }
    private RangedGasterEmissionProgram(){}
    public static Program prepare(RangedGasterPlanning.Prepared prepared){
        Objects.requireNonNull(prepared);
        var resource=prepared.resource().numerical();var nodes=prepared.geometry().nodes();
        if(nodes.isEmpty()||nodes.size()>72||resource.standard()+(long)resource.titan()!=nodes.size()
                ||resource.nativeManaCost()<1||!Double.isFinite(resource.outputRawIntelligence())||resource.outputRawIntelligence()<0
                ||prepared.charges().size()!=nodes.size())throw new IllegalArgumentException("Exact native-priced Gaster batch required");
        var kinds=nodes.stream().map(RangedBlasterGeometryPlan.Node::kind).toList();
        var shots=schedule(prepared.firing(),kinds,prepared.charges(),prepared.chargeTier());
        return new Program(shots,kinds,resource.outputRawIntelligence(),resource.nativeManaCost());
    }
    /** Shared arithmetic only; no emission here can authorize a native hit. */
    static List<Shot> schedule(RangedPreferences.Firing mode,List<RangedBlasterGeometryPlan.Kind> kinds,List<RangedGasterPlanning.Charge> charges){
        return schedule(mode,kinds,charges,0);
    }
    private static List<Shot> schedule(RangedPreferences.Firing mode,List<RangedBlasterGeometryPlan.Kind> kinds,
            List<RangedGasterPlanning.Charge> charges,int tier){
        if(mode==null||mode==RangedPreferences.Firing.AUTO||kinds==null||charges==null||kinds.isEmpty()||kinds.size()>72||charges.size()!=kinds.size())
            throw new IllegalArgumentException("Resolved bounded firing program required");
        if(mode==RangedPreferences.Firing.SINGLE&&kinds.size()!=1)
            throw new IllegalArgumentException("Single fire cannot silently become a multi-node batch");
        var shots=new ArrayList<Shot>();boolean[] seen=new boolean[kinds.size()];
        for(var charge:charges){
            int node=charge.node();
            if(node<0||node>=kinds.size()||seen[node]||kinds.get(node)==null||charge.firstFireInTicks()<RangedManifestIntensity.chargeTicks(kinds.get(node).chargeTicks,tier))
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
