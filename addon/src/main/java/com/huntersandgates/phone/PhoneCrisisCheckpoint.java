package com.huntersandgates.phone;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Bounded public-report checkpoints. A first observation is silent; stale reports cannot replay alerts. */
final class PhoneCrisisCheckpoint {
    static final int MAX_SEEN=128;
    private static final Gson GSON=new Gson();
    private static final Set<String> PHASES=Set.of("BREACH","INFESTATION","EVACUATION","DISASTER","CONTAINMENT","RECLAMATION","RECOVERY","RESOLVED");
    record Mark(UUID id,String phase,long day){
        Mark{Objects.requireNonNull(id);if(phase==null||!PHASES.contains(phase)||day<0)throw new IllegalArgumentException("Invalid reported phase");}
    }
    record State(int schema,boolean seeded,long latestDay,List<Mark> marks){
        State{
            marks=List.copyOf(marks);
            if(schema!=1||latestDay<0||marks.size()>MAX_SEEN||marks.stream().map(Mark::id).distinct().count()!=marks.size()
                    ||marks.stream().anyMatch(m->m.day()>latestDay)||!seeded&&(!marks.isEmpty()||latestDay!=0))
                throw new IllegalArgumentException("Invalid crisis checkpoint");
        }
    }
    record Update(State state,int alerts){}
    private PhoneCrisisCheckpoint(){}
    static State empty(){return new State(1,false,0,List.of());}
    static Optional<State> read(String data){
        if(data==null||data.isEmpty())return Optional.of(empty());
        if(data.length()>32_000)return Optional.empty();
        try{return Optional.ofNullable(GSON.fromJson(data,State.class));}catch(RuntimeException invalid){return Optional.empty();}
    }
    static String encode(State state){return GSON.toJson(state);}
    static Update observe(State before,List<Mark> reports,boolean notify){
        var seen=new LinkedHashMap<UUID,Mark>();before.marks().forEach(m->seen.put(m.id(),m));
        int changes=0;long latest=before.latestDay();
        for(var next:reports.stream().sorted(Comparator.comparingLong(Mark::day).thenComparing(Mark::id)).toList()){
            var old=seen.get(next.id());
            if(old!=null&&next.day()<old.day())continue;
            if(old==null&&next.day()<before.latestDay())continue;
            if(before.seeded()&&notify&&(old==null||!old.phase().equals(next.phase())))changes++;
            if(!next.equals(old)){seen.remove(next.id());seen.put(next.id(),next);}
            latest=Math.max(latest,next.day());
        }
        var marks=new ArrayList<>(seen.values());
        if(marks.size()>MAX_SEEN)marks=new ArrayList<>(marks.subList(marks.size()-MAX_SEEN,marks.size()));
        return new Update(new State(1,true,latest,marks),changes);
    }
}
