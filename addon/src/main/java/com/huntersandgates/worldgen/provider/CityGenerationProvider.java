package com.huntersandgates.worldgen.provider;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/** Generator metadata only. Existing country, property, population and transport owners remain authoritative. */
public interface CityGenerationProvider {
    ResourceLocation id();
    String version();
    /** Must reject other generators without planning terrain or requesting chunks. */
    boolean supports(ServerLevel level);
    /** Called on the server thread at world admission; includes resolved settings, not just a preset name. */
    String configurationHash(ServerLevel level);
    /** Nonblocking: empty means unplanned OR absent; never evidence that land is free for construction. */
    Optional<Lot> peekLot(ServerLevel level, ChunkPos chunk);
    /** Plans native metadata off thread. The result does not prove generated blocks, access or occupancy. */
    CompletableFuture<Optional<Lot>> planLot(ServerLevel level, ChunkPos chunk);

    record Lot(String id, String district, ChunkPos chunk, String nativeType, String interior,
               int streetLevel, boolean road, boolean subwayStation, Optional<String> schematic) {
        public Lot {
            if(id==null||id.isBlank()||id.length()>256||district==null||district.isBlank()||district.length()>128
                    ||chunk==null||nativeType==null||nativeType.isBlank()||nativeType.length()>128
                    ||interior==null||interior.length()>256||streetLevel< -64||streetLevel>319||schematic==null)
                throw new IllegalArgumentException("Invalid native city lot metadata");
            // Lot identities are NOT whole-building identities or property ownership grants.
            if(Math.abs((long)chunk.x)>1_875_000||Math.abs((long)chunk.z)>1_875_000)
                throw new IllegalArgumentException("Native city lot is outside the world border envelope");
        }
    }
}
