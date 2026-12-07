package com.huntersandgates.integration.system;
import static org.junit.jupiter.api.Assertions.*;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

final class SystemRouteOrderTest{
    private static ClassNode owner(String name,String priority,boolean canceled){
        var node=new ClassNode();node.name=name;
        var method=new MethodNode(Opcodes.ACC_PUBLIC|Opcodes.ACC_STATIC,"nativeOpen",SystemRouteOrder.OPENING,null,null);
        var annotation=new AnnotationNode(SystemRouteOrder.SUBSCRIBE);annotation.values=new ArrayList<>();
        if(priority!=null){annotation.values.add("priority");annotation.values.add(new String[]{SystemRouteOrder.PRIORITY,priority});}
        annotation.values.add("receiveCanceled");annotation.values.add(canceled);
        method.visibleAnnotations=new ArrayList<>(List.of(annotation));node.methods.add(method);return node;
    }
    @Test void defaultNormalBecomesLowWithoutChangingOtherMethods(){
        var sls=owner(SystemRouteOrder.SLS,null,false);var dungeon=owner(SystemRouteOrder.DUNGEONS,null,false);
        var other=new MethodNode(Opcodes.ACC_PUBLIC|Opcodes.ACC_STATIC,"other","()V",null,null);dungeon.methods.add(other);
        var plan=SystemRouteOrder.choose(sls,dungeon);assertEquals("LOW",plan.replacement());SystemRouteOrder.apply(dungeon,plan);
        assertEquals("NORMAL",SystemRouteOrder.handler(sls,SystemRouteOrder.SLS).priority());
        assertEquals("LOW",SystemRouteOrder.handler(dungeon,SystemRouteOrder.DUNGEONS).priority());assertSame(other,dungeon.methods.get(1));
        assertEquals(Boolean.FALSE,dungeon.methods.getFirst().visibleAnnotations.getFirst().values.get(1));
        assertThrows(IllegalArgumentException.class,()->SystemRouteOrder.apply(dungeon,plan));
    }
    @Test void explicitHighMovesOneTier(){
        var sls=owner(SystemRouteOrder.SLS,"HIGH",false);var dungeon=owner(SystemRouteOrder.DUNGEONS,"HIGH",false);
        var plan=SystemRouteOrder.choose(sls,dungeon);SystemRouteOrder.apply(dungeon,plan);
        assertEquals("HIGH",SystemRouteOrder.handler(sls,SystemRouteOrder.SLS).priority());
        assertEquals("NORMAL",SystemRouteOrder.handler(dungeon,SystemRouteOrder.DUNGEONS).priority());
    }
    @Test void unsupportedShapesAreRefused(){
        var sls=owner(SystemRouteOrder.SLS,"NORMAL",false);
        assertThrows(IllegalArgumentException.class,()->SystemRouteOrder.choose(sls,owner(SystemRouteOrder.DUNGEONS,"HIGH",false)));
        assertThrows(IllegalArgumentException.class,()->SystemRouteOrder.choose(sls,owner(SystemRouteOrder.DUNGEONS,"NORMAL",true)));
        var duplicate=owner(SystemRouteOrder.DUNGEONS,"NORMAL",false);duplicate.methods.add(duplicate.methods.getFirst());
        assertThrows(IllegalArgumentException.class,()->SystemRouteOrder.choose(sls,duplicate));
        var changed=owner(SystemRouteOrder.DUNGEONS,"NORMAL",false);changed.methods.getFirst().desc="()V";
        assertThrows(IllegalArgumentException.class,()->SystemRouteOrder.choose(sls,changed));
        var instance=owner(SystemRouteOrder.DUNGEONS,"NORMAL",false);instance.methods.getFirst().access=Opcodes.ACC_PUBLIC;
        assertThrows(IllegalArgumentException.class,()->SystemRouteOrder.choose(sls,instance));
        assertThrows(IllegalArgumentException.class,()->SystemRouteOrder.choose(owner(SystemRouteOrder.SLS,"LOWEST",false),owner(SystemRouteOrder.DUNGEONS,"LOWEST",false)));
    }
}
