package com.huntersandgates.society.commerce;

import java.util.*;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TimberStateTest {
    private static final List<TimberState.Cell> TRUNK=List.of(new TimberState.Cell(8,65,8),new TimberState.Cell(8,66,8),new TimberState.Cell(8,67,8));
    @Test void originalRetirementAndOutputIdentitySurviveCommerceReload(){
        var commerce=new CommerceState();var timber=commerce.timber();UUID worker=UUID.randomUUID(),id=UUID.randomUUID();
        var job=timber.commission(id,worker,UUID.randomUUID(),2,7,TRUNK);assertNotNull(job);
        UUID source=job.lotId(TRUNK.getFirst());assertTrue(timber.retire(TRUNK.getFirst()));
        assertFalse(timber.retire(TRUNK.getFirst()));
        var restored=CommerceState.fromTag(commerce.toTag()).timber();var reloaded=restored.forWorker(worker);
        assertNotNull(reloaded);assertEquals(2,reloaded.remaining().size());assertEquals(source,reloaded.lotId(TRUNK.getFirst()));
        assertFalse(reloaded.remaining().contains(TRUNK.getFirst()));
        assertTrue(restored.cancel(id));assertNull(restored.forWorker(worker));
        assertFalse(restored.cancel(id));assertEquals(1,restored.size());
        assertFalse(CommerceState.fromTag(CommerceState.fromTag(commerce.toTag()).toTag()).timber().job(id).remaining().contains(TRUNK.getFirst()));
    }
    @Test void activePermissionsCannotOverlapOrAssignWorkerTwice(){
        var timber=new TimberState();UUID worker=UUID.randomUUID(),grantor=UUID.randomUUID();
        assertNotNull(timber.commission(UUID.randomUUID(),worker,grantor,0,0,TRUNK));
        assertNull(timber.commission(UUID.randomUUID(),UUID.randomUUID(),grantor,0,0,TRUNK));
        var other=List.of(new TimberState.Cell(12,65,8),new TimberState.Cell(12,66,8));
        assertNull(timber.commission(UUID.randomUUID(),worker,grantor,0,0,other));
        assertEquals(1,timber.size());
    }
    @Test void malformedPermissionsAreRejectedByNativeCarrierBoundary(){
        assertThrows(IllegalArgumentException.class,()->new TimberState().commission(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),0,0,List.of(TRUNK.getFirst())));
        assertThrows(IllegalArgumentException.class,()->new TimberState().commission(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),0,0,List.of(TRUNK.getFirst(),TRUNK.getLast())));
        var timber=new TimberState();timber.commission(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),0,0,TRUNK);
        final CompoundTag encoded=timber.toTag();encoded.putInt("schema",2);
        assertThrows(IllegalArgumentException.class,()->TimberState.fromTag(encoded));
        final CompoundTag duplicate=timber.toTag();var jobs=duplicate.getList("jobs",Tag.TAG_COMPOUND);jobs.add(jobs.getCompound(0).copy());
        assertThrows(IllegalArgumentException.class,()->TimberState.fromTag(duplicate));
    }
}
