package com.huntersandgates.city.infrastructure;

import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class InfrastructureChunkLookupTest {
    // Captured from the unchanged db3718b compiled owner, before the index change.
    private static final String GOLDEN="87ce22edd12a7d86ec6f65c72ccfca838e72abf272aaef350bbd67ce1451f566";
    private static ArrayList<InfrastructurePlan.Facility> diagonalFacilities() {
        var result=new ArrayList<InfrastructurePlan.Facility>();
        for(int i=0;i<1024;i++) {
            int coordinate=(i-512)*64,country=i/64,city=(i/16)%4;
            result.add(new InfrastructurePlan.Facility("f/"+country+"/"+city+"/parking/"+(i%16),
                new SiteKey(country,city),FacilityKind.PARKING,
                new InfrastructurePlan.Footprint(coordinate,coordinate,coordinate+31,coordinate+31),
                69,Direction.NORTH,InfrastructurePlan.TEMPLATE_POLICY,List.of()));
        }
        return result;
    }
    private static InfrastructurePlan restore(List<InfrastructurePlan.Facility> facilities) {
        return InfrastructurePlan.restore(9,"a".repeat(64),"e".repeat(64),facilities,List.of(),GOLDEN);
    }
    @Test void diagonalPackedKeysRetainExactFootprintsAndNegativeChunkSeams() {
        var facilities=diagonalFacilities();var plan=restore(facilities);var reopened=restore(plan.facilities());
        assertEquals(GOLDEN,plan.fingerprint());assertEquals(GOLDEN,reopened.fingerprint());
        for(var f:facilities) {
            int x=Math.floorDiv(f.footprint().minX(),16),z=Math.floorDiv(f.footprint().minZ(),16);
            assertEquals(0,Long.hashCode(InfrastructurePlan.chunkKey(x,z)),"The fixture exercises actual packed-key collisions");
            for(int dx=-1;dx<=2;dx++)for(int dz=-1;dz<=2;dz++) {
                var expected=dx>=0&&dx<=1&&dz>=0&&dz<=1?List.of(f):List.<InfrastructurePlan.Facility>of();
                assertEquals(expected,plan.atChunk(x+dx,z+dz));assertEquals(expected,reopened.atChunk(x+dx,z+dz));
                assertEquals(!expected.isEmpty(),plan.reservesChunk(x+dx,z+dz));
            }
            assertEquals(f,plan.at(f.footprint().minX(),70,f.footprint().minZ()).orElseThrow());
        }
        assertTrue(plan.atChunk(Integer.MIN_VALUE,Integer.MAX_VALUE).isEmpty());
        assertTrue(plan.atChunk(Integer.MAX_VALUE,Integer.MIN_VALUE).isEmpty());
    }
    @Test void callerListsAndReturnedBucketsCannotChangeTheFrozenPlan() {
        var supplied=diagonalFacilities();var first=supplied.getFirst();var plan=restore(supplied);
        int chunk=Math.floorDiv(first.footprint().minX(),16);var bucket=plan.atChunk(chunk,chunk);
        supplied.clear();assertEquals(1024,plan.facilities().size());assertEquals(List.of(first),bucket);
        assertThrows(UnsupportedOperationException.class,bucket::clear);
        assertThrows(UnsupportedOperationException.class,()->plan.facilities().clear());
        assertEquals(GOLDEN,plan.fingerprint());assertEquals(List.of(first),plan.atChunk(chunk,chunk));
    }
}
