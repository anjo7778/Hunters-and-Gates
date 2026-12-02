package com.huntersandgates.phone;

import java.util.Optional;
import java.util.Set;

/** Deliberately separates a public registration from a physical power measurement. */
public final class DeviceReadings {
    public static final int HUNTER_RANGE=12, GATE_RANGE=32, SURVEY_RANGE=64;
    private static final Set<String> RANKS=Set.of("E","D","C","B","A","S","SS","SSS","EX","X","GOD");
    public record Registration(String name,String rank,String status){}
    public record GateSignal(int distance,String direction,String strength){}
    private DeviceReadings(){}
    public static Optional<Registration> disclosedRegistration(String name,String rank,String status,boolean concealed){
        if(concealed||name==null||name.isBlank()||rank==null||!RANKS.contains(rank)||status==null
                ||!Set.of("ACTIVE","SUSPENDED","RETIRED").contains(status))return Optional.empty();
        return Optional.of(new Registration(name,rank,status));
    }
    public static Optional<GateSignal> gateSignal(double dx,double dy,double dz){
        double range=Math.hypot(Math.hypot(dx,dz),dy);
        if(!Double.isFinite(range)||range>GATE_RANGE)return Optional.empty();
        int distance=(int)Math.ceil(range);
        String direction;
        if(Math.hypot(dx,dz)<0.5)direction=dy>0.5?"Above":dy< -0.5?"Below":"Here";
        else{
            int sector=Math.floorMod((int)Math.round(Math.toDegrees(Math.atan2(dx,-dz))/45.0),8);
            direction=new String[]{"N","NE","E","SE","S","SW","W","NW"}[sector];
        }
        return Optional.of(new GateSignal(distance,direction,range<=8?"Strong":range<=20?"Moderate":"Weak"));
    }
    public record SurveySignal(String distanceBand,String direction,String strength){}
    /** Broad local detection reports a coarse band and bearing, never a gate identity or rank. */
    public static Optional<SurveySignal> surveySignal(double dx,double dy,double dz){
        double range=Math.hypot(Math.hypot(dx,dz),dy);
        if(!Double.isFinite(range)||range>SURVEY_RANGE)return Optional.empty();
        String direction;
        if(Math.hypot(dx,dz)<0.5)direction=dy>0.5?"Above":dy< -0.5?"Below":"Here";
        else{
            int sector=Math.floorMod((int)Math.round(Math.toDegrees(Math.atan2(dx,-dz))/45.0),8);
            direction=new String[]{"N","NE","E","SE","S","SW","W","NW"}[sector];
        }
        return Optional.of(new SurveySignal(range<=16?"0–16":range<=32?"17–32":"33–64",
                direction,range<=16?"Strong":range<=32?"Moderate":"Weak"));
    }
    /** A deliberately coarse intensity, calibrated only to the disclosed rank's published instrument limit. */
    public enum ManaIntensity { FAINT, LOW, MODERATE, STRONG, SATURATED }
    public static Optional<ManaIntensity> manaIntensity(boolean permitted,double current,double effectiveMaximum,double publicCalibration){
        if(!permitted||!Double.isFinite(current)||!Double.isFinite(effectiveMaximum)||!Double.isFinite(publicCalibration)
                ||current<0||effectiveMaximum<=0||publicCalibration<=0)return Optional.empty();
        double ratio=Math.min(Math.min(current,effectiveMaximum),publicCalibration)/publicCalibration;
        return Optional.of(ratio<=0.05?ManaIntensity.FAINT:ratio<0.25?ManaIntensity.LOW:
                ratio<0.60?ManaIntensity.MODERATE:ratio<0.95?ManaIntensity.STRONG:ManaIntensity.SATURATED);
    }
    public static int percent(double current,double maximum){
        if(!Double.isFinite(current)||!Double.isFinite(maximum)||maximum<=0)return 0;
        return (int)Math.round(Math.max(0,Math.min(1,current/maximum))*100);
    }
}
