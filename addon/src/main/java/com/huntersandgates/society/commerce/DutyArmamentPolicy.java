package com.huntersandgates.society.commerce;

/** Provisional in-game duty equipment budget. No creation of items or currency. */
public final class DutyArmamentPolicy {
    public static final int MAX_LOTS=64;
    public static final long CASH_RESERVE=100;
    public static final long MAX_BID=500;
    private DutyArmamentPolicy(){}
    public static boolean profession(String role){
        return "POLICE".equals(role)||"POLICE_OFFICER".equals(role)||"SOLDIER".equals(role);
    }
    public static long limit(long wallet){
        return wallet<=CASH_RESERVE?0:Math.min(MAX_BID,Math.min(wallet/10,wallet-CASH_RESERVE));
    }
    public static boolean eligible(boolean correctRole,boolean available,boolean existingItemOrBid,long wallet,long amount){
        return correctRole&&available&&!existingItemOrBid&&amount>0&&amount<=limit(wallet);
    }
}
