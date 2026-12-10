package com.huntersandgates.worldgen.provider;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;

/** Native metadata and read-only material policy. Existing country, property, population and transport owners remain authoritative. */
public interface CityGenerationProvider {
    ResourceLocation id();
    String version();
    /** Must reject other generators without planning terrain or requesting chunks. */
    boolean supports(ServerLevel level);
    /** Called on the server thread at world admission; includes resolved settings, not just a preset name. */
    String configurationHash(ServerLevel level);
    /**
     * Snapshot the material policy for loaded street inspection without planning
     * terrain or requesting chunks. Callers must first verify this provider's
     * saved binding and the column's native road lot, then independently inspect
     * shape, support, fluid and headroom. This filter grants no route admission.
     * Providers that do not publish a wider bound policy remain asphalt-only.
     */
    default Predicate<BlockState> streetSurfaceMaterials(ServerLevel level) {
        var asphalt=ResourceLocation.fromNamespaceAndPath("roads","asphalt");
        return state->state!=null&&asphalt.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    }
    /** Optional explicit endpoint capability, never inferred from a generic
     * lot name by the infrastructure owner. Materials still need loaded shape,
     * support and pedestrian headroom checks. This grants no public property. */
    default boolean nativeParkingLot(Lot lot) { return false; }
    /** Typed, separately admitted ground-floor retail capability. */
    default boolean nativeStorefrontLot(Lot lot) { return false; }
    /** Explicit original public-paving metadata only; every actual column and
     * the final original road still need independent physical admission. */
    default boolean nativePlazaLot(Lot lot){return false;}
    /** Bound native sidewalk paving only; road markings and plaza foundations
     * cannot substitute for the generator's pedestrian surface palette. */
    default Predicate<BlockState> nativePlazaAccessMaterials(ServerLevel level){return state->false;}
    /** Typed native residence candidate. This metadata grants no household,
     * beds, usable doorway or property; the original owners prove those. */
    default boolean nativeHomeLot(Lot lot) { return false; }
    /** Typed government premises eligible for an explicit civic-use check.
     * This is not evidence of a generated police station or assigned staff. */
    default boolean nativeGovernmentLot(Lot lot) { return false; }
    default Predicate<BlockState> nativeParkingAccessMaterials(ServerLevel level,boolean parkingLot) {
        return state->false;
    }
    /** Geographic generators may anchor new political geography at their actual native projected spawn. */
    default Optional<Origin> countryOrigin(ServerLevel level){return Optional.empty();}
    record Origin(int x,int z){
        public Origin {if(Math.abs((long)x)>2_000_000||Math.abs((long)z)>2_000_000)throw new IllegalArgumentException("Terrain origin exceeds supported country coordinates");}
    }
    /** Nonblocking: empty means unplanned OR absent; never evidence that land is free for construction. */
    Optional<Lot> peekLot(ServerLevel level, ChunkPos chunk);
    /** Plans native metadata off thread. The result does not prove generated blocks, access or occupancy. */
    CompletableFuture<Optional<Lot>> planLot(ServerLevel level, ChunkPos chunk);

    record Retail(String scale,String trade) {
        public Retail {
            if(scale==null||!scale.matches("[A-Z_]{1,32}")||trade==null||!trade.matches("[A-Z_]{1,48}"))
                throw new IllegalArgumentException("Invalid native retail classification");
        }
    }
    /** Actual selected generator intent, available before a server exists. No global preset-name cache. */
    default Optional<CreationSelection> creation(net.minecraft.world.level.chunk.ChunkGenerator generator){return Optional.empty();}
    record CreationSelection(String description,boolean infrastructure){
        public CreationSelection{if(description==null||description.isBlank()||description.length()>120)throw new IllegalArgumentException("Invalid native city creation description");}
    }

    /** Default denial: metadata adapters cannot activate country-aligned native generation. */
    default Optional<CityPlanningIntegration> planning(ServerLevel level){return Optional.empty();}

    /** Pre-generation facility integration. Default denial preserves providers without a reviewed native reservation API. */
    default FacilityAdmission reserveFacility(ServerLevel level,CityFacilityReservation reservation) {
        return FacilityAdmission.UNSUPPORTED;
    }
    enum FacilityAdmission { RESERVED, ALREADY_RESERVED, UNSUPPORTED, NOT_FRESH, OVERLAP, UNSUPPORTED_GEOMETRY, NATIVE_VETO }

    record Lot(String id, String district, ChunkPos chunk, String nativeType, String interior,
               int streetLevel, boolean road, boolean subwayStation, Optional<String> schematic,Optional<Retail> retail) {
        public Lot(String id,String district,ChunkPos chunk,String nativeType,String interior,int streetLevel,
                   boolean road,boolean subwayStation,Optional<String> schematic){
            this(id,district,chunk,nativeType,interior,streetLevel,road,subwayStation,schematic,Optional.empty());
        }
        public Lot {
            if(id==null||id.isBlank()||id.length()>256||district==null||district.isBlank()||district.length()>128
                    ||chunk==null||nativeType==null||nativeType.isBlank()||nativeType.length()>128
                    ||interior==null||interior.length()>256||streetLevel< -64||streetLevel>319||schematic==null||retail==null)
                throw new IllegalArgumentException("Invalid native city lot metadata");
            // Lot identities are NOT whole-building identities or property ownership grants.
            if(Math.abs((long)chunk.x)>1_875_000||Math.abs((long)chunk.z)>1_875_000)
                throw new IllegalArgumentException("Native city lot is outside the world border envelope");
        }
    }
}
