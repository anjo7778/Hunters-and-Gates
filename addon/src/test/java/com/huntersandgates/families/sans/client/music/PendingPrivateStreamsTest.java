package com.huntersandgates.families.sans.client.music;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Decoder-future ownership only. No audio file, native channel or playback. */
class PendingPrivateStreamsTest {
    @Test void completedButUnattachedResourcesAreClosedOnceAndLateRegistrationIsDenied(){
        var owner=new PendingPrivateStreams();var closed=new AtomicInteger();
        PendingPrivateStreams.Pending pending=closed::incrementAndGet;
        assertTrue(owner.register(pending));owner.retire();owner.retire();
        assertEquals(1,closed.get());assertEquals(0,owner.pendingCount());
        assertFalse(owner.register(()->fail("Caller must close a rejected late decoder")));
        assertFalse(owner.beginAttach(pending));
    }
    @Test void nativeAttachmentTransfersCleanupAndCannotBeClaimedTwice(){
        var owner=new PendingPrivateStreams();var closed=new AtomicInteger();
        PendingPrivateStreams.Pending stream=closed::incrementAndGet;
        assertTrue(owner.register(stream));assertTrue(owner.beginAttach(stream));assertFalse(owner.beginAttach(stream));
        owner.retire();assertEquals(0,closed.get(),"Attached resource belongs to native Channel cleanup");
    }
    @Test void cleanupCallbacksRunOutsideTheOwnerLockAndCannotReopenIt()throws Exception{
        var owner=new PendingPrivateStreams();var closes=new AtomicInteger();
        try(var worker=Executors.newSingleThreadExecutor()){
            assertTrue(owner.register(()->{
                var done=new CountDownLatch(1);
                worker.submit(()->{assertFalse(owner.register(()->{}));closes.incrementAndGet();done.countDown();});
                try{assertTrue(done.await(2,TimeUnit.SECONDS),"Cleanup cannot hold the registration lock");}
                catch(InterruptedException failure){Thread.currentThread().interrupt();throw new AssertionError(failure);}
            }));
            owner.retire();assertEquals(1,closes.get());
        }
    }
    @Test void oneFailedCleanupCannotLeakTheOtherPendingDecoder(){
        var owner=new PendingPrivateStreams();var attempted=new AtomicInteger();
        assertTrue(owner.register(()->{attempted.incrementAndGet();throw new IllegalStateException("Controlled decoder cleanup fault");}));
        assertTrue(owner.register(attempted::incrementAndGet));owner.retire();assertEquals(2,attempted.get());
        assertEquals(0,owner.pendingCount());
    }
}
