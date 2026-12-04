package com.huntersandgates.immersion;

import java.util.UUID;
import java.util.Objects;

/** Conservative, provisional limits for optional collectible purchases. No currency owner. */
public final class CollectorMarketPolicy {
    public static final int MAX_PRESS_LOTS = 64;
    public static final int MAX_COLLECTION = 3;
    public static final int RESALE_DAYS = 14;
    public static final long CASH_RESERVE = 100;
    public enum Edition {
        CARD(15,8), MAGAZINE(30,15);
        public final long ceiling,resale;
        Edition(long ceiling,long resale){this.ceiling=ceiling;this.resale=resale;}
    }
    public record Print(UUID subject,Edition edition,long day) {
        public Print {
            Objects.requireNonNull(subject);Objects.requireNonNull(edition);
            if(day<0)throw new IllegalArgumentException("Negative print date");
        }
        public boolean sameSubjectEdition(Print other){
            return other!=null&&subject.equals(other.subject)&&edition==other.edition;
        }
    }
    private CollectorMarketPolicy() {}

    /** A stable subset of existing NPCs is interested, rather than everyone bidding every day. */
    public static boolean interested(UUID buyer){
        return buyer!=null&&Math.floorMod(buyer.hashCode(),4)==0;
    }
    public static long bidLimit(long available,Edition edition){
        if(available<=CASH_RESERVE||edition==null)return 0;
        return Math.min(edition.ceiling,Math.min(available/20,available-CASH_RESERVE));
    }
    public static boolean mayResell(long closed,long now){
        return closed>=0&&now>=closed&&now-closed>=RESALE_DAYS&&now<=Long.MAX_VALUE-3;
    }
}
