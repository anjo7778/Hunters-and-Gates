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
    static final Set<String> BLOCKS=Set.of("minecraft:stone","minecraft:deepslate",
            "minecraft:iron_ore","minecraft:deepslate_iron_ore","minecraft:coal_ore","minecraft:deepslate_coal_ore",
            "minecraft:copper_ore","minecraft:deepslate_copper_ore");
    record Cell(int x,int y,int z,String block){
        Cell {
            if(x<1||x>14||z<1||z>14||y< -64||y>319||block==null||!BLOCKS.contains(block))
                throw new IllegalArgumentException("Invalid original natural resource cell");
        }
        int key(){return ((y+64)<<8)|(z<<4)|x;}
    }
    private final long seed,live;
    private final int x,z;
    private final String geometry,fingerprint;
    private final List<Cell> cells;
    MunicipalNaturalDepositCensus(long seed,String geometry,int x,int z,List<Cell> cells,long live){
        if(geometry==null||!geometry.matches("[0-9a-f]{64}")||Math.abs((long)x)>125_000||Math.abs((long)z)>125_000
                ||cells==null||cells.size()>MunicipalNaturalDepositLedger.MAX_CELLS||live<0
                ||(live&~mask(cells.size()))!=0)throw new IllegalArgumentException("Invalid natural resource census");
        int previous=-1;
        for(var cell:cells){if(cell==null||cell.key()<=previous)throw new IllegalArgumentException("Repeated or unordered natural resource cell");previous=cell.key();}
        this.seed=seed;this.geometry=geometry;this.x=x;this.z=z;this.cells=List.copyOf(cells);this.live=live;
        try{fingerprint=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(tree(false).toString().getBytes(StandardCharsets.UTF_8)));}
        catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
    static long mask(int count){return (1L<<count)-1;}
    int x(){return x;}int z(){return z;}List<Cell> cells(){return cells;}String fingerprint(){return fingerprint;}
    boolean live(int index){return index>=0&&index<cells.size()&&(live&(1L<<index))!=0;}
    MunicipalNaturalDepositCensus retire(int index){
        if(index<0||index>=cells.size())throw new IllegalArgumentException("Unknown original resource cell");
        return live(index)?new MunicipalNaturalDepositCensus(seed,geometry,x,z,cells,live&~(1L<<index)):this;
    }
    private JsonObject tree(boolean mutable){
        var root=new JsonObject();root.addProperty("schema",1);root.addProperty("policy",POLICY);root.addProperty("seed",seed);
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
                    ||number(root,"schema")!=1||!text(root,"policy").equals(POLICY)||number(root,"seed")!=seed
                    ||!text(root,"geometry").equals(geometry)||number(root,"chunkX")!=x||number(root,"chunkZ")!=z)return Optional.empty();
            var array=root.getAsJsonArray("cells");if(array.size()>MunicipalNaturalDepositLedger.MAX_CELLS)return Optional.empty();
            var cells=new ArrayList<Cell>();
            for(var element:array){var row=element.getAsJsonObject();if(!row.keySet().equals(Set.of("x","y","z","block")))return Optional.empty();
                cells.add(new Cell(Math.toIntExact(number(row,"x")),Math.toIntExact(number(row,"y")),Math.toIntExact(number(row,"z")),text(row,"block")));}
            return Optional.of(new MunicipalNaturalDepositCensus(seed,geometry,x,z,cells,number(root,"live")));
        }catch(RuntimeException invalid){return Optional.empty();}
    }
}
