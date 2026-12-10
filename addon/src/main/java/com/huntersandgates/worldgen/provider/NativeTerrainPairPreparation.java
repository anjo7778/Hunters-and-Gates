package com.huntersandgates.worldgen.provider;

import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.*;
import java.util.function.Consumer;

/** Existing detached native queries only. Workers never publish to an owner
 * cache; the calling owner receives each measured pair in its requested order. */
public final class NativeTerrainPairPreparation {
    public record Measured(CityTerrainSurvey.Point at,CityTerrainSurvey.Heights heights){
        public Measured{Objects.requireNonNull(at);Objects.requireNonNull(heights);}
    }
    private NativeTerrainPairPreparation(){}
    public static void prepare(CityPlanningIntegration.HeightSource source,List<CityTerrainSurvey.Point> coordinates,
            int maximum,Consumer<Measured> publish,String workerName){
        Objects.requireNonNull(source);Objects.requireNonNull(publish);Objects.requireNonNull(workerName);
        var inputs=List.copyOf(coordinates);
        if(maximum<1||inputs.size()>maximum)throw new IllegalStateException("Native input coordinate budget exceeded");
        if(inputs.isEmpty()||!source.supportsParallelPairs())return;
        var workers=Executors.newFixedThreadPool(2,task->{var thread=new Thread(task,workerName);thread.setDaemon(true);return thread;});
        var pending=new ArrayDeque<Future<Measured>>();
        try{
            for(var at:inputs){
                pending.addLast(workers.submit(()->new Measured(at,source.pair(at.x(),at.z()))));
                if(pending.size()>=4)publish(pending.removeFirst(),publish);
            }
            while(!pending.isEmpty())publish(pending.removeFirst(),publish);
        }finally{workers.shutdownNow();}
    }
    private static void publish(Future<Measured> future,Consumer<Measured> publisher){
        try{publisher.accept(future.get());}
        catch(InterruptedException interrupted){Thread.currentThread().interrupt();throw new IllegalStateException("Native terrain input preparation interrupted",interrupted);}
        catch(ExecutionException failed){
            var cause=failed.getCause();if(cause instanceof RuntimeException error)throw error;if(cause instanceof Error error)throw error;
            throw new IllegalStateException("Original native terrain input failed",cause);
        }
    }
}
