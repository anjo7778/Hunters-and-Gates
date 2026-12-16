package com.huntersandgates.phone;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Public listings and the viewer's own deeds/leases, never a new property ledger. */
public final class PhoneEstate {
    public static final int MAX_ROWS=48, MAX_TOTAL=16_384, MAX_TEXT=160, MAX_MESSAGE=256, RENT_DAYS=7, MAX_RENT_DAYS=30;
    public static final long MAX_MONEY=1_000_000_000_000_000L, LEASE_TICKS=1200;
    public enum Action { BUY, RENT_WEEK, RENT_CUSTOM, SELL }
    public record Row(String kind,String address,String region,int x,int z,long purchase,long nightly,
                      boolean owned,boolean rented,long until,boolean buy,boolean rent,long resale) {
        public Row(String kind,String address,String region,int x,int z,long purchase,long nightly,
                   boolean owned,boolean rented,long until,boolean buy,boolean rent){
            this(kind,address,region,x,z,purchase,nightly,owned,rented,until,buy,rent,0);
        }
        public Row {
            text(kind,80);text(address,MAX_TEXT);text(region,MAX_TEXT);
            if(Math.abs((long)x)>2_000_000||Math.abs((long)z)>2_000_000||purchase<0||purchase>MAX_MONEY
                    ||nightly<0||nightly>MAX_MONEY/MAX_RENT_DAYS||until< -1||owned&&rented
                    ||(owned||rented)&&(buy||rent)||buy&&purchase<1||rent&&nightly<1
                    ||rented&&until<0||!rented&&until!=-1||resale<0||resale>MAX_MONEY||resale>0&&!owned)
                throw new IllegalArgumentException("Invalid property listing");
        }
        public boolean permits(Action action){return switch(action){case BUY->buy;case RENT_WEEK,RENT_CUSTOM->rent;case SELL->resale>0;};}
        public long cost(Action action){return cost(action,action==Action.RENT_WEEK||action==Action.RENT_CUSTOM?RENT_DAYS:0);}
        public long cost(Action action,int days){
            if(!validDuration(action,days))throw new IllegalArgumentException("Invalid rental duration");
            return switch(action){case BUY->purchase;case RENT_WEEK,RENT_CUSTOM->nightly*days;case SELL->resale;};
        }
    }
    public record View(boolean available,int total,List<Row> rows,UUID token,String message,long cycle) {
        public View {
            rows=List.copyOf(rows);text(message,MAX_MESSAGE);
            if(cycle<0||(!available&&cycle!=0)||rows.stream().anyMatch(r->r.rented()&&r.until()<=cycle)
                    ||total<0||total>MAX_TOTAL||rows.size()>MAX_ROWS||rows.size()>total
                    ||!available&&(total!=0||token!=null)
                    ||token!=null&&rows.stream().noneMatch(r->r.buy()||r.rent()||r.resale()>0))
                throw new IllegalArgumentException("Invalid property view");
        }
        /** Days at the server snapshot, never a client-side lease or a clock source. */
        public long daysLeft(int index){
            Row row=rows.get(index);
            return row.rented()?row.until()-cycle:0;
        }
    }
    record Offer(String id,long version,Row row) {
        Offer{Objects.requireNonNull(row);text(id,160);if(version<0)throw new IllegalArgumentException("Invalid property version");}
    }
    record Lease(UUID actor,UUID token,long tick,List<Offer> offers) {
        Lease {Objects.requireNonNull(actor);Objects.requireNonNull(token);offers=List.copyOf(offers);}
        boolean permits(UUID viewer,UUID supplied,long now,int index,Action action,Offer current) {
            return actor.equals(viewer)&&token.equals(supplied)&&tick>=0&&now>=tick&&now-tick<=LEASE_TICKS
                    &&index>=0&&index<offers.size()&&current!=null&&offers.get(index).equals(current)&&current.row().permits(action);
        }
    }
    static boolean validDuration(Action action,int days){return switch(action){case BUY,SELL->days==0;case RENT_WEEK->days==RENT_DAYS;case RENT_CUSTOM->days>=1&&days<=MAX_RENT_DAYS;};}
    private PhoneEstate(){}
    public static View unavailable(String message){return new View(false,0,List.of(),null,PhoneInbox.clean(message,MAX_MESSAGE),0);}
    private static void text(String s,int max){if(s==null||s.isBlank()||s.length()>max)throw new IllegalArgumentException("Invalid property text");}
}
