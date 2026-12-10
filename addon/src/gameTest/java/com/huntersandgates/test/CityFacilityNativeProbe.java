package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.worldgen.provider.CityFacilityReservation;
import com.huntersandgates.worldgen.provider.CityGenerationProvider;
import com.huntersandgates.worldgen.provider.CityGenerationProvider.FacilityAdmission;
import com.huntersandgates.worldgen.provider.CityGenerationProviders;
import com.huntersandgates.worldgen.provider.CityProviderServer;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Fresh native world fixture. Never attaches itself to a player save or declares a functional airport. */
@EventBusSubscriber(modid=HuntersGatesTestMod.MOD_ID,value=Dist.DEDICATED_SERVER)
public final class CityFacilityNativeProbe {
    private static final List<Map<String,Object>> CHECKS=new ArrayList<>();
    private static ServerLevel level;private static CityGenerationProvider provider;
    private static CityFacilityReservation request;private static Throwable failure;
    private static long began;private static int phase;private static boolean finished;
    private static byte[] reservedBytes;
    private static final boolean REOPEN=Boolean.getBoolean("huntersgates.cityFacilityReopen");
    private static String originalFileHash,initialConfiguration,preparationBinding;
    private CityFacilityNativeProbe(){}
    private static void require(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
    private static java.nio.file.Path file(){return level.getServer().getWorldPath(LevelResource.ROOT).resolve("data/cityworld_sites.json");}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void preparing(LevelEvent.Load event){
        if(event.getLevel() instanceof ServerLevel candidate)prepareBeforeAdmission(candidate);
    }
    /** Called by the test-only admission-entry observation, before any country
     * listener can freeze its provider binding. Event priority ties are not a
     * native reservation lifecycle. The real admission owner remains unchanged. */
    public static void prepareBeforeAdmission(ServerLevel candidate){
        if(!Boolean.getBoolean("huntersgates.cityFacilityNative")||!Level.OVERWORLD.equals(candidate.dimension()))return;
        if(level!=null){
            if(level!=candidate)failure=new IllegalStateException("Facility fixture cannot adopt another level");
            return;
        }
        level=candidate;began=System.nanoTime();
        preparationBinding=CityProviderServer.bindingFor(level).map(b->b.configurationHash()).orElse("unbound");
        try{
            require(preparationBinding.equals("unbound"),"Native facility preparation must precede canonical provider admission");
            require(level.getServer().isDedicatedServer()&&Files.isRegularFile(FMLPaths.GAMEDIR.get().resolve("city-provider-native.marker")),"An isolated fresh dedicated fixture is required");
            provider=CityGenerationProviders.forWorld(level).orElseThrow();
            if(REOPEN){
                require(((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).isInitialized(),"Reopen must load a previously initialized real level.dat");
                var previous=com.google.gson.JsonParser.parseString(Files.readString(FMLPaths.GAMEDIR.get().resolve("city-facility-native-result.json"))).getAsJsonObject();
                require(previous.get("status").getAsString().equals("passed")&&previous.get("source").getAsString().equals(System.getProperty("huntersgates.cityProviderNativeSource","local")),"Reopen requires source-matched successful original evidence");
                var geometry=previous.getAsJsonObject("request");
                request=new CityFacilityReservation(geometry.get("facility").getAsString(),geometry.get("min_x").getAsInt(),geometry.get("min_z").getAsInt(),geometry.get("max_x").getAsInt(),geometry.get("max_z").getAsInt(),geometry.get("ground_y").getAsInt(),geometry.get("clear_top_y").getAsInt(),geometry.get("clearance").getAsInt());
                originalFileHash=previous.get("native_sites_sha256").getAsString();
                require(sha(Files.readAllBytes(file())).equals(originalFileHash),"Disk-backed native reservation changed across actual server replacement");
                require(provider.reserveFacility(level,request)==FacilityAdmission.ALREADY_RESERVED,"Reopen may verify the original native reservation but cannot create another");
                reservedBytes=Files.readAllBytes(file());
                initialConfiguration=previous.get("configuration").getAsString();
                CHECKS.add(Map.of("name","native_reservation_survives_real_server_reopen","native_sites_sha256",originalFileHash));
                return;
            }
            require(!Files.exists(file()),"The foreign-metadata fixture requires a genuinely fresh reservation file");
            Files.createDirectories(file().getParent());
            // Existing metadata fixture only: no foreign-world entity or physical camp is claimed.
            Files.writeString(file(),"{\"minecraft:the_end\":[{\"x\":1000000,\"z\":-1000000,\"radius\":1,\"ground\":300,\"margin\":2,\"paved\":false}]}");
            // Fixed bounded candidate set; the original vault-preservation veto is honored.
            int vetoes=0;
            for(int i=0;i<4;i++){
                int x=4096+i*1024,z=4096+i*1536;
                var kind=FacilityKind.AIRPORT;var box=new InfrastructurePlan.Footprint(x,z,x+kind.width()-1,z+kind.depth()-1);
                var facility=new InfrastructurePlan.Facility("f/0/0/airport/0",new SiteKey(0,0),kind,box,71,Direction.NORTH,
                        InfrastructurePlan.TEMPLATE_POLICY,InfrastructurePlan.rooms(kind,box,71));
                var proposed=CityFacilityReservation.of(facility);
                var admission=provider.reserveFacility(level,proposed);
                if(admission==FacilityAdmission.NATIVE_VETO){vetoes++;continue;}
                require(admission==FacilityAdmission.RESERVED,"Fresh native reservation was denied: "+admission);
                request=proposed;break;
            }
            require(request!=null,"All bounded airport candidates met actual native reservation vetoes");
            var envelope=request.envelope(8,2);int reach=envelope.radius()+envelope.margin();
            int planned=0;
            for(int z=envelope.centerZ()-reach;z<=envelope.centerZ()+reach;z++)for(int x=envelope.centerX()-reach;x<=envelope.centerX()+reach;x++){
                require(!level.hasChunk(x,z),"Reservation planning must not generate a chunk");planned++;
            }
            reservedBytes=Files.readAllBytes(file());originalFileHash=sha(reservedBytes);
            var foreign=com.google.gson.JsonParser.parseString(new String(reservedBytes,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("minecraft:the_end");
            require(foreign.size()==1&&foreign.get(0).getAsJsonObject().get("ground").getAsInt()==300
                    &&foreign.get(0).getAsJsonObject().get("x").getAsInt()==1000000,"The original foreign dimension metadata was lost or clamped to HG facility limits");
            CHECKS.add(Map.of("name","native_foreign_dimension_metadata_preserved"));
            CHECKS.add(Map.of("name","fresh_native_facility_reserved_before_generation","facility",request.facility(),"center",List.of(envelope.centerX(),envelope.centerZ()),"radius",envelope.radius(),"ground_y",request.groundY(),"clear_top_y",request.clearTopY(),"clearance",request.clearance(),"cold_chunks",planned,"native_vetoes",vetoes));
            require(provider.reserveFacility(level,request)==FacilityAdmission.ALREADY_RESERVED,"Repeated native admission must be idempotent");
            require(java.util.Arrays.equals(reservedBytes,Files.readAllBytes(file())),"Idempotent admission rewrote native data");
            CHECKS.add(Map.of("name","duplicate_reservation_preserves_native_file"));
            var overlap=new CityFacilityReservation("f/0/0/hospital/0",request.minX(),request.minZ(),request.minX()+31,request.minZ()+47,75,98,0);
            require(provider.reserveFacility(level,overlap)==FacilityAdmission.OVERLAP,"A conflicting facility must preserve the first native reservation");
            require(java.util.Arrays.equals(reservedBytes,Files.readAllBytes(file())),"Overlap denial changed the first reservation");
            CHECKS.add(Map.of("name","conflicting_facility_preserves_prior_reservation"));
            String original=provider.configurationHash(level);
            try{
                Files.writeString(file(),"{broken native metadata");
                boolean refused=false;
                try{provider.reserveFacility(level,request);}catch(IllegalStateException expected){refused=true;}
                require(refused&&Files.readString(file()).equals("{broken native metadata"),"Unreadable native data must be preserved without fallback or replacement");
            }finally{Files.write(file(),reservedBytes);}
            require(provider.configurationHash(level).equals(original),"Restored original reservation identity changed");
            CHECKS.add(Map.of("name","malformed_native_reservation_file_is_preserved"));
        }catch(Throwable error){failure=error;}
    }
    @SubscribeEvent public static void started(ServerStartedEvent event){
        if(!Boolean.getBoolean("huntersgates.cityFacilityNative"))return;
        if(failure!=null){finish(event.getServer(),failure);return;}
        try{
            require(level!=null&&request!=null,"The fresh reservation event never ran");
            var binding=CityProviderServer.bindingFor(level).orElseThrow();
            require(binding.configurationHash().equals(provider.configurationHash(level)),"The saved provider did not capture native facility reservation policy");
            if(REOPEN){
                require(binding.configurationHash().equals(initialConfiguration),"Provider binding changed across real disk reopen");
                CHECKS.add(Map.of("name","provider_binding_survives_real_server_reopen","configuration",binding.configurationHash()));
                phase=1;report("running",null);return;
            }
            initialConfiguration=binding.configurationHash();
            require(!InfrastructureServer.isReady(level,request.facility())&&InfrastructureServer.facility(level,request.facility()).isEmpty(),"A metadata reservation must not mint facility ownership or construction completion");
            CHECKS.add(Map.of("name","reservation_is_not_facility_completion","configuration",binding.configurationHash()));
            var late=new CityFacilityReservation("f/0/0/hospital/1",40_000,40_000,40_031,40_047,71,98,0);
            require(provider.reserveFacility(level,late)==FacilityAdmission.NOT_FRESH,"An initialized world must not receive a new reservation");
            require(java.util.Arrays.equals(reservedBytes,Files.readAllBytes(file())),"Late-world denial changed the original file");
            CHECKS.add(Map.of("name","initialized_world_cannot_acquire_new_native_reservation"));
            phase=1;report("running",null);
        }catch(Throwable error){finish(event.getServer(),error);}
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        if(phase!=1||finished||event.getServer()!=level.getServer())return;
        try{
            require(System.nanoTime()-began<180_000_000_000L,"Native reservation proof exceeded 180 seconds");
            int samples=0,clear=0,nonAir=0;var chunks=new java.util.HashSet<Long>();
            int[] xs={request.minX()-request.clearance(),(request.minX()+request.maxX())/2,request.maxX()+request.clearance()};
            int[] zs={request.minZ()-request.clearance(),(request.minZ()+request.maxZ())/2,request.maxZ()+request.clearance()};
            for(int z:zs)for(int x:xs){
                var chunk=level.getChunk(x>>4,z>>4,ChunkStatus.FULL,true);chunks.add(chunk.getPos().toLong());
                var floor=new BlockPos(x,request.groundY(),z);var state=chunk.getBlockState(floor);
                require(state.isSolidRender(chunk,floor)&&state.getFluidState().isEmpty(),"Reserved native ground was not actually built at its exact grade: "+floor+" = "+state);
                for(int y=request.groundY()+1;y<=request.clearTopY();y++){
                    var at=new BlockPos(x,y,z);var block=chunk.getBlockState(at);
                    require(block.getCollisionShape(chunk,at).isEmpty()&&block.getFluidState().isEmpty(),"Native collision/fluid obstructs the reserved construction space: "+at+" = "+block);
                    if(!block.isAir())nonAir++;clear++;
                }
                samples++;
            }
            CHECKS.add(Map.of("name","native_generated_facility_ground_and_collision_clearance","actual_full_chunks",chunks.size(),"sampled_columns",samples,"clear_blocks",clear,"noncolliding_nonair_blocks",nonAir,"ground_y",request.groundY(),"clear_top_y",request.clearTopY()));
            // A real obstruction must still fail the exact same native shape predicate.
            var obstruction=new BlockPos(xs[1],request.groundY()+3,zs[1]);var prior=level.getBlockState(obstruction);
            require(prior.isAir(),"Controlled obstruction position must be actual air");
            try{
                require(level.setBlockAndUpdate(obstruction,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()),"Actual native obstruction placement failed");
                var blocked=level.getBlockState(obstruction);
                require(!blocked.getCollisionShape(level,obstruction).isEmpty(),"A real solid obstacle must not pass reservation collision clearance");
            }finally{level.setBlockAndUpdate(obstruction,prior);}
            require(level.getBlockState(obstruction).equals(prior),"The disposable obstruction must restore its exact previous native state");
            CHECKS.add(Map.of("name","actual_solid_obstruction_fails_collision_clearance"));
            require(java.util.Arrays.equals(reservedBytes,Files.readAllBytes(file())),"Physical generation changed the durable native reservation");
            finish(event.getServer(),null);
        }catch(Throwable error){finish(event.getServer(),error);}
    }
    private static void finish(MinecraftServer server,Throwable error){
        finished=true;report(error==null?"passed":"failed",error);server.halt(false);
    }
    private static String sha(byte[] data){
        try{return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(data));}
        catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
    private static void report(String status,Throwable error){
        try{
            var result=new java.util.LinkedHashMap<String,Object>();result.put("schema",1);result.put("status",status);
            result.put("scope","Native reservation component only; no functional airport, vehicle, ownership or service acceptance");
            result.put("source",System.getProperty("huntersgates.cityProviderNativeSource","local"));
            result.put("elapsed_ms",(System.nanoTime()-began)/1_000_000);result.put("checks",List.copyOf(CHECKS));
            result.put("mode",REOPEN?"reopen":"fresh");
            result.put("provider_binding_at_preparation",preparationBinding);
            if(level!=null)result.put("provider_binding_at_report",CityProviderServer.bindingFor(level).map(b->b.configurationHash()).orElse("unbound"));
            if(request!=null)result.put("request",Map.of("facility",request.facility(),"min_x",request.minX(),"min_z",request.minZ(),"max_x",request.maxX(),"max_z",request.maxZ(),"ground_y",request.groundY(),"clear_top_y",request.clearTopY(),"clearance",request.clearance()));
            if(originalFileHash!=null)result.put("native_sites_sha256",originalFileHash);
            if(initialConfiguration!=null)result.put("configuration",initialConfiguration);
            if(error!=null){result.put("error",error.toString());com.mojang.logging.LogUtils.getLogger().error("HG_NATIVE_FACILITY_FAILED",error);}
            else if(status.equals("passed"))com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_FACILITY_PASSED {} checks",CHECKS.size());
            Files.writeString(FMLPaths.GAMEDIR.get().resolve(REOPEN?"city-facility-reopen-result.json":"city-facility-native-result.json"),new GsonBuilder().setPrettyPrinting().create().toJson(result));
        }catch(java.io.IOException failure){throw new IllegalStateException("Cannot retain native facility proof",failure);}
    }
}
