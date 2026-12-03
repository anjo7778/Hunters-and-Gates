package com.huntersandgates.society.raid;

import com.huntersandgates.society.SocietyServicesState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.util.*;
import static com.huntersandgates.society.raid.RaidDebriefLedger.*;

/** Invocation-local comparison of a validated offscreen forecast with actual native Hunter counters.
 * Never authorizes a native outcome, clears a gate, or spends/awards any native resources. */
public final class NativeForecastSettlement {
    private record Entry(UUID hunter,UUID guild,Counters before,Forecast forecast) {}
    public static final class Capture {
        private final SocietyServicesState owner;
        private final long cycle;
        private final int rank;
        private final List<Entry> entries;
        private boolean consumed;
        private Capture(SocietyServicesState owner,long cycle,int rank,List<Entry> entries){
            this.owner=owner;this.cycle=cycle;this.rank=rank;this.entries=List.copyOf(entries);
        }
    }
    private NativeForecastSettlement(){}

    public static Capture begin(HunterSocietySavedData data,ExpeditionProgress.State state,Iterable<UUID> participants,int rank){
        if(state==null||state.turn()<1||state.turn()>Integer.MAX_VALUE||rank<1||rank>9
                ||!(participants instanceof Collection<?> collection)||collection.size()!=state.members().size())return null;
        var owner=NativeRaidDebriefs.owner(data);
        if(owner==null||data.getSimulationCycle()<0)return null;
        var ids=new HashSet<UUID>();
        for(UUID id:participants)if(id==null||!ids.add(id))return null;
        var entries=new ArrayList<Entry>();
        for(var member:state.members()){
            if(!ids.remove(member.id()))return null;
            var profile=data.getHunterProfile(member.id());
            var before=NativeRaidDebriefs.counters(profile);
            if(before==null||!member.id().equals(profile.hunterId))return null;
            entries.add(new Entry(member.id(),profile.slrGuildId,before,Forecast.from(state,member)));
        }
        return ids.isEmpty()?new Capture(owner,data.getSimulationCycle(),rank,entries):null;
    }

    /** Call only after the original native settlement invocation returns normally. */
    public static void committed(HunterSocietySavedData data,Capture capture,boolean success){
        if(capture==null||capture.consumed)return;
        capture.consumed=true;
        var owner=NativeRaidDebriefs.owner(data);
        if(owner!=capture.owner||data.getSimulationCycle()!=capture.cycle)return;
        var outcome=success?Outcome.SUCCESS:Outcome.FAILURE;
        var batch=new ArrayList<Comparison>();
        for(var entry:capture.entries){
            var profile=data.getHunterProfile(entry.hunter());
            var after=NativeRaidDebriefs.counters(profile);
            if(after==null||!entry.hunter().equals(profile.hunterId)||!Objects.equals(entry.guild(),profile.slrGuildId)
                    ||!entry.before().committed(after,outcome))return;
            batch.add(new Comparison(entry.hunter(),entry.guild(),entry.before(),after,entry.forecast()));
        }
        if(owner.raidDebriefs().compare(capture.cycle,capture.rank,outcome,batch))data.setDirty();
    }
}
