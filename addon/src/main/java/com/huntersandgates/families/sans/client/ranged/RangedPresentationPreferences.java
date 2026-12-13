package com.huntersandgates.families.sans.client.ranged;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Local display/audio choices only; never attached to a player or sent to a server. */
public record RangedPresentationPreferences(Hud hud,Audio audio,List<UUID> playedTrials){
    public static final int MAX_TRIALS=32;
    public record Hud(boolean visible,double x,double y,double scale,double opacity,boolean autoHide){
        public Hud(boolean visible,double x,double y,double scale,double opacity){
            this(visible,x,y,scale,opacity,false);
        }
        public boolean shows(boolean activity){return visible&&(!autoHide||activity);}
        public Hud placed(double x,double y){return new Hud(visible,x,y,scale,opacity,autoHide);}
        public Hud{range(x,0,1);range(y,0,1);range(scale,.6,1.5);range(opacity,.2,1);}
    }
    public record Audio(boolean enabled,String file,boolean loop,double volume,int fadeTicks,boolean resume){
        public Audio{
            if(file==null||!file.matches("[A-Za-z0-9][A-Za-z0-9_.-]{0,115}\\.ogg")||file.contains(".."))
                throw new IllegalArgumentException("Use an OGG filename inside the local audio directory");
            range(volume,0,1);if(fadeTicks<0||fadeTicks>100)throw new IllegalArgumentException("Invalid audio fade");
        }
    }
    public static final RangedPresentationPreferences DEFAULT=new RangedPresentationPreferences(
            new Hud(true,1,.55,.85,.85,true),new Audio(false,"sans.ogg",true,.55,15,false),List.of());
    public RangedPresentationPreferences{
        Objects.requireNonNull(hud);Objects.requireNonNull(audio);playedTrials=List.copyOf(playedTrials);
        if(playedTrials.size()>MAX_TRIALS||playedTrials.stream().anyMatch(Objects::isNull)
                ||new HashSet<>(playedTrials).size()!=playedTrials.size())throw new IllegalArgumentException("Invalid local trial playback history");
    }
    private static void range(double value,double min,double max){
        if(!Double.isFinite(value)||value<min||value>max)throw new IllegalArgumentException("Invalid local presentation setting");
    }
    public RangedPresentationPreferences withHud(Hud value){return new RangedPresentationPreferences(value,audio,playedTrials);}
    public RangedPresentationPreferences withAudio(Audio value){return new RangedPresentationPreferences(hud,value,playedTrials);}
    public RangedPresentationPreferences played(UUID trial){
        if(trial==null||playedTrials.contains(trial))return this;
        var entries=new ArrayList<>(playedTrials);entries.add(trial);while(entries.size()>MAX_TRIALS)entries.removeFirst();
        return new RangedPresentationPreferences(hud,audio,entries);
    }
}
