package com.huntersandgates.mesh;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FamilyMeshDataTest {
    private static final String TRIANGLE="{\"points\":[[0,0,0],[1,0,0],[0,1,0]],\"color\":16777215}";
    private static String mesh(String triangle){return "{\"schema\":1,\"triangles\":["+triangle+"]}";}
    private static List<FamilyMeshData.Triangle> parse(String text){return FamilyMeshData.parse(text.getBytes(StandardCharsets.UTF_8));}
    private static void rejects(String text){assertThrows(IllegalArgumentException.class,()->parse(text),text.length()>200?"bounded adversarial mesh":text);}

    @Test void pathAdmissionUsesCanonicalRegistryAndExactFamilyOwnership(){
        var registered=Set.of("water","ice","spirit_arsenal");
        assertTrue(FamilyMeshData.admissible("huntersgates","families/water/meshes/crest_2-hi.json",registered::contains));
        assertTrue(FamilyMeshData.admissible("huntersgates","families/water/meshes/"+"a".repeat(64)+".json",registered::contains));
        assertTrue(FamilyMeshData.admissible("huntersgates","families/spirit_arsenal/meshes/0.json",registered::contains));
        for(String path:List.of("families/unknown/meshes/crest.json","meshes/spirit_blade_0.json","families/water/other/crest.json",
                "families/water/meshes/../crest.json","families/water/meshes/crest/other.json","families/water/meshes/.crest.json",
                "families/water/meshes/crest.json.json","families/water/meshes/a..b.json","families/water/meshes/crest.JSON",
                "families/Water/meshes/crest.json","families/water/meshes/café.json","families/water/meshes/"+"a".repeat(65)+".json"))
            assertFalse(FamilyMeshData.admissible("huntersgates",path,registered::contains),path);
        assertFalse(FamilyMeshData.admissible("minecraft","families/water/meshes/crest.json",registered::contains));
        assertFalse(FamilyMeshData.admissible(null,null,registered::contains));
        assertFalse(FamilyMeshData.admissible("huntersgates","families/water/meshes/crest.json",null));
        assertFalse(FamilyMeshData.admissible("huntersgates","families/water/meshes/crest.json",family->{throw new IllegalStateException();}));
    }
    @Test void acceptedDataIsImmutableAndPreservesCoordinatesAndPackedColor(){
        var triangles=parse(mesh(TRIANGLE));assertEquals(1,triangles.size());var triangle=triangles.getFirst();
        assertEquals(new FamilyMeshData.Point(1,0,0),triangle.second());assertEquals(0xffffff,triangle.color());
        assertThrows(UnsupportedOperationException.class,()->triangles.add(triangle));
        assertEquals(0,parse("{\"triangles\":[],\"schema\":1}").size());
    }
    @Test void colorRequiresAnExactUnsignedRgbInteger(){
        for(String color:List.of("0","16777215"))assertEquals(Integer.parseInt(color),parse(mesh(TRIANGLE.replace("16777215",color))).getFirst().color());
        for(String color:List.of("-1","16777216","999999999999999999999999999","1.0","1e1","\"12\"","null","true"))
            rejects(mesh(TRIANGLE.replace("16777215",color)));
    }
    @Test void finiteCoordinateBoundsApplyBeforeFloatRounding(){
        assertEquals(-8f,parse(mesh(TRIANGLE.replace("[0,0,0]","[-8,8,1e-3]"))).getFirst().first().x());
        for(String value:List.of("8.0000000001","-8.0000000001","9","-9","1e309","-1e309","NaN","Infinity","-Infinity","\"1\"","null","true"))
            rejects(mesh(TRIANGLE.replace("[0,0,0]","["+value+",0,0]")));
    }
    @Test void everyTriangleHasExactlyThreeNumericXyzPoints(){
        for(String points:List.of("[]","[[0,0,0]]","[[0,0,0],[1,0,0]]","[[0,0,0],[1,0,0],[0,1,0],[0,0,1]]",
                "[[0,0],[1,0,0],[0,1,0]]","[[0,0,0,0],[1,0,0],[0,1,0]]","[{},[1,0,0],[0,1,0]]","[null,[1,0,0],[0,1,0]]"))
            rejects(mesh("{\"points\":"+points+",\"color\":1}"));
    }
    @Test void schemaDuplicatesUnknownDataAndTrailingDocumentsAreRejected(){
        rejects("{}");rejects("[]");rejects("{\"schema\":1}");rejects("{\"triangles\":[]}");
        for(String schema:List.of("0","2","1.0","1e0","\"1\"","null"))rejects("{\"schema\":"+schema+",\"triangles\":[]}");
        rejects("{\"schema\":1,\"schema\":1,\"triangles\":[]}");
        rejects("{\"schema\":1,\"triangles\":[],\"triangles\":[]}");
        rejects(mesh(TRIANGLE.replace("\"color\":16777215","\"color\":1,\"color\":2")));
        rejects(mesh(TRIANGLE.replace("\"color\":16777215","\"color\":1,\"points\":[]")));
        rejects(mesh("{\"points\":[[0,0,0],[1,0,0],[0,1,0]]}"));
        rejects(mesh(TRIANGLE.replace("\"color\":16777215","\"color\":1,\"texture\":\"foreign:atlas\"")));
        rejects(mesh(TRIANGLE)+" {}");rejects(mesh(TRIANGLE)+" true");rejects("/*comment*/"+mesh(TRIANGLE));
    }
    @Test void resourceBudgetIsInclusiveAndUtf8IsStrict(){
        byte[] exact=new byte[FamilyMeshData.MAX_RESOURCE_BYTES];Arrays.fill(exact,(byte)' ');
        byte[] valid=mesh(TRIANGLE).getBytes(StandardCharsets.UTF_8);System.arraycopy(valid,0,exact,0,valid.length);
        assertEquals(1,FamilyMeshData.parse(exact).size());
        assertThrows(IllegalArgumentException.class,()->FamilyMeshData.parse(Arrays.copyOf(exact,exact.length+1)));
        byte[] invalid=valid.clone();invalid[2]=(byte)0xc3;invalid[3]=(byte)0x28;
        assertThrows(IllegalArgumentException.class,()->FamilyMeshData.parse(invalid));
        assertThrows(IllegalArgumentException.class,()->FamilyMeshData.parse(null));rejects("");
    }
    @Test void triangleBudgetIsIndependentOfTheResourceByteLimit(){
        String exact="{\"schema\":1,\"triangles\":["+String.join(",",Collections.nCopies(4096,TRIANGLE))+"]}";
        assertTrue(exact.getBytes(StandardCharsets.UTF_8).length<FamilyMeshData.MAX_RESOURCE_BYTES);
        assertEquals(4096,parse(exact).size());rejects(exact.substring(0,exact.length()-2)+","+TRIANGLE+"]}");
    }
    @Test void deeplyNestedUnrecognizedPayloadsFailWithoutRecursiveDomParsing(){
        String deep="[".repeat(10_000)+"0"+"]".repeat(10_000);
        rejects(deep);rejects("{\"schema\":1,\"triangles\":[],\"foreign\":"+deep+"}");
        rejects(mesh(TRIANGLE.replace("[0,0,0]","["+deep+",0,0]")));
    }
    @Test void allExistingConverterOutputsFitTheApprovedFlatColorSchema()throws IOException{
        for(int variant=0;variant<3;variant++)try(var stream=getClass().getResourceAsStream("/assets/huntersgates/meshes/spirit_blade_"+variant+".json")){
            assertNotNull(stream);var parsed=FamilyMeshData.parse(stream.readAllBytes());
            assertTrue(parsed.size()>900&&parsed.size()<=4096,"Existing licensed Spirit geometry remains accepted as converter-format evidence");
        }
    }
}
