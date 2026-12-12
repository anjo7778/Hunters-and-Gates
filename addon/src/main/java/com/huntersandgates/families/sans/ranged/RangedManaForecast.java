package com.huntersandgates.families.sans.ranged;

import java.util.List;
import java.util.Objects;

/** Non-spendable rolling demand estimate for one coordinator. Values describe
 * exact planned native prices, not a private resource bank or permission to
 * renew a source. The owning coordinator must bind each source to its genuine
 * paid native controller before including it. Active ranged source maintenance is
 * integrated; estimates never stand in for an actual native debit. */
public final class RangedManaForecast {
    public enum Channel { BLASTER,BONE,GRAVITY,EVASION,FLIGHT,MANIFESTATION,DOMAIN,GATE,EYE }
    public record Demand(Channel channel,int nativePrice,int nextInTicks,int intervalTicks,int remainingPayments){
        public Demand {
            Objects.requireNonNull(channel);
            if(nativePrice<1||nextInTicks<0||nextInTicks>2400||intervalTicks<1||intervalTicks>2400
                    ||remainingPayments<1||remainingPayments>2400)throw new IllegalArgumentException("Invalid finite paid-source forecast");
        }
        long payments(int ticks){
            return ticks<nextInTicks?0:Math.min(remainingPayments,1L+(ticks-nextInTicks)/intervalTicks);
        }
    }
    public record Window(double dueNow,double dueSecond,double dueFiveSeconds,double continuingPerSecond){}
    private RangedManaForecast(){}
    public static Window estimate(List<Demand> demands){
        if(demands==null||demands.size()>512)throw new IllegalArgumentException("Bounded source demands required");
        // Finite integer products are exact in double within these declared
        // limits; no integer truncation or saturation underprices a large cast.
        double now=0,second=0,five=0,rate=0;
        for(var demand:demands){
            Objects.requireNonNull(demand);
            now+=(double)demand.nativePrice()*demand.payments(0);
            second+=(double)demand.nativePrice()*demand.payments(20);
            five+=(double)demand.nativePrice()*demand.payments(100);
            rate+=(double)demand.nativePrice()*20/demand.intervalTicks();
        }
        return new Window(now,second,five,rate);
    }
}
