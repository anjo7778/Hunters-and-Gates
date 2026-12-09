package com.huntersandgates.test.city;

import com.huntersandgates.food.FoodSavedData;
import com.huntersandgates.food.world.FoodDistrictPlan;
import com.huntersandgates.food.world.FoodWorldActors;
import java.util.*;
import me.daddychurchill.CityWorld.api.CityWorldAPI;
import me.daddychurchill.CityWorld.api.LotInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/** Bounded original metadata discovery only. Metadata ranks a scene; it never
 * certifies construction, a parking endpoint, a road or a pedestrian path. The
 * server subsequently loads one declared 144-chunk scene and applies all of
 * those original physical checks. This planner places or removes no blocks. */
final class NativeRegionalFoodScenePlanner {
    private static final int MAX_LOTS=16,MAX_QUERIES=1024,MAX_CASES=64;
    private static final BlockPos DISCOVERY_ANCHOR=new BlockPos(4096,0,0);
    record Selection(List<ChunkPos> chunks,ChunkPos source,ChunkPos destination,
                     ChunkPos storefront,Map<String,Object> observations) {}
    record GuardCoverage(boolean covered,Map<String,Object> receipt) {}
    private record Candidate(ChunkPos source,ChunkPos destination,ChunkPos storefront,
                             BlockPos district,List<ChunkPos> chunks,int occupiedColumns,
                             int unknownColumns,Map<String,Integer> nativeTypes) {}
    private final ServerLevel level;
    private final Map<ChunkPos,Optional<LotInfo>> metadata=new LinkedHashMap<>();
    private final Set<Long> relativeColumns=new LinkedHashSet<>();
    private int additionalQueries;
    private NativeRegionalFoodScenePlanner(ServerLevel level){
        this.level=level;
        for(var placement:FoodSavedData.createPlan("regional_native",BlockPos.ZERO).placements()){
            var p=placement.position();relativeColumns.add(key(p.getX(),p.getZ()));
        }
    }
    static Selection discover(ServerLevel level){return new NativeRegionalFoodScenePlanner(level).discover();}
    private Selection discover(){
        if(level.getServer().isSameThread())throw new IllegalStateException("Native metadata discovery must remain off the server thread");
        var center=CityWorldAPI.nearestCity(level,DISCOVERY_ANCHOR,4096,120_000L).orElseThrow();
        var shops=CityWorldAPI.findLots(level,center,l->l.lotClass().equals("StoreBuildingLot")&&l.isShop(),512,MAX_LOTS,60_000L);
        var parking=CityWorldAPI.findLots(level,center,l->l.lotClass().equals("ParkingLot")&&!l.isSchematic(),512,MAX_LOTS,60_000L);
        for(var lot:shops)metadata.put(lot.chunk(),Optional.of(lot));
        for(var lot:parking)metadata.put(lot.chunk(),Optional.of(lot));
        if(shops.isEmpty()||parking.size()<2)throw new IllegalStateException("Bounded native metadata has no source parking and receiving parking/storefront");
        var candidates=new ArrayList<Candidate>();
        // A different source lot gets a candidate before another road-side
        // variant of an earlier lot. Exact physical variants are observed later.
        for(int[] direction:new int[][]{{-1,0},{1,0},{0,-1},{0,1}})for(var source:parking){
            if(candidates.size()>=MAX_CASES)break;
            var cp=source.chunk();var road=new ChunkPos(cp.x+direction[0],cp.z+direction[1]);
            if(!lot(road).map(LotInfo::isRoad).orElse(false))continue;
            int x=direction[0]<0?cp.getMinBlockX()+1:direction[0]>0?cp.getMaxBlockX()-1:cp.getMinBlockX()+7;
            int z=direction[1]<0?cp.getMinBlockZ()+1:direction[1]>0?cp.getMaxBlockZ()-1:cp.getMinBlockZ()+7;
            var district=new BlockPos(x+22,source.streetLevel()+2,z-21);
            var footprint=columns(district);var types=new TreeMap<String,Integer>();int occupied=0,unknown=0;
            for(var entry:footprint.entrySet()){
                var original=lot(entry.getKey()).orElse(null);
                if(original==null){unknown+=entry.getValue();continue;}
                types.merge(original.lotClass(),entry.getValue(),Integer::sum);
                if(!Set.of("NatureLot","VanillaNatureLot").contains(original.lotClass()))occupied+=entry.getValue();
            }
            Candidate best=null;
            for(var destination:parking){
                if(destination.chunk().equals(cp)||distance(cp,destination.chunk())>8)continue;
                for(var shop:shops){
                    if(distance(destination.chunk(),shop.chunk())>2)continue;
                    if(footprint.containsKey(cp)||footprint.containsKey(destination.chunk())||footprint.containsKey(shop.chunk()))continue;
                    var scene=scene(footprint.keySet(),cp,destination.chunk(),shop.chunk());if(scene==null)continue;
                    var next=new Candidate(cp,destination.chunk(),shop.chunk(),district,scene,occupied,unknown,Map.copyOf(types));
                    if(best==null||distance(cp,next.destination)<distance(cp,best.destination))best=next;
                }
            }
            if(best!=null)candidates.add(best);
        }
        // Occupied native lots are penalized rather than relabeled as empty.
        // A low score is only a search hint: original preflight must still pass.
        candidates.sort(Comparator.comparingInt(Candidate::unknownColumns).thenComparingInt(Candidate::occupiedColumns)
                .thenComparingInt(c->c.source.x).thenComparingInt(c->c.source.z)
                .thenComparingInt(c->c.district.getX()).thenComparingInt(c->c.district.getZ()));
        var rows=new ArrayList<Map<String,Object>>();
        for(var candidate:candidates){
            var row=new LinkedHashMap<String,Object>();row.put("source_parking_chunk",coordinates(candidate.source));
            row.put("destination_parking_chunk",coordinates(candidate.destination));row.put("storefront_chunk",coordinates(candidate.storefront));
            row.put("district_origin",List.of(candidate.district.getX(),candidate.district.getY(),candidate.district.getZ()));
            row.put("occupied_native_columns",candidate.occupiedColumns);row.put("unknown_columns",candidate.unknownColumns);
            row.put("original_native_types",candidate.nativeTypes);rows.add(row);
        }
        var observations=new LinkedHashMap<String,Object>();
        observations.put("scope","original metadata ranking only; physical approval remains mandatory; no terrain edits");
        observations.put("seed",level.getSeed());
        observations.put("discovery_anchor",List.of(DISCOVERY_ANCHOR.getX(),DISCOVERY_ANCHOR.getY(),DISCOVERY_ANCHOR.getZ()));
        observations.put("native_city_center",List.of(center.getX(),center.getY(),center.getZ()));
        observations.put("nearest_city_radius",4096);observations.put("lot_search_radius",512);
        observations.put("maximum_parking_lots",MAX_LOTS);observations.put("maximum_storefront_lots",MAX_LOTS);
        observations.put("maximum_additional_metadata_queries",MAX_QUERIES);observations.put("additional_metadata_queries",additionalQueries);
        observations.put("complete_normal_footprint_columns",relativeColumns.size());
        observations.put("parking_chunks",parking.stream().map(p->coordinates(p.chunk())).toList());
        observations.put("storefront_chunks",shops.stream().map(s->coordinates(s.chunk())).toList());
        observations.put("maximum_candidate_cases",MAX_CASES);observations.put("candidates",rows);
        if(candidates.isEmpty())return new Selection(List.of(),null,null,null,observations);
        var chosen=candidates.getFirst();
        return new Selection(chosen.chunks,chosen.source,chosen.destination,chosen.storefront,observations);
    }
    private Optional<LotInfo> lot(ChunkPos cp){
        var known=metadata.get(cp);if(known!=null)return known;
        if(additionalQueries>=MAX_QUERIES)throw new IllegalStateException("Native regional metadata search exceeded its declared1024-query bound");
        additionalQueries++;var observed=CityWorldAPI.lotAt(level,cp.getMiddleBlockPosition(64));metadata.put(cp,observed);return observed;
    }
    private Map<ChunkPos,Integer> columns(BlockPos origin){
        var result=new LinkedHashMap<ChunkPos,Integer>();
        for(long column:relativeColumns){int x=(int)(column>>32),z=(int)column;
            result.merge(new ChunkPos(Math.floorDiv(origin.getX()+x,16),Math.floorDiv(origin.getZ()+z,16)),1,Integer::sum);}
        return result;
    }
    private static List<ChunkPos> scene(Set<ChunkPos> footprint,ChunkPos source,ChunkPos destination,ChunkPos shop){
        var required=new HashSet<>(footprint);required.add(shop);
        // A permitted 24-block short walk can move within that radius of its
        // target. Both native pedestrian adapters then require body +/-40 and
        // target +/-8. Four surrounding chunks cover the potential64-block
        // search envelope inside each endpoint lot. Exact observed doorway
        // and service positions are checked again before commissioning.
        for(var endpoint:List.of(source,destination,shop))for(int dx=-4;dx<=4;dx++)for(int dz=-4;dz<=4;dz++)
            required.add(new ChunkPos(endpoint.x+dx,endpoint.z+dz));
        int minX=required.stream().mapToInt(c->c.x).min().orElseThrow(),maxX=required.stream().mapToInt(c->c.x).max().orElseThrow();
        int minZ=required.stream().mapToInt(c->c.z).min().orElseThrow(),maxZ=required.stream().mapToInt(c->c.z).max().orElseThrow();
        if(maxX-minX>=12||maxZ-minZ>=12)return null;
        minX-=(12-(maxX-minX+1))/2;minZ-=(12-(maxZ-minZ+1))/2;
        var scene=new ArrayList<ChunkPos>();for(int z=0;z<12;z++)for(int x=0;x<12;x++)scene.add(new ChunkPos(minX+x,minZ+z));
        return List.copyOf(scene);
    }
    static GuardCoverage guardCoverage(List<ChunkPos> scene,FoodDistrictPlan plan,BlockPos sourceService,
            BlockPos destinationService,BlockPos doorway){
        var required=new HashSet<ChunkPos>();
        for(var placement:plan.placements())required.add(new ChunkPos(placement.position()));
        var warehouse=plan.sites().stream().filter(s->s.kind().equals("WAREHOUSE")).findFirst().orElseThrow();
        var transfer=new BlockPos(plan.origin().getX()-2,warehouse.floorOrigin().getY()+1,warehouse.floorOrigin().getZ()-2);
        // Cover every position at which either original short-walk guard can
        // run, including detours within its24-block target distance. This is
        // stronger than padding only the endpoint's own floor column.
        for(var target:List.of(sourceService,transfer,destinationService,doorway))pad(required,target,24+40);
        pad(required,warehouse.loadingDock(),40);
        for(var point:FoodWorldActors.districtRoute(plan,warehouse.loadingDock(),transfer))pad(required,point,40);
        for(var point:FoodWorldActors.districtRoute(plan,transfer,warehouse.loadingDock()))pad(required,point,40);
        int minX=required.stream().mapToInt(c->c.x).min().orElseThrow(),maxX=required.stream().mapToInt(c->c.x).max().orElseThrow();
        int minZ=required.stream().mapToInt(c->c.z).min().orElseThrow(),maxZ=required.stream().mapToInt(c->c.z).max().orElseThrow();
        boolean covered=new HashSet<>(scene).containsAll(required);
        return new GuardCoverage(covered,Map.of("covered",covered,"body_search_radius",40,"target_search_radius",8,
                "maximum_local_walk",24,"required_chunks",required.size(),"required_chunk_bounds",List.of(minX,minZ,maxX,maxZ),
                "minimum_rectangle_chunks",(maxX-minX+1)*(maxZ-minZ+1)));
    }
    private static void pad(Set<ChunkPos> required,BlockPos point,int radius){
        for(int x=Math.floorDiv(point.getX()-radius,16);x<=Math.floorDiv(point.getX()+radius,16);x++)
            for(int z=Math.floorDiv(point.getZ()-radius,16);z<=Math.floorDiv(point.getZ()+radius,16);z++)required.add(new ChunkPos(x,z));
    }
    private static int distance(ChunkPos a,ChunkPos b){return Math.abs(a.x-b.x)+Math.abs(a.z-b.z);}
    private static List<Integer> coordinates(ChunkPos cp){return List.of(cp.x,cp.z);}
    private static long key(int x,int z){return ((long)x<<32)|(z&0xffffffffL);}
}
