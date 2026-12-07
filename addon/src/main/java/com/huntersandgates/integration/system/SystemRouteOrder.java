package com.huntersandgates.integration.system;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

/** Select exactly one original subscriber in each authenticated class. */
public final class SystemRouteOrder {
    public static final String SLS="com/nexs/sls/client/hud/SLRPanelBridge";
    public static final String DUNGEONS="fr/saruki/slrdungeons/client/SystemTakeover";
    public static final String OPENING="(Lnet/neoforged/neoforge/client/event/ScreenEvent$Opening;)V";
    public static final String SUBSCRIBE="Lnet/neoforged/bus/api/SubscribeEvent;";
    public static final String PRIORITY="Lnet/neoforged/bus/api/EventPriority;";
    private static final List<String> ORDER=List.of("HIGHEST","HIGH","NORMAL","LOW","LOWEST");
    private SystemRouteOrder(){}
    public record Handler(String name,String priority){}
    public record Plan(Handler sls,Handler dungeon,String replacement){}
    private record Selected(AnnotationNode annotation,Handler handler){}

    private static Selected select(ClassNode node,String owner){
        if(!owner.equals(node.name))throw new IllegalArgumentException("Unexpected native routing owner");
        var candidates=new ArrayList<Selected>();
        for(MethodNode m:node.methods){
            if(!OPENING.equals(m.desc)||m.visibleAnnotations==null)continue;
            var annotations=m.visibleAnnotations.stream().filter(a->SUBSCRIBE.equals(a.desc)).toList();
            if(annotations.isEmpty())continue;
            if(annotations.size()!=1||(m.access&Opcodes.ACC_STATIC)==0||(m.access&Opcodes.ACC_ABSTRACT)!=0)
                throw new IllegalArgumentException("Ambiguous native opening subscriber");
            var annotation=annotations.getFirst();
            List<Object> values=annotation.values==null?List.of():annotation.values;
            String priority="NORMAL";
            var seen=new HashSet<String>();
            if(values.size()%2!=0)throw new IllegalArgumentException("Malformed event annotation");
            for(int i=0;i<values.size();i+=2){
                if(!(values.get(i) instanceof String key)||!seen.add(key))
                    throw new IllegalArgumentException("Duplicate event annotation member");
                Object value=values.get(i+1);
                if("priority".equals(key)){
                    if(!(value instanceof String[] e)||e.length!=2||!PRIORITY.equals(e[0])||!ORDER.contains(e[1]))
                        throw new IllegalArgumentException("Unknown native priority");
                    priority=e[1];
                }
                if("receiveCanceled".equals(key)&&!Boolean.FALSE.equals(value))
                    throw new IllegalArgumentException("Native canceled-event semantics differ");
            }
            candidates.add(new Selected(annotation,new Handler(m.name,priority)));
        }
        if(candidates.size()!=1)throw new IllegalArgumentException("Expected exactly one annotated opening handler: "+owner);
        return candidates.getFirst();
    }
    public static Handler handler(ClassNode node,String owner){return select(node,owner).handler();}
    public static Plan choose(ClassNode sls,ClassNode dungeon){
        var first=handler(sls,SLS);var second=handler(dungeon,DUNGEONS);
        int i=ORDER.indexOf(first.priority());
        if(!first.priority().equals(second.priority())||i<0||i+1>=ORDER.size())
            throw new IllegalArgumentException("Original subscriber priorities differ from candidate contract");
        return new Plan(first,second,ORDER.get(i+1));
    }
    /** Mutate only the reviewed annotation, never an original handler body. */
    public static void apply(ClassNode dungeon,Plan plan){
        var selected=select(dungeon,DUNGEONS);
        int i=ORDER.indexOf(plan.sls().priority());
        if(!selected.handler().equals(plan.dungeon())||!plan.sls().priority().equals(plan.dungeon().priority())
                ||i<0||i+1>=ORDER.size()||!ORDER.get(i+1).equals(plan.replacement()))
            throw new IllegalArgumentException("Native subscriber changed before application");
        var values=new ArrayList<Object>(selected.annotation().values==null?List.of():selected.annotation().values);
        boolean replaced=false;
        for(int n=0;n<values.size();n+=2)if("priority".equals(values.get(n))){
            values.set(n+1,new String[]{PRIORITY,plan.replacement()});replaced=true;
        }
        if(!replaced){values.add("priority");values.add(new String[]{PRIORITY,plan.replacement()});}
        selected.annotation().values=values;
        if(!handler(dungeon,DUNGEONS).equals(new Handler(plan.dungeon().name(),plan.replacement())))
            throw new IllegalStateException("Expected native priority was not installed");
    }
}
