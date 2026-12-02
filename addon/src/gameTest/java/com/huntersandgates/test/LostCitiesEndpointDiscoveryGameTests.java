package com.huntersandgates.test;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual native async FULL requests/tickets; not generated-airport or flight acceptance. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class LostCitiesEndpointDiscoveryGameTests {
    @GameTest(template="empty",timeoutTicks=1_000_000,batch="huntersgates_endpoint_async")
    public static void nativeEndpointAsyncCompletesExactFootprintsOneTicketAtATime(GameTestHelper h){
        var first=cold(h,0);var second=cold(h,20);
        var discovery=new NativeEndpointDiscovery(h.getLevel(),List.of(first,second),2);
        var scope=new Scope(h,discovery);
        try{
            h.assertTrue(!discovery.poll()&&discovery.requested()==1&&discovery.heldTickets()==1,"First native request is pending alone");
            h.assertTrue(h.getLevel().getChunkSource().getChunkNow(second.x,second.z)==null,"A later endpoint was not requested ahead of its turn");
        }catch(RuntimeException|Error failure){scope.close();throw failure;}
        scope.await(()->{
            boolean done=discovery.poll();
            h.assertTrue(discovery.heldTickets()<=1&&discovery.completed()<=discovery.requested(),"Native endpoint admission exceeded one held ticket");
            if(!done)return false;
            h.assertTrue(discovery.completed()==2&&discovery.requested()==2&&discovery.heldTickets()==0&&discovery.closed(),"Both exact FULL chunks finish with no retained fixture ticket");
            h.assertTrue(discovery.poll()&&discovery.requested()==2,"Completed polling cannot admit another chunk");return true;
        });
    }

    @GameTest(template="empty",timeoutTicks=1_000_000,batch="huntersgates_endpoint_async")
    public static void nativeEndpointClosingOneObserverCannotCancelAnotherNativeRequest(GameTestHelper h){
        var target=cold(h,40);
        var first=new NativeEndpointDiscovery(h.getLevel(),List.of(target),1);
        var second=new NativeEndpointDiscovery(h.getLevel(),List.of(target),1);
        var scope=new Scope(h,first,second);
        try{
            first.poll();second.poll();
            h.assertTrue(first.heldTickets()==1&&second.heldTickets()==1,"Independent observers own distinct native tickets");
            first.close();first.close();
            h.assertTrue(first.closed()&&first.heldTickets()==0&&second.heldTickets()==1,"Closing is idempotent and retains the other observer's ticket");
        }catch(RuntimeException|Error failure){scope.close();throw failure;}
        scope.await(()->{
            if(!second.poll())return false;
            h.assertTrue(second.completed()==1&&second.heldTickets()==0,"The genuine second native FULL future survives first-observer cleanup");return true;
        });
    }

    @GameTest(template="empty",timeoutTicks=1_000_000,batch="huntersgates_endpoint_async")
    public static void nativeEndpointDiscoveryRejectsOffThreadMutationBeforeNativeAdmission(GameTestHelper h){
        var target=cold(h,60);var discovery=new NativeEndpointDiscovery(h.getLevel(),List.of(target),1);
        var scope=new Scope(h,discovery);
        var rejected=CompletableFuture.supplyAsync(()->{
            try{discovery.poll();return false;}catch(IllegalStateException expected){return true;}
        });
        scope.await(()->{
            if(!rejected.isDone())return false;
            h.assertTrue(rejected.join()&&discovery.requested()==0&&discovery.heldTickets()==0,"Wrong-thread polling admits no native work or ticket");
            h.assertTrue(h.getLevel().getChunkSource().getChunkNow(target.x,target.z)==null,"Rejected off-thread work cannot discover its endpoint");return true;
        });
    }

    @GameTest(template="empty",timeoutTicks=1_000_000,batch="huntersgates_endpoint_async")
    public static void nativeEndpointBudgetAndDuplicateVetoLeaveNativeDiscoveryUsable(GameTestHelper h){
        var target=cold(h,80);var other=cold(h,100);
        try{new NativeEndpointDiscovery(h.getLevel(),List.of(target,other),1);h.fail("An oversized endpoint plan was accepted");}
        catch(IllegalArgumentException expected){}
        try{new NativeEndpointDiscovery(h.getLevel(),List.of(target,target),2);h.fail("A duplicate endpoint plan was accepted");}
        catch(IllegalArgumentException expected){}
        h.assertTrue(h.getLevel().getChunkSource().getChunkNow(target.x,target.z)==null,"Rejected plans perform no native chunk request");
        var discovery=new NativeEndpointDiscovery(h.getLevel(),List.of(target),1);var scope=new Scope(h,discovery);
        scope.await(()->{
            if(!discovery.poll())return false;
            h.assertTrue(discovery.completed()==1&&discovery.requested()==1&&discovery.heldTickets()==0,"The following valid native plan completes without leaked quota/tickets");return true;
        });
    }

    private static ChunkPos cold(GameTestHelper h,int salt){
        var base=new ChunkPos(h.absolutePos(BlockPos.ZERO));
        for(int i=0;i<8;i++){
            var p=new ChunkPos(base.x+256+salt*16+i*31,base.z+256);
            if(h.getLevel().getChunkSource().getChunkNow(p.x,p.z)==null)return p;
        }
        throw new IllegalStateException("No bounded cold native endpoint is available");
    }

    private static final class Scope implements AutoCloseable {
        final GameTestHelper h;final List<NativeEndpointDiscovery> owned;final long started=System.nanoTime();boolean closed;
        Scope(GameTestHelper h,NativeEndpointDiscovery... owned){
            this.h=h;this.owned=List.of(owned);
            h.testInfo.addListener(new GameTestListener(){
                @Override public void testStructureLoaded(GameTestInfo info){}
                @Override public void testPassed(GameTestInfo info,GameTestRunner runner){close();}
                @Override public void testFailed(GameTestInfo info,GameTestRunner runner){close();}
                @Override public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner runner){close();}
            });
        }
        void await(BooleanSupplier step){
            h.startSequence().thenWaitUntil(()->{
                if(closed)return;
                try{
                    h.assertTrue(System.nanoTime()-started<45_000_000_000L,"Actual native endpoint request exceeded its bounded wall trial");
                    if(step.getAsBoolean()){close();h.succeed();return;}
                }catch(Throwable failure){close();h.testInfo.fail(failure);return;}
                throw new GameTestAssertException("Waiting for the actual asynchronous native endpoint");
            });
        }
        @Override public void close(){if(closed)return;for(var discovery:owned)discovery.close();closed=true;}
    }
}
