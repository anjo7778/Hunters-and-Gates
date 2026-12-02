package com.huntersandgates.society.commerce;

import java.util.*;

/** Bounded reservations of actual primary-material lots for reviewed sword recipes. */
public final class NpcMaterialAllocation {
    public static final int MAX_STOCK_LOTS=512, MAX_RESERVED_LOTS=6;
    public record Stock(UUID id,int count){
        public Stock{Objects.requireNonNull(id);if(count<1||count>NpcCraftRules.MAX_STACK)throw new IllegalArgumentException("Invalid material stock");}
    }
    public record Take(UUID id,int count,int units){
        public Take{Objects.requireNonNull(id);if(count<1||count>NpcCraftRules.MAX_STACK||units<1||units>count||units>MAX_RESERVED_LOTS)
            throw new IllegalArgumentException("Invalid material reservation");}
        public int left(){return count-units;}
    }
    public record Plan(List<Take> primary,int stickCount,int freedLots){
        public Plan{
            primary=List.copyOf(primary);
            if(stickCount<1||stickCount>NpcCraftRules.MAX_STACK||primary.isEmpty()||primary.size()>MAX_RESERVED_LOTS
                    ||freedLots!=(stickCount==1?1:0)+primary.stream().mapToInt(t->t.left()==0?1:0).sum())
                throw new IllegalArgumentException("Invalid allocation");
            int units=primary.stream().mapToInt(Take::units).sum();
            if(units!=2&&units!=4&&units!=6)throw new IllegalArgumentException("Unsupported recipe consumption");
            validate(primary,units);
        }
    }
    public record Quote(NpcCraftRules.Quality quality,Plan plan,int days,long fee){}
    private NpcMaterialAllocation(){}

    public static void validate(List<Take> takes,int required){
        Objects.requireNonNull(takes);
        if(required<2||required>MAX_RESERVED_LOTS||takes.isEmpty()||takes.size()>required)
            throw new IllegalArgumentException("Invalid primary reservation size");
        var seen=new HashSet<UUID>();int total=0;
        for(int i=0;i<takes.size();i++){
            var t=Objects.requireNonNull(takes.get(i));
            if(!seen.add(t.id())||i<takes.size()-1&&t.left()!=0)throw new IllegalArgumentException("Duplicate or unnecessary reserved lot");
            total+=t.units();
        }
        if(total!=required)throw new IllegalArgumentException("Incorrect material total");
    }
    /** Smallest stacks first; the final lot may be partially consumed. No search over combinations. */
    public static Plan select(List<Stock> stocks,int stickCount,int lotCount,int capacity,NpcCraftRules.Quality quality){
        Objects.requireNonNull(stocks);Objects.requireNonNull(quality);
        if(stocks.size()>MAX_STOCK_LOTS||stickCount<1||stickCount>NpcCraftRules.MAX_STACK
                ||capacity<2||capacity>MAX_STOCK_LOTS||lotCount<stocks.size()+1||lotCount>capacity)return null;
        var seen=new HashSet<UUID>();var sorted=new ArrayList<>(stocks);
        for(var stock:sorted)if(!seen.add(Objects.requireNonNull(stock).id()))throw new IllegalArgumentException("Duplicate stock identity");
        sorted.sort(Comparator.comparingInt(Stock::count).thenComparing(Stock::id));
        int remaining=quality.ironUnits(),freed=stickCount==1?1:0;
        var takes=new ArrayList<Take>();
        for(var s:sorted){
            if(remaining==0)break;
            int used=Math.min(remaining,s.count());takes.add(new Take(s.id(),s.count(),used));
            remaining-=used;if(used==s.count())freed++;
        }
        if(remaining!=0||lotCount-freed>=capacity)return null;
        return new Plan(takes,stickCount,freed);
    }
    public static Quote quote(NpcCraftRules.Quality quality,boolean master,boolean learned,int base,Plan plan,
                              int ordinaryDays,long nativeValue,long wallet){
        if(plan==null||quality==null||!quality.authorized(master,learned)||quality.durability(base)<=0
                ||ordinaryDays<1||ordinaryDays>8||nativeValue<1||nativeValue>CommerceRules.MAX_PRICE)return null;
        if(plan.primary().stream().mapToInt(Take::units).sum()!=quality.ironUnits())return null;
        int days=ordinaryDays+quality.extraDays;
        long fee=CommerceRules.workFee(nativeValue,days);
        return NpcRepairRules.affordable(wallet,fee)?new Quote(quality,plan,days,fee):null;
    }
}
