package com.huntersandgates.families.sans.ranged;
import static org.junit.jupiter.api.Assertions.*;
import com.google.gson.*;
import java.util.*;
import net.minecraft.world.phys.*;
import org.junit.jupiter.api.Test;

/** Regression for the actual retained CI report-writer failure. No module
 * opens, Optional reflection adapter or gameplay authority in diagnostics. */
final class RangedThreatDiagnosticsTest {
    @Test void originalNativeVolumeAndCurveHavePortableJson(){
        var body=UUID.randomUUID();var box=new AABB(-1,0,-1,1,2,1);
        var frame=new RangedCombatRuntime.ThreatFrameObservation(4,Vec3.ZERO,new Vec3(0,0,1),.01,box);
        var source=new RangedCombatRuntime.ThreatSourceObservation(body,"minecraft:husk",Vec3.ZERO,Vec3.ZERO,box,List.of(frame),List.of(.2,.4,.6,.8));
        String json=assertDoesNotThrow(()->new GsonBuilder().create().toJson(source));
        var parsed=JsonParser.parseString(json).getAsJsonObject();assertEquals(body.toString(),parsed.get("source").getAsString());
        assertEquals(-1,parsed.getAsJsonArray("frames").get(0).getAsJsonObject().getAsJsonObject("nativeVolume").get("minX").getAsDouble());
        assertEquals(4,parsed.getAsJsonArray("nativeRootTravel").size());assertFalse(json.contains("Optional"));
    }
    @Test void ordinaryProjectileLineNeedsNoReflectedOptionalValue(){
        var frame=new RangedCombatRuntime.ThreatFrameObservation(1,Vec3.ZERO,new Vec3(0,0,1),.1,null);
        String json=assertDoesNotThrow(()->new GsonBuilder().create().toJson(frame));
        var parsed=JsonParser.parseString(json).getAsJsonObject();assertEquals(1,parsed.get("afterTicks").getAsInt());
        assertFalse(parsed.has("nativeVolume"));assertFalse(json.contains("Optional"));
    }
}
