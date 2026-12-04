package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.world.level.ChunkPos;

/** Reads existing readiness only after the original diagonal setup bound fails. */
final class NativeTrafficReadinessFailureObservation {
    private static final int MAX_CHUNKS=64,MAX_BYTES=128*1024;
    private NativeTrafficReadinessFailureObservation(){}

    static void failed(GameTestHelper helper,int minX,int maxX,int minZ,int maxZ,
            int y,int setupTicks,long setupStartedNanos){
        try{
            long cells=((long)maxX-minX+1)*((long)maxZ-minZ+1);
            if(cells<1||cells>MAX_CHUNKS){
                System.out.println("HG_NATIVE_TRAFFIC_READINESS_UNAVAILABLE region_bound");return;
            }
            long began=System.nanoTime();
            var level=helper.getLevel();
            var report=new LinkedHashMap<String,Object>();
            report.put("kind","read_only_diagonal_native_readiness_failure_v1");
            report.put("source_commit",System.getenv("GITHUB_SHA"));
            report.put("original_bound_already_failed",true);
            report.put("original_setup_tick_bound",4000);
            report.put("original_setup_wall_seconds",30);
            report.put("setup_ticks",setupTicks);
            report.put("elapsed_nanos_since_setup_started",began-setupStartedNanos);
            report.put("game_test_tick",helper.getTick());
            report.put("native_game_time",level.getGameTime());
            report.put("native_server_tick",level.getServer().getTickCount());
            report.put("scope","Terminal reads of existing holders and readiness; no loading, tickets, tasks, waits or motion");
            report.put("snapshot_reads_are_not_atomic",true);
            var chunks=new ArrayList<Map<String,Object>>();
            for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++){
                var row=new LinkedHashMap<String,Object>();
                long key=ChunkPos.asLong(x,z);
                row.put("x",x);row.put("z",z);
                row.put("forced",level.getForcedChunks().contains(key));
                row.put("entities_loaded",level.areEntitiesLoaded(key));
                row.put("position_entity_ticking",level.isPositionEntityTicking(new BlockPos(x*16+8,y,z*16+8)));
                row.put("full_chunk_now",level.getChunkSource().getChunkNow(x,z)!=null);
                var holder=level.getChunkSource().chunkMap.getVisibleChunkIfPresent(key);
                row.put("visible_holder",holder!=null);
                if(holder!=null){
                    row.put("ticket_level",holder.getTicketLevel());
                    row.put("queue_level",holder.getQueueLevel());
                    row.put("generation_references",holder.getGenerationRefCount());
                    row.put("ticket_target_full_status",String.valueOf(holder.getFullStatus()));
                    row.put("latest_completed_generation_status",read(()->String.valueOf(holder.getLatestStatus())));
                    row.put("persisted_status",read(()->String.valueOf(holder.getPersistedStatus())));
                    row.put("full_future",future(holder.getFullChunkFuture()));
                    row.put("ticking_future",future(holder.getTickingChunkFuture()));
                    row.put("entity_ticking_future",future(holder.getEntityTickingChunkFuture()));
                }
                chunks.add(row);
            }
            report.put("chunks",chunks);
            report.put("capture_nanos",System.nanoTime()-began);
            report.put("capture_timing_scope","Existing-state reads only; excludes serialization and output");
            byte[] bytes=(new GsonBuilder().setPrettyPrinting().serializeNulls().create().toJson(report)+"\n")
                .getBytes(StandardCharsets.UTF_8);
            if(bytes.length>MAX_BYTES){
                System.out.println("HG_NATIVE_TRAFFIC_READINESS_UNAVAILABLE byte_bound");return;
            }
            Path cwd=Path.of("").toAbsolutePath().normalize();
            String profile=switch(cwd.getFileName().toString()){
                case "gametest-world"->"full";
                case "gametest-without-society"->"without-society";
                default->null;
            };
            if(profile!=null){
                Path output=cwd.getParent().resolve("modern-native-evidence");
                Files.createDirectories(output);
                Files.write(output.resolve(profile+"-diagonal-readiness-failure.json"),bytes);
            }else System.out.println("HG_NATIVE_TRAFFIC_READINESS_FILE_UNAVAILABLE unexpected_working_directory");
            System.out.println("HG_NATIVE_TRAFFIC_READINESS_FAILURE_BEGIN");
            System.out.print(new String(bytes,StandardCharsets.UTF_8));
            System.out.println("HG_NATIVE_TRAFFIC_READINESS_FAILURE_END");
        }catch(Exception|LinkageError unavailable){
            System.out.println("HG_NATIVE_TRAFFIC_READINESS_UNAVAILABLE "+unavailable.getClass().getSimpleName());
        }
    }

    private static Object read(java.util.function.Supplier<?> getter){
        try{return getter.get();}
        catch(RuntimeException|LinkageError unavailable){return Map.of("read_error",unavailable.getClass().getSimpleName());}
    }

    private static String future(CompletableFuture<? extends ChunkResult<?>> future){
        if(future==null)return "absent";
        if(!future.isDone())return "pending";
        try{
            ChunkResult<?> result=future.getNow(null);
            return result==null?"completed_null":result.isSuccess()?"completed_success":"completed_unavailable";
        }catch(RuntimeException failure){return "completed_exception:"+failure.getClass().getSimpleName();}
    }
}
