package com.huntersandgates.society.commerce;

import java.util.*;

/** Bounded quotes over real whole auction lots; neither stock nor later bids are reserved here. */
public final class NpcSupplyQuotes {
    public static final int MAX_NEED=12, MAX_OFFERS=512, MAX_GROUPS=4;
    public record Offer(UUID lot,int units,long price){
        public Offer{
            Objects.requireNonNull(lot);
            if(units<1||units>NpcCraftRules.MAX_STACK||price<1||price>CommerceRules.MAX_PRICE)
                throw new IllegalArgumentException("Invalid supply offer");
        }
    }
    public record Quote(int need,List<Offer> offers){
        public Quote{
            offers=List.copyOf(offers);
            if(need<0||need>MAX_NEED||offers.size()>need)throw new IllegalArgumentException("Invalid supply quote");
            var seen=new HashSet<UUID>();int units=0;
            for(var offer:offers){
                if(!seen.add(offer.lot()))throw new IllegalArgumentException("Duplicate supply lot");
                units+=offer.units();
            }
            if(units<need)throw new IllegalArgumentException("Incomplete supply quote");
        }
        public long price(){return offers.stream().mapToLong(Offer::price).sum();}
        public Offer first(){return offers.stream().min(Comparator.comparingLong(Offer::price).thenComparing(Offer::lot)).orElse(null);}
    }
    private record Choice(long price,List<Offer> offers){}
    private NpcSupplyQuotes(){}

    /** Minimum total whole-lot price covering a small missing quantity, with no repeated listing.
     * Saturating 0/1 dynamic programming: O(MAX_OFFERS * MAX_NEED), independent of stack size.
     * On equal prices prefer fewer lots, then the first stable UUID-ordered solution.
     */
    public static Quote cover(int need,List<Offer> offers){
        Objects.requireNonNull(offers);
        if(need<0||need>MAX_NEED||offers.size()>MAX_OFFERS)return null;
        if(need==0)return new Quote(0,List.of());
        var sorted=new ArrayList<>(offers);var seen=new HashSet<UUID>();
        for(var offer:sorted)if(!seen.add(Objects.requireNonNull(offer).lot()))throw new IllegalArgumentException("Duplicate supply offer");
        sorted.sort(Comparator.comparing(Offer::lot));
        var best=new Choice[need+1];best[0]=new Choice(0,List.of());
        for(var offer:sorted){
            for(int have=need-1;have>=0;have--){
                var previous=best[have];if(previous==null)continue;
                int next=Math.min(need,have+offer.units());long price=previous.price()+offer.price();
                var old=best[next];int lots=previous.offers().size()+1;
                if(old!=null&&(old.price()<price||old.price()==price&&old.offers().size()<=lots))continue;
                var chosen=new ArrayList<>(previous.offers());chosen.add(offer);
                best[next]=new Choice(price,List.copyOf(chosen));
            }
        }
        return best[need]==null?null:new Quote(need,best[need].offers());
    }

    /** All missing material groups and labor must fit the current quarter-wallet budget. */
    public static boolean affordable(long wallet,long labor,List<Quote> groups){
        if(wallet<0||labor<1||labor>CommerceRules.MAX_PRICE||groups==null||groups.size()>MAX_GROUPS)return false;
        long total=labor;var seen=new HashSet<UUID>();
        for(var quote:groups){
            if(quote==null)return false;
            for(var offer:quote.offers()){
                if(!seen.add(offer.lot()))return false;
                total+=offer.price();
            }
        }
        return total<=wallet/4;
    }
}
