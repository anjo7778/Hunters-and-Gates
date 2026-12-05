package com.huntersandgates.client;

import java.util.*;

/** Bounded diagnostic evidence, enabled only by the disposable client test profile. */
public final class FamilyRenderAudit {
    private static final boolean ENABLED=Boolean.getBoolean("huntersgates.clientSmoke");
    private static final Map<String,Set<String>> DRAWN=new LinkedHashMap<>();
    private static final Set<String> FRAME=new HashSet<>();
    private static final Map<String,Set<String>> FRAME_PARTS=new HashMap<>();
    private static final Map<String,Set<String>> FRAME_STAGES=new HashMap<>();
    private static String formationSource;
    private static java.util.function.Consumer<FormationDraw> formationObserver;
    private static FormationDraw formationNode;
    private static long frame;
    /** Actual submitted beam geometry, scoped to one native formation node. */
    public record FormationDraw(long frame,UUID controller,UUID owner,String source,int index,int count,
                                int age,int charge,float length,int vertices) {}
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
    public static void observeFormationNodes(String source,java.util.function.Consumer<FormationDraw> observer){
        if(!ENABLED)throw new IllegalStateException("Formation observation requires the disposable client profile");
        formationSource=source;formationObserver=observer;formationNode=null;
    }
    public static void beginFormationNode(UUID controller,UUID owner,String source,int index,int count,int age,int charge,float length){
        if(ENABLED&&formationObserver!=null&&Objects.equals(formationSource,source))
            formationNode=new FormationDraw(frame,controller,owner,source,index,count,age,charge,length,0);
    }
    public static void submittedFormationBeam(String source,int vertices){
        var node=formationNode;
        if(!ENABLED||formationObserver==null||node==null||!node.source().equals(source)||vertices<=0)return;
        formationObserver.accept(new FormationDraw(node.frame(),node.controller(),node.owner(),node.source(),node.index(),node.count(),
                node.age(),node.charge(),node.length(),vertices));
    }
    public static void endFormationNode(){formationNode=null;}
}
