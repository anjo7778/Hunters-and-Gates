package com.huntersandgates.phone;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Owner-scoped credential display and issuance receipts, never an access-control ledger. */
public final class PhoneCredentials {
    public static final int MAX_ROWS=48, MAX_LABEL=80, MAX_DETAIL=240, MAX_TOTAL=20_483;
    public static final long LEASE_TICKS=1200;
    public enum Kind {
        HUNTER_LICENSE("Hunter license"), PASSPORT("Passport"), BANK_CARD("Bank card"),
        PROPERTY_KEYCARD("Property keycard"), VEHICLE_KEY("Vehicle key");
        private final String label;
        Kind(String label){this.label=label;}
        public String label(){return label;}
    }
    public record Row(Kind kind,String title,String detail,boolean issueable) {
        public Row {
            Objects.requireNonNull(kind);
            checked(title,MAX_LABEL);checked(detail,MAX_DETAIL);
            // The phone requests replacement cards from the native property service.
        }
    }
    public record View(boolean available,int total,List<Row> rows,UUID token,String message) {
        public View {
            rows=List.copyOf(rows);checked(message,MAX_DETAIL);
            if(total<0||total>MAX_TOTAL||rows.size()>MAX_ROWS||rows.size()>total
                    ||(!available&&(total!=0||token!=null))
                    ||token!=null&&rows.stream().noneMatch(Row::issueable))
                throw new IllegalArgumentException("Invalid credentials view");
        }
        public View expired(String reason){return new View(available,total,rows,null,PhoneInbox.clean(reason,MAX_DETAIL));}
    }
    record Evidence(String target,Row row) {
        Evidence {checked(target,MAX_DETAIL);Objects.requireNonNull(row);}
    }
    record Lease(UUID actor,UUID token,long tick,List<Evidence> evidence) {
        Lease {Objects.requireNonNull(actor);Objects.requireNonNull(token);evidence=List.copyOf(evidence);
            if(evidence.size()>MAX_ROWS||tick<0)throw new IllegalArgumentException("Invalid credential lease");}
        boolean permits(UUID viewer,UUID supplied,long now,int index,Evidence current){
            return actor.equals(viewer)&&token.equals(supplied)&&now>=tick&&now-tick<=LEASE_TICKS
                    &&index>=0&&index<evidence.size()&&current!=null&&evidence.get(index).equals(current)&&current.row().issueable();
        }
    }
    private PhoneCredentials(){}
    public static View unavailable(String message){return new View(false,0,List.of(),null,PhoneInbox.clean(message,MAX_DETAIL));}
    static boolean explicitVehicleAccess(UUID viewer,UUID owner,boolean personal,UUID renter,long until,long day,boolean namedKey){
        return personal&&viewer.equals(owner)||viewer.equals(renter)&&until>=day||namedKey;
    }
    static boolean explicitPropertyAccess(UUID viewer,UUID owner,boolean personal,UUID renter,long until,long day,boolean guest){
        return personal&&viewer.equals(owner)||viewer.equals(renter)&&until>day||guest;
    }
    static boolean holderMatches(UUID viewer,UUID holder){return viewer!=null&&viewer.equals(holder);}
    static boolean passportMatches(UUID viewer,UUID holder,boolean active,boolean player,int nationality,String target){
        return active&&player&&nationality>=0&&holderMatches(viewer,holder)&&("country/"+nationality).equals(target);
    }
    private static void checked(String value,int max){
        if(value==null||value.isBlank()||value.length()>max)throw new IllegalArgumentException("Invalid credential text");
    }
}
