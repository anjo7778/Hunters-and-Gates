package com.huntersandgates.client;

import java.util.*;

/** Bounded diagnostic evidence, enabled only by the disposable client test profile. */
public final class FamilyRenderAudit {
    private static final boolean ENABLED=Boolean.getBoolean("huntersgates.clientSmoke");
    private static final Map<String,Set<String>> DRAWN=new LinkedHashMap<>();
    private static final Map<String,Set<String>> FRAME=new HashMap<>();
    private FamilyRenderAudit() {}
    public static void drawn(String source,String family,String component){
        if(!ENABLED||source.isBlank()||DRAWN.size()>=2048)return;
        String stage=family+":"+component;
        DRAWN.computeIfAbsent(source,k->new LinkedHashSet<>()).add(stage);
        FRAME.computeIfAbsent(source,k->new HashSet<>()).add(stage);
    }
    public static void beginFrame(){FRAME.clear();}
    public static boolean inFrame(String ability){return FRAME.containsKey(ability);}
    public static boolean inFrame(String ability,String family,String component){
        return FRAME.getOrDefault(ability,Set.of()).contains(family+":"+component);
    }
    public static boolean saw(String ability){return DRAWN.containsKey(ability);}
    public static Map<String,Set<String>> snapshot(){var copy=new LinkedHashMap<String,Set<String>>();DRAWN.forEach((k,v)->copy.put(k,Set.copyOf(v)));return copy;}
    public static void reset(String ability){DRAWN.remove(ability);FRAME.remove(ability);}
}
