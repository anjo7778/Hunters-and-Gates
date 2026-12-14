package com.huntersandgates.test;

import com.google.gson.JsonObject;
import com.huntersandgates.worldgen.WorldCityServer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import me.daddychurchill.CityWorld.worldgen.CitySites;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;

/** Test-only observation around the original native shaping call. Never writes
 * terrain, substitutes heights, alters a target grade or calls shaping itself. */
public final class NativeGeographicGradeProof {
    private static final String NAME="actual_original_native_core_and_apron_shaping";
    private static final Map<Object,NativeGeographicGradeProof> ACTIVE=new IdentityHashMap<>();
    private final Object generator;
    private final List<Target> targets;
    private volatile String observationFailure;
    private record Target(int x,int z,String zone,int country,int city,int grade) {
        ChunkPos chunk(){return new ChunkPos(x,z);}
    }
    private record Phase(Target target,int[] before,int[] shaped){}
    private final Map<Long,Phase> phases=new HashMap<>();
    private record ReadState(String status,int[] heightmap,int[] physicalTop){}
    private record Capture(ReadState before,ReadState after){}
    private final Map<Long,Capture> captures=new HashMap<>();
    private NativeGeographicGradeProof(Object generator,List<Target> targets){this.generator=generator;this.targets=List.copyOf(targets);}
    static NativeGeographicGradeProof begin(ServerLevel level,JsonObject previous){
        var generator=(CityWorldChunkGenerator)level.getChunkSource().getGenerator();
        var targets=new ArrayList<Target>();
        var selection=new ArrayList<Map<String,Object>>();
        if(previous!=null){
            var saved=oldCheck(previous);
            for(var element:saved.getAsJsonArray("chunks")){
                var row=element.getAsJsonObject();var cp=row.getAsJsonArray("chunk");
                targets.add(new Target(cp.get(0).getAsInt(),cp.get(1).getAsInt(),row.get("zone").getAsString(),row.get("country").getAsInt(),row.get("city").getAsInt(),row.get("grade").getAsInt()));
            }
        }else{
            var sites=generator.getContext(level).citySites;
            var geometry=WorldCityServer.planFor(level).orElseThrow();var terrain=WorldCityServer.terrainFor(level).orElseThrow();
            var raw=com.huntersandgates.worldgen.provider.CityGenerationProviders.forWorld(level).orElseThrow().planning(level).orElseThrow().captureRawTerrain(level);
            int scenarios=0;int[] rawBudget={32};
            // Fixed bounded scenario search using native policy, before observing
            // any generated result. Never discard a failed captured column.
            for(var city:geometry.sites())if(terrain.admitted(city.countryId(),city.cityId())){
                if(++scenarios>16)break;
                var site=sites.siteAt(city.centerX(),city.centerZ());if(site==null)continue;
                var coreTrace=new SelectionTrace(city.countryId(),city.cityId(),"core",rawBudget[0]);selection.add(coreTrace.values);
                var core=pair(level,sites,site,city,true,raw,rawBudget,coreTrace);
                if(core.size()!=2)continue;
                var apronTrace=new SelectionTrace(city.countryId(),city.cityId(),"apron",rawBudget[0]);selection.add(apronTrace.values);
                var apron=pair(level,sites,site,city,false,raw,rawBudget,apronTrace);
                if(core.size()==2&&apron.size()==2){targets.addAll(core);targets.addAll(apron);break;}
            }
        }
        require(targets.size()==4&&targets.stream().map(t->t.chunk().toLong()).distinct().count()==4,"No complete bounded native core/apron scenario; selection="+new com.google.gson.Gson().toJson(selection));
        var proof=new NativeGeographicGradeProof(generator,targets);
        if(previous==null)synchronized(ACTIVE){require(ACTIVE.putIfAbsent(generator,proof)==null,"Native shaping observation already owned");}
        return proof;
    }
    /** Package-local diagnostic only: observes four original native NOISE calls
     * on detached chunks. It cannot publish full-world shaping acceptance. */
    static NativeGeographicGradeProof detachedDiagnostic(CityWorldChunkGenerator generator,CitySites sites,
            List<ChunkPos> core,List<ChunkPos> apron,int country,int city){
        require(core.size()==2&&apron.size()==2,"Diagnostic needs the same complete four native targets");
        var targets=new ArrayList<Target>();
        for(var list:List.of(core,apron))for(var cp:list){
            var site=sites.influencing(cp.x,cp.z);require(site!=null,"Missing original detached site");
            targets.add(new Target(cp.x,cp.z,list==core?"core":"apron",country,city,site.level()));
        }
        require(targets.stream().map(t->t.chunk().toLong()).distinct().count()==4,"Duplicate diagnostic chunks");
        var proof=new NativeGeographicGradeProof(generator,targets);
        synchronized(ACTIVE){require(ACTIVE.putIfAbsent(generator,proof)==null,"Diagnostic observer already owned");}
        return proof;
    }
    void preserveDetachedDiagnostic()throws java.io.IOException{
        synchronized(this){require(phases.size()==4&&captures.size()==4&&observationFailure==null,
                "Detached collection did not observe all four actual original calls: "+observationFailure);}
        preserveDiagnostic(false);
    }
    private static List<Target> pair(ServerLevel level,CitySites sites,CitySites.Site site,
            com.huntersandgates.worldgen.CitySitePlan.Site city,boolean core,
            com.huntersandgates.worldgen.provider.CityPlanningIntegration.HeightSource raw,int[] rawBudget,SelectionTrace trace){
        int cx=site.centreX()>>4,cz=site.centreZ()>>4;
        int[][] directions={{1,0},{0,1},{-1,0},{0,-1}};
        int first=core?1:Math.max(1,site.radius()/16-4),last=core?4:(site.reach()+15)/16;
        for(int ring=first;ring<=last;ring++)for(var direction:directions){
            int x=cx+direction[0]*ring,z=cz+direction[1]*ring;
            var result=new ArrayList<Target>();
            for(int n=0;n<2;n++){
                int px=x+direction[1]*n,pz=z+direction[0]*n;
                if(level.getChunkSource().getChunkNow(px,pz)!=null){trace.count("already_loaded");break;}
                if(!site.equals(sites.influencing(px,pz))){trace.count("different_native_owner");break;}
                if(sites.isCityChunk(px,pz)!=core){trace.count("different_native_zone");break;}
                boolean water=false;
                for(int dz=-1;dz<=1;dz++)for(int dx=-1;dx<=1;dx++)water|=sites.isChannelChunk(px+dx,pz+dz)||sites.isRiverChunk(px+dx,pz+dz);
                if(water){trace.count("native_water_neighbor");break;}
                if(core&&!city.containsChunk(px,pz)){trace.count("outside_original_city_box");break;}
                if(!core){
                    double near=Double.POSITIVE_INFINITY,far=Double.NEGATIVE_INFINITY;
                    for(int dx:new int[]{0,15})for(int dz:new int[]{0,15}){double edge=sites.edgeDistance(site,px*16+dx,pz*16+dz);near=Math.min(near,edge);far=Math.max(far,edge);}
                    if(near<7||far>96){trace.count("outside_apron_edge_envelope");break;}
                }
                result.add(new Target(px,pz,core?"core":"apron",city.countryId(),city.cityId(),site.level()));
            }
            if(result.size()==2){
                if(!core){
                    // Original native heights/functions choose a useful scenario;
                    // only the later actual before/after callback is evidence.
                    if(rawBudget[0]--<=0){trace.count("raw_budget_exhausted");return List.of();}
                    int[] witness=transitionWitness(sites,site,result);int px=witness[0],pz=witness[1];
                    int before=raw.firstFreeY(px,pz,Heightmap.Types.OCEAN_FLOOR_WG)-1;
                    int shaped=sites.groundAt(site,px,pz,before);
                    trace.raw.add(Map.of("x",px,"z",pz,"before",before,"native_shaped",shaped,"grade",site.level()));
                    if(shaped==before||shaped==site.level()){trace.count(shaped==before?"raw_witness_unchanged":"raw_witness_flat_grade");continue;}
                }
                trace.count("selected_pair");return result;
            }
        }
        return List.of();
    }
    /** Planning heuristic only, never a substitute for later actual 1,024-column captures. */
    private static int[] transitionWitness(CitySites sites,CitySites.Site site,List<Target> targets){
        // Pinned original CitySites uses APRON=6 and minimum taper=16.
        // Fourteen is the midpoint of that narrowest transition in its edge metric.
        double best=Double.POSITIVE_INFINITY;int bx=0,bz=0;
        for(var target:targets)for(int z=target.z()*16;z<target.z()*16+16;z++)for(int x=target.x()*16;x<target.x()*16+16;x++){
            double distance=Math.abs(sites.edgeDistance(site,x,z)-14.0);
            if(distance<best){best=distance;bx=x;bz=z;}
        }
        return new int[]{bx,bz};
    }
    /** Passive bounded counters; preserves original candidate/query order and budgets. */
    private static final class SelectionTrace {
        private final Map<String,Object> values=new LinkedHashMap<>();
        private final Map<String,Integer> counts=new TreeMap<>();
        private final List<Map<String,Integer>> raw=new ArrayList<>();
        private SelectionTrace(int country,int city,String zone,int budget){
            values.put("country",country);values.put("city",city);values.put("zone",zone);
            values.put("raw_budget_at_entry",budget);values.put("rejections_and_selection",counts);values.put("actual_raw_witness_columns",raw);
        }
        private void count(String key){counts.merge(key,1,Integer::sum);}
    }
    public static Object before(Object generator,ChunkAccess chunk,CitySites.Site site){
        NativeGeographicGradeProof proof;synchronized(ACTIVE){proof=ACTIVE.get(generator);}
        if(proof==null)return null;
        synchronized(proof){
            var target=proof.targets.stream().filter(t->t.chunk().equals(chunk.getPos())).findFirst().orElse(null);
            if(target==null)return null;
            try{require(target.grade()==site.level(),"Native shaping changed the reserved original grade");
                boolean present=chunk.hasPrimedHeightmap(Heightmap.Types.OCEAN_FLOOR_WG);
                int[] before=heights(chunk);
                var raw=new ReadState(chunk.getPersistedStatus().toString(),before,physicalHeights(chunk));
                proof.describe(chunk,"before",present,raw);
                return new Ticket(proof,target,before,raw);}
            catch(RuntimeException failure){proof.observationFailure=failure.toString();return null;}
        }
    }
    private record Ticket(NativeGeographicGradeProof proof,Target target,int[] before,ReadState read){}
    public static void after(Object token,ChunkAccess chunk){
        if(!(token instanceof Ticket ticket))return;
        synchronized(ticket.proof()){
            try{
                boolean present=chunk.hasPrimedHeightmap(Heightmap.Types.OCEAN_FLOOR_WG);
                var phase=new Phase(ticket.target(),ticket.before(),heights(chunk));
                require(ticket.proof().phases.putIfAbsent(chunk.getPos().toLong(),phase)==null,"Repeated original shaping cannot certify first generation");
                var capture=new Capture(ticket.read(),new ReadState(chunk.getPersistedStatus().toString(),phase.shaped(),physicalHeights(chunk)));
                ticket.proof().captures.put(chunk.getPos().toLong(),capture);
                ticket.proof().preserveOneDiagnostic(ticket.target(),capture);
                ticket.proof().describe(chunk,"after",present,capture.after());
            }catch(RuntimeException failure){ticket.proof().observationFailure=failure.toString();}
        }
    }
    private int emitted;
    private void describe(ChunkAccess chunk,String phase,boolean present,ReadState read){
        if(emitted>=8)return;
        emitted++;
        var summary=GradeColumnSummary.describe(phase,chunk.getPos().x,chunk.getPos().z,chunk.getMinBuildHeight(),
                present,read.status(),read.heightmap(),read.physicalTop());
        summary.put("source",System.getProperty("huntersgates.cityProviderNativeSource","local"));
        com.mojang.logging.LogUtils.getLogger().info("HG_GEO_COLUMNS {}",new com.google.gson.Gson().toJson(summary));
    }
    private static int[] heights(ChunkAccess chunk){
        int[] result=new int[256];for(int z=0;z<16;z++)for(int x=0;x<16;x++)result[z*16+x]=chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG,x,z);return result;
    }
    /** Passive reads of the same four already-owned native chunks, not raw
     * terrain queries, heightmap priming, generation or admission evidence. */
    private static int[] physicalHeights(ChunkAccess chunk){
        int[] result=new int[256];Arrays.fill(result,chunk.getMinBuildHeight()-1);
        var at=new BlockPos.MutableBlockPos();var predicate=Heightmap.Types.OCEAN_FLOOR_WG.isOpaque();
        for(int z=0;z<16;z++)for(int x=0;x<16;x++)for(int y=chunk.getMaxBuildHeight()-1;y>=chunk.getMinBuildHeight();y--){
            if(predicate.test(chunk.getBlockState(at.set(chunk.getPos().getMinBlockX()+x,y,chunk.getPos().getMinBlockZ()+z)))){result[z*16+x]=y;break;}
        }
        return result;
    }
    private void preserveOneDiagnostic(Target target,Capture capture){
        var path=net.neoforged.fml.loading.FMLPaths.GAMEDIR.get().resolve("native-geographic-shaping-capture-"+target.x()+"-"+target.z()+"-diagnostic.json");
        var data=Map.of("scope","PASSIVE_NATIVE_CALL_DIAGNOSTIC_ONLY_NO_ADMISSION",
                "source",System.getProperty("huntersgates.cityProviderNativeSource","local"),"target",target,"capture",capture);
        try{java.nio.file.Files.writeString(path,new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(data),
                java.nio.charset.StandardCharsets.UTF_8,java.nio.file.StandardOpenOption.CREATE_NEW);}
        catch(java.io.IOException failure){throw new java.io.UncheckedIOException(failure);}
    }
    private void preserveDiagnostic(boolean reopen)throws java.io.IOException{
        var rows=new ArrayList<Map<String,Object>>();
        synchronized(this){for(var target:targets){var row=new LinkedHashMap<String,Object>();row.put("target",target);row.put("capture",captures.get(target.chunk().toLong()));rows.add(row);}}
        var diagnostic=Map.of("scope","PASSIVE_FOUR_CHUNK_DIAGNOSTIC_ONLY_NO_ADMISSION",
                "source",System.getProperty("huntersgates.cityProviderNativeSource","local"),
                "reopen",reopen,"captures",rows);
        var path=net.neoforged.fml.loading.FMLPaths.GAMEDIR.get().resolve("native-geographic-shaping-"+(reopen?"reopen":"fresh")+"-diagnostic.json");
        java.nio.file.Files.writeString(path,new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(diagnostic),
                java.nio.charset.StandardCharsets.UTF_8,java.nio.file.StandardOpenOption.CREATE_NEW);
    }
    List<ChunkPos> chunks(){return targets.stream().map(Target::chunk).toList();}
    Map<String,Object> observe(ServerLevel level,JsonObject previous)throws Exception{
        preserveDiagnostic(previous!=null);
        require(observationFailure==null,"Passive native shaping observation failed: "+observationFailure);
        var result=new ArrayList<Map<String,Object>>();int changed=0,transition=0;
        var nativeSites=((CityWorldChunkGenerator)generator).getContext(level).citySites;
        for(var target:targets){
            var actual=nativeSites.influencing(target.x(),target.z());
            require(actual!=null&&actual.level()==target.grade(),"Observed native grade changed across construction/reopen");
            Phase phase;
            Capture physical=null;
            if(previous==null){
                synchronized(this){
                    phase=phases.get(target.chunk().toLong());
                    physical=captures.get(target.chunk().toLong());
                }
                require(phase!=null&&physical!=null,"Selected native chunk lacks the original shaping call and independent physical capture: "+target.chunk());
                require(physical.before().physicalTop().length==256&&physical.after().physicalTop().length==256,
                        "Incomplete independent physical column capture: "+target.chunk());
            }
            else{
                var old=oldCheck(previous).getAsJsonArray("chunks").asList().stream().map(e->e.getAsJsonObject()).filter(r->r.getAsJsonArray("chunk").get(0).getAsInt()==target.x()&&r.getAsJsonArray("chunk").get(1).getAsInt()==target.z()).findFirst().orElseThrow();
                int[] before=new com.google.gson.Gson().fromJson(old.get("before"),int[].class),shaped=new com.google.gson.Gson().fromJson(old.get("shaped"),int[].class);phase=new Phase(target,before,shaped);
            }
            require(phase.before().length==256&&phase.shaped().length==256,"Incomplete original native shaping columns");
            for(int i=0;i<256;i++){
                int before=phase.before()[i],after=phase.shaped()[i];
                String location=" target="+target+" column="+i+" world="+(target.x()*16+i%16)+","+(target.z()*16+i/16);
                String evidence=" before="+before+" after="+after+" grade="+target.grade();
                if(physical!=null){
                    int rawPhysical=physical.before().physicalTop()[i],shapedPhysical=physical.after().physicalTop()[i];
                    evidence+=" physical_before="+rawPhysical+" physical_after="+shapedPhysical
                            +" before_status="+physical.before().status()+" after_status="+physical.after().status();
                    // The original generator itself consumes the native heightmap. A mismatch is
                    // a native integration defect, not permission to substitute scanned heights.
                    require(rawPhysical==before&&shapedPhysical==after,
                            "Native shaping heightmap disagrees with the independent physical column:"+location+evidence);
                }
                require(before>=level.getMinBuildHeight()&&before<level.getMaxBuildHeight()&&after>=Math.min(before,target.grade())&&after<=Math.max(before,target.grade()),
                        "Native shaping escaped the original raw-to-grade cut/fill envelope:"+location+evidence);
                if(target.zone().equals("core"))require(after==target.grade(),"Original core failed to reach its actual native grade");
                if(before!=after)changed++;
                if(target.zone().equals("apron")&&after!=before&&after!=target.grade())transition++;
            }
            // These exact targets already completed the normal FULL generation loop.
            // A naturally unloaded target is read back through the same native
            // chunk owner, just like the complete original building observer.
            var chunk=level.getChunk(target.x(),target.z());
            require(chunk.hasData(com.huntersandgates.city.infrastructure.InfrastructureServer.GENERATION_PROOF)
                    &&"committed".equals(chunk.getData(com.huntersandgates.city.infrastructure.InfrastructureServer.GENERATION_PROOF)),"Observed terrain target lacks its original committed FULL generation");
            var digest=MessageDigest.getInstance("SHA-256");var encoded=new IdentityHashMap<net.minecraft.world.level.block.state.BlockState,byte[]>();
            for(int y=level.getMinBuildHeight();y<level.getMaxBuildHeight();y++)for(int z=0;z<16;z++)for(int x=0;x<16;x++){
                var state=chunk.getBlockState(new BlockPos(target.x()*16+x,y,target.z()*16+z));digest.update(encoded.computeIfAbsent(state,s->(s.toString()+"\n").getBytes(StandardCharsets.UTF_8)));
            }
            var row=new LinkedHashMap<String,Object>();row.put("chunk",List.of(target.x(),target.z()));row.put("zone",target.zone());row.put("country",target.country());row.put("city",target.city());row.put("grade",target.grade());
            row.put("before",phase.before());row.put("shaped",phase.shaped());row.put("final_block_sha256",HexFormat.of().formatHex(digest.digest()));result.add(Collections.unmodifiableMap(row));
        }
        require(observationFailure==null,"Original native shaping unexpectedly repeated while observing FULL chunks: "+observationFailure);
        require(changed>0&&transition>0,"Scenario lacks an actual native cut/fill and intermediate apron transition");
        return Map.of("name",NAME,"scope","four_original_native_chunks_only","columns",1024,"min_y",level.getMinBuildHeight(),"max_y_exclusive",level.getMaxBuildHeight(),"inspected_blocks",1024L*level.getHeight(),"changed_columns",changed,"intermediate_apron_columns",transition,"chunks",List.copyOf(result));
    }
    void close(){synchronized(ACTIVE){ACTIVE.remove(generator,this);}}
    private static JsonObject oldCheck(JsonObject previous){
        var matches=previous.getAsJsonArray("checks").asList().stream().map(e->e.getAsJsonObject()).filter(r->NAME.equals(r.get("name").getAsString())).toList();require(matches.size()==1,"Missing unique original shaping observation");return matches.getFirst();
    }
    private static void require(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
}
