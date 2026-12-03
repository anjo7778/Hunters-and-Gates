package com.huntersandgates.client;

import java.util.*;

/** Bounded diagnostic evidence, enabled only by the disposable client test profile. */
public final class FamilyRenderAudit {
    private static final boolean ENABLED=Boolean.getBoolean("huntersgates.clientSmoke");
    private static final Map<String,Set<String>> DRAWN=new LinkedHashMap<>();
    private static final Set<String> FRAME=new HashSet<>();
    private static final Map<String,Set<String>> FRAME_PARTS=new HashMap<>();
    private static final Map<String,Set<String>> FRAME_STAGES=new HashMap<>();
    private static long frame;
    private FamilyRenderAudit() {}
    public static void drawn(String source,String family,String component){
        if(!ENABLED||source.isBlank()||DRAWN.size()>=2048)return;
        DRAWN.computeIfAbsent(source,k->new LinkedHashSet<>()).add(family+":"+component);FRAME.add(source);
        FRAME_PARTS.computeIfAbsent(source,k->new HashSet<>()).add(component);
        FRAME_STAGES.computeIfAbsent(source,k->new HashSet<>()).add(family+":"+component);
    }
    public static void beginFrame(){frame++;FRAME.clear();FRAME_PARTS.clear();FRAME_STAGES.clear();}
    public static long frame(){return frame;}
    public static boolean inFrame(String ability){return FRAME.contains(ability);}
    public static boolean inFrame(String ability,String component){return FRAME_PARTS.getOrDefault(ability,Set.of()).contains(component);}
    public static boolean inFrame(String ability,String family,String component){return FRAME_STAGES.getOrDefault(ability,Set.of()).contains(family+":"+component);}
    public static boolean saw(String ability){return DRAWN.containsKey(ability);}
    public static Map<String,Set<String>> snapshot(){var copy=new LinkedHashMap<String,Set<String>>();DRAWN.forEach((k,v)->copy.put(k,Set.copyOf(v)));return copy;}
    public static void reset(String ability){DRAWN.remove(ability);FRAME.remove(ability);FRAME_PARTS.remove(ability);FRAME_STAGES.remove(ability);}
}
