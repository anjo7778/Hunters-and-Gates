package com.huntersandgates.transport.service;

import java.util.UUID;

/** A private, server-derived medical road endpoint. It is not a facility,
 * property, public terminal, or generic transport destination. */
public record MedicalPickup(int x,int z){
    public static final String ENDPOINT="medical-pickup/", ROUTE="road/medical-pickup/";
    private static final int LIMIT=29_999_984;
    public MedicalPickup{
        if(x < -LIMIT||x>LIMIT||z < -LIMIT||z>LIMIT)throw new IllegalArgumentException("Invalid medical pickup bounds");
    }
    public String id(){return ENDPOINT+x+"/"+z;}
    public String label(){return "Roadside pickup at X "+x+", Z "+z;}
    public static boolean endpoint(String id){return id!=null&&id.startsWith(ENDPOINT);}
    public static boolean privateRoute(String id){return id!=null&&id.startsWith(ROUTE);}
    public static MedicalPickup parse(String id){
        if(!endpoint(id)||id.length()>64)return null;
        var parts=id.substring(ENDPOINT.length()).split("/",-1);
        if(parts.length!=2)return null;
        try{
            var point=new MedicalPickup(Integer.parseInt(parts[0]),Integer.parseInt(parts[1]));
            return point.id().equals(id)?point:null;
        }catch(IllegalArgumentException malformed){return null;}
    }
    public static boolean validRouteId(String id){
        if(!privateRoute(id))return false;
        try{return (ROUTE+UUID.fromString(id.substring(ROUTE.length()))).equals(id);}
        catch(IllegalArgumentException malformed){return false;}
    }
}
