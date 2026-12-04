package com.huntersandgates.phone;

import java.util.UUID;

/** Notification choices are independent of delivery and public scanner disclosure. */
public final class PhonePreferences {
    public static final int SERVICES=1,MESSAGES=2,GATES=4,SHARE_MANA=8,DEFAULT_MASK=7,ALL=15,MAX_MESSAGE=160;
    public static final long LEASE_TICKS=1200;
    private PhonePreferences(){}
    public record Settings(boolean master,int mask){
        public Settings{if(!valid(mask))throw new IllegalArgumentException("Invalid phone preference mask");}
        public boolean notification(int category){
            return master&&(category==SERVICES||category==MESSAGES||category==GATES)&&(mask&category)!=0;
        }
        public boolean sharesMana(){return (mask&SHARE_MANA)!=0;}
    }
    public record View(boolean available,Settings settings,UUID token,String message){
        public View{
            if(settings==null||message==null||message.isBlank()||message.length()>MAX_MESSAGE
                    ||!available&&(settings.master()||settings.mask()!=0||token!=null))
                throw new IllegalArgumentException("Invalid phone preferences");
        }
    }
    public static boolean valid(int mask){return mask>=0&&(mask&~ALL)==0;}
    public static View unavailable(String message){return new View(false,new Settings(false,0),null,PhoneInbox.clean(message,MAX_MESSAGE));}
    static boolean sameLease(UUID owner,UUID actor,UUID token,UUID supplied,long issued,long now,Settings before,Settings current){
        return owner.equals(actor)&&token.equals(supplied)&&issued>=0&&now>=issued&&now-issued<=LEASE_TICKS
                &&before!=null&&before.equals(current);
    }
}
