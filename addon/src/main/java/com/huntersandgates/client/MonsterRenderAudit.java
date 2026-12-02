package com.huntersandgates.client;

import java.util.*;
import com.huntersandgates.monster.MonsterSocietyState;

/** Bounded render-submission evidence used only by the disposable rendered-client verification. */
public final class MonsterRenderAudit {
    public record Draw(UUID entity,MonsterSocietyState.Species species,boolean core){}
    private static final boolean ENABLED=Boolean.getBoolean("huntersgates.clientSmoke");
    private static final Map<UUID,Draw> FRAME=new LinkedHashMap<>();
    private MonsterRenderAudit(){}
    public static void beginFrame(){if(ENABLED)FRAME.clear();}
    public static void record(UUID entity,MonsterSocietyState.Species species,boolean core){
        if(ENABLED&&(FRAME.size()<64||FRAME.containsKey(entity)))FRAME.put(entity,new Draw(entity,species,core));
    }
    public static boolean rendered(UUID id){return ENABLED&&FRAME.containsKey(id);}
    public static List<Draw> draws(){return ENABLED?List.copyOf(FRAME.values()):List.of();}
}
