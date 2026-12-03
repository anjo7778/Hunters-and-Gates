package com.huntersandgates.appearance;

import com.huntersandgates.appearance.EffectMesh.Point;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EquipmentLayersTest {
    @Test void sampleUvMeshIsBoundedAndSeamsMatch(){
        var mesh=EquipmentUvMesh.plateSample();
        assertEquals(3,mesh.faces().size());
        for(var face:mesh.faces()){
            assertEquals(1,face.normal().lengthSquared(),1e-10);
            assertTrue(face.normal().z()<0);
        }
        var left=mesh.faces().get(0);var middle=mesh.faces().get(1);
        assertEquals(left.b(),middle.a());
        assertEquals(left.c(),middle.d());
        assertThrows(UnsupportedOperationException.class,()->mesh.faces().clear());
        assertThrows(IllegalArgumentException.class,()->new EquipmentUvMesh.Vertex(Point.ZERO,Float.NaN,0));
        assertThrows(IllegalArgumentException.class,()->new EquipmentUvMesh.Vertex(Point.ZERO,1.01f,0));
        assertThrows(IllegalArgumentException.class,()->new EquipmentUvMesh(List.of()));
    }
    private static WeaponSweepMesh.Sample sample(int index,int age,boolean connected){
        double a=index*.12;
        return new WeaponSweepMesh.Sample(Point.ZERO,new Point(Math.cos(a),Math.sin(a),0),age,connected);
    }
    @Test void sweepUsesActualBladeEndpointsAndQualityBound(){
        List<WeaponSweepMesh.Sample> history=new ArrayList<>();
        for(int i=0;i<=20;i++)history.add(sample(i,20-i,i>0));
        var low=WeaponSweepMesh.build(history,30,VisualQuality.LOW);
        var cinematic=WeaponSweepMesh.build(history,30,VisualQuality.CINEMATIC);
        assertEquals(4,low.size());
        assertEquals(16,cinematic.size());
        assertEquals(history.getLast().tip(),cinematic.getLast().quad().c());
        assertEquals(0,cinematic.getFirst().uOld());
        assertEquals(1,cinematic.getLast().uNew());
        assertEquals(1,cinematic.getLast().opacityNew());
    }
    @Test void sweepNeverBridgesDiscontinuityOrInvalidHistory(){
        var a=sample(0,3,false);var b=sample(1,2,true);
        var c=sample(2,1,false);var d=sample(3,0,true);
        assertEquals(1,WeaponSweepMesh.build(List.of(a,b,c,d),10,VisualQuality.CINEMATIC).size());
        assertTrue(WeaponSweepMesh.build(List.of(a,new WeaponSweepMesh.Sample(
                new Point(20,0,0),new Point(21,0,0),0,true)),10,VisualQuality.HIGH).isEmpty());
        assertTrue(WeaponSweepMesh.build(List.of(a,new WeaponSweepMesh.Sample(Point.ZERO,Point.ZERO,0,true)),10,VisualQuality.HIGH).isEmpty());
        assertTrue(WeaponSweepMesh.build(List.of(b,a),10,VisualQuality.HIGH).isEmpty());
    }
}
