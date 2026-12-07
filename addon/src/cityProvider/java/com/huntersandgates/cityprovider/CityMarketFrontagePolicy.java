package com.huntersandgates.cityprovider;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Clipboard.Clipboard;
import me.daddychurchill.CityWorld.Clipboard.ClipboardLot;
import me.daddychurchill.CityWorld.Clipboard.PasteProvider.SchematicFamily;
import me.daddychurchill.CityWorld.Plats.RoadLot;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.compat.BlockFace;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;

/** Admission of the original market only. Native CityWorld still selects and places every lot. */
public final class CityMarketFrontagePolicy {
    public static final String POLICY="hg_market_native_road_frontage_v1";
    private static final String MARKET="hg_market_lane_homes_01";
    private static final String ARCHITECTURE="huntersgates_city_architecture";
    // The original architecture-3 manifest pins the same bytes in all three families.
    private static final int NBT_SIZE=47917,YML_SIZE=230;
    private static final String NBT_SHA="6d4d52e1894ffac6aed68c543f4794f03ede4f20dadf610253866612a893647e";
    private static final String YML_SHA="6f2f266403776d86a973655e7078e7515b4fdf51b466ac6f6a298a996cef7091";
    private static final List<BlockFace> SIDES=List.of(BlockFace.NORTH,BlockFace.SOUTH,BlockFace.EAST,BlockFace.WEST);
    private CityMarketFrontagePolicy(){}

    /** Attached to the exact Clipboard instance returned by the authenticated native load. */
    public interface OwnedClipboard {
        boolean huntersgates$isOwnedMarket();
        void huntersgates$markOwnedMarket();
    }

    public static boolean applies(Clipboard clip){
        return (Object)clip instanceof OwnedClipboard owned&&owned.huntersgates$isOwnedMarket()
                &&ModList.get().isLoaded(ARCHITECTURE);
    }

    /** Other paths, extensions and families retain their native behaviour, even with the same basename. */
    public static boolean ownsSource(String name,SchematicFamily family,String fileName)throws IOException{
        if(!MARKET.equals(name)||!ModList.get().isLoaded(ARCHITECTURE))return false;
        if(family==null)return false;
        String folder=switch(family){case LOWRISE->"Lowrise";case MIDRISE->"Midrise";case NEIGHBORHOOD->"Neighborhood";default->null;};
        if(folder==null||fileName==null)return false;
        Path config=FMLPaths.CONFIGDIR.get().toAbsolutePath().normalize();
        Path expected=config.resolve("cityworld/schematics").resolve(folder).resolve(MARKET+".nbt");
        Path actual;
        try{actual=Path.of(fileName);}catch(java.nio.file.InvalidPathException unrelated){return false;}
        if(!actual.isAbsolute()||!actual.normalize().equals(expected))return false;
        // Only this bounded claimed path and its appended native sidecar are examined.
        for(Path at=expected;at!=null;at=at.getParent()){
            if(Files.isSymbolicLink(at))throw new IOException("Linked original market source is unsupported: "+at);
            if(at.equals(config))break;
        }
        requireFile(expected,NBT_SIZE);
        Path sidecar=expected.resolveSibling(expected.getFileName()+".yml");
        if(Files.isSymbolicLink(sidecar))throw new IOException("Linked original market sidecar is unsupported: "+sidecar);
        requireFile(sidecar,YML_SIZE);
        return true;
    }

