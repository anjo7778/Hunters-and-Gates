package com.huntersandgates.citylife;

/** Canonical bounded lot identities. HOUSE/1 belongs to the original populated
 * settlement and must never become a newly funded development reservation. */
final class DevelopmentSiteIdentity {
    static final int ADDITIONAL_LOTS_PER_SITE=8;
    private DevelopmentSiteIdentity(){}
    static int ordinal(String facility){
        if(facility==null)return -1;
        int slash=facility.lastIndexOf('/');if(slash<0)return -1;
        String value=facility.substring(slash+1);
        try{int number=Integer.parseInt(value);return Integer.toString(number).equals(value)?number:-1;}
        catch(NumberFormatException malformed){return -1;}
    }
    static boolean matches(String facility,boolean housing,int country,int city){
        if(facility==null||country<0||country>31||city<0||city>8)return false;
        String prefix="f/"+country+"/"+city+(housing?"/house/":"/shop/");
        if(!facility.startsWith(prefix))return false;
        int ordinal=ordinal(facility);
        boolean supported=ordinal==0||(housing?ordinal>=2&&ordinal<=ADDITIONAL_LOTS_PER_SITE+1
                :ordinal>=1&&ordinal<=ADDITIONAL_LOTS_PER_SITE);
        return facility.equals(prefix+ordinal)&&supported;
    }
    static boolean growth(String facility){return ordinal(facility)>0;}
    static boolean reservation(String facility,String fingerprint){
        return growth(facility)?fingerprint!=null&&fingerprint.matches("[a-f0-9]{64}"):fingerprint==null;
    }
}
