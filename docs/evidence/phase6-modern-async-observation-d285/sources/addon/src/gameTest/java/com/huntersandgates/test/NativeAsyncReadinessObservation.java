package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.mojang.logging.LogUtils;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/** Test-only observations of original calls. No native work is requested or awaited. */
public final class NativeAsyncReadinessObservation {
    public static final String PROPERTY="huntersgates.nativeAsyncReadinessObservation";
    public static final int SCAN=0,LOAD=1,REGION=2,ENTITY=3,TICKING=4;
    private static final String[] KINDS={"scan_chunk","load_async","old_region","entity_load","entity_ticking"};
    private static final int MAX_SCOPES=2,MAX_FUTURES=8,MAX_STACK=12;
    private static final Object REGISTRY=new Object();
    private static volatile Scope[] active=new Scope[0];
    private static final ThreadLocal<OldCall> OLD=new ThreadLocal<>();
    private static final AtomicLong HOOK_ERRORS=new AtomicLong();

    public static final class Scope {
        final Object lock=new Object();
        final String kind;
        final int x,z;
        final BlockPos position;
        final Thread ownerThread=Thread.currentThread();
        final long armedNano=System.nanoTime(),hookErrorBaseline=HOOK_ERRORS.get();
        ServerLevel level;
        GameTestHelper helper;
        Object chunkMap,entityManager,entityStorage;
        volatile boolean open=true;
        Worker[] workers=new Worker[2];
        final FutureRow[] futures=new FutureRow[MAX_FUTURES];
        final long[] requests=new long[KINDS.length],returns=new long[KINDS.length],throwsBeforeReturn=new long[KINDS.length],omissions=new long[KINDS.length];
        long errors,wrongThread,oldCalls,oldOutside,oldReturns,oldThrows,joinCalls,joinReturns,joinThrows,joinUnlinked;
        long futureSequence,replacedDone,replacedPending,replacedExceptional,replacedCancelled;
        long admissionNano,readinessCalls,signalPolls,entityStatusCalls;
        int fixtureTicks,builds,phase,readyWait;
        Map<String,Object> firstReadiness=Map.of(),lastReadiness=Map.of(),firstSignal=Map.of(),lastSignal=Map.of();
        Map<String,Object> admission=Map.of(),firstOld=Map.of(),lastOld=Map.of();
        Map<String,Object> firstEntityStatus=Map.of(),lastEntityStatus=Map.of(),firstOmission=Map.of();
        String firstTicket="",lastTicket="",bindingFailure="";
        Scope(GameTestHelper h,String kind,BlockPos position) {
            this.kind=kind;this.position=position.immutable();level=h.getLevel();helper=h;
            var chunk=new ChunkPos(position);x=chunk.x;z=chunk.z;
        }
    }
    private static final class Worker {
        final String role;
        Object owner,mailbox;
        AtomicBoolean shutdown;
        AtomicInteger mailboxStatus,queueSize;
        String mailboxName="",dispatcherClass="";
        long entries,exits,throwsCount,overlap,epoch,entryNano,exitNano;
        int running;
        Thread latestRunner;
        Map<String,Object> admission=Map.of();
        Worker(String role){this.role=role;}
    }
    private static final class FutureRow {
        Object owner;
        Thread caller;
        CompletableFuture<?> future;
        int kind,x,z;
        long sequence,firstNano,lastNano,firstCompletedObservedNano,replacements,parentOldSequence;
        int joinsActive;
        long joinsStarted,joinsReturned,joinsThrew;
        String relation="",firstState="",lastState="";
        Map<String,Object> first=Map.of();
    }
    private record Target(Scope scope,Object owner,String role,long sequence,long parentOldSequence) {}
    public static final class Request {
        final Target[] targets;
        final int kind,x,z;
        final Thread caller=Thread.currentThread();
        final long entryNano=System.nanoTime();
        Request(Target[] targets,int kind,int x,int z){this.targets=targets;this.kind=kind;this.x=x;this.z=z;}
    }
    public static final class OldCall {
        final OldCall previous;
        final Object worker;
        final Scope[] scopes;
        final long[] sequences;
        final int x,z,radius;
        OldCall(OldCall previous,Object worker,Scope[] scopes,long[] sequences,int x,int z,int radius){
            this.previous=previous;this.worker=worker;this.scopes=scopes;this.sequences=sequences;this.x=x;this.z=z;this.radius=radius;
        }
    }
    public static final class Join {
        final Scope[] scopes;
        final FutureRow[] rows;
        Join(Scope[] scopes,FutureRow[] rows){this.scopes=scopes;this.rows=rows;}
    }
    private record RunTarget(Scope scope,Worker worker,long epoch) {}
    public static final class Run {
        final RunTarget[] targets;
        final Thread thread=Thread.currentThread();
        Run(RunTarget[] targets){this.targets=targets;}
    }

