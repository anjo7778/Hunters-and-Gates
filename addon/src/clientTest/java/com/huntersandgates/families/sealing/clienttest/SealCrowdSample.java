package com.huntersandgates.families.sealing.clienttest;

import com.google.gson.GsonBuilder;
import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.sealing.SealArrayController;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Bounded diagnostic of two genuine four-caster production scenes. It does not
 * create/refill/reset a source or substitute for the native repeated-duel test.
 */
final class SealCrowdSample {
    private static final Map<String,Map<String,Object>> RESULTS=new LinkedHashMap<>();
    private final SealClientFixture scene;
    private final String id;
    private final Set<UUID> sources;
    private final long start;
    private final List<Double> frames=new ArrayList<>(),ticks=new ArrayList<>();
    private long previousFrame,lastTick=-1;
    private int maxControllers,maxNodes;
    private volatile boolean active=true;
    private Map<String,Object> result;

    SealCrowdSample(SealClientFixture scene,String id) {
        this.scene=scene;this.id=id;start=scene.hero.serverLevel().getGameTime();
        if(!Set.of("sealing_seal_reading","sealing_counter_sigil").contains(id))throw new IllegalArgumentException("Unknown crowd scenario");
        sources=Set.copyOf(scene.arrays.stream().map(SealArrayController::getUUID).toList());
        SealClientFixture.require(sources.size()==4,"Crowd sampling requires four actual independently paid arrays");
    }
    synchronized void rendered(RenderLevelStageEvent event) {
        var client=Minecraft.getInstance();
        if(!active||event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES||client.level==null||client.screen!=null)return;
        int controllers=0,nodes=0;
        if(!FamilyRenderAudit.inFrame("sealing_interlocking_seal_array","seal_script_array"))return;
        for(var entity:client.level.entitiesForRendering())if(entity instanceof SealArrayController array
            &&sources.contains(array.getUUID())&&event.getFrustum().isVisible(array.getBoundingBoxForCulling())) {
            controllers++;nodes+=array.nodes().size();
        }
        maxControllers=Math.max(maxControllers,controllers);maxNodes=Math.max(maxNodes,nodes);
        // Include only frames where all real production controllers are drawn.
        // This is submitted geometry, not a claim that every anchor is on-screen.
        long now=System.nanoTime();
        if(controllers==4&&nodes==24&&previousFrame!=0&&frames.size()<2048)frames.add((now-previousFrame)/1e6);
        previousFrame=controllers==4&&nodes==24?now:0;
    }
    synchronized boolean poll(ServerPlayer player) {
        scene.healthy();
        SealClientFixture.require(player==scene.hero&&active,"Crowd poll retains its exact native scene");
        SealClientFixture.require(scene.arrays.size()==4&&scene.arrays.stream().allMatch(array->array.leaseValid()&&array.nodes().size()==6),
            "Every sampled native tick retains four real leased six-node arrays");
        long tick=player.server.getTickCount();
        if(tick!=lastTick) {
            lastTick=tick;long nanos=player.server.getTickTimesNanos()[(int)((tick-1+100)%100)];
            if(nanos>0&&ticks.size()<128)ticks.add(nanos/1e6);
        }
        return player.serverLevel().getGameTime()-start>=40;
    }
    synchronized void finish() {
        active=false;
        SealClientFixture.require(frames.size()>=30&&ticks.size()>=20&&maxControllers==4&&maxNodes==24,
            "Crowded render acceptance requires real production frames and completed native tick samples");
        result=new LinkedHashMap<>();result.put("native_preparation_casts",4);result.put("controllers",maxControllers);
        result.put("native_preparation_mana_spent",scene.preparationManaSpent);
        result.put("logical_nodes_submitted",maxNodes);result.put("observed_game_ticks",scene.hero.serverLevel().getGameTime()-start);
        result.put("frame_interval_ms",stats(frames));result.put("completed_server_tick_ms",stats(ticks));
        result.put("scope","Two independently initialized four-caster scenes; actual warm production render submissions and native completed ticks. Integrated-server contention and normal GC are included; no FPS superiority or three-cycle client claim.");
    }
    synchronized void afterCleanup() {
        SealClientFixture.require(result!=null&&!active&&scene.sourcesClosed(),
            "All crowd sources and registered fixture players close before later performance scenarios");
        result.put("remaining_server_controllers",0);result.put("remaining_registered_peers",0);
        if(RESULTS.size()>=2&&!RESULTS.containsKey(id))throw new AssertionError("Unbounded crowd evidence");
        RESULTS.put(id,Map.copyOf(result));
        var document=Map.of("schema",1,"source_commit",System.getenv().getOrDefault("GITHUB_SHA","local"),
            "status",RESULTS.size()==2?"passed":"partial","scenarios",Map.copyOf(RESULTS));
        try {
            var output=Minecraft.getInstance().gameDirectory.toPath().resolve("client-evidence/sealing-crowd-performance.json");
            Files.createDirectories(output.getParent());Files.writeString(output,new GsonBuilder().setPrettyPrinting().create().toJson(document));
        } catch(java.io.IOException error) { throw new IllegalStateException("Cannot preserve actual Sealing crowd evidence",error); }
    }
    boolean clientSourcesGone() {
        var level=Minecraft.getInstance().level;if(level==null)return false;
        for(var entity:level.entitiesForRendering())if(sources.contains(entity.getUUID()))return false;
        return true;
    }
    private static Map<String,Object> stats(List<Double> samples) {
        var sorted=samples.stream().sorted().toList();
        return Map.of("samples",sorted.size(),"mean",sorted.stream().mapToDouble(Double::doubleValue).average().orElseThrow(),
            "p50",sorted.get((sorted.size()-1)/2),"p95",sorted.get((int)((sorted.size()-1)*.95)),
            "p99",sorted.get((int)((sorted.size()-1)*.99)),"max",sorted.getLast());
    }
}