    private static void requireFile(Path path,int expectedSize)throws IOException{
        if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||Files.size(path)!=expectedSize)
            throw new IOException("Original market source is missing or changed: "+path);
    }

    /** Verify the bytes the native loader will parse, avoiding a file/hash versus stream race. */
    public static byte[] verifiedBytes(InputStream stream,boolean sidecar)throws IOException{
        int size=sidecar?YML_SIZE:NBT_SIZE;String expected=sidecar?YML_SHA:NBT_SHA;
        if(stream==null)throw new IOException("Original market "+(sidecar?"sidecar":"structure")+" is missing");
        byte[] bytes=stream.readNBytes(size+1);
        try{
            if(bytes.length!=size||!HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)).equals(expected))
                throw new IOException("Original market "+(sidecar?"sidecar":"structure")+" differs from architecture-3");
        }catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
        return bytes;
    }

    /** Additional native setLot refusals, checked for the whole footprint before the matcher selects it. */
    public static boolean permitsFootprint(PlatMap map,CityWorldGenerator generator,int x,int z,int width,int length){
        if(generator!=map.generator)throw new IllegalArgumentException("Market placement must use its platmap's native generator");
        if(width<=0||length<=0||x<0||z<0||width>PlatMap.Width||length>PlatMap.Width
                ||x>PlatMap.Width-width||z>PlatMap.Width-length)return false;
        for(int dx=0;dx<width;dx++)for(int dz=0;dz<length;dz++){
            int chunkX=map.originX+x+dx,chunkZ=map.originZ+z+dz;
            // Pinned ClipboardLot.isPlaceableAt delegates exactly to inCityRange.
            if(!generator.getSettings().inCityRange(chunkX,chunkZ)||generator.isStructureReserved(chunkX,chunkZ)
                    ||generator.shapeProvider.refusesLotAt(chunkX,chunkZ))return false;
        }
        return true;
    }

    public static boolean nativeRoad(PlatMap map,int x,int z){
        return map.inBounds(x,z)&&map.getLot(x,z) instanceof RoadLot;
    }

    /** The actual objects, not merely a boolean reported by the native void placement helper. */
    public static Placement observePlacement(PlatMap map,Clipboard clip,int x,int z,Rotation rotation){
        int width=clip.footprintChunkX(rotation),length=clip.footprintChunkZ(rotation);
        if(width!=2||length!=2)throw new IllegalStateException("Original market footprint differs from architecture-3");
        var pieces=new ArrayList<ClipboardLot>(width*length);
        for(int dx=0;dx<width;dx++)for(int dz=0;dz<length;dz++){
            var actual=map.getLot(x+dx,z+dz);
            if(!(actual instanceof ClipboardLot piece)||piece.getClip()!=clip
                    ||piece.getChunkX()!=map.originX+x+dx||piece.getChunkZ()!=map.originZ+z+dz)
                throw new IllegalStateException("Native market placement did not produce its complete footprint at "+(map.originX+x)+","+(map.originZ+z));
            pieces.add(piece);
        }
        var observed=new Placement(x,z,width,length,List.copyOf(pieces));
        observed.requireIntact(map);
        return observed;
    }

    public record Placement(int x,int z,int width,int length,List<ClipboardLot> pieces){
        /** Rechecked after every native context/backfill step, before the completed plan can be published. */
        public void requireIntact(PlatMap map){
            boolean frontage=false;int index=0;
            for(int dx=0;dx<width;dx++)for(int dz=0;dz<length;dz++){
                int px=x+dx,pz=z+dz;var piece=pieces.get(index++);
                if(map.getLot(px,pz)!=piece)throw new IllegalStateException("Native market footprint changed before plan publication at "+(map.originX+px)+","+(map.originZ+pz));
                for(var side:SIDES){
                    int nx=px+switch(side){case EAST->1;case WEST->-1;default->0;};
                    int nz=pz+switch(side){case SOUTH->1;case NORTH->-1;default->0;};
                    if(!nativeRoad(map,nx,nz))continue;
                    boolean[] opening=piece.roadOpening(map.generator,side);
                    if(opening!=null)for(boolean open:opening)if(open){frontage=true;break;}
                }
            }
            if(!frontage)throw new IllegalStateException("Native market has no authored opening to an adjacent RoadLot at "+(map.originX+x)+","+(map.originZ+z));
        }
    }
}
