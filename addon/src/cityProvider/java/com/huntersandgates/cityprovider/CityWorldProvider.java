package com.huntersandgates.cityprovider;

import com.huntersandgates.worldgen.provider.CityGenerationProvider;
import com.huntersandgates.worldgen.provider.CityGenerationProviders;
import com.mojang.serialization.JsonOps;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.api.CityWorldAPI;
import me.daddychurchill.CityWorld.api.LotInfo;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
import me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.neoforged.fml.common.Mod;

/** Interoperability via the pinned public native API; no copied generator or competing ownership. */
@Mod("huntersgates_city_provider")
public final class CityWorldProvider implements CityGenerationProvider {
    public interface PlanningAdapter {
        Optional<com.huntersandgates.worldgen.provider.CityPlanningIntegration> forWorld(ServerLevel level);
    }
    public interface CreationAdapter{Optional<CityGenerationProvider.CreationSelection> forGenerator(ChunkGenerator generator);}
    private static volatile CreationAdapter creationAdapter;
    public static synchronized void installCreationAdapter(CreationAdapter adapter){
        if(adapter==null||creationAdapter!=null)throw new IllegalStateException("Native city creation adapter cannot be replaced");
        creationAdapter=adapter;
    }
    @Override public Optional<CityGenerationProvider.CreationSelection> creation(ChunkGenerator generator){
        var adapter=creationAdapter;return adapter==null?Optional.empty():adapter.forGenerator(generator);
    }
    private static volatile PlanningAdapter planningAdapter;
    public static synchronized void installPlanningAdapter(PlanningAdapter adapter){
        if(adapter==null || planningAdapter!=null)throw new IllegalStateException("Native city planning adapter cannot be replaced");
        planningAdapter=adapter;
    }
    @Override public Optional<com.huntersandgates.worldgen.provider.CityPlanningIntegration> planning(ServerLevel level){
        var adapter=planningAdapter;return adapter==null?Optional.empty():adapter.forWorld(level);
    }
    public CityWorldProvider(){CityGenerationProviders.register(this);}
    @Override public ResourceLocation id(){return ResourceLocation.fromNamespaceAndPath("huntersgates","cityworld");}
    @Override public String version(){return net.neoforged.fml.ModList.get().getModContainerById("cityworld").orElseThrow().getModInfo().getVersion()+(architectureEnabled()?"/adapter-5-architecture-3-roads-2.0.0":"/adapter-2-roads-2.0.0");}
    @Override public boolean supports(ServerLevel level){return level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator;}
    @Override public String configurationHash(ServerLevel level){
        if(!supports(level))throw new IllegalArgumentException("Not a CityWorld level");
        var generator=(CityWorldChunkGenerator)level.getChunkSource().getGenerator();
        var ops=level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        var encodedTree=ChunkGenerator.CODEC.encodeStart(ops,generator).getOrThrow().getAsJsonObject();
        String encoded=encodedTree.toString();
        // These native palettes change actual generated blocks and must participate in saved-world identity.
        for(String part:java.util.List.of("surface","lines","sidewalk")){
            var key=net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK,
                    ResourceLocation.fromNamespaceAndPath("cityworld","palette/modern/street/"+part));
            var ids=new java.util.ArrayList<String>();
            for(var holder:net.minecraft.core.registries.BuiltInRegistries.BLOCK.getTagOrEmpty(key))
                ids.add(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(holder.value()).toString());
            java.util.Collections.sort(ids);encoded+="\nStreet "+part+"="+ids;
        }
        encoded+="\nRoads=2.0.0; surface="+com.huntersandgates.transport.roads.RoadSurfacePalette.ROADS_POLICY;

