package com.huntersandgates.phone;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Bounded owner-only quote choices. There is no spendable phone balance. */
public final class PhoneFinance {
    public static final int MAX_ROWS=32,MAX_TITLE=96,MAX_DETAIL=256;
    public static final long MAX_WALLET=1_000_000_000_000_000L,MAX_TRANSFER=1_000_000_000_000L,LEASE_TICKS=1200;
    public enum Action{DEPOSIT,WITHDRAW,TRANSFER,BUY_GOODS}
    public record Row(Action action,String title,String detail,long unitPrice,long maximum){
        public Row{
            Objects.requireNonNull(action);text(title,MAX_TITLE);text(detail,MAX_DETAIL);
            if(unitPrice<1||maximum<1||maximum>MAX_WALLET/unitPrice
                    ||action!=Action.BUY_GOODS&&unitPrice!=1
                    ||action==Action.TRANSFER&&maximum>MAX_TRANSFER||action==Action.BUY_GOODS&&maximum>16)
                throw new IllegalArgumentException("Invalid banking offer");
        }
        public long cost(long quantity){
            if(quantity<1||quantity>maximum)throw new IllegalArgumentException("Invalid banking amount");
            return quantity*unitPrice;
        }
    }
    public record View(boolean available,boolean savingsAvailable,long wallet,long savings,List<Row> rows,UUID token,String message,PhoneCurrency.View external){
        public View(boolean available,boolean savingsAvailable,long wallet,long savings,List<Row> rows,UUID token,String message){
            this(available,savingsAvailable,wallet,savings,rows,token,message,PhoneCurrency.unavailable(PhoneCurrency.Status.UNAVAILABLE));
        }
        public View{
            Objects.requireNonNull(external);
            rows=List.copyOf(rows);text(message,MAX_DETAIL);
            if(wallet<0||wallet>MAX_WALLET||savings<0||savings>MAX_WALLET||rows.size()>MAX_ROWS
                    ||!savingsAvailable&&(savings!=0||rows.stream().anyMatch(r->r.action()==Action.DEPOSIT||r.action()==Action.WITHDRAW))
                    ||!available&&(wallet!=0||savings!=0||savingsAvailable||!rows.isEmpty()||token!=null)
                    ||token!=null&&rows.isEmpty()||!available&&external.status()==PhoneCurrency.Status.READ_ONLY)
                throw new IllegalArgumentException("Invalid finance view");
        }
        public View expired(){return new View(available,savingsAvailable,wallet,savings,rows,null,"Quote expired. Reopen the phone for current balances and offers.",external);}
    }
    private PhoneFinance(){}
    public static View unavailable(String message){return new View(false,false,0,0,List.of(),null,PhoneInbox.clean(message,MAX_DETAIL));}
    static boolean validLease(UUID owner,UUID actor,UUID token,UUID supplied,long issued,long now){
        return owner.equals(actor)&&token.equals(supplied)&&issued>=0&&now>=issued&&now-issued<=LEASE_TICKS;
    }
    static boolean validRequest(long quantity){return quantity>=1&&quantity<=MAX_WALLET;}
    private static void text(String s,int max){if(s==null||s.isBlank()||s.length()>max)throw new IllegalArgumentException("Invalid finance text");}
}
