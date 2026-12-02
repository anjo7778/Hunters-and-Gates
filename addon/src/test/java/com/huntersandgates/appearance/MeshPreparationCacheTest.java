package com.huntersandgates.appearance;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class MeshPreparationCacheTest {
    @Test void detailedAcceptedMaskFallsBackOnceAndRetainsBodyUntilItsSelectionChanges() {
        // Valid 1024px UV texture: four-texel alpha cells. The coarse mask itself
        // already exceeds the combined wall budget before native triangle splits.
        var mask=SkinShellEdges.capture(1024,(x,y)->((x/4+y/4)&1)==0?255:0);
        int segments=0;
        for(var part:SkinShellEdges.Part.values())segments+=mask.edges(part,true).size();
        assertTrue(segments>SkinShellEdges.MAX_BOUND_SEGMENTS);
        final int required=segments;
        var cache=new MeshPreparationCache<Object,String,List<String>>();
        Object mesh=new Object();
        var full=new AtomicInteger();var fallback=new AtomicInteger();
        var body=List.of("shaped torso","textured jacket");
        var first=cache.resolve(mesh,"skin-a/no-armor",()->{
            full.incrementAndGet();SkinShellEdges.requireBoundSegmentBudget(required);return List.of("full mesh");
        },()->{fallback.incrementAndGet();return body;},List.of());
        assertEquals(MeshPreparationCache.Outcome.WITHOUT_CONNECTED_WALLS,first.outcome());
        assertSame(body,first.value());
        for(int frame=0;frame<120;frame++)assertSame(first,cache.resolve(mesh,"skin-a/no-armor",()->{
            full.incrementAndGet();throw new AssertionError("Repeated expensive preparation");
        },()->{fallback.incrementAndGet();return List.of();},List.of()));
        assertEquals(1,full.get());assertEquals(1,fallback.get());
        var normal=cache.resolve(mesh,"skin-b/no-armor",()->List.of("shaped torso","connected jacket"),()->{
            throw new AssertionError("Ordinary profile must keep its walls");
        },List.of());
        assertEquals(MeshPreparationCache.Outcome.COMPLETE,normal.outcome());
        assertEquals(List.of("shaped torso","connected jacket"),normal.value());
        assertNull(cache.get(mesh,"skin-a/no-armor"));
        assertNotSame(normal,cache.resolve(mesh,"skin-b/chest-armor",List::of,List::of,List.of()));
        cache.clear();assertNull(cache.get(mesh,"skin-b/chest-armor"));
    }

    @Test void unpreparableMeshIsAlsoCachedWithoutRepeatedFallbackOrExceptions() {
        var cache=new MeshPreparationCache<Object,Integer,String>();var mesh=new Object();
        var first=cache.resolve(mesh,1,()->{throw new SkinShellEdges.BudgetExceededException("budget");},
                ()->{throw new IllegalStateException("Unsupported native part");},"native original");
        assertEquals(MeshPreparationCache.Outcome.UNAVAILABLE,first.outcome());
        assertEquals("native original",first.value());
        assertInstanceOf(IllegalStateException.class,first.failure());
        assertSame(first,cache.resolve(mesh,1,()->{throw new AssertionError("retry");},()->"retry","native original"));
        var linked=cache.resolve(mesh,2,()->{throw new NoClassDefFoundError("native optional type");},
                ()->{throw new AssertionError("Not a shell-budget failure");},"native original");
        assertEquals(MeshPreparationCache.Outcome.UNAVAILABLE,linked.outcome());
        assertInstanceOf(NoClassDefFoundError.class,linked.failure());
    }
}
