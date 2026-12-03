package com.huntersandgates.phone;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** An owner-scoped snapshot of native facilities, incidents and explicit vehicle permissions. */
public final class PhoneSafety {
    public static final int MAX_ROWS=48,MAX_TITLE=96,MAX_DETAIL=240;
    public static final long LEASE_TICKS=1200;
    public enum Kind { EMERGENCY_CONTACT, INCIDENT, FIRE_REPORT, VEHICLE, RECOVERY, TERMINAL, MEDICAL, HUNTER_SOS, AMBULANCE, PROPERTY_ACCESS }
    public enum Action { NONE, REPORT_FIRE, LOCK, UNLOCK, RECOVER, OPEN_TERMINAL, REQUEST_MEDIC, CANCEL_MEDIC, REQUEST_HUNTER, CANCEL_HUNTER, REQUEST_AMBULANCE, DISPATCH_AMBULANCE, TREAT_ON_SCENE, ASSIST_BOARDING, GRANT_PROPERTY_GUEST, REVOKE_PROPERTY_GUEST;
        public boolean propertyGuest(){return this==GRANT_PROPERTY_GUEST||this==REVOKE_PROPERTY_GUEST;}
        /** Native assisted boarding, treatment and ambulance dispatch change travel quotes. */
        public boolean invalidatesTravelQuote(){return this==ASSIST_BOARDING||this==TREAT_ON_SCENE
                ||this==DISPATCH_AMBULANCE||this==REQUEST_AMBULANCE;}
    }
    public record Row(Kind kind,String title,String detail,Action action){
        public Row {
            Objects.requireNonNull(kind);Objects.requireNonNull(action);
            text(title,MAX_TITLE);text(detail,MAX_DETAIL);
            if(action==Action.REPORT_FIRE&&kind!=Kind.FIRE_REPORT
                    ||(action==Action.LOCK||action==Action.UNLOCK)&&kind!=Kind.VEHICLE
                    ||action==Action.RECOVER&&kind!=Kind.RECOVERY
                    ||action==Action.OPEN_TERMINAL&&kind!=Kind.TERMINAL
                    ||(action==Action.REQUEST_MEDIC||action==Action.CANCEL_MEDIC)&&kind!=Kind.MEDICAL
                    ||(action==Action.REQUEST_HUNTER||action==Action.CANCEL_HUNTER)&&kind!=Kind.HUNTER_SOS
                    ||(action==Action.REQUEST_AMBULANCE||action==Action.DISPATCH_AMBULANCE||action==Action.TREAT_ON_SCENE||action==Action.ASSIST_BOARDING)&&kind!=Kind.AMBULANCE
                    ||action.propertyGuest()&&kind!=Kind.PROPERTY_ACCESS)
                throw new IllegalArgumentException("Invalid safety action");
        }
    }
    public record View(boolean available,List<Row> rows,UUID token,String message){
        public View {
            rows=List.copyOf(rows);text(message,MAX_DETAIL);
            if(rows.size()>MAX_ROWS||!available&&(!rows.isEmpty()||token!=null)
                    ||token!=null&&rows.stream().noneMatch(r->r.action()!=Action.NONE))
                throw new IllegalArgumentException("Invalid safety snapshot");
        }
        public View expired(String reason){return new View(available,rows,null,PhoneInbox.clean(reason,MAX_DETAIL));}
    }
    record Evidence(String target,String identity,Row row){
        Evidence {text(target,MAX_DETAIL);text(identity,2048);Objects.requireNonNull(row);}
    }
    record Lease(UUID actor,UUID token,long tick,List<Evidence> evidence){
        Lease {
            Objects.requireNonNull(actor);Objects.requireNonNull(token);evidence=List.copyOf(evidence);
            if(tick<0||evidence.size()>MAX_ROWS)throw new IllegalArgumentException("Invalid safety lease");
        }
        boolean permits(UUID viewer,UUID supplied,long now,int index,Action action,Evidence current){
            return actor.equals(viewer)&&token.equals(supplied)&&now>=tick&&now-tick<=LEASE_TICKS
                    &&index>=0&&index<evidence.size()&&current!=null&&evidence.get(index).equals(current)
                    &&action!=Action.NONE&&current.row().action()==action;
        }
    }
    private PhoneSafety(){}
    static boolean explicitVehicleTracking(UUID viewer,UUID owner,boolean personal,UUID renter,long expiry,long day){
        return personal&&viewer.equals(owner)||viewer.equals(renter)&&day<=expiry;
    }
    static boolean mayChangeLock(boolean owner,boolean idle,boolean rented,boolean stored,boolean stationaryEmptyBody){
        return owner&&idle&&!rented&&(stored||stationaryEmptyBody);
    }
    public static View unavailable(String message){return new View(false,List.of(),null,PhoneInbox.clean(message,MAX_DETAIL));}
    private static void text(String value,int max){
        if(value==null||value.isBlank()||value.length()>max)throw new IllegalArgumentException("Invalid safety text");
    }
}