        if(architectureEnabled())encoded+="\nArchitecture="+CityArchitectureIdentity.capture(level);
        var facilities=CityWorldFacilityReservations.fingerprint(level);
        if(facilities.isPresent())encoded+="\nNative facility sites="+facilities.orElseThrow();
        if(earthSettings(encodedTree).isPresent())encoded+="\nTellus projection="+TellusOrigin.projectionMode();
        if(planning(level).isPresent()){
            var geometry=com.huntersandgates.worldgen.WorldCityServer.planFor(level).orElseThrow(()->new IllegalStateException("Native city policy was not installed"));
            var terrain=com.huntersandgates.worldgen.WorldCityServer.terrainFor(level).orElseThrow();
            encoded+="\nHG city policy="+planning(level).orElseThrow().policy()+"\nGeometry="+geometry.fingerprint()+"\nTerrain="+terrain.fingerprint();
        }
        String resolved=CityWorldSettingsData.CODEC.encodeStart(JsonOps.INSTANCE,generator.resolvedSettings()).getOrThrow().toString();
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest((encoded+"\n"+resolved).getBytes(StandardCharsets.UTF_8)));}
        catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
    @Override public Predicate<BlockState> streetSurfaceMaterials(ServerLevel level){
        if(!supports(level))return state->false;
        var generator=(CityWorldChunkGenerator)level.getChunkSource().getGenerator();
        var ops=level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        var encoded=ChunkGenerator.CODEC.encodeStart(ops,generator).getOrThrow().getAsJsonObject();
        var style=encoded.has("style")?Optional.of(encoded.get("style").getAsString()):Optional.<String>empty();
        // This binding fingerprints the modern street tags. Other styles keep
        // the SPI's conservative material policy until their palettes are bound.
        if(CityWorldGenerator.parseStyle(style)!=CityWorldGenerator.WorldStyle.MODERN)
            return CityGenerationProvider.super.streetSurfaceMaterials(level);
        Set<Block> surface=palette("palette/modern/street/surface");
        if(surface.isEmpty())return CityGenerationProvider.super.streetSurfaceMaterials(level);
        Set<Block> lines=palette("palette/modern/street/lines");
        if(lines.isEmpty()&&palette("palette/street/lines").isEmpty()){
            // Pinned RoadLot uses MaterialProvider road entry 1 (QUARTZ_BLOCK)
            // when both native lines tags are empty. This is original generated
            // marking material, never permission to accept arbitrary quartz.
            lines.add(Blocks.QUARTZ_BLOCK);
        }
        // Unscoped palette overrides are not in this adapter's saved identity,
        // so they cannot widen the accepted materials. The actual sidewalk
        // palette always wins exclusions, including overlapping tag members.
        Set<Block> sidewalk=palette("palette/modern/street/sidewalk");
        if(sidewalk.isEmpty())sidewalk=palette("palette/street/sidewalk");
        if(sidewalk.isEmpty())sidewalk.add(Blocks.STONE_SLAB);
        surface.addAll(lines);surface.removeAll(sidewalk);
        Set<Block> accepted=Set.copyOf(surface);
        return state->state!=null&&accepted.contains(state.getBlock());
    }
    private static Set<Block> palette(String path){
        var key=net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath("cityworld",path));
        Set<Block> blocks=new HashSet<>();
        for(var holder:net.minecraft.core.registries.BuiltInRegistries.BLOCK.getTagOrEmpty(key))blocks.add(holder.value());
        return blocks;
    }
    @Override public boolean nativeParkingLot(Lot lot){
        // Pinned Urban.ParkingLot is the actual isolated native car-park role;
        // MallLot, generic buildings and schematic lots are not this capability.
        return lot!=null&&!lot.road()&&lot.nativeType().equals("ParkingLot")&&lot.schematic().isEmpty();
    }
    @Override public boolean nativeStorefrontLot(Lot lot){
        // The pinned StoreBuildingLot owns one classified shop per chunk,
        // including connected buildings. Mall slices are not individual shops.
        return lot!=null&&!lot.road()&&lot.nativeType().equals("StoreBuildingLot")
                &&lot.schematic().isEmpty()&&lot.retail().isPresent();
    }
    @Override public boolean nativePlazaLot(Lot lot){
        return lot!=null&&!lot.road()&&lot.nativeType().equals("ConcreteLot")
                &&lot.schematic().isEmpty()&&lot.retail().isEmpty()&&lot.interior().isEmpty();
    }
    @Override public Predicate<BlockState> nativePlazaAccessMaterials(ServerLevel level){
        if(!supports(level))return state->false;
        var generator=(CityWorldChunkGenerator)level.getChunkSource().getGenerator();
        var ops=level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        var encoded=ChunkGenerator.CODEC.encodeStart(ops,generator).getOrThrow().getAsJsonObject();
        var style=encoded.has("style")?Optional.of(encoded.get("style").getAsString()):Optional.<String>empty();
        if(CityWorldGenerator.parseStyle(style)!=CityWorldGenerator.WorldStyle.MODERN)return state->false;
        Set<Block> sidewalk=palette("palette/modern/street/sidewalk");
        if(sidewalk.isEmpty())sidewalk=palette("palette/street/sidewalk");
        if(sidewalk.isEmpty())sidewalk.add(Blocks.STONE_SLAB);
        var accepted=Set.copyOf(sidewalk);return state->state!=null&&accepted.contains(state.getBlock());
    }
    @Override public boolean nativeHomeLot(Lot lot){
        // Pinned Rural.HouseLot is one isolated generated house. Floating,
        // flooded, dune and generic apartment lots need their own admission.
        return lot!=null&&!lot.road()&&lot.nativeType().equals("HouseLot")
                &&lot.schematic().isEmpty()&&lot.retail().isEmpty();
    }
    @Override public boolean nativeGovernmentLot(Lot lot){
        // GovernmentBuildingLot chooses exactly City hall, Courthouse or
        // School. A school is not eligible police-use premises; no PoliceLot
        // is invented from this provider's metadata. Physical civic equipment
        // and explicit use registration remain original-owner requirements.
        return lot!=null&&!lot.road()&&lot.nativeType().equals("GovernmentBuildingLot")
                &&lot.schematic().isEmpty()&&lot.retail().isEmpty()
                &&Set.of("City hall","Courthouse").contains(lot.interior());
    }
    @Override public Predicate<BlockState> nativeParkingAccessMaterials(ServerLevel level,boolean parkingLot){
        if(!supports(level))return state->false;
        var generator=(CityWorldChunkGenerator)level.getChunkSource().getGenerator();
        var ops=level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        var encoded=ChunkGenerator.CODEC.encodeStart(ops,generator).getOrThrow().getAsJsonObject();
        var style=encoded.has("style")?Optional.of(encoded.get("style").getAsString()):Optional.<String>empty();
        if(CityWorldGenerator.parseStyle(style)!=CityWorldGenerator.WorldStyle.MODERN)return state->false;
        var street=streetSurfaceMaterials(level);
        Set<Block> extra=new HashSet<>();
        if(parkingLot){
            // Original ParkingLot.generateActualBlocks uses these two fixed
            // lane/space markings over RoadLot.cityPavement, independent of tags.
            // ParkingLot does not use the road kit's asphalt surface tag: the
            // pinned default cityPavement is CYAN_TERRACOTTA. Read the exact
            // public native material selector after the loaded lot established
            // its cached context; this does not plan or request terrain.
            var pavement=me.daddychurchill.CityWorld.Plats.RoadLot.cityPavement(generator.getContext(level));
            if(pavement==null||!pavement.isBlock()||pavement.getBlock()==null)return state->false;
            extra.add(pavement.getBlock());
            extra.add(Blocks.WHITE_CONCRETE);extra.add(Blocks.YELLOW_CONCRETE);
        }else{
            extra.addAll(palette("palette/modern/street/sidewalk"));
            if(extra.isEmpty()&&palette("palette/street/sidewalk").isEmpty())extra.add(Blocks.STONE_SLAB);
        }
        var frozen=Set.copyOf(extra);
        return state->state!=null&&((!parkingLot&&street.test(state))||frozen.contains(state.getBlock()));
    }
    private static boolean architectureEnabled(){return net.neoforged.fml.ModList.get().isLoaded("huntersgates_city_architecture");}
    @Override public Optional<Origin> countryOrigin(ServerLevel level){
        if(!supports(level))return Optional.empty();
        var ops=level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        var encoded=ChunkGenerator.CODEC.encodeStart(ops,level.getChunkSource().getGenerator()).getOrThrow().getAsJsonObject();
        return earthSettings(encoded).map(TellusOrigin::project);
    }
    private static Optional<JsonObject> earthSettings(JsonObject generator){
        if(!generator.has("terrain_delegate"))return Optional.empty();
        var delegate=generator.getAsJsonObject("terrain_delegate");
        if(!delegate.has("type")||!delegate.get("type").getAsString().equals("tellus:earth"))return Optional.empty();
        if(!java.util.Set.of("cityworld:hg_terrain","cityworld:hg_civilization").contains(generator.get("type").getAsString()))
            throw new IllegalArgumentException("Tellus city terrain requires the reviewed explicit terrain codec; no vanilla fallback is accepted");
        return Optional.of(delegate.getAsJsonObject("settings"));
    }
    /** Optional native types load only for an actual decoded Tellus terrain delegate. */
    private static final class TellusOrigin {
        private static String projectionMode(){return com.yucareux.tellus.worldgen.EarthProjection.projectionModeId();}
        private static Origin project(JsonObject settings){
            double scale=settings.get("world_scale").getAsDouble(),lat=settings.get("spawn_latitude").getAsDouble(),lon=settings.get("spawn_longitude").getAsDouble();
            if(!Double.isFinite(scale)||scale<=0||!Double.isFinite(lat)||!Double.isFinite(lon))
                throw new IllegalArgumentException("Invalid native Tellus geographic origin");
            // Identical public projection and floor operation used by the original native constructor.
            int x=net.minecraft.util.Mth.floor(lon*com.yucareux.tellus.worldgen.EarthProjection.blocksPerDegree(scale));
            int z=net.minecraft.util.Mth.floor(com.yucareux.tellus.worldgen.EarthProjection.latToBlockZ(lat,scale));
            return new Origin(x,z);
        }
    }
    @Override public FacilityAdmission reserveFacility(ServerLevel level,com.huntersandgates.worldgen.provider.CityFacilityReservation reservation){
        return CityWorldFacilityReservations.reserve(level,reservation);
    }
    @Override public Optional<Lot> peekLot(ServerLevel level,ChunkPos chunk){
        if(!supports(level))return Optional.empty();
        var planned=CityWorldAPI.lotAtIfPlanned(level,chunk.getMiddleBlockPosition(64));
        if(planned.isEmpty())return Optional.empty();
        // lotAtIfPlanned has already obtained this per-world native context.
        var context=((CityWorldChunkGenerator)level.getChunkSource().getGenerator()).getContext(level);
        return planned.flatMap(lot->snapshot(context,snapshotPrefix(level),lot));
    }
    @Override public CompletableFuture<Optional<Lot>> planLot(ServerLevel level,ChunkPos chunk){
        if(!supports(level))return CompletableFuture.completedFuture(Optional.empty());
        var context=((CityWorldChunkGenerator)level.getChunkSource().getGenerator()).getContext(level);
        String prefix=snapshotPrefix(level);
        // The continuation reads only the native concurrent metadata cache and
        // captured identity; it never accesses live chunks from a planner thread.
        return CityWorldAPI.lotAtAsync(level,chunk.getMiddleBlockPosition(64)).thenApply(lot->lot.flatMap(value->snapshot(context,prefix,value)));
    }
    private String snapshotPrefix(ServerLevel level){return id()+"/"+level.dimension().location()+"/"+level.getSeed();}
    private Optional<Lot> snapshot(CityWorldGenerator context,String prefix,LotInfo nativeLot){
        var c=nativeLot.chunk();
        int streetLevel=nativeLot.streetLevel();
        if(context.vanillaLand){
            var sites=context.citySites;
            if(sites==null)return Optional.empty();
            int x=c.getMiddleBlockX(),z=c.getMiddleBlockZ();
            // Pinned LotInfo reports the unshifted generator level. Native
            // terrain generation and decoration instead use CitySites.shift.
            // knownVerdictAt is a ConcurrentHashMap lookup, unlike siteAt or
            // influencing, which may plan terrain or join pending work.
            var verdict=sites.knownVerdictAt(x,z);
            if(verdict==null)return Optional.empty();
            var site=verdict.site();
            if(site!=null){
                // Match the native influencing(chunkX,chunkZ) selection using
                // its cached verdict and reach, without invoking its planner.
                long dx=(long)x-site.centreX(),dz=(long)z-site.centreZ(),reach=(long)site.reach()+12;
                if(dx*dx+dz*dz<=reach*reach){
                    long shifted=(long)streetLevel+sites.shift(site);
                    if(shifted< -64||shifted>319)return Optional.empty();
                    streetLevel=(int)shifted;
                }
            }
        }
        String identity=prefix+"/lot/"+c.x+"/"+c.z;
        // District identity follows the native ten-chunk platmap, including negative coordinates.
        String district=prefix+"/district/"+Math.floorDiv(c.x,10)+"/"+Math.floorDiv(c.z,10);
        var retail=Optional.ofNullable(nativeLot.shop()).map(shop->new Retail(shop.scale().name(),shop.trade().name()));
        return Optional.of(new Lot(identity,district,c,nativeLot.lotClass(),nativeLot.interior()==null?"":nativeLot.interior(),streetLevel,nativeLot.isRoad(),nativeLot.subway(),Optional.ofNullable(nativeLot.schematicName()),retail));
    }
}
