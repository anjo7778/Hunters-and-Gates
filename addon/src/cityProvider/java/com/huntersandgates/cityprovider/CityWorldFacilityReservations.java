package com.huntersandgates.cityprovider;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.huntersandgates.worldgen.provider.CityFacilityReservation;
import com.huntersandgates.worldgen.provider.CityGenerationProvider.FacilityAdmission;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import me.daddychurchill.CityWorld.api.CityWorldAPI;
import me.daddychurchill.CityWorld.api.SiteResult;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
import me.daddychurchill.CityWorld.worldgen.ReservedSites;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.ServerLevelData;

/** Existing CityWorld reservation owner only. Neither creates facilities nor marks construction complete. */
final class CityWorldFacilityReservations {
    private static final int MAX_BYTES=8_388_608,MAX_SITES=13_824;
    private CityWorldFacilityReservations(){}
    static FacilityAdmission reserve(ServerLevel level,CityFacilityReservation request) {
        if(!level.getServer().isSameThread())throw new IllegalStateException("Facility admission belongs to the owning server thread");
        if(!(level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator generator))return FacilityAdmission.UNSUPPORTED;
        final CityFacilityReservation.Envelope envelope;
        try{envelope=request.envelope(CityWorldAPI.MAX_SITE_RADIUS,ReservedSites.MARGIN);}
        catch(IllegalArgumentException unsupported){return FacilityAdmission.UNSUPPORTED_GEOMETRY;}
        // The native API would silently raise an underwater pad. Preserve the requested exact facility grade instead.
        if(envelope.groundY()<=generator.getSeaLevel()||request.clearTopY()>=level.getMaxBuildHeight())
            return FacilityAdmission.UNSUPPORTED_GEOMETRY;
        var expected=new ReservedSites.Site(envelope.centerX(),envelope.centerZ(),envelope.radius(),envelope.groundY());
        var file=level.getServer().getWorldPath(LevelResource.ROOT).resolve("data/cityworld_sites.json");
        Map<String,List<ReservedSites.Site>> before=read(file);
        var owner=ReservedSites.bind(level);if(owner==null)throw new IllegalStateException("Native site owner is unavailable");
        String dimension=level.dimension().location().toString();
        var saved=before.getOrDefault(dimension,List.of());
        if(!same(saved,owner.sites()))throw new IllegalStateException("Native site memory differs from its durable reservation file");
        if(saved.contains(expected))return FacilityAdmission.ALREADY_RESERVED;
        if(((ServerLevelData)level.getLevelData()).isInitialized())return FacilityAdmission.NOT_FRESH;
        for(var existing:saved){
            int separation=envelope.radius()+envelope.margin()+existing.radius()+existing.margin();
            if(Math.abs((long)envelope.centerX()-existing.centreX())<=separation
                    &&Math.abs((long)envelope.centerZ()-existing.centreZ())<=separation)return FacilityAdmission.OVERLAP;
        }
        int reach=envelope.radius()+envelope.margin();
        for(int z=envelope.centerZ()-reach;z<=envelope.centerZ()+reach;z++)
            for(int x=envelope.centerX()-reach;x<=envelope.centerX()+reach;x++)
                if(level.hasChunk(x,z))return FacilityAdmission.NOT_FRESH;
        if(before.values().stream().mapToInt(List::size).sum()>=MAX_SITES)
            throw new IllegalStateException("Native facility reservation budget exhausted");
        SiteResult result=CityWorldAPI.reserveSite(level,new ChunkPos(envelope.centerX(),envelope.centerZ()),envelope.radius(),envelope.groundY());
        if(result!=SiteResult.RESERVED){
            if(!before.equals(read(file))||!same(saved,owner.sites()))
                throw new IllegalStateException("Vetoed native reservation changed its prior owner state");
            return FacilityAdmission.NATIVE_VETO;
        }
        var wanted=new LinkedHashMap<>(before);var next=new ArrayList<>(saved);next.add(expected);wanted.put(dimension,List.copyOf(next));
        if(!wanted.equals(read(file))||!same(next,owner.sites()))
            throw new IllegalStateException("Native facility reservation was not durably committed; world creation must stop before generation");
        return FacilityAdmission.RESERVED;
    }
    static java.util.Optional<String> fingerprint(ServerLevel level) {
        var all=read(level.getServer().getWorldPath(LevelResource.ROOT).resolve("data/cityworld_sites.json"));
        var sites=all.getOrDefault(level.dimension().location().toString(),List.of());
        if(sites.isEmpty())return java.util.Optional.empty();
        var canonical=new StringBuilder("cityworld-native-sites-v1\n");
        sites.stream().map(site->site.centreX()+":"+site.centreZ()+":"+site.radius()+":"+site.y()+":"+site.margin()+":"+site.paved())
                .sorted().forEach(row->canonical.append(row).append('\n'));
        try{return java.util.Optional.of(java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(canonical.toString().getBytes(StandardCharsets.UTF_8))));}
        catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
    private static boolean same(List<ReservedSites.Site> a,List<ReservedSites.Site> b){return a.size()==b.size()&&Set.copyOf(a).equals(Set.copyOf(b));}
    /** Native load logs and ignores malformed files. Integration must reject them before any writer can replace data. */
    private static Map<String,List<ReservedSites.Site>> read(java.nio.file.Path path) {
        if(!Files.exists(path))return Map.of();
        try{
            if(Files.isSymbolicLink(path)||!Files.isRegularFile(path)||Files.size(path)>MAX_BYTES)
                throw new IllegalStateException("Unusable native reservation file");
            byte[] bytes;
            try(var input=Files.newInputStream(path)){bytes=input.readNBytes(MAX_BYTES+1);}
            if(bytes.length>MAX_BYTES)throw new IllegalStateException("Oversized native reservation file");
            var root=JsonParser.parseString(new String(bytes,StandardCharsets.UTF_8)).getAsJsonObject();
            var result=new LinkedHashMap<String,List<ReservedSites.Site>>();int count=0;
            for(var entry:root.entrySet()){
                if(ResourceLocation.tryParse(entry.getKey())==null||!entry.getValue().isJsonArray())throw new IllegalStateException("Invalid native dimension reservation");
                var sites=new ArrayList<ReservedSites.Site>();
                for(var value:entry.getValue().getAsJsonArray()){
                    if(++count>MAX_SITES)throw new IllegalStateException("Oversized native site list");
                    JsonObject item=value.getAsJsonObject();
                    var keys=new java.util.HashSet<>(item.keySet());
                    keys.removeAll(Set.of("x","z","radius","ground","y","margin","paved"));
                    if(!keys.isEmpty()||item.has("ground")==item.has("y"))throw new IllegalStateException("Unsupported native reservation fields");
                    int x=integer(item,"x"),z=integer(item,"z"),radius=integer(item,"radius");
                    int y=item.has("ground")?integer(item,"ground"):Math.addExact(integer(item,"y"),1);
                    int margin=item.has("margin")?integer(item,"margin"):ReservedSites.MARGIN;
                    // Other native dimensions/sites need not use HG's tighter facility bounds.
                    if(Math.abs((long)x)>1_875_000||Math.abs((long)z)>1_875_000||radius<0||radius>CityWorldAPI.MAX_SITE_RADIUS
                            ||y< -2048||y>4095||margin<0||margin>8)throw new IllegalStateException("Unsupported native reservation bounds");
                    boolean paved=false;
                    if(item.has("paved")){
                        var flag=item.get("paved");if(!flag.isJsonPrimitive()||!flag.getAsJsonPrimitive().isBoolean())throw new IllegalStateException("Invalid native paving flag");
                        paved=flag.getAsBoolean();
                    }
                    var site=new ReservedSites.Site(x,z,radius,y,margin,paved);
                    if(sites.contains(site))throw new IllegalStateException("Duplicate native reservation");
                    sites.add(site);
                }
                result.put(entry.getKey(),List.copyOf(sites));
            }
            return Map.copyOf(result);
        }catch(java.io.IOException|RuntimeException failure){throw new IllegalStateException("Native reservation data was preserved; facility admission is stopped",failure);}
    }
    private static int integer(JsonObject object,String key){
        var value=object.get(key);
        if(value==null||!value.isJsonPrimitive()||!value.getAsJsonPrimitive().isNumber())throw new IllegalStateException("Invalid native reservation integer");
        try{return value.getAsBigDecimal().intValueExact();}
        catch(ArithmeticException failure){throw new IllegalStateException("Non-integral native reservation geometry",failure);}
    }
}
