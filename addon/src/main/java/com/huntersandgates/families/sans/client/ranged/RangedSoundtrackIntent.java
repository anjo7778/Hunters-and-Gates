package com.huntersandgates.families.sans.client.ranged;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Episode identity is the actual sustained source or original trial attempt,
 * never an attack, intensity, resource sample or elapsed tick. */
public final class RangedSoundtrackIntent {
    public record Episode(UUID identity,boolean trial){public Episode{Objects.requireNonNull(identity);}}
    public record Decision(Episode episode,boolean requested,boolean newlyObserved){
        /** Losing a context requests a fade; it must not turn a once-only
         * trial stream into a resumable/looping Manifestation during that fade. */
        public boolean playbackTrial(boolean previous){return episode==null?previous:episode.trial();}
    }
    private Episode current;
    private boolean admitted;
    public Decision observe(boolean enabled,UUID manifestation,UUID trial,Set<UUID> playedTrials){
        Episode next=!enabled?null:trial!=null?new Episode(trial,true):manifestation!=null?new Episode(manifestation,false):null;
        boolean changed=!Objects.equals(current,next);
        if(changed){current=next;admitted=next!=null&&(!next.trial()||!playedTrials.contains(next.identity()));}
        return new Decision(current,admitted,changed);
    }
    public void clear(){current=null;admitted=false;}
}
