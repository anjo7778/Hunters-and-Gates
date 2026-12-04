package com.huntersandgates.phone;

import java.util.OptionalLong;
import java.util.UUID;

/** Reserved native gold principal. A missing account is empty; invalid persisted data is never reset. */
final class PhoneSavings {
    static final long MAX=1_000_000_000_000_000L;
    private PhoneSavings(){}
    static OptionalLong read(UUID owner,String stored){
        if(stored==null)return OptionalLong.of(0);
        if(stored.length()>80)return OptionalLong.empty();
        String prefix="1:"+owner+":";
        if(!stored.startsWith(prefix))return OptionalLong.empty();
        String amount=stored.substring(prefix.length());
        if(!amount.matches("0|[1-9][0-9]{0,15}"))return OptionalLong.empty();
        try{
            long value=Long.parseLong(amount);
            return value<=MAX?OptionalLong.of(value):OptionalLong.empty();
        }catch(NumberFormatException invalid){return OptionalLong.empty();}
    }
    static String encode(UUID owner,long value){
        if(value<0||value>MAX)throw new IllegalArgumentException("Invalid savings principal");
        return "1:"+owner+":"+value;
    }
    static long depositLimit(long wallet,long saved){return valid(wallet,saved)?Math.min(wallet,MAX-saved):0;}
    static long withdrawLimit(long wallet,long saved){return valid(wallet,saved)?Math.min(saved,MAX-wallet):0;}
    private static boolean valid(long wallet,long saved){return wallet>=0&&wallet<=MAX&&saved>=0&&saved<=MAX;}
}
