package com.huntersandgates.families.sans.ranged;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/** One bounded Judgment Hall price interval. This snapshot cannot authorize
 * a cast, debit, attack or reveal. The paid owner rechecks live world, lease,
 * original bodies, hostility and sight wherever it uses this geometry. */
final class JudgmentHallFootprint<T> {
    static final int MAX_RADIUS=16, MAX_BODIES=8, INTERVAL=20;
    record Anchor(double x,double y,double z){
        Anchor{
            if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z))
                throw new IllegalArgumentException("Finite anchor required");
        }
        boolean contains(int radius,double px,double py,double pz){
            if(radius<1||radius>MAX_RADIUS)return false;
            double dx=px-x,dy=py-y,dz=pz-z;
            return dx*dx+dy*dy+dz*dz<=radius*radius;
        }
    }
    private final Anchor anchor;
    private final Set<T> observed;
    private final int radius,tier,weight;
    JudgmentHallFootprint(Anchor anchor,int radius,int tier,List<T> original,int inspected){
        if(anchor==null||radius<1||radius>MAX_RADIUS||tier<1||tier>3||original==null
                ||original.size()>MAX_BODIES||inspected<original.size()||inspected>128)
            throw new IllegalArgumentException("Unbounded Judgment Hall interval");
        this.anchor=anchor;this.radius=radius;this.tier=tier;
        observed=Collections.newSetFromMap(new IdentityHashMap<>());
        for(T body:original)if(body==null||!observed.add(body))throw new IllegalArgumentException("Distinct original bodies required");
        // Area in 8-block radius units plus the observed scan and the
        // number of bodies the paid pulse may support. Empty space costs MP.
        weight=(1+(radius*radius+63)/64)*tier+observed.size()+(inspected+7)/8;
    }
    List<T> originals(){return List.copyOf(observed);}
    Anchor anchor(){return anchor;}
    int radius(){return radius;}
    int intensity(){return tier;}
    int weight(){return weight;}
    boolean contains(double x,double y,double z){return anchor.contains(radius,x,y,z);}
    boolean covers(T original,double x,double y,double z){return observed.contains(original)&&contains(x,y,z);}
    boolean current(int paidAt,int now){return paidAt>=0&&now>=paidAt&&(long)now-paidAt<INTERVAL;}
    // A contested target receives no extra mark gain. This is applied
    // before all existing event, source and body caps, never to damage.
    double markRate(boolean contested){return contested?.1:.1+.01*tier;}
    // Choose the stronger funded amplifier once. This applies to a new legal
    // impulse only. Neither existing momentum nor damage uses this factor.
    double controlFactor(T original,double x,double y,double z,boolean contested,double manifest){
        if(!Double.isFinite(manifest)||manifest<1||manifest>1.5)throw new IllegalArgumentException("Invalid original control factor");
        return contested||!covers(original,x,y,z)?manifest:Math.max(manifest,1+.05*tier);
    }
}
