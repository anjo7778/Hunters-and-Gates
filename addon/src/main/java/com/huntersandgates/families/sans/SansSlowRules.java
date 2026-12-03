package com.huntersandgates.families.sans;

import java.util.Collection;

/** Native attribute operation order, with existing negative sources kept intact. No extra movement resource. */
public final class SansSlowRules {
    public enum Operation {ADD,BASE,TOTAL}
    public record Modifier(double amount,Operation operation){}
    private SansSlowRules(){}
    public static double positiveBaseline(double base,Collection<Modifier> modifiers){
        if(!Double.isFinite(base)||base<=0)return 0;
        double added=base;for(var modifier:modifiers)if(modifier.operation==Operation.ADD&&modifier.amount>0&&Double.isFinite(modifier.amount))added+=modifier.amount;
        double value=added;for(var modifier:modifiers)if(modifier.operation==Operation.BASE&&modifier.amount>0&&Double.isFinite(modifier.amount))value+=added*modifier.amount;
        for(var modifier:modifiers)if(modifier.operation==Operation.TOTAL&&modifier.amount>0&&Double.isFinite(modifier.amount))value*=1+modifier.amount;
        return Double.isFinite(value)?value:0;
    }
    /** A weaker field adds no slow; stronger fields fill only the difference to their capped reduction. */
    public static double additionalMultiplier(double current,double positiveBaseline,double strongest){
        if(!Double.isFinite(current)||current<=0||!Double.isFinite(positiveBaseline)||positiveBaseline<=0
                ||!Double.isFinite(strongest)||strongest<=0)return 0;
        double desired=positiveBaseline*(1-Math.min(.75,strongest));
        return Math.max(-.75,Math.min(0,desired/current-1));
    }
}
