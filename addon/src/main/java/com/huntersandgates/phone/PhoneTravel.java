package com.huntersandgates.phone;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Native travel display and one-use choices; never a ticket or routing ledger. */
public final class PhoneTravel {
    public static final int MAX_ROWS=32,MAX_TITLE=96,MAX_DETAIL=240;
    public static final long MAX_FARE=1_000_000_000_000_000L,LEASE_TICKS=1200;
    public enum Action {
        NONE, BOOK, BOARD, CANCEL, NAVIGATE, STOP_NAVIGATION,
        BUY_VEHICLE, BUY_USED_VEHICLE, SELL_VEHICLE, RENT_VEHICLE, COLLECT_VEHICLE, STORE_VEHICLE, RETURN_RENTAL, REPAIR_VEHICLE,
        BOOK_TRANSFER, BOOK_CHARTER,
        BUY_AIRCRAFT, COLLECT_AIRCRAFT, STORE_AIRCRAFT, REPAIR_AIRCRAFT, INVITE_CHARTER_GUEST, REVOKE_CHARTER_GUEST;
        public boolean aircraftAction(){return ordinal()>=BUY_AIRCRAFT.ordinal()&&ordinal()<=REPAIR_AIRCRAFT.ordinal();}
        public boolean guestAction(){return this==INVITE_CHARTER_GUEST||this==REVOKE_CHARTER_GUEST;}
        public boolean vehicleAction(){return ordinal()>=BUY_VEHICLE.ordinal()&&ordinal()<=REPAIR_VEHICLE.ordinal();}
        public boolean paidVehicle(){return this==BUY_VEHICLE||this==BUY_USED_VEHICLE||this==SELL_VEHICLE||this==RENT_VEHICLE||this==REPAIR_VEHICLE;}
        public boolean scheduledBooking(){return this==BOOK||this==BOOK_TRANSFER;}
        public boolean requiresConfirmation(){return scheduledBooking()||this==BOOK_CHARTER||vehicleAction()||aircraftAction()||guestAction();}
        /** Mirrors the access-quote invalidations after the native vehicle/air service request. */
        public boolean invalidatesAccessQuotes(){return vehicleAction()||aircraftAction()||guestAction();}
    }
    public record Row(String title,String detail,long fare,long departure,long arrival,Action action){
        public Row{
            text(title,MAX_TITLE);text(detail,MAX_DETAIL);Objects.requireNonNull(action);
            if(fare<0||fare>MAX_FARE||departure< -1||arrival< -1||departure==-1&&arrival!=-1
                    ||arrival!=-1&&arrival<departure||action.scheduledBooking()&&(departure<0||arrival<0)
                    ||action==Action.BOOK_CHARTER&&(departure!=-1||arrival!=-1||fare<1)
                    ||action.vehicleAction()&&(departure!=-1||arrival!=-1||(action.paidVehicle()?fare<1:fare!=0))
                    ||action.aircraftAction()&&(departure!=-1||arrival!=-1||((action==Action.BUY_AIRCRAFT||action==Action.REPAIR_AIRCRAFT)?fare<1:fare!=0))
                    ||action.guestAction()&&(fare!=0||departure!=-1||arrival!=-1))
                throw new IllegalArgumentException("Invalid travel row");
        }
    }
    public record View(boolean available,List<Row> rows,UUID token,String message){
        public View{
            rows=List.copyOf(rows);text(message,MAX_DETAIL);
            if(rows.size()>MAX_ROWS||!available&&(!rows.isEmpty()||token!=null)
                    ||token!=null&&rows.stream().noneMatch(r->r.action()!=Action.NONE))
                throw new IllegalArgumentException("Invalid travel snapshot");
        }
        public View expired(String reason){return new View(available,rows,null,PhoneInbox.clean(reason,MAX_DETAIL));}
    }
    private PhoneTravel(){}
    public static View unavailable(String message){return new View(false,List.of(),null,PhoneInbox.clean(message,MAX_DETAIL));}
    static boolean validLease(UUID owner,UUID actor,UUID token,UUID supplied,long issued,long now){
        return owner.equals(actor)&&token.equals(supplied)&&issued>=0&&now>=issued&&now-issued<=LEASE_TICKS;
    }
    /** Periodic departure may advance with the native clock; the displayed price and travel duration must not change. */
    static boolean sameServiceQuote(Row displayed,Row current){
        return displayed.action().scheduledBooking()&&current.action()==displayed.action()
                &&displayed.title().equals(current.title())&&displayed.detail().equals(current.detail())
                &&displayed.fare()==current.fare()&&current.departure()>=displayed.departure()
                &&current.arrival()-current.departure()==displayed.arrival()-displayed.departure();
    }
    static boolean publicRoute(String id){return id!=null&&!id.startsWith("rescue/")&&!id.startsWith("charter/")
            &&!id.startsWith("owned/")&&!id.startsWith("ownedwalk/")
            &&!com.huntersandgates.transport.service.MedicalPickup.privateRoute(id);}
    private static void text(String s,int max){if(s==null||s.isBlank()||s.length()>max)throw new IllegalArgumentException("Invalid travel text");}
}
