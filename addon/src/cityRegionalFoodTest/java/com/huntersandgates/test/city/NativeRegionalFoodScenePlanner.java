package com.huntersandgates.test.city;

import com.huntersandgates.food.FoodSavedData;
import com.huntersandgates.food.world.FoodDistrictPlan;
import com.huntersandgates.food.world.FoodWorldActors;
import com.huntersandgates.transport.service.RoadVehicleRoute;
import java.util.*;
import me.daddychurchill.CityWorld.api.CityWorldAPI;
import me.daddychurchill.CityWorld.api.LotInfo;
import me.daddychurchill.CityWorld.worldgen.CitySites;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.entity.Mob;

/** Bounded original metadata discovery only. Metadata ranks a scene; it never
 * certifies construction, a parking endpoint, a road or a pedestrian path. The
 * server charges an initial physical probe to the same144-chunk ledger, then
 * freezes the measured full scene before construction or movement. All of
 * those original physical checks remain. This planner edits no blocks. */
final class NativeRegionalFoodScenePlanner {
    private static final int MAX_LOTS=16,MAX_QUERIES=1024,MAX_CASES=64;
    // Retained original pure context forecast: ranks3/4 tie on three generic
    // urban maps and original distance breaks the tie. No online forecast,
    // extra lot query, or physical approval follows from this ranking.
    private static final int DISCOVERY_RADIUS=4096,CACHED_SITE_RANK=3;
    private static final long DISCOVERY_MILLIS=120_000L;
    private static final int[][] DIRECTIONS={{-1,0},{1,0},{0,-1},{0,1}};
    private static final BlockPos DISCOVERY_ANCHOR=new BlockPos(4096,0,0);
    record Selection(List<ChunkPos> chunks,ChunkPos source,ChunkPos destination,
                     ChunkPos storefront,Map<String,Object> observations) {}
    record GuardCoverage(boolean covered,Set<ChunkPos> required,Map<String,Object> receipt) {}
    private record Candidate(ChunkPos source,ChunkPos destination,ChunkPos storefront,
                             BlockPos district,List<ChunkPos> chunks,int occupiedColumns,
                             int unknownColumns,Map<String,Integer> nativeTypes) {}
    private record SceneAllocation(List<ChunkPos> chunks,List<Integer> requiredBounds) {
        boolean fits(){return !chunks.isEmpty();}
        int width(){return requiredBounds.get(2)-requiredBounds.get(0)+1;}
        int depth(){return requiredBounds.get(3)-requiredBounds.get(1)+1;}
    }
    private final ServerLevel level;
    private final Map<ChunkPos,Optional<LotInfo>> metadata=new LinkedHashMap<>();
    private final Map<String,Object> observations=new LinkedHashMap<>();
    private final Set<Long> relativeColumns=new LinkedHashSet<>();
    private int additionalQueries,cachedSiteReads,lotQueries;
    private NativeRegionalFoodScenePlanner(ServerLevel level){
        this.level=level;
        for(var placement:FoodSavedData.createPlan("regional_native",BlockPos.ZERO).placements()){
            var p=placement.position();relativeColumns.add(key(p.getX(),p.getZ()));
        }
    }
    static Selection discover(ServerLevel level){return new NativeRegionalFoodScenePlanner(level).discover();}
    private Selection discover(){
        if(level.getServer().isSameThread())throw new IllegalStateException("Native metadata discovery must remain off the server thread");
        observations.put("scope","original metadata ranking only; physical approval remains mandatory; no terrain edits");
        observations.put("seed",level.getSeed());
        observations.put("discovery_anchor",List.of(DISCOVERY_ANCHOR.getX(),DISCOVERY_ANCHOR.getY(),DISCOVERY_ANCHOR.getZ()));
        observations.put("nearest_city_radius",DISCOVERY_RADIUS);observations.put("nearest_city_budget_ms",DISCOVERY_MILLIS);
        observations.put("lot_search_radius",512);observations.put("maximum_parking_lots",MAX_LOTS);
        observations.put("maximum_storefront_lots",MAX_LOTS);observations.put("maximum_candidate_cases",MAX_CASES);
        observations.put("maximum_additional_metadata_queries",MAX_QUERIES);
        observations.put("additional_query_accounting","one shared1024 budget for read-only cached-site lookups and later original lotAt queries; no separate per-city budget");
        try{return discoverBounded();}
        catch(Exception failure){
            observations.put("failure",failure.toString());recordQueryCounts();
            return new Selection(List.of(),null,null,null,Map.copyOf(observations));
        }
    }
    private Selection discoverBounded(){
        var nearest=CityWorldAPI.nearestCity(level,DISCOVERY_ANCHOR,DISCOVERY_RADIUS,DISCOVERY_MILLIS)
                .orElseThrow(()->new IllegalStateException("Original nearest-city discovery returned no accepted city within4096"));
        observations.put("original_nearest_city_center",List.of(nearest.getX(),nearest.getY(),nearest.getZ()));
        var center=nextCachedCity(nearest);
        observations.put("native_city_center",List.of(center.getX(),center.getY(),center.getZ()));
        var parking=CityWorldAPI.findLots(level,center,l->l.lotClass().equals("ParkingLot")&&!l.isSchematic(),512,MAX_LOTS,60_000L);
        observations.put("parking_query_count",1);observations.put("parking_chunks",parking.stream().map(p->coordinates(p.chunk())).toList());
        // Spend the same single bounded storefront query around an original
        // parking lot. A city-center query can exhaust its16 results on stores
        // too far from every returned parking lot before reaching the relevant
        // roadside stores. The deterministic medoid favors the whole observed
        // parking cluster, without an additional query or a new city search.
        var storefrontAnchor=parking.isEmpty()?center:parking.stream().min(
                Comparator.comparingLong((LotInfo p)->parking.stream().mapToLong(q->squaredChunkDistance(p.chunk(),q.chunk())).sum())
                        .thenComparingInt(p->p.chunk().x).thenComparingInt(p->p.chunk().z))
                .orElseThrow().chunk().getMiddleBlockPosition(center.getY());
        var shops=CityWorldAPI.findLots(level,storefrontAnchor,l->l.lotClass().equals("StoreBuildingLot")&&l.isShop(),512,MAX_LOTS,60_000L);
        observations.put("storefront_query_count",1);observations.put("storefront_chunks",shops.stream().map(s->coordinates(s.chunk())).toList());
        observations.put("storefront_search_anchor",List.of(storefrontAnchor.getX(),storefrontAnchor.getY(),storefrontAnchor.getZ()));
        observations.put("storefront_search_policy","one original query centered on the deterministic medoid of the original parking lots");
        for(var lot:shops)metadata.put(lot.chunk(),Optional.of(lot));
        for(var lot:parking)metadata.put(lot.chunk(),Optional.of(lot));
        if(shops.isEmpty()||parking.size()<2)throw new IllegalStateException("Bounded native metadata has no source parking and receiving parking/storefront");
        var nativeRoads=new LinkedHashMap<ChunkPos,List<ChunkPos>>();
        for(var parkingLot:parking){
            var cp=parkingLot.chunk();var roads=new ArrayList<ChunkPos>();
            for(var d:DIRECTIONS){var neighbor=new ChunkPos(cp.x+d[0],cp.z+d[1]);
                if(lot(neighbor).map(LotInfo::isRoad).orElse(false))roads.add(neighbor);}
            nativeRoads.put(cp,List.copyOf(roads));
        }
        var candidates=new ArrayList<Candidate>();
        var sourceSides=new ArrayList<Map<String,Object>>();
        // A different source lot gets a candidate before another road-side
        // variant of an earlier lot. Exact physical variants are observed later.
        for(int[] direction:DIRECTIONS)for(var source:parking){
            if(sourceSides.size()>=MAX_CASES)break;
            var cp=source.chunk();var road=new ChunkPos(cp.x+direction[0],cp.z+direction[1]);
            var originalRoad=lot(road);var side=new LinkedHashMap<String,Object>();
            side.put("source_parking_chunk",coordinates(cp));side.put("adjacent_chunk",coordinates(road));
            side.put("adjacent_native_type",originalRoad.map(LotInfo::lotClass).orElse("unknown"));
            side.put("adjacent_native_road",originalRoad.map(LotInfo::isRoad).orElse(false));sourceSides.add(side);
            if(!originalRoad.map(LotInfo::isRoad).orElse(false))continue;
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
            side.put("district_origin",List.of(district.getX(),district.getY(),district.getZ()));
            side.put("occupied_native_columns",occupied);side.put("unknown_columns",unknown);side.put("original_native_types",types);
            Candidate best=null;
            int nearbyParking=0,withoutRoad=0,pairs=0,distanceRejections=0,protectedHints=0,allocationRejections=0,accepted=0;
            long nearestLowerBound=Long.MAX_VALUE;SceneAllocation smallestRejected=null;
            for(var destination:parking){
                var destinationRoads=nativeRoads.get(destination.chunk());
                if(destination.chunk().equals(cp)||distance(cp,destination.chunk())>8)continue;
                if(destinationRoads.isEmpty()){withoutRoad++;continue;}
                nearbyParking++;
                for(var shop:shops){
                    pairs++;long lowerBound=minimumDeclaredWalkSquared(destination.chunk(),shop.chunk());
                    nearestLowerBound=Math.min(nearestLowerBound,lowerBound);
                    if(lowerBound>24L*24){distanceRejections++;continue;}
                    if(footprint.containsKey(cp)||footprint.containsKey(destination.chunk())||footprint.containsKey(shop.chunk()))protectedHints++;
                    var roads=new ArrayList<>(nativeRoads.get(cp));roads.addAll(destinationRoads);
                    var allocation=probe(cp,destination.chunk(),shop.chunk(),roads);
                    if(!allocation.fits()){
                        allocationRejections++;
                        if(smallestRejected==null||allocation.width()*allocation.depth()<smallestRejected.width()*smallestRejected.depth())smallestRejected=allocation;
                        continue;
                    }
                    accepted++;
                    var next=new Candidate(cp,destination.chunk(),shop.chunk(),district,allocation.chunks,occupied,unknown,Map.copyOf(types));
                    if(best==null||distance(cp,next.destination)<distance(cp,best.destination))best=next;
                }
            }
            side.put("nearby_destination_parking",nearbyParking);side.put("destinations_without_native_road",withoutRoad);
            side.put("storefront_pairs_considered",pairs);side.put("last_mile_lower_bound_rejections",distanceRejections);
            side.put("representative_protected_footprint_hints",protectedHints);side.put("initial_probe_budget_rejections",allocationRejections);
            side.put("metadata_accepted_pairs",accepted);
            if(nearestLowerBound!=Long.MAX_VALUE)side.put("nearest_storefront_lower_bound_squared",nearestLowerBound);
            if(smallestRejected!=null)side.put("smallest_rejected_probe",Map.of("required_chunk_bounds",smallestRejected.requiredBounds,
                    "width",smallestRejected.width(),"depth",smallestRejected.depth(),"maximum_chunks",144));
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
            row.put("original_native_types",candidate.nativeTypes);row.put("initial_probe_chunks",candidate.chunks.size());rows.add(row);
        }
        recordQueryCounts();
        observations.put("complete_normal_footprint_columns",relativeColumns.size());
        observations.put("last_mile_metadata_gate",Map.of("maximum_walk",24,"parking_box_expansion",0,"storefront_box_expansion",1,
                "scope","horizontal lower bound from the original parking box to the exterior doorway box; finite actual-door hypotheses and all native service/connector/walk approvals remain mandatory"));
        observations.put("source_side_observations",sourceSides);
        observations.put("maximum_candidate_cases",MAX_CASES);observations.put("candidates",rows);
        if(candidates.isEmpty())return new Selection(List.of(),null,null,null,observations);
        var chosen=candidates.getFirst();
        return new Selection(chosen.chunks,chosen.source,chosen.destination,chosen.storefront,observations);
    }
    /** Snapshot only verdicts the original discovery already cached. A cache
     * miss is retained as a miss; it never triggers judging, planning or a
     * chunk request. The next actual accepted center is chosen once, before
     * the one parking query and one storefront query are spent. */
    private BlockPos nextCachedCity(BlockPos nearest){
        if(!(level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator generator))
            throw new IllegalStateException("Regional discovery requires the original CityWorld generator");
        var sites=generator.citySites();
        if(sites==null||sites.cell()<160)throw new IllegalStateException("Original cached city-site grid is unavailable or unbounded");
        int cell=sites.cell();
        int minX=Math.floorDiv(DISCOVERY_ANCHOR.getX()-DISCOVERY_RADIUS,cell),maxX=Math.floorDiv(DISCOVERY_ANCHOR.getX()+DISCOVERY_RADIUS,cell);
        int minZ=Math.floorDiv(DISCOVERY_ANCHOR.getZ()-DISCOVERY_RADIUS,cell),maxZ=Math.floorDiv(DISCOVERY_ANCHOR.getZ()+DISCOVERY_RADIUS,cell);
        observations.put("cached_site_selection_policy","zero-based rank3 among already accepted centers within the unchanged discovery circle, ordered by squared anchor distance then centerX and centerZ; retained original pure context forecast ties ranks3/4 on three generic urban maps, original distance breaks the tie; no online forecast or additional city queries");
        observations.put("selected_cached_site_rank",CACHED_SITE_RANK);observations.put("original_site_cell_size",cell);
        observations.put("cached_site_cell_bounds",List.of(minX,minZ,maxX,maxZ));
        var reads=new ArrayList<Map<String,Object>>();observations.put("cached_site_verdict_reads",reads);
        var accepted=new LinkedHashMap<Long,CitySites.Site>();
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++){
            spendQuery();cachedSiteReads++;
            var verdict=sites.knownVerdictAt(x*cell,z*cell);var row=new LinkedHashMap<String,Object>();
            row.put("cell",List.of(x,z));row.put("query_block",List.of(x*cell,z*cell));row.put("known",verdict!=null);
            if(verdict!=null){
                row.put("refusals",Objects.toString(verdict.refusals(),""));var site=verdict.site();row.put("accepted",site!=null);
                if(site!=null){
                    row.put("site",siteReceipt(site));long distance=siteDistanceSquared(site);
                    boolean inBounds=distance<=(long)DISCOVERY_RADIUS*DISCOVERY_RADIUS;
                    row.put("anchor_distance_squared",distance);row.put("inside_discovery_radius",inBounds);
                    if(inBounds)accepted.putIfAbsent(key(site.centreX(),site.centreZ()),site);
                }
            }
            reads.add(row);
        }
        var ranked=new ArrayList<>(accepted.values());
        ranked.sort(Comparator.comparingLong(NativeRegionalFoodScenePlanner::siteDistanceSquared)
                .thenComparingInt(CitySites.Site::centreX).thenComparingInt(CitySites.Site::centreZ));
        var rankedRows=new ArrayList<Map<String,Object>>();
        for(int rank=0;rank<ranked.size();rank++)rankedRows.add(Map.of("rank",rank,"site",siteReceipt(ranked.get(rank)),
                "anchor_distance_squared",siteDistanceSquared(ranked.get(rank))));
        observations.put("ranked_cached_accepted_sites",rankedRows);recordQueryCounts();
        if(ranked.size()<=CACHED_SITE_RANK)
            throw new IllegalStateException("The unchanged nearest-city search did not cache rank"+CACHED_SITE_RANK+" within4096; no new city was judged or queried");
        var selected=ranked.get(CACHED_SITE_RANK);
        var center=new BlockPos(selected.centreX(),selected.level()+1,selected.centreZ());
        if(center.equals(nearest))throw new IllegalStateException("Cached rank"+CACHED_SITE_RANK+" equals the original nearest city; no different city may be invented");
        observations.put("selected_cached_site",siteReceipt(selected));
        return center;
    }
    private static long siteDistanceSquared(CitySites.Site site){
        long dx=(long)site.centreX()-DISCOVERY_ANCHOR.getX(),dz=(long)site.centreZ()-DISCOVERY_ANCHOR.getZ();
        return dx*dx+dz*dz;
    }
    private static Map<String,Object> siteReceipt(CitySites.Site site){
        return Map.of("center",List.of(site.centreX(),site.level()+1,site.centreZ()),"level",site.level(),
                "radius",site.radius(),"districts",site.districts(),"water",site.water(),"near",site.near());
    }
    private void spendQuery(){
        if(additionalQueries>=MAX_QUERIES)throw new IllegalStateException("Native regional metadata search exceeded its shared1024-query bound");
        additionalQueries++;
    }
    private void recordQueryCounts(){
        observations.put("additional_metadata_queries",additionalQueries);observations.put("cached_site_reads",cachedSiteReads);
        observations.put("original_lot_metadata_queries",lotQueries);
    }
    private Optional<LotInfo> lot(ChunkPos cp){
        var known=metadata.get(cp);if(known!=null)return known;
        spendQuery();lotQueries++;var observed=CityWorldAPI.lotAt(level,cp.getMiddleBlockPosition(64));metadata.put(cp,observed);return observed;
    }
    private Map<ChunkPos,Integer> columns(BlockPos origin){
        var result=new LinkedHashMap<ChunkPos,Integer>();
        for(long column:relativeColumns){int x=(int)(column>>32),z=(int)column;
            result.merge(new ChunkPos(Math.floorDiv(origin.getX()+x,16),Math.floorDiv(origin.getZ()+z,16)),1,Integer::sum);}
        return result;
    }
    /** Only endpoint/road/store observation is loaded first. The full normal
     * district and measured navigation union is admitted after real endpoints
     * exist; every probe chunk remains charged to the same final144 ledger. */
    private static SceneAllocation probe(ChunkPos source,ChunkPos destination,ChunkPos shop,List<ChunkPos> roads){
        var endpoints=new ArrayList<>(List.of(source,destination,shop));endpoints.addAll(roads);
        int minX=endpoints.stream().mapToInt(c->c.x).min().orElseThrow()-1,maxX=endpoints.stream().mapToInt(c->c.x).max().orElseThrow()+1;
        int minZ=endpoints.stream().mapToInt(c->c.z).min().orElseThrow()-1,maxZ=endpoints.stream().mapToInt(c->c.z).max().orElseThrow()+1;
        var bounds=List.of(minX,minZ,maxX,maxZ);
        if((maxX-minX+1)*(maxZ-minZ+1)>144)return new SceneAllocation(List.of(),bounds);
        var chunks=new ArrayList<ChunkPos>();for(int z=minZ;z<=maxZ;z++)for(int x=minX;x<=maxX;x++)chunks.add(new ChunkPos(x,z));
        return new SceneAllocation(List.copyOf(chunks),bounds);
    }
    static GuardCoverage guardCoverage(Collection<ChunkPos> scene,FoodDistrictPlan plan,BlockPos sourceService,
            BlockPos destinationService,BlockPos doorway){
        var required=new HashSet<ChunkPos>();
        for(var placement:plan.placements())required.add(new ChunkPos(placement.position()));
        var warehouse=plan.sites().stream().filter(s->s.kind().equals("WAREHOUSE")).findFirst().orElseThrow();
        var transfer=new BlockPos(plan.origin().getX()-2,warehouse.floorOrigin().getY()+1,warehouse.floorOrigin().getZ()-2);
        var outbound=new ArrayList<BlockPos>();outbound.add(warehouse.loadingDock());
        outbound.addAll(FoodWorldActors.districtRoute(plan,warehouse.loadingDock(),transfer));outbound.add(transfer);
        var returning=new ArrayList<BlockPos>();returning.add(transfer);
        returning.addAll(FoodWorldActors.districtRoute(plan,transfer,warehouse.loadingDock()));returning.add(warehouse.loadingDock());
        var walks=List.of(outbound,returning,List.of(transfer,sourceService),List.of(destinationService,doorway));
        // The actual known waypoint corridors retain the native40-block body
        // search, including diagonal segment corners. Unknown24-block detours
        // are not invented here. Every real body and native path is checked
        // against the frozen scene on each movement tick; no extra chunks can
        // be requested if its actual navigation leaves this declared region.
        for(var walk:walks){
            for(var point:walk)pad(required,point,8);
            for(int i=1;i<walk.size();i++)corridor(required,walk.get(i-1),walk.get(i),40);
        }
        int minX=required.stream().mapToInt(c->c.x).min().orElseThrow(),maxX=required.stream().mapToInt(c->c.x).max().orElseThrow();
        int minZ=required.stream().mapToInt(c->c.z).min().orElseThrow(),maxZ=required.stream().mapToInt(c->c.z).max().orElseThrow();
        boolean covered=new HashSet<>(scene).containsAll(required);
        var receipt=new LinkedHashMap<String,Object>();receipt.put("covered",covered);receipt.put("body_search_radius",40);
        receipt.put("target_search_radius",8);receipt.put("maximum_local_walk",24);receipt.put("required_chunks",required.size());
        receipt.put("required_chunk_bounds",List.of(minX,minZ,maxX,maxZ));receipt.put("minimum_rectangle_chunks",(maxX-minX+1)*(maxZ-minZ+1));
        receipt.put("declared_walks",walks.stream().map(w->w.stream().map(p->List.of(p.getX(),p.getY(),p.getZ())).toList()).toList());
        receipt.put("scope","complete normal district and original declared waypoint corridors; actual body40/target8 checked on every movement tick");
        return new GuardCoverage(covered,Set.copyOf(required),receipt);
    }
    static Set<ChunkPos> roadCoverage(RoadVehicleRoute.Path road){
        var required=new HashSet<ChunkPos>();var points=road.points();int width=road.nativeHalfWidth();
        for(int i=1;i<points.size();i++){
            var a=points.get(i-1);var b=points.get(i);
            for(int x=Math.min(a.x(),b.x())-width;x<=Math.max(a.x(),b.x())+width;x++)
                for(int z=Math.min(a.z(),b.z())-width;z<=Math.max(a.z(),b.z())+width;z++)
                    if(road.surface16(x,z).isPresent())required.add(new ChunkPos(x>>4,z>>4));
        }
        return Set.copyOf(required);
    }
    static Set<ChunkPos> roadSearchCoverage(RoadVehicleRoute.Path road){
        var required=new HashSet<ChunkPos>();var points=road.points();
        // A native body/target remains on the observed strip; the original
        // loadedAhead guard additionally needs four blocks on every side.
        for(int i=1;i<points.size();i++){
            var a=points.get(i-1);var b=points.get(i);
            corridor(required,new BlockPos(a.x(),0,a.z()),new BlockPos(b.x(),0,b.z()),road.nativeHalfWidth()+4);
        }
        return Set.copyOf(required);
    }
    static void requireLoadedRoad(ServerLevel level,Set<ChunkPos> declared,RoadVehicleRoute.Path path,
            io.github.foundationgames.automobility.entity.AutomobileEntity body){
        double previous=Math.max(0,body.getPersistentData().getDouble("huntersgates_progress"));
        double progress=path.project(body.getX(),body.getZ(),previous);
        var end=path.sample(path.distance(),0);double approach=com.huntersandgates.transport.vehicle.AutomobilityAdapter.parkingApproach(body);
        boolean docking=path.distance()-progress<=approach
                &&body.position().distanceToSqr(new net.minecraft.world.phys.Vec3(end.x(),end.y(),end.z()))<(approach+2)*(approach+2);
        var target=docking?end:com.huntersandgates.transport.vehicle.RoadTrafficServer.lookAhead(path,progress,body);
        var required=new HashSet<ChunkPos>();
        corridor(required,body.blockPosition(),BlockPos.containing(target.x(),target.y(),target.z()),4);
        for(var cp:required)if(!declared.contains(cp)||level.getChunkSource().getChunkNow(cp.x,cp.z)==null)
            throw new IllegalStateException("Actual native vehicle loaded-ahead guard left the frozen regional scene: "+body.getUUID()+"/"+cp);
    }
    static void requireLoadedWalk(ServerLevel level,Set<ChunkPos> declared,Mob body){
        var required=new HashSet<ChunkPos>();pad(required,body.blockPosition(),40);
        body.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET)
                .ifPresent(walk->search(required,body.blockPosition(),walk.getTarget().currentBlockPosition()));
        var path=body.getNavigation().getPath();
        if(path!=null){
            search(required,body.blockPosition(),path.getTarget());
            for(int i=path.getNextNodeIndex();i<path.getNodeCount();i++){
                var node=path.getNode(i);pad(required,new BlockPos(node.x,node.y,node.z),40);
            }
        }
        for(var cp:required)if(!declared.contains(cp)||level.getChunkSource().getChunkNow(cp.x,cp.z)==null)
            throw new IllegalStateException("Actual native pedestrian search left the frozen regional scene: "+body.getUUID()+"/"+cp);
    }
    private static void search(Set<ChunkPos> required,BlockPos body,BlockPos target){
        rectangle(required,Math.min(body.getX()-40,target.getX()-8),Math.min(body.getZ()-40,target.getZ()-8),
                Math.max(body.getX()+40,target.getX()+8),Math.max(body.getZ()+40,target.getZ()+8));
    }
    private static void corridor(Set<ChunkPos> required,BlockPos from,BlockPos to,int radius){
        rectangle(required,Math.min(from.getX(),to.getX())-radius,Math.min(from.getZ(),to.getZ())-radius,
                Math.max(from.getX(),to.getX())+radius,Math.max(from.getZ(),to.getZ())+radius);
    }
    private static void pad(Set<ChunkPos> required,BlockPos point,int radius){corridor(required,point,point,radius);}
    private static void rectangle(Set<ChunkPos> required,int minX,int minZ,int maxX,int maxZ){
        for(int x=Math.floorDiv(minX,16);x<=Math.floorDiv(maxX,16);x++)
            for(int z=Math.floorDiv(minZ,16);z<=Math.floorDiv(maxZ,16);z++)required.add(new ChunkPos(x,z));
    }
    private static long minimumDeclaredWalkSquared(ChunkPos parking,ChunkPos shop){
        long gapX=Math.max(0L,Math.max((long)shop.getMinBlockX()-1-parking.getMaxBlockX(),
                (long)parking.getMinBlockX()-shop.getMaxBlockX()-1));
        long gapZ=Math.max(0L,Math.max((long)shop.getMinBlockZ()-1-parking.getMaxBlockZ(),
                (long)parking.getMinBlockZ()-shop.getMaxBlockZ()-1));
        return gapX*gapX+gapZ*gapZ;
    }
    private static int distance(ChunkPos a,ChunkPos b){return Math.abs(a.x-b.x)+Math.abs(a.z-b.z);}
    private static long squaredChunkDistance(ChunkPos a,ChunkPos b){long x=(long)a.x-b.x,z=(long)a.z-b.z;return x*x+z*z;}
    private static List<Integer> coordinates(ChunkPos cp){return List.of(cp.x,cp.z);}
    private static long key(int x,int z){return ((long)x<<32)|(z&0xffffffffL);}
}
