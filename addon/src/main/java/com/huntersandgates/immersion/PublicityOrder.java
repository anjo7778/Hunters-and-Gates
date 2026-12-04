package com.huntersandgates.immersion;

import java.util.Objects;
import java.util.UUID;

/** Bounded metadata for a material-backed print commission. Not an item or wallet owner. */
public record PublicityOrder(UUID subject,int country,Edition edition) {
    public static final long LABOR_GOLD = 10;
    public static final int WORK_DAYS = 1;
    public static final int MAX_PENDING_PER_REPORTER = 3;
    public enum Edition { MAGAZINE, CARD }
    public PublicityOrder {
        Objects.requireNonNull(subject);
        Objects.requireNonNull(edition);
        if(country<0||country>=32)throw new IllegalArgumentException("Invalid print region");
    }
    public String title(){return edition==Edition.MAGAZINE?"Hunter magazine commission":"Hunter card commission";}
    /** One complete unit of labor on a later society day; no partial output. */
    public static boolean due(long orderedDay,long workDay){return orderedDay>=0&&workDay>orderedDay;}
    /** The ordinary commerce escrow's states have distinct input/output shapes. */
    public static boolean validEscrow(String status,int completed,int required,int inputs,int outputs){
        if(required!=WORK_DAYS||status==null)return false;
        return switch(status){
            case "WORKING", "CANCELLED" -> completed==0&&inputs==2&&outputs==0;
            case "READY" -> completed==1&&inputs==0&&outputs==1;
            case "CLAIMED" -> (completed==0||completed==1)&&inputs==0&&outputs==0;
            default -> false;
        };
    }
}
