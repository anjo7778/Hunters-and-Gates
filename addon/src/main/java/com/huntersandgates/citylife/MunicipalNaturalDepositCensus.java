package com.huntersandgates.citylife;

import com.google.gson.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** Prospective, bounded original FEATURES observations. The immutable census
 * remains separate from its live mask, so an empty/retired original is never
 * resurveyed or treated as newly generated resources. No material is created. */
final class MunicipalNaturalDepositCensus {
    static final String POLICY="municipal_natural_features_v1";
    static final int MAX_BYTES=16_384;
    static final String QUARRY_POLICY="municipal_natural_quarry_features_v2";
    static final Set<String> SOILS=Set.of("minecraft:dirt","minecraft:grass_block","minecraft:rooted_dirt","minecraft:coarse_dirt");
    static final Set<String> BLOCKS=Set.of("minecraft:stone","minecraft:deepslate",
            "minecraft:iron_ore","minecraft:deepslate_iron_ore","minecraft:coal_ore","minecraft:deepslate_coal_ore",
            "minecraft:copper_ore","minecraft:deepslate_copper_ore");
    record Cell(int x,int y,int z,String block){
        Cell {
            if(x<1||x>14||z<1||z>14||y< -64||y>319||block==null||!BLOCKS.contains(block)&&!SOILS.contains(block))
                throw new IllegalArgumentException("Invalid original natural resource cell");
        }
        int key(){return ((y+64)<<8)|(z<<4)|x;}
    }
    private final long seed,live;
    private final int schema;
    private final int x,z;
    private final String geometry,fingerprint;
    private final List<Cell> cells;
    MunicipalNaturalDepositCensus(long seed,String geometry,int x,int z,List<Cell> cells,long live){
        this(1,seed,geometry,x,z,cells,live);
    }
    static MunicipalNaturalDepositCensus quarry(long seed,String geometry,int x,int z,List<Cell> cells,long live){
        return new MunicipalNaturalDepositCensus(2,seed,geometry,x,z,cells,live);
    }
    private MunicipalNaturalDepositCensus(int schema,long seed,String geometry,int x,int z,List<Cell> cells,long live){
        if(geometry==null||!geometry.matches("[0-9a-f]{64}")||Math.abs((long)x)>125_000||Math.abs((long)z)>125_000
                ||cells==null||cells.size()>MunicipalNaturalDepositLedger.MAX_CELLS||cells.stream().anyMatch(Objects::isNull)||live<0
                ||(live&~mask(cells.size()))!=0)throw new IllegalArgumentException("Invalid natural resource census");
        if(schema!=1&&schema!=2||schema==1&&cells.stream().anyMatch(c->!BLOCKS.contains(c.block())))
            throw new IllegalArgumentException("Original schema cannot acquire new excavation authority");
        if(schema==2){
            if(cells.isEmpty()||cells.stream().noneMatch(c->BLOCKS.contains(c.block())))throw new IllegalArgumentException("A quarry must include actual original resource blocks");
            int minX=15,maxX=0,minZ=15,maxZ=0,minY=320,maxY=-65;
            for(var cell:cells){minX=Math.min(minX,cell.x());maxX=Math.max(maxX,cell.x());minZ=Math.min(minZ,cell.z());maxZ=Math.max(maxZ,cell.z());minY=Math.min(minY,cell.y());maxY=Math.max(maxY,cell.y());}
            if(maxX-minX>1||maxZ-minZ>1||maxY-minY>7)throw new IllegalArgumentException("Quarry witnesses must stay inside one original2x2x8 native face");
        }
        int previous=-1;
        for(var cell:cells){if(cell==null||cell.key()<=previous)throw new IllegalArgumentException("Repeated or unordered natural resource cell");previous=cell.key();}
        this.schema=schema;this.seed=seed;this.geometry=geometry;this.x=x;this.z=z;this.cells=List.copyOf(cells);this.live=live;
        try{fingerprint=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(tree(false).toString().getBytes(StandardCharsets.UTF_8)));}
        catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
    static long mask(int count){return (1L<<count)-1;}
    boolean quarry(){return schema==2;}
    int x(){return x;}int z(){return z;}List<Cell> cells(){return cells;}String fingerprint(){return fingerprint;}
    boolean live(int index){return index>=0&&index<cells.size()&&(live&(1L<<index))!=0;}
    MunicipalNaturalDepositCensus retire(int index){
        if(index<0||index>=cells.size())throw new IllegalArgumentException("Unknown original resource cell");
        return live(index)?new MunicipalNaturalDepositCensus(schema,seed,geometry,x,z,cells,live&~(1L<<index)):this;
    }
    private JsonObject tree(boolean mutable){
        var root=new JsonObject();root.addProperty("schema",schema);root.addProperty("policy",schema==1?POLICY:QUARRY_POLICY);root.addProperty("seed",seed);
        root.addProperty("geometry",geometry);root.addProperty("chunkX",x);root.addProperty("chunkZ",z);
        var array=new JsonArray();
        for(var cell:cells){var row=new JsonObject();row.addProperty("x",cell.x());row.addProperty("y",cell.y());row.addProperty("z",cell.z());row.addProperty("block",cell.block());array.add(row);}
        root.add("cells",array);if(mutable)root.addProperty("live",live);return root;
    }
    String encode(){var encoded=tree(true).toString();if(encoded.getBytes(StandardCharsets.UTF_8).length>MAX_BYTES)throw new IllegalArgumentException("Oversized natural census");return encoded;}
    private static long number(JsonObject row,String key){
        var value=row.get(key);
        if(value==null||!value.isJsonPrimitive()||!value.getAsJsonPrimitive().isNumber()
                ||!value.getAsString().matches("-?(0|[1-9][0-9]*)"))throw new IllegalArgumentException("Invalid census integer");
        return Long.parseLong(value.getAsString());
    }
    private static String text(JsonObject row,String key){
        var value=row.get(key);if(value==null||!value.isJsonPrimitive()||!value.getAsJsonPrimitive().isString())throw new IllegalArgumentException("Invalid census text");return value.getAsString();
    }
    static Optional<MunicipalNaturalDepositCensus> decode(String raw,long seed,String geometry,int x,int z){
        if(raw==null||raw.isEmpty()||raw.length()>MAX_BYTES||raw.getBytes(StandardCharsets.UTF_8).length>MAX_BYTES)return Optional.empty();
        try{
            var root=JsonParser.parseString(raw).getAsJsonObject();
            if(!root.keySet().equals(Set.of("schema","policy","seed","geometry","chunkX","chunkZ","cells","live"))
                    ||!(number(root,"schema")==1&&text(root,"policy").equals(POLICY)
                        ||number(root,"schema")==2&&text(root,"policy").equals(QUARRY_POLICY))||number(root,"seed")!=seed
                    ||!text(root,"geometry").equals(geometry)||number(root,"chunkX")!=x||number(root,"chunkZ")!=z)return Optional.empty();
            var array=root.getAsJsonArray("cells");if(array.size()>MunicipalNaturalDepositLedger.MAX_CELLS)return Optional.empty();
            var cells=new ArrayList<Cell>();
            for(var element:array){var row=element.getAsJsonObject();if(!row.keySet().equals(Set.of("x","y","z","block")))return Optional.empty();
                cells.add(new Cell(Math.toIntExact(number(row,"x")),Math.toIntExact(number(row,"y")),Math.toIntExact(number(row,"z")),text(row,"block")));}
            return Optional.of(new MunicipalNaturalDepositCensus(Math.toIntExact(number(root,"schema")),seed,geometry,x,z,cells,number(root,"live")));
        }catch(RuntimeException invalid){return Optional.empty();}
    }
}
