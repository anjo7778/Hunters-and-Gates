package com.huntersandgates.worldgen.provider;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CityProviderCivicCapabilityTest {
    /** A provider without an explicit capability may not be promoted from
     * generic metadata; none of these read-only checks may invoke planning. */
    private static final CityGenerationProvider UNSUPPORTED=new CityGenerationProvider(){
        public ResourceLocation id(){throw new AssertionError("Capability inspection must not bind a provider");}
        public String version(){throw new AssertionError("Capability inspection must not bind a provider");}
        public boolean supports(ServerLevel level){throw new AssertionError("Capability inspection must not inspect a world");}
        public String configurationHash(ServerLevel level){throw new AssertionError("Capability inspection must not reconfigure terrain");}
        public Optional<Lot> peekLot(ServerLevel level,ChunkPos chunk){throw new AssertionError("Capability inspection must not inspect another lot");}
        public CompletableFuture<Optional<Lot>> planLot(ServerLevel level,ChunkPos chunk){throw new AssertionError("Capability inspection must never plan terrain");}
    };

    @Test void absentNativeCivicCapabilityCannotBeInferredFromClassNamesOrInteriorLabels(){
        for(var row:List.of(List.of("HouseLot",""),List.of("GovernmentBuildingLot","City hall"),
                List.of("GovernmentBuildingLot","Courthouse"),List.of("GovernmentBuildingLot","School"),
                List.of("StoreBuildingLot","House"),List.of("PoliceLot","Police"))){
            var lot=new CityGenerationProvider.Lot("fixture/lot","fixture/district",new ChunkPos(-2,3),row.getFirst(),row.getLast(),64,false,false,Optional.empty());
            assertFalse(UNSUPPORTED.nativeHomeLot(lot));assertFalse(UNSUPPORTED.nativeGovernmentLot(lot));
            assertFalse(UNSUPPORTED.nativeStorefrontLot(lot));assertFalse(UNSUPPORTED.nativeParkingLot(lot));
        }
        assertFalse(UNSUPPORTED.nativeHomeLot(null));assertFalse(UNSUPPORTED.nativeGovernmentLot(null));
    }

    @Test void addingReadOnlyCapabilitiesDoesNotChangeOriginalLotMetadataOrConstructors(){
        var old=new CityGenerationProvider.Lot("fixture/lot","fixture/district",new ChunkPos(7,-9),"HouseLot","",68,false,false,Optional.empty());
        var full=new CityGenerationProvider.Lot("fixture/lot","fixture/district",new ChunkPos(7,-9),"HouseLot","",68,false,false,Optional.empty(),Optional.empty());
        assertEquals(old,full);assertEquals(old.hashCode(),full.hashCode());
        assertFalse(UNSUPPORTED.nativeHomeLot(old));assertEquals(full,old);
        assertTrue(old.retail().isEmpty(),"Native homes retain their nonretail metadata rather than acquiring a fabricated shop classification");
    }
}
