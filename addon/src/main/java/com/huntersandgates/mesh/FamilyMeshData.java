package com.huntersandgates.mesh;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.*;
import java.nio.charset.*;
import java.util.*;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/** Pure bounded flat-color geometry. Resource lookup, rendering and reload stay client-owned. */
public final class FamilyMeshData {
    public static final int MAX_RESOURCE_BYTES=1_048_576;
    public static final int MAX_TRIANGLES=4096;
    public static final float MAX_ABS_COORDINATE=8;
    private static final Pattern PATH=Pattern.compile("families/([a-z][a-z0-9_]{0,63})/meshes/([a-z0-9][a-z0-9_-]{0,63})\\.json");
    private static final Pattern UNSIGNED_INTEGER=Pattern.compile("0|[1-9][0-9]{0,7}");

    public record Point(float x,float y,float z) {
        public Point {if(!bounded(x)||!bounded(y)||!bounded(z))throw invalid("Point exceeds finite local bounds");}
    }
    public record Triangle(Point first,Point second,Point third,int color) {
        public Triangle {
            Objects.requireNonNull(first);Objects.requireNonNull(second);Objects.requireNonNull(third);
            if(color<0||color>0xffffff)throw invalid("Color must be packed RGB");
        }
    }
    private FamilyMeshData(){}

    /** Canonical registration only; callers must not substitute acquisition/awakening policy. */
    public static boolean admissible(String namespace,String path,Predicate<String> registeredFamily){
        if(!"huntersgates".equals(namespace)||path==null||registeredFamily==null)return false;
        var match=PATH.matcher(path);if(!match.matches())return false;
        try{return registeredFamily.test(match.group(1));}catch(RuntimeException failure){return false;}
    }

    /** Accept one strict schema-1 object, without recursive DOM parsing or unknown nested payloads. */
    public static List<Triangle> parse(byte[] bytes){
        if(bytes==null||bytes.length>MAX_RESOURCE_BYTES)throw invalid("Mesh exceeds resource byte budget");
        var decoder=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT);
        try(var reader=new JsonReader(new InputStreamReader(new ByteArrayInputStream(bytes),decoder))){
            reader.setLenient(false);expect(reader,JsonToken.BEGIN_OBJECT);reader.beginObject();
            boolean schema=false,triangles=false;List<Triangle> result=null;
            while(reader.hasNext())switch(reader.nextName()){
                case "schema" -> {if(schema||unsignedInteger(reader)!=1)throw invalid("Expected one schema-1 declaration");schema=true;}
                case "triangles" -> {if(triangles)throw invalid("Duplicate triangles");triangles=true;result=triangles(reader);}
                default -> throw invalid("Unknown mesh field");
            }
            reader.endObject();
            if(!schema||!triangles||reader.peek()!=JsonToken.END_DOCUMENT)throw invalid("Expected one complete schema-1 mesh");
            return List.copyOf(result);
        }catch(IOException|IllegalStateException error){throw new IllegalArgumentException("Invalid family mesh JSON",error);}
    }
    private static List<Triangle> triangles(JsonReader reader)throws IOException{
        expect(reader,JsonToken.BEGIN_ARRAY);reader.beginArray();var result=new ArrayList<Triangle>();
        while(reader.hasNext()){
            if(result.size()>=MAX_TRIANGLES)throw invalid("Mesh exceeds triangle budget");
            result.add(triangle(reader));
        }
        reader.endArray();return result;
    }
    private static Triangle triangle(JsonReader reader)throws IOException{
        expect(reader,JsonToken.BEGIN_OBJECT);reader.beginObject();Point[] points=null;Integer color=null;
        while(reader.hasNext())switch(reader.nextName()){
            case "points" -> {if(points!=null)throw invalid("Duplicate points");points=points(reader);}
            case "color" -> {if(color!=null)throw invalid("Duplicate color");color=unsignedInteger(reader);if(color>0xffffff)throw invalid("Color must be packed RGB");}
            default -> throw invalid("Unknown triangle field");
        }
        reader.endObject();if(points==null||color==null)throw invalid("Triangle needs points and color");
        return new Triangle(points[0],points[1],points[2],color);
    }
    private static Point[] points(JsonReader reader)throws IOException{
        expect(reader,JsonToken.BEGIN_ARRAY);reader.beginArray();var points=new Point[3];
        for(int i=0;i<3;i++){
            if(!reader.hasNext())throw invalid("Triangle needs exactly three points");
            expect(reader,JsonToken.BEGIN_ARRAY);reader.beginArray();float[] xyz=new float[3];
            for(int axis=0;axis<3;axis++){
                if(!reader.hasNext())throw invalid("Point needs exactly xyz");
                expect(reader,JsonToken.NUMBER);double value=Double.parseDouble(reader.nextString());
                if(!Double.isFinite(value)||Math.abs(value)>MAX_ABS_COORDINATE)throw invalid("Point exceeds finite local bounds");
                xyz[axis]=(float)value;
            }
            if(reader.hasNext())throw invalid("Point needs exactly xyz");reader.endArray();points[i]=new Point(xyz[0],xyz[1],xyz[2]);
        }
        if(reader.hasNext())throw invalid("Triangle needs exactly three points");reader.endArray();return points;
    }
    private static int unsignedInteger(JsonReader reader)throws IOException{
        expect(reader,JsonToken.NUMBER);String value=reader.nextString();
        if(!UNSIGNED_INTEGER.matcher(value).matches())throw invalid("Expected a packed integer");
        return Integer.parseInt(value);
    }
    private static boolean bounded(float value){return Float.isFinite(value)&&Math.abs(value)<=MAX_ABS_COORDINATE;}
    private static void expect(JsonReader reader,JsonToken token)throws IOException{if(reader.peek()!=token)throw invalid("Unexpected mesh token");}
    private static IllegalArgumentException invalid(String message){return new IllegalArgumentException(message);}
}
