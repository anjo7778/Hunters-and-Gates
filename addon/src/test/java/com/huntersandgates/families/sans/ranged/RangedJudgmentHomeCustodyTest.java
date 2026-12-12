package com.huntersandgates.families.sans.ranged;

import java.util.List;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class RangedJudgmentHomeCustodyTest {
    @Test void fallbackInteriorNeedsOneChunkAndSignedBoundariesStayBounded() {
        assertEquals(List.of(new ChunkPos(0,0)),RangedJudgmentHomeCustody.homeChunks(new Vec3(8.5,64,8.5)));
        assertEquals(List.of(new ChunkPos(-1,-1),new ChunkPos(-1,0),new ChunkPos(0,-1),new ChunkPos(0,0)),
                RangedJudgmentHomeCustody.homeChunks(new Vec3(.5,64,.5)));
        assertEquals(List.of(new ChunkPos(-2,-2),new ChunkPos(-2,-1),new ChunkPos(-1,-2),new ChunkPos(-1,-1)),
                RangedJudgmentHomeCustody.homeChunks(new Vec3(-15.5,64,-15.5)));
        for(double x:List.of(-16.01,-16.0,-.01,0.0,15.99,16.0))
            for(double z:List.of(-16.01,-16.0,-.01,0.0,15.99,16.0))
                assertTrue(RangedJudgmentHomeCustody.homeChunks(new Vec3(x,64,z)).size()<=4);
    }
    @Test void malformedAndOutOfWorldDestinationsNeverBecomeHomeTicketRequests() {
        assertTrue(RangedJudgmentHomeCustody.homeChunks(null).isEmpty());
        for(var home:List.of(new Vec3(Double.NaN,64,0),new Vec3(0,Double.POSITIVE_INFINITY,0),
                new Vec3(0,64,Double.NEGATIVE_INFINITY),new Vec3(29_999_001,64,0),new Vec3(0,64,-29_999_001)))
            assertTrue(RangedJudgmentHomeCustody.homeChunks(home).isEmpty());
    }
    @Test void ChunkReadoutsAreImmutableAndDoNotExposeAPublicLeaseConstructor() {
        var chunks=RangedJudgmentHomeCustody.homeChunks(new Vec3(.5,64,.5));
        assertThrows(UnsupportedOperationException.class,()->chunks.clear());
        assertEquals(0,RangedJudgmentHomeCustody.Lease.class.getConstructors().length);
    }
}
