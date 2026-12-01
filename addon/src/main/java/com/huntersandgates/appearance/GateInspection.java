package com.huntersandgates.appearance;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.OptionalLong;

/**
 * Immutable, presentation-only snapshot. The provider must disclose only
 * information the viewer is authorized to know. No client countdown prediction.
 */
public record GateInspection(GateAppearance appearance, OptionalLong reportedBreakTicks) {
    public GateInspection {
        Objects.requireNonNull(appearance);
        Objects.requireNonNull(reportedBreakTicks);
        if(reportedBreakTicks.isPresent()&&reportedBreakTicks.getAsLong()<0)
            throw new IllegalArgumentException("Reported countdown cannot be negative");
        // No countdown is meaningful for an already breaking/closed gate,
        // or an unknown state. Do not expose contradictory provider data.
        if(!countdownApplicable(appearance.state()))reportedBreakTicks=OptionalLong.empty();
    }

    public static GateInspection unreported(GateAppearance appearance){
        return new GateInspection(appearance,OptionalLong.empty());
    }

    public static GateInspection reported(GateAppearance appearance,long remainingTicks){
        return new GateInspection(appearance,OptionalLong.of(remainingTicks));
    }

    private static boolean countdownApplicable(GateAppearance.State state){
        return state==GateAppearance.State.STABLE||state==GateAppearance.State.UNSTABLE;
    }

    public String rankText(){
        return switch(appearance.rank()){
            case OMEGA -> "Omega (\u03A9)";
            case UNKNOWN -> "Unknown";
            default -> appearance.rank().label();
        };
    }
    public String countdownText(){
        if(appearance.state()==GateAppearance.State.CLOSED||appearance.state()==GateAppearance.State.BREAK)
            return "Not applicable";
        if(reportedBreakTicks.isEmpty())return "Not reported";
        long ticks=reportedBreakTicks.getAsLong();
        // Round up partial seconds; avoid overflowing Long.MAX_VALUE.
        long seconds=ticks/20+(ticks%20==0?0:1);
        long days=seconds/86400;
        if(days>9999)return "9999d+";
        long hours=seconds/3600%24, minutes=seconds/60%60, remainder=seconds%60;
        if(days>0)return String.format(Locale.ROOT,"%dd %02d:%02d:%02d",days,hours,minutes,remainder);
        if(hours>0)return String.format(Locale.ROOT,"%02d:%02d:%02d",hours,minutes,remainder);
        return String.format(Locale.ROOT,"%02d:%02d",minutes,remainder);
    }

    /** The displayed text and colors are shared by the world label and inspection screen. */
    public record Line(String text,int argb){}
    public List<Line> worldLines(){
        return List.of(
                new Line("Rank: "+rankText()+" | "+appearance.kind().label(),appearance.rank().argb()),
                new Line(appearance.state().label(),appearance.state().markerArgb()));
    }
    public List<Line> inspectionLines(){
        return List.of(
                new Line("Rank: "+rankText(),appearance.rank().argb()),
                new Line("Type: "+appearance.kind().label(),appearance.kind().energyArgb()),
                new Line("Status: "+appearance.state().label(),appearance.state().markerArgb()),
                new Line("Break timer: "+countdownText(),0xFFE1E8F3));
    }
}
