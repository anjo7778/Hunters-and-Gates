package com.huntersandgates.test;

import com.huntersandgates.cityprovider.CityWorldTellusLifecycle;
import com.huntersandgates.test.mixin.NativeTellusRefinementStateAccess;
import com.mojang.serialization.JsonOps;
import com.yucareux.tellus.worldgen.EarthChunkGenerator;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;

/** Actual native jobs in supported deferred stress mode, never a production default or cold-performance claim. */
final class NativeTellusTerrainPair implements AutoCloseable {
    static final boolean ENABLED=Boolean.getBoolean("huntersgates.cityTellusDeferredProof");
    private final ServerLevel city,reference;
    private final EarthChunkGenerator cityOwner,referenceOwner;
    private final NativeTellusRefinementStateAccess cityState,referenceState;
    private final ChunkPos natural,road;
    private final List<BlockPos> samples=new ArrayList<>();
    private final Map<ChunkPos,Long> hospitalJobs=new LinkedHashMap<>();
    private final long cityToken,referenceToken,roadToken;
    private final String beforeCity,beforeReference;
    private boolean closed;
    private static void require(boolean ok,String text){if(!ok)throw new IllegalStateException(text);}
    private NativeTellusTerrainPair(ServerLevel city,ServerLevel reference,EarthChunkGenerator cityOwner,
            EarthChunkGenerator referenceOwner,ChunkPos natural,ChunkPos road,com.google.gson.JsonObject previous){
        boolean reopen=previous!=null;
        this.city=city;this.reference=reference;this.cityOwner=cityOwner;this.referenceOwner=referenceOwner;
        this.cityState=(NativeTellusRefinementStateAccess)(Object)cityOwner;this.referenceState=(NativeTellusRefinementStateAccess)(Object)referenceOwner;
        this.natural=natural;this.road=road;
        require(!city.getForcedChunks().contains(natural.toLong())&&!city.getForcedChunks().contains(road.toLong())
                &&!reference.getForcedChunks().contains(natural.toLong()),"The isolated test cannot adopt another owner's forced chunk");
        try{
        city.setChunkForced(natural.x,natural.z,true);reference.setChunkForced(natural.x,natural.z,true);
        city.setChunkForced(road.x,road.z,true);
        city.getChunk(natural.x,natural.z);reference.getChunk(natural.x,natural.z);
        require(!CityWorldTellusLifecycle.protectedChunk(city,cityOwner,natural),"The real wilderness sample must be outside all existing city/infrastructure reservations");
        require(CityWorldTellusLifecycle.protectedChunk(city,cityOwner,road),"The real original asphalt chunk must retain its existing construction ownership");
        if(reopen){cityToken=referenceToken=roadToken=0;}
        else {
            cityToken=token(cityState,natural);referenceToken=token(referenceState,natural);roadToken=token(cityState,road);
            require(cityState.hg$nativeRefinementPending(natural)&&referenceState.hg$nativeRefinementPending(natural)
                    &&cityState.hg$nativeRefinementPending(road),"All three observed chunks need genuine native queued jobs before any server callback");
        }
        // Reopen compares the immutable actually observed positions. Re-querying raw terrain
        // heights can select other blocks after asynchronous native input caches settle.
        if(reopen){
            for(var row:terrainCheck(previous).getAsJsonArray("samples")){
                var at=row.getAsJsonArray();require(at.size()==3,"Invalid original native sample coordinate");
                var pos=new BlockPos(at.get(0).getAsInt(),at.get(1).getAsInt(),at.get(2).getAsInt());
                require(new ChunkPos(pos).equals(natural)&&pos.getY()>=city.getMinBuildHeight()+2&&pos.getY()<city.getMaxBuildHeight()-1,
                        "Original native sample must remain in the same FULL chunk and build bounds");samples.add(pos);
            }
            require(samples.size()==16&&new HashSet<>(samples).size()==16,"Original actual native sample set is incomplete");
        }else for(int z=2;z<16;z+=4)for(int x=2;x<16;x+=4){
            int worldX=natural.getMinBlockX()+x,worldZ=natural.getMinBlockZ()+z;
            int y=referenceOwner.getBaseHeight(worldX,worldZ,Heightmap.Types.OCEAN_FLOOR_WG,reference,reference.getChunkSource().randomState())-1;
            require(y>=reference.getMinBuildHeight()+2&&y<reference.getMaxBuildHeight()-1,"Native reference support column outside supported build bounds");
            samples.add(new BlockPos(worldX,y,worldZ));
        }
        beforeCity=hash(city);beforeReference=hash(reference);
        NativeTellusDeferredObservation.begin(city,cityOwner);NativeTellusDeferredObservation.begin(reference,referenceOwner);
        }catch(Throwable failure){close();throw failure;}
    }
    static NativeTellusTerrainPair begin(ServerLevel city,BlockPos actualRoad,com.google.gson.JsonObject previous){
        require(ENABLED&&Boolean.getBoolean("tellus.chunkgen.memoryOnlyTerrainCriticalPath")
                &&Boolean.getBoolean("tellus.chunkgen.deferTerrainRefinement"),"The explicit supported deferred stress profile must be selected before native class loading");
        var wrapper=(me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator)city.getChunkSource().getGenerator();
        var cityOwner=(EarthChunkGenerator)wrapper.terrainDelegate().orElseThrow();
        var key=ResourceKey.create(Registries.DIMENSION,ResourceLocation.fromNamespaceAndPath("huntersgates","city_tellus_reference"));
        var reference=city.getServer().getLevel(key);require(reference!=null,"Actual unwrapped Tellus reference dimension was not loaded by Minecraft");
        require(reference.getChunkSource().getGenerator() instanceof EarthChunkGenerator,"Reference must use the original native generator directly");
        var original=(EarthChunkGenerator)reference.getChunkSource().getGenerator();
        var ops=city.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        require(ChunkGenerator.CODEC.encodeStart(ops,cityOwner).getOrThrow().equals(ChunkGenerator.CODEC.encodeStart(ops,original).getOrThrow()),
                "Actual wrapped and unwrapped Tellus generators must have identical native configuration");
        require(CityWorldTellusLifecycle.nativeOwner(city,wrapper)==cityOwner
                &&CityWorldTellusLifecycle.nativeOwner(reference,original)==original,"Existing native callback lookup must preserve each actual terrain owner");
        ChunkPos natural=null;
        if(previous!=null){
            var check=terrainCheck(previous);var pos=check.getAsJsonArray("chunk");natural=new ChunkPos(pos.get(0).getAsInt(),pos.get(1).getAsInt());
        }else{
            var spawn=new ChunkPos(city.getSharedSpawnPos());
            int[] directions={1,0,-1,0,1};
            for(int radius=40;radius<=160&&natural==null;radius+=20)for(int i=0;i<4&&natural==null;i++){
                var candidate=new ChunkPos(spawn.x+directions[i]*radius,spawn.z+directions[i+1]*radius);
                if(!CityWorldTellusLifecycle.protectedChunk(city,cityOwner,candidate))natural=candidate;
            }
        }
        require(natural!=null,"No actual unreserved native wilderness chunk within the bounded survey");
        return new NativeTellusTerrainPair(city,reference,cityOwner,original,natural,new ChunkPos(actualRoad),previous);
    }
    private static long token(NativeTellusRefinementStateAccess owner,ChunkPos pos){
        Long value=owner.hg$nativeRefinementStamps().get(pos.toLong());
        require(value!=null&&value>0,"Expected a real native generation token for "+pos);return value;
    }
    void observeHospitalChunk(ChunkPos pos,boolean reopen){
        if(reopen)return;
        require(CityWorldTellusLifecycle.protectedChunk(city,cityOwner,pos),"The original hospital must retain its canonical reservation");
        require(cityState.hg$nativeRefinementPending(pos),"A freshly generated hospital chunk must have its genuine deferred job before callback retirement");
        hospitalJobs.put(pos,token(cityState,pos));
    }
    private final Map<ChunkPos,Long> additionalProtectedJobs=new LinkedHashMap<>();
    void observeAdditionalProtectedChunk(ChunkPos pos,boolean reopen){
        if(reopen)return;
        require(CityWorldTellusLifecycle.protectedChunk(city,cityOwner,pos),"The original complete building/crossing must retain its canonical reservation");
        if(cityState.hg$nativeRefinementPending(pos))additionalProtectedJobs.put(pos,token(cityState,pos));
    }
    boolean ready(){return hospitalJobs.entrySet().stream().allMatch(e->retired(cityState,e.getKey(),e.getValue()))
            &&additionalProtectedJobs.entrySet().stream().allMatch(e->retired(cityState,e.getKey(),e.getValue()))
            &&retired(cityState,natural,cityToken)&&retired(referenceState,natural,referenceToken)
            &&retired(cityState,road,roadToken);}
    private static boolean retired(NativeTellusRefinementStateAccess owner,ChunkPos pos,long stamp){
        Long current=owner.hg$nativeRefinementStamps().get(pos.toLong());
        require(current==null||current==stamp,"Unexpected regeneration cannot certify the observed original job");
        return !owner.hg$nativeRefinementPending(pos)&&current==null;
    }
    Map<String,Object> verify(com.google.gson.JsonObject previous){
        require(ready(),"Actual native jobs have not all retired");
        String actual=hash(city),expected=hash(reference);
        require(actual.equals(expected),"Actual wilderness support blocks differ from the same-settings unwrapped Tellus reference: "+actual+" versus "+expected);
        var cityTicks=NativeTellusDeferredObservation.snapshot(city);var referenceTicks=NativeTellusDeferredObservation.snapshot(reference);
        for(var sample:List.of(cityTicks,referenceTicks))require((int)sample.get("calls")>=2&&(int)sample.get("duplicates")==0
                &&(int)sample.get("wrong_owner")==0,"The original native terrain callback must run with its exact owner at most once per real server tick");
        if(previous!=null){var old=terrainCheck(previous);require(old.get("support_sha256").getAsString().equals(actual),"Actual refined support blocks changed at the original positions across native save/new-server reopen: "+actual+" versus "+old.get("support_sha256").getAsString());}
        var out=new LinkedHashMap<String,Object>();out.put("name","original_native_deferred_terrain_completed_and_owned_blocks_preserved");
        out.put("profile","supported_native_deferred_stress_only");out.put("policy",CityWorldTellusLifecycle.POLICY);
        out.put("chunk",List.of(natural.x,natural.z));out.put("road_chunk",List.of(road.x,road.z));
        out.put("samples",samples.stream().map(p->List.of(p.getX(),p.getY(),p.getZ())).toList());out.put("support_blocks",samples.size()*3);
        out.put("support_sha256",actual);out.put("reference_sha256",expected);out.put("before_city_sha256",beforeCity);out.put("before_reference_sha256",beforeReference);
        out.put("original_city_token",cityToken);out.put("original_reference_token",referenceToken);out.put("original_protected_road_token",roadToken);
        out.put("protected_hospital_jobs",hospitalJobs.size());if(!additionalProtectedJobs.isEmpty())out.put("additional_protected_jobs",additionalProtectedJobs.size());out.put("pending_jobs_retired",true);out.put("tokens_retired",true);out.put("same_native_configuration",true);
        out.put("city_callback",cityTicks);out.put("reference_callback",referenceTicks);out.put("actual_save_reopen",previous!=null);
        return out;
    }
    private String hash(ServerLevel level){
        try{
            var digest=java.security.MessageDigest.getInstance("SHA-256");
            for(var pos:samples)for(int below=0;below<=2;below++){
                var at=pos.below(below);digest.update((at.toShortString()+" "+level.getBlockState(at)+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
            return java.util.HexFormat.of().formatHex(digest.digest());
        }catch(java.security.NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}
    }
    private static com.google.gson.JsonObject terrainCheck(com.google.gson.JsonObject receipt){
        for(var check:receipt.getAsJsonArray("checks"))if(check.getAsJsonObject().get("name").getAsString().equals("original_native_deferred_terrain_completed_and_owned_blocks_preserved"))return check.getAsJsonObject();
        throw new IllegalStateException("No original native terrain check in the source-matched fresh receipt");
    }
    @Override public void close(){
        if(closed)return;closed=true;NativeTellusDeferredObservation.close(city);NativeTellusDeferredObservation.close(reference);
        city.setChunkForced(natural.x,natural.z,false);reference.setChunkForced(natural.x,natural.z,false);city.setChunkForced(road.x,road.z,false);
    }
}