    public static Scope arm(GameTestHelper h,String kind,BlockPos position) {
        Scope scope=null;
        try {
            if(!Boolean.getBoolean(PROPERTY)||!("landmark".equals(kind)||"cold_signal".equals(kind)))return null;
            scope=new Scope(h,kind,position);
            synchronized(REGISTRY){
                if(active.length>=MAX_SCOPES)return null;
                for(var existing:active)if(existing.open&&existing.level==scope.level&&existing.kind.equals(kind))return null;
                try{
                    scope.chunkMap=scope.level.getChunkSource().chunkMap;
                    scope.workers[0]=worker("chunk",field(scope.chunkMap,"worker"));
                    scope.entityManager=field(scope.level,"entityManager");
                    scope.entityStorage=field(scope.entityManager,"permanentStorage");
                    Object simple=field(scope.entityStorage,"simpleRegionStorage");
                    scope.workers[1]=worker("entity",field(simple,"worker"));
                }catch(Throwable unavailable){scope.errors++;scope.bindingFailure=bounded(unavailable.getClass().getName());}
                var copy=new Scope[active.length+1];System.arraycopy(active,0,copy,0,active.length);copy[active.length]=scope;active=copy;
            }
            Scope held=scope;
            h.testInfo.addListener(new GameTestListener(){
                public void testStructureLoaded(GameTestInfo info){}
                public void testPassed(GameTestInfo info,GameTestRunner runner){finish(held,"test_pass");}
                public void testFailed(GameTestInfo info,GameTestRunner runner){finish(held,"test_fail");}
                public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner runner){finish(held,"test_rerun");}
            });
            return scope;
        }catch(Throwable unavailable){
            if(scope!=null){scope.errors++;finish(scope,"arm_observation_failed");}
            return null;
        }
    }
    private static Worker worker(String role,Object owner)throws ReflectiveOperationException{
        var row=new Worker(role);row.owner=owner;row.mailbox=field(owner,"mailbox");
        row.shutdown=(AtomicBoolean)field(owner,"shutdownRequested");
        row.mailboxStatus=(AtomicInteger)field(row.mailbox,"status");
        row.queueSize=(AtomicInteger)field(field(row.mailbox,"queue"),"size");
        row.mailboxName=bounded(String.valueOf(field(row.mailbox,"name")));
        row.dispatcherClass=bounded(field(row.mailbox,"dispatcher").getClass().getName());
        row.admission=workerState(row);return row;
    }
    private static Object field(Object owner,String name)throws ReflectiveOperationException{
        if(owner==null)throw new IllegalStateException("Missing held field owner");
        for(Class<?> type=owner.getClass();type!=null;type=type.getSuperclass()){
            try{Field field=type.getDeclaredField(name);field.setAccessible(true);return field.get(owner);}
            catch(NoSuchFieldException missing){}
        }
        throw new NoSuchFieldException(owner.getClass().getName()+"."+name);
    }
    private static boolean near(Scope scope,int x,int z){return Math.abs((long)x-scope.x)<=2&&Math.abs((long)z-scope.z)<=2;}
    private static Worker heldWorker(Scope scope,Object owner){
        for(var worker:scope.workers)if(worker!=null&&worker.owner==owner)return worker;return null;
    }
    private static String state(CompletableFuture<?> future){
        if(future==null)return "no_returned_future";
        if(!future.isDone())return "pending_at_read";
        if(future.isCancelled())return "cancelled_at_read";
        if(future.isCompletedExceptionally())return "exceptional_at_read";
        return "completed_normally_at_read";
    }
    private static String bounded(String text){return text.length()<=160?text:text.substring(0,160);}
    private static void observationError(){try{HOOK_ERRORS.incrementAndGet();}catch(Throwable ignored){}}
    private static Map<String,Object> clock(Scope scope){
        var row=new LinkedHashMap<String,Object>();row.put("nano",Long.toString(System.nanoTime()));
        if(scope.ownerThread==Thread.currentThread()){
            if(scope.level!=null)row.put("game_time",scope.level.getGameTime());
            if(scope.helper!=null)row.put("game_test_tick",scope.helper.getTick());
        }else row.put("native_counters","unobserved_off_owner_thread");
        row.put("fixture_ticks",scope.fixtureTicks);row.put("builds",scope.builds);row.put("phase",scope.phase);row.put("ready_wait",scope.readyWait);
        return row;
    }
    public static void progress(Scope scope,int ticks,int builds,int phase,int readyWait){
        if(scope==null)return;
        try{synchronized(scope.lock){if(scope.open){scope.fixtureTicks=ticks;scope.builds=builds;scope.phase=phase;scope.readyWait=readyWait;}}}
        catch(Throwable ignored){observationError();}
    }
    public static void admitted(Scope scope){
        if(scope==null)return;
        try{synchronized(scope.lock){if(scope.open){scope.admissionNano=System.nanoTime();scope.admission=Map.copyOf(clock(scope));}}}
        catch(Throwable ignored){observationError();}
    }
    public static String ticket(Scope scope,String value){
        if(scope==null)return value;
        try{synchronized(scope.lock){if(scope.open){if(scope.firstTicket.isEmpty())scope.firstTicket=bounded(value);scope.lastTicket=bounded(value);}}}
        catch(Throwable ignored){observationError();}return value;
    }
    public static void landmarkReady(ServerLevel level,BlockPos position,boolean value){
        try{for(var scope:active)if(scope.open&&scope.kind.equals("landmark")&&scope.level==level&&scope.position.equals(position)){
            synchronized(scope.lock){
                if(!scope.open)continue;
                if(scope.ownerThread!=Thread.currentThread()){scope.wrongThread++;continue;}
                scope.readinessCalls++;var row=new LinkedHashMap<>(clock(scope));row.put("returned",value);
                row.put("scope","Original matching NativeLandmarkChunks.ready return; caller not inferred");
                if(scope.firstReadiness.isEmpty())scope.firstReadiness=Map.copyOf(row);scope.lastReadiness=Map.copyOf(row);
            }
        }}catch(Throwable ignored){observationError();}
    }
    public static boolean signalOperand(Scope scope,boolean first,boolean value){
        if(scope==null)return value;
        try{synchronized(scope.lock){if(!scope.open)return value;
            if(scope.ownerThread!=Thread.currentThread()){scope.wrongThread++;return value;}
            if(first){
                scope.signalPolls++;var row=new LinkedHashMap<>(clock(scope));row.put("sequence",scope.signalPolls);
                row.put("entity_ticking",value);row.put("entities_loaded",value?"selected_but_return_not_observed":"not_called_by_short_circuit");
                scope.lastSignal=Map.copyOf(row);if(scope.firstSignal.isEmpty())scope.firstSignal=scope.lastSignal;
            }else{
                var row=new LinkedHashMap<>(scope.lastSignal);row.put("entities_loaded",value);scope.lastSignal=Map.copyOf(row);
                if(scope.signalPolls==1)scope.firstSignal=scope.lastSignal;
            }
        }}catch(Throwable ignored){observationError();}return value;
    }

    public static OldCall beginOld(Object worker,ChunkPos position,int radius){
        OldCall previous=null;
        try{
            previous=OLD.get();
            if(active.length==0&&previous==null)return null;
            var matches=new ArrayList<Scope>(MAX_SCOPES);var sequences=new ArrayList<Long>(MAX_SCOPES);
            for(var scope:active)if(scope.open&&heldWorker(scope,worker)!=null){
                synchronized(scope.lock){
                    if(!scope.open)continue;
                    if(!near(scope,position.x,position.z)){scope.oldOutside++;continue;}
                    matches.add(scope);long sequence=++scope.oldCalls;sequences.add(sequence);
                    var row=Map.<String,Object>of("sequence",sequence,"x",position.x,"z",position.z,"radius",radius,
                            "entry_nano",Long.toString(System.nanoTime()),"return_state","not_observed");
                    if(scope.firstOld.isEmpty())scope.firstOld=row;scope.lastOld=row;
                }
            }
            if(matches.isEmpty()&&previous==null)return null;
            long[] ids=new long[sequences.size()];for(int i=0;i<ids.length;i++)ids[i]=sequences.get(i);
            var call=new OldCall(previous,worker,matches.toArray(Scope[]::new),ids,position.x,position.z,radius);OLD.set(call);return call;
        }catch(Throwable unavailable){
            observationError();
            try{if(previous==null)OLD.remove();else OLD.set(previous);}catch(Throwable ignored){observationError();}return null;
        }
    }
    public static void endOld(OldCall call,boolean returned,boolean value){
        if(call==null)return;
        try{for(int i=0;i<call.scopes.length;i++){var scope=call.scopes[i];synchronized(scope.lock){if(scope.open){
            if(returned)scope.oldReturns++;else scope.oldThrows++;
            var row=new LinkedHashMap<String,Object>();row.put("sequence",call.sequences[i]);row.put("x",call.x);row.put("z",call.z);row.put("radius",call.radius);
            row.put("return_nano",Long.toString(System.nanoTime()));row.put("returned_normally",returned);if(returned)row.put("value",value);
            row.put("scope","Latest completed observed original isOldChunkAround call; outstanding latest entry may differ");
            scope.lastOld=Map.copyOf(row);
        }}}}
        catch(Throwable ignored){observationError();}
        finally{try{if(OLD.get()==call){if(call.previous==null)OLD.remove();else OLD.set(call.previous);}}catch(Throwable ignored){observationError();}}
    }
    public static Request request(Object owner,int kind,int x,int z){
        try{
            if(active.length==0)return null;
            var targets=new ArrayList<Target>(MAX_SCOPES);var old=kind==REGION?OLD.get():null;
            for(var scope:active){
                if(!scope.open)continue;String role=null;long parent=0;
                var worker=heldWorker(scope,owner);
                if(kind==REGION){
                    if(old==null||old.worker!=owner)continue;
                    for(int i=0;i<old.scopes.length;i++)if(old.scopes[i]==scope){role=worker==null?"unresolved_worker":worker.role;parent=old.sequences[i];break;}
                }else if(kind==SCAN&&worker!=null)role=worker.role;
                else if(kind==LOAD&&worker!=null
                        &&(worker.role.equals("entity")?x==scope.x&&z==scope.z:near(scope,x,z)))role=worker.role;
                else if(kind==ENTITY&&owner==scope.entityStorage&&x==scope.x&&z==scope.z)role="entity_storage";
                else if(kind==TICKING&&owner==scope.chunkMap&&x==scope.x&&z==scope.z)role="entity_ticking";
                if(role==null)continue;
                synchronized(scope.lock){if(scope.open)targets.add(new Target(scope,owner,role,++scope.requests[kind],parent));}
            }
            return targets.isEmpty()?null:new Request(targets.toArray(Target[]::new),kind,x,z);
        }catch(Throwable ignored){observationError();return null;}
    }
    public static Request requestAt(Object owner,int kind,ChunkPos position){
        try{return position==null?null:request(owner,kind,position.x,position.z);}
        catch(Throwable ignored){observationError();return null;}
    }
    public static Request tickingRequest(Object map,ChunkHolder holder){
        try{var pos=holder.getPos();return request(map,TICKING,pos.x,pos.z);}
        catch(Throwable ignored){observationError();return null;}
    }
    public static void returned(Request call,CompletableFuture<?> future,boolean returned){
        if(call==null)return;
        try{for(var target:call.targets){
            var scope=target.scope();synchronized(scope.lock){
                if(!scope.open)continue;
                if(!returned){scope.throwsBeforeReturn[call.kind]++;continue;}
                scope.returns[call.kind]++;
                if(future==null){scope.errors++;continue;}
                FutureRow row=null;int free=-1;
                for(int i=0;i<scope.futures.length;i++){
                    var seen=scope.futures[i];
                    if(seen==null){if(free<0)free=i;}
                    else if(seen.owner==target.owner()&&seen.kind==call.kind&&seen.caller==call.caller){row=seen;break;}
                }
                if(row==null&&free<0){
                    scope.omissions[call.kind]++;
                    if(scope.firstOmission.isEmpty())scope.firstOmission=Map.of("kind",KINDS[call.kind],"x",call.x,"z",call.z,
                            "caller_id",call.caller.getId(),"reason","eight distinct current worker/caller/kind keys already retained");
                    continue;
                }
                if(row!=null&&row.future!=future&&row.joinsActive>0){
                    scope.omissions[call.kind]++;
                    if(scope.firstOmission.isEmpty())scope.firstOmission=Map.of("kind",KINDS[call.kind],"x",call.x,"z",call.z,
                            "caller_id",call.caller.getId(),"reason","retained original region join is still active on this key");
                    continue;
                }
                long now=System.nanoTime();String observedState=state(future);
                if(row==null){row=new FutureRow();row.owner=target.owner();row.caller=call.caller;row.kind=call.kind;scope.futures[free]=row;}
                else if(row.future!=null&&row.future!=future){
                    switch(state(row.future)){
                        case "pending_at_read" -> scope.replacedPending++;
                        case "cancelled_at_read" -> scope.replacedCancelled++;
                        case "exceptional_at_read" -> scope.replacedExceptional++;
                        default -> scope.replacedDone++;
                    }
                    row.replacements++;
                }
                if(row.future!=future){row.firstCompletedObservedNano=0;row.firstNano=now;row.firstState=observedState;}
                row.future=future;row.x=call.x;row.z=call.z;row.lastNano=now;row.sequence=++scope.futureSequence;
                row.parentOldSequence=target.parentOldSequence();
                row.relation=call.kind==REGION?"actual getOrCreate return inside observed near-fixture isOldChunkAround"
                        :call.kind==SCAN?"same held storage worker; parent old-region future membership not observed"
                        :call.kind==LOAD?"actual held worker and scoped coordinates"
                        :"actual held owner and exact fixture chunk";
                row.lastState=observedState;
                if(row.firstCompletedObservedNano==0&&!row.lastState.equals("pending_at_read"))row.firstCompletedObservedNano=now;
                if(row.first.isEmpty()){
                    var first=new LinkedHashMap<String,Object>();first.put("sequence",row.sequence);first.put("x",row.x);first.put("z",row.z);
                    first.put("nano",Long.toString(now));first.put("state",row.lastState);first.put("role",target.role());row.first=Map.copyOf(first);
                }
            }
        }}catch(Throwable ignored){observationError();}
    }
    public static Join beginJoin(CompletableFuture<?> future){
        try{
            var old=OLD.get();if(old==null||old.scopes.length==0)return null;
            var scopes=new ArrayList<Scope>(MAX_SCOPES);var rows=new ArrayList<FutureRow>(MAX_SCOPES);
            for(var scope:old.scopes)synchronized(scope.lock){
                if(!scope.open)continue;scope.joinCalls++;FutureRow found=null;
                for(var row:scope.futures)if(row!=null&&row.kind==REGION&&row.future==future&&row.caller==Thread.currentThread()){found=row;break;}
                if(found==null){scope.joinUnlinked++;continue;}
                found.joinsActive++;found.joinsStarted++;scopes.add(scope);rows.add(found);
            }
            return scopes.isEmpty()?null:new Join(scopes.toArray(Scope[]::new),rows.toArray(FutureRow[]::new));
        }catch(Throwable ignored){observationError();return null;}
    }
    public static void endJoin(Join call,boolean returned){
        if(call==null)return;
        try{for(int i=0;i<call.scopes.length;i++){var scope=call.scopes[i];synchronized(scope.lock){
            if(!scope.open)continue;var row=call.rows[i];row.joinsActive--;
            if(returned){scope.joinReturns++;row.joinsReturned++;}else{scope.joinThrows++;row.joinsThrew++;}
        }}}catch(Throwable ignored){observationError();}
    }

    public static Run beginRun(Object mailbox){
        try{
            if(active.length==0)return null;var targets=new ArrayList<RunTarget>(MAX_SCOPES);
            for(var scope:active)if(scope.open)for(var worker:scope.workers)if(worker!=null&&worker.mailbox==mailbox){
                synchronized(scope.lock){if(!scope.open)continue;
                    worker.entries++;worker.running++;if(worker.running>1)worker.overlap++;
                    worker.entryNano=System.nanoTime();worker.latestRunner=Thread.currentThread();
                    targets.add(new RunTarget(scope,worker,++worker.epoch));
                }
            }
            return targets.isEmpty()?null:new Run(targets.toArray(RunTarget[]::new));
        }catch(Throwable ignored){observationError();return null;}
    }
    public static void endRun(Run call,boolean returned){
        if(call==null)return;
        try{for(var target:call.targets){var scope=target.scope();synchronized(scope.lock){
            if(!scope.open)continue;var worker=target.worker();worker.exits++;if(!returned)worker.throwsCount++;
            worker.running--;worker.exitNano=System.nanoTime();
            if(worker.epoch==target.epoch()&&worker.latestRunner==call.thread)worker.latestRunner=null;
        }}}catch(Throwable ignored){observationError();}
    }
    public static void entityStatus(Object manager,long chunk,Object value,boolean returned){
        try{for(var scope:active)if(scope.open&&scope.entityManager==manager&&ChunkPos.asLong(scope.x,scope.z)==chunk){
            synchronized(scope.lock){if(!scope.open)continue;
                if(scope.ownerThread!=Thread.currentThread()){scope.wrongThread++;continue;}
                scope.entityStatusCalls++;var row=new LinkedHashMap<>(clock(scope));row.put("original_put_returned",returned);
                row.put("actual_supplied_state",value instanceof Enum<?> e?e.name():"non_enum_unavailable");
                row.put("scope","Original processPendingLoads put for exact fixture chunk; no loading-state requery");
                if(scope.firstEntityStatus.isEmpty())scope.firstEntityStatus=Map.copyOf(row);scope.lastEntityStatus=Map.copyOf(row);
            }
        }}catch(Throwable ignored){observationError();}
    }
    private static Map<String,Object> workerState(Worker worker){
        var row=new LinkedHashMap<String,Object>();row.put("nano",Long.toString(System.nanoTime()));
        row.put("shutdown_requested",worker.shutdown.get());int status=worker.mailboxStatus.get();
        row.put("mailbox_status",status);row.put("closed_bit",(status&1)!=0);row.put("scheduled_bit",(status&2)!=0);
        row.put("atomic_queue_size",worker.queueSize.get());return row;
    }
    private static Map<String,Object> runnerStack(Thread thread){
        var row=new LinkedHashMap<String,Object>();
        if(thread==null){row.put("state","no_active_runner_observed");return row;}
        row.put("thread_id",thread.getId());row.put("thread_name",bounded(thread.getName()));row.put("request_nano",Long.toString(System.nanoTime()));
        try{
            var info=ManagementFactory.getThreadMXBean().getThreadInfo(thread.getId(),MAX_STACK);
            if(info==null){row.put("state","thread_info_unavailable");return row;}
            row.put("state",info.getThreadState().name());var frames=new ArrayList<String>();
            for(var frame:info.getStackTrace())frames.add(bounded(frame.toString()));
            row.put("frames",frames);row.put("depth_limit",MAX_STACK);
            row.put("scope","Latest outstanding original mailbox.run wrapper; shared activity, not causal request membership");
        }catch(Throwable unavailable){row.put("state","stack_unavailable");row.put("error",bounded(unavailable.getClass().getName()));}
        return row;
    }
    public static void finish(Scope scope,String trigger){
        if(scope==null)return;
        var row=new LinkedHashMap<String,Object>();
        var stacks=new ArrayList<Map<String,Object>>(2);
        try{
            Thread[] runners=new Thread[2];
            synchronized(scope.lock){
                if(!scope.open)return;scope.open=false;
                row.put("schema",1);row.put("status","diagnostic_only");row.put("kind",scope.kind);row.put("trigger",bounded(trigger));
                String source=System.getenv("GITHUB_SHA");row.put("source_commit",source==null?"unobserved":bounded(source));
                row.put("chunk_x",scope.x);row.put("chunk_z",scope.z);row.put("armed_nano",Long.toString(scope.armedNano));
                row.put("admission_return_nano",scope.admissionNano==0?"unobserved":Long.toString(scope.admissionNano));row.put("admission_counters",scope.admission);row.put("terminal",clock(scope));
                row.put("binding_failure",scope.bindingFailure);row.put("errors",scope.errors);row.put("wrong_thread",scope.wrongThread);
                row.put("shared_hook_errors_since_arm",HOOK_ERRORS.get()-scope.hookErrorBaseline);
                row.put("first_native_ticket_text",scope.firstTicket);row.put("last_native_ticket_text",scope.lastTicket);
                row.put("matching_landmark_ready_returns",scope.readinessCalls);row.put("first_landmark_ready",scope.firstReadiness);row.put("latest_landmark_ready",scope.lastReadiness);
                row.put("signal_first_operand_returns",scope.signalPolls);row.put("first_signal_operands",scope.firstSignal);row.put("latest_signal_operands",scope.lastSignal);
                row.put("entity_state_put_calls",scope.entityStatusCalls);row.put("first_entity_state_put",scope.firstEntityStatus);row.put("latest_entity_state_put",scope.lastEntityStatus);
                var kinds=new LinkedHashMap<String,Object>();
                for(int i=0;i<KINDS.length;i++)kinds.put(KINDS[i],Map.of("original_entries",scope.requests[i],"original_returns",scope.returns[i],
                        "original_throws_before_return",scope.throwsBeforeReturn[i],"unretained_new_keys",scope.omissions[i]));
                row.put("original_calls",kinds);row.put("near_fixture_old_checks",scope.oldCalls);row.put("outside_old_checks",scope.oldOutside);
                row.put("old_check_returns",scope.oldReturns);row.put("old_check_throws",scope.oldThrows);
                row.put("first_old_check_entry",scope.firstOld);row.put("latest_old_check_entry_or_completion",scope.lastOld);
                row.put("original_region_join_calls",scope.joinCalls);row.put("original_region_join_returns",scope.joinReturns);
                row.put("original_region_join_throws",scope.joinThrows);row.put("original_region_join_identity_unobserved",scope.joinUnlinked);
                row.put("first_unretained_request",scope.firstOmission);
                row.put("replaced_futures",Map.of("done_normally_at_replacement",scope.replacedDone,"pending_at_replacement",scope.replacedPending,
                        "exceptional_at_replacement",scope.replacedExceptional,"cancelled_at_replacement",scope.replacedCancelled));
                var futures=new ArrayList<Map<String,Object>>();
                for(var future:scope.futures)if(future!=null){
                    var value=new LinkedHashMap<String,Object>();value.put("kind",KINDS[future.kind]);value.put("caller_id",future.caller.getId());
                    value.put("caller_name",bounded(future.caller.getName()));value.put("first_return_on_key",future.first);
                    value.put("current_sequence",future.sequence);value.put("current_x",future.x);value.put("current_z",future.z);
                    value.put("current_first_return_nano",Long.toString(future.firstNano));value.put("latest_return_nano",Long.toString(future.lastNano));
                    value.put("current_first_return_state",future.firstState);value.put("latest_return_state",future.lastState);
                    value.put("coordinate_unit",future.kind==REGION?"region":"chunk");String terminal=state(future.future);value.put("terminal_future_state",terminal);
                    if(future.firstCompletedObservedNano==0&&!terminal.equals("pending_at_read"))future.firstCompletedObservedNano=System.nanoTime();
                    value.put("current_first_completion_observed_nano",future.firstCompletedObservedNano==0?"unobserved":Long.toString(future.firstCompletedObservedNano));
                    value.put("completion_time_scope","First observed complete state only; no callback or exact completion-time claim");
                    value.put("key_replacements",future.replacements);value.put("parent_old_call_sequence",future.parentOldSequence);
                    value.put("joins_active_at_snapshot",future.joinsActive);value.put("joins_started",future.joinsStarted);
                    value.put("joins_returned",future.joinsReturned);value.put("joins_threw",future.joinsThrew);value.put("relation",future.relation);
                    futures.add(value);
                }
                row.put("future_limit",MAX_FUTURES);row.put("current_latest_original_futures",futures);
                row.put("future_retention","Current/latest per actual owner/caller/kind; replaces earlier values on that same key. Additional distinct keys are counted as omitted. An omitted blocking identity is unknown.");
                var workers=new ArrayList<Map<String,Object>>();
                for(int i=0;i<scope.workers.length;i++){var worker=scope.workers[i];if(worker==null)continue;
                    var value=new LinkedHashMap<String,Object>();value.put("role",worker.role);value.put("mailbox_name",worker.mailboxName);value.put("dispatcher_class",worker.dispatcherClass);
                    value.put("admission",worker.admission);value.put("terminal",workerState(worker));value.put("run_entries",worker.entries);value.put("run_exits",worker.exits);
                    value.put("run_throws",worker.throwsCount);value.put("run_wrappers_outstanding",worker.running);value.put("overlapping_wrapper_entries",worker.overlap);
                    value.put("last_run_entry_nano",Long.toString(worker.entryNano));value.put("last_run_exit_nano",Long.toString(worker.exitNano));
                    value.put("scope","Same held native worker; shared activity alone is not a dependency or lost-work proof");
                    workers.add(value);runners[i]=worker.latestRunner;
                }
                row.put("workers",workers);
            }
            for(var runner:runners)stacks.add(runnerStack(runner));
            row.put("active_io_runner_snapshots",stacks);
            row.put("limits","Two scopes, two held I/O workers, eight current future keys, one 12-frame terminal stack per observed active worker; no callbacks, new requests, future payload reads, awaits, timing controls or per-tick output.");
            String json=new GsonBuilder().disableHtmlEscaping().setPrettyPrinting().create().toJson(row)+"\n";
            byte[] bytes=json.getBytes(StandardCharsets.UTF_8);
            if(bytes.length>32768||json.lines().anyMatch(line->line.length()>512)){
                LogUtils.getLogger().warn("HG_NATIVE_ASYNC_READINESS_UNAVAILABLE kind={} payload_bound",scope.kind);return;
            }
            // The unchanged native-modern collector uploads this existing sibling directory.
            try{
                Path cwd=Path.of("").toAbsolutePath().normalize();
                String profile=switch(cwd.getFileName().toString()){
                    case "gametest-world" -> "full";
                    case "gametest-without-society" -> "without-society";
                    default -> null;
                };
                if(profile==null)LogUtils.getLogger().warn("HG_NATIVE_ASYNC_READINESS_FILE_UNAVAILABLE kind={} unexpected_working_directory",scope.kind);
                else{
                    Path output=cwd.getParent().resolve("modern-native-evidence");Files.createDirectories(output);
                    Files.write(output.resolve(profile+"-"+scope.kind+"-async-readiness.json"),bytes);
                }
            }catch(Throwable unavailable){
                LogUtils.getLogger().warn("HG_NATIVE_ASYNC_READINESS_FILE_UNAVAILABLE kind={} error={}",scope.kind,unavailable.getClass().getName());
            }
            LogUtils.getLogger().info("HG_NATIVE_ASYNC_READINESS {}",json);
        }catch(Throwable unavailable){
            try{LogUtils.getLogger().warn("HG_NATIVE_ASYNC_READINESS_UNAVAILABLE kind={} error={}",scope.kind,unavailable.getClass().getName());}catch(Throwable ignored){observationError();}
        }finally{
            try{
                synchronized(REGISTRY){var kept=new ArrayList<Scope>(MAX_SCOPES);for(var existing:active)if(existing!=scope)kept.add(existing);active=kept.toArray(Scope[]::new);}
                synchronized(scope.lock){
                    scope.open=false;scope.level=null;scope.helper=null;scope.chunkMap=null;scope.entityManager=null;scope.entityStorage=null;
                    for(var future:scope.futures)if(future!=null){future.future=null;future.owner=null;future.caller=null;}
                    for(var worker:scope.workers)if(worker!=null){worker.owner=null;worker.mailbox=null;worker.latestRunner=null;worker.shutdown=null;worker.mailboxStatus=null;worker.queueSize=null;}
                }
            }catch(Throwable ignored){observationError();}
        }
    }
    private NativeAsyncReadinessObservation(){}
}
