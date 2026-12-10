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
    static final String STAIR_POLICY="municipal_natural_stair_access_v3";
    static final String STONE_STAIR_POLICY="municipal_natural_stone_access_v4";
    record Position(int x,int y,int z){
        Position{if(x<1||x>14||z<1||z>14||y< -64||y>319)throw new IllegalArgumentException("Invalid original access position");}
        Position above(){return new Position(x,y+1,z);}
    }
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
        Position position(){return new Position(x,y,z);}
    }
    private final long seed,live;
    private final int schema;
    private final int x,z;
    private final String geometry,fingerprint;
    private final List<Cell> cells;
    private final Position target;
    private final List<Position> access;
    MunicipalNaturalDepositCensus(long seed,String geometry,int x,int z,List<Cell> cells,long live){
        this(1,seed,geometry,x,z,cells,live,null,List.of());
    }
    static MunicipalNaturalDepositCensus quarry(long seed,String geometry,int x,int z,List<Cell> cells,long live){
        return new MunicipalNaturalDepositCensus(2,seed,geometry,x,z,cells,live,null,List.of());
    }
    static MunicipalNaturalDepositCensus stairQuarry(long seed,String geometry,int x,int z,List<Cell> cells,long live,
                                                     Position target,List<Position> access){
        return new MunicipalNaturalDepositCensus(3,seed,geometry,x,z,cells,live,target,access);
    }
    static MunicipalNaturalDepositCensus stoneStairQuarry(long seed,String geometry,int x,int z,List<Cell> cells,long live,
                                                          Position target,List<Position> access){
        return new MunicipalNaturalDepositCensus(4,seed,geometry,x,z,cells,live,target,access);
    }
    private MunicipalNaturalDepositCensus(int schema,long seed,String geometry,int x,int z,List<Cell> cells,long live,
                                           Position target,List<Position> access){
        if(geometry==null||!geometry.matches("[0-9a-f]{64}")||Math.abs((long)x)>125_000||Math.abs((long)z)>125_000
                ||cells==null||cells.size()>MunicipalNaturalDepositLedger.MAX_CELLS||cells.stream().anyMatch(Objects::isNull)||live<0
                ||(live&~mask(cells.size()))!=0)throw new IllegalArgumentException("Invalid natural resource census");
        if(schema!=1&&schema!=2&&schema!=3&&schema!=4||schema==1&&cells.stream().anyMatch(c->!BLOCKS.contains(c.block()))
                ||access==null||schema<3&&(target!=null||!access.isEmpty()))
            throw new IllegalArgumentException("Original schema cannot acquire new excavation authority");
        if(schema==2){
            if(cells.isEmpty()||cells.stream().noneMatch(c->BLOCKS.contains(c.block())))throw new IllegalArgumentException("A quarry must include actual original resource blocks");
            int minX=15,maxX=0,minZ=15,maxZ=0,minY=320,maxY=-65;
            for(var cell:cells){minX=Math.min(minX,cell.x());maxX=Math.max(maxX,cell.x());minZ=Math.min(minZ,cell.z());maxZ=Math.max(maxZ,cell.z());minY=Math.min(minY,cell.y());maxY=Math.max(maxY,cell.y());}
            if(maxX-minX>1||maxZ-minZ>1||maxY-minY>7)throw new IllegalArgumentException("Quarry witnesses must stay inside one original2x2x8 native face");
        }
        if(schema>=3)validateAccess(cells,target,access,schema==4);
        int previous=-1;
        for(var cell:cells){if(cell==null||cell.key()<=previous)throw new IllegalArgumentException("Repeated or unordered natural resource cell");previous=cell.key();}
        this.schema=schema;this.seed=seed;this.geometry=geometry;this.x=x;this.z=z;this.cells=List.copyOf(cells);this.live=live;
        this.target=target;this.access=List.copyOf(access);
        try{fingerprint=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(tree(false).toString().getBytes(StandardCharsets.UTF_8)));}
        catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
    private static void validateAccess(List<Cell> cells,Position target,List<Position> access,boolean stone){
        if(target==null||access.isEmpty()||access.size()>6||access.stream().anyMatch(Objects::isNull))
            throw new IllegalArgumentException("Require one original bounded stair route and resource");
        var last=access.getLast();int dx=target.x()-last.x(),dz=target.z()-last.z();
        if(Math.abs(dx)+Math.abs(dz)!=1||target.y()!=last.y())throw new IllegalArgumentException("Original ore must adjoin the final actual floor");
        var allowed=new HashSet<Position>();allowed.add(target);allowed.add(target.above());
        for(int n=0;n<access.size();n++){
            var point=access.get(n);
            if(point.y()< -63||point.y()>316)throw new IllegalArgumentException("Original stair lacks in-world support/headroom");
            if(n>0){var previous=access.get(n-1);
                if(point.x()-previous.x()!=dx||point.z()-previous.z()!=dz||point.y()!=previous.y()-1)
                    throw new IllegalArgumentException("Original access must descend one native block per horizontal cell");
            }
            allowed.add(new Position(point.x(),point.y()-1,point.z()));
            allowed.add(point);allowed.add(point.above());allowed.add(point.above().above());allowed.add(point.above().above().above());
        }
        for(var point:access)if(cells.stream().noneMatch(c->c.x()==point.x()&&c.z()==point.z()&&c.y()==point.y()-1))
            throw new IllegalArgumentException("Every original stair support must retain its immutable witness");
        var mouth=access.getFirst();
        if(cells.stream().anyMatch(c->c.x()==mouth.x()&&c.z()==mouth.z()&&c.y()>=mouth.y()&&c.y()<=mouth.y()+2))
            throw new IllegalArgumentException("Original access must start at a three-high open native mouth");
        if(cells.stream().noneMatch(c->c.position().equals(target)&&(stone?c.block().equals("minecraft:stone"):(c.block().endsWith("iron_ore")||c.block().endsWith("coal_ore"))))
                ||cells.stream().anyMatch(c->!allowed.contains(c.position())||c.block().endsWith("copper_ore")))
            throw new IllegalArgumentException("Original stair can authorize only its finite clearance and exact ordinary ore/cap");
    }
    static long mask(int count){return (1L<<count)-1;}
    boolean quarry(){return schema>=2;}
    boolean stairway(){return schema>=3;}
    /** Support and roof witnesses authorize the existing overhead guard, never extraction. */
    boolean mineable(Cell cell){
        if(!stairway())return true;
        var at=cell.position();
        return at.equals(target)||access.stream().anyMatch(p->at.equals(p)||at.equals(p.above())||at.equals(p.above().above()));
    }
    List<Position> access(){return access;}
    Position target(){return target;}
    int x(){return x;}int z(){return z;}List<Cell> cells(){return cells;}String fingerprint(){return fingerprint;}
    boolean live(int index){return index>=0&&index<cells.size()&&(live&(1L<<index))!=0;}
    MunicipalNaturalDepositCensus retire(int index){
        if(index<0||index>=cells.size())throw new IllegalArgumentException("Unknown original resource cell");
        return live(index)?new MunicipalNaturalDepositCensus(schema,seed,geometry,x,z,cells,live&~(1L<<index),target,access):this;
    }
    private JsonObject tree(boolean mutable){
        var root=new JsonObject();root.addProperty("schema",schema);root.addProperty("policy",schema==1?POLICY:schema==2?QUARRY_POLICY:schema==3?STAIR_POLICY:STONE_STAIR_POLICY);root.addProperty("seed",seed);
        root.addProperty("geometry",geometry);root.addProperty("chunkX",x);root.addProperty("chunkZ",z);
        var array=new JsonArray();
        for(var cell:cells){var row=new JsonObject();row.addProperty("x",cell.x());row.addProperty("y",cell.y());row.addProperty("z",cell.z());row.addProperty("block",cell.block());array.add(row);}
        root.add("cells",array);
        if(schema>=3){var route=new JsonArray();for(var point:access)route.add(positionTree(point));root.add("access",route);root.add("target",positionTree(target));}
        if(mutable)root.addProperty("live",live);return root;
    }
    private static JsonObject positionTree(Position point){var row=new JsonObject();row.addProperty("x",point.x());row.addProperty("y",point.y());row.addProperty("z",point.z());return row;}
    private static Position position(JsonObject row){
        if(!row.keySet().equals(Set.of("x","y","z")))throw new IllegalArgumentException("Changed original access fields");
        return new Position(Math.toIntExact(number(row,"x")),Math.toIntExact(number(row,"y")),Math.toIntExact(number(row,"z")));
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
            int schema=Math.toIntExact(number(root,"schema"));
            var fields=new HashSet<>(Set.of("schema","policy","seed","geometry","chunkX","chunkZ","cells","live"));
            if(schema>=3)fields.addAll(Set.of("target","access"));
            if(!root.keySet().equals(fields)
                    ||!(schema==1&&text(root,"policy").equals(POLICY)||schema==2&&text(root,"policy").equals(QUARRY_POLICY)
                        ||schema==3&&text(root,"policy").equals(STAIR_POLICY)||schema==4&&text(root,"policy").equals(STONE_STAIR_POLICY))||number(root,"seed")!=seed
                    ||!text(root,"geometry").equals(geometry)||number(root,"chunkX")!=x||number(root,"chunkZ")!=z)return Optional.empty();
            var array=root.getAsJsonArray("cells");if(array.size()>MunicipalNaturalDepositLedger.MAX_CELLS)return Optional.empty();
            var cells=new ArrayList<Cell>();
            for(var element:array){var row=element.getAsJsonObject();if(!row.keySet().equals(Set.of("x","y","z","block")))return Optional.empty();
                cells.add(new Cell(Math.toIntExact(number(row,"x")),Math.toIntExact(number(row,"y")),Math.toIntExact(number(row,"z")),text(row,"block")));}
            var route=new ArrayList<Position>();Position target=null;
            if(schema>=3){
                var rawRoute=root.getAsJsonArray("access");if(rawRoute.isEmpty()||rawRoute.size()>6)return Optional.empty();
                for(var point:rawRoute)route.add(position(point.getAsJsonObject()));target=position(root.getAsJsonObject("target"));
            }
            return Optional.of(new MunicipalNaturalDepositCensus(schema,seed,geometry,x,z,cells,number(root,"live"),target,route));
        }catch(RuntimeException invalid){return Optional.empty();}
    }
}
