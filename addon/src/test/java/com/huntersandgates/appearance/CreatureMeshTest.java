package com.huntersandgates.appearance;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CreatureMeshTest {
    private JsonObject source(String model)throws IOException{
        try(var reader=new InputStreamReader(getClass().getResourceAsStream("/assets/huntersgates/meshes/creatures/"+model+".json"),StandardCharsets.UTF_8)){return JsonParser.parseReader(reader).getAsJsonObject();}
    }
    @Test void importedAuthoredClipsKeepFiniteAnatomyAndActuallyAnimateTheOriginalGeometry()throws Exception{
        for(String model:new String[]{"wolf","stag"}){
            var mesh=CreatureMesh.read(source(model));assertTrue(mesh.vertexCount()>3000&&mesh.triangleCount()>1900);
            var first=new float[mesh.vertices.length];var moved=first.clone();var matrices=new float[mesh.jointCount*12];
            mesh.pose("idle",0,first,matrices);mesh.pose("walk",.37,moved,matrices);double change=0;float minimumY=Float.MAX_VALUE,maximumY=-Float.MAX_VALUE;
            for(int i=0;i<first.length;i++){assertTrue(Float.isFinite(first[i])&&Float.isFinite(moved[i])&&Math.abs(moved[i])<12);change+=Math.abs(first[i]-moved[i]);if(i%3==1){minimumY=Math.min(minimumY,first[i]);maximumY=Math.max(maximumY,first[i]);}}
            assertTrue(change>10,"The creature retains actual authored leg/head animation, not a static mesh");
            assertTrue(minimumY>-.2&&maximumY>(model.equals("stag")?5:2),"Skinning retains feet, body and attached antlers in the original coordinate space");
            assertThrows(IllegalArgumentException.class,()->mesh.pose("invented",0,moved,matrices));assertThrows(IllegalArgumentException.class,()->mesh.pose("walk",Double.NaN,moved,matrices));
        }
    }
    @Test void malformedInfluencesAndUnboundedAnimationCannotEnterTheRenderer()throws Exception{
        var invalid=source("wolf");invalid.getAsJsonArray("joints").get(0).getAsJsonArray().set(0,new JsonPrimitive(64));
        assertThrows(IllegalArgumentException.class,()->CreatureMesh.read(invalid));
        var tooLong=source("wolf");tooLong.getAsJsonObject("animations").getAsJsonObject("walk").addProperty("duration",1000);
        assertThrows(IllegalArgumentException.class,()->CreatureMesh.read(tooLong));
    }
}
