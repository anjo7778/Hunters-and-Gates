package com.huntersandgates.test.city;

import com.huntersandgates.food.FoodSavedData;
import com.huntersandgates.food.world.FoodDistrictPlan;
import com.huntersandgates.food.world.FoodRegionalTransfer;
import com.huntersandgates.food.world.FoodWorldActors;
import com.huntersandgates.transport.service.RoadVehicleRoute;
import java.util.*;
import me.daddychurchill.CityWorld.api.CityWorldAPI;
import me.daddychurchill.CityWorld.api.LotInfo;
import me.daddychurchill.CityWorld.Plats.Urban.Mall;
import me.daddychurchill.CityWorld.Support.PlatMap;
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
    // This is a subdivision of the existing1024-query budget, not a second
    // allowance. Leave256 observations for the selected city's full plan.
    private static final int DISCOVERY_RADIUS=4096,SURVEY_QUERY_LIMIT=768;
    // ConstructionContext inherits the original completed-building branch,
    // which can contain actual surface parking and StoreBuildingLot shops.
    private static final Set<String> SURVEY_CONTEXTS=Set.of(
            "HighriseContext","MidriseContext","LowriseContext","ConstructionContext");
    // These original contexts can place a mall's actual ParkingLot objects.
    // Only the original nominated map is surveyed; MallLot is not a shop.
    private static final Set<String> MALL_CONTEXTS=Set.of("NeighborhoodContext","FarmContext","OutlandContext");
    private static final long DISCOVERY_MILLIS=120_000L;
    private static final int[][] DIRECTIONS={{-1,0},{1,0},{0,-1},{0,1}};
    private static final BlockPos DISCOVERY_ANCHOR=discoveryAnchor();
    private static BlockPos discoveryAnchor(){
        var value=System.getProperty("huntersgates.regionalFoodAnchor","4096,0");
        if(!value.matches("-?[0-9]{1,7},-?[0-9]{1,7}"))throw new IllegalArgumentException("Invalid declared regional anchor");
        var parts=value.split(",");int x=Integer.parseInt(parts[0]),z=Integer.parseInt(parts[1]);
        if(Math.abs((long)x)>1_000_000L||Math.abs((long)z)>1_000_000L)throw new IllegalArgumentException("Declared regional anchor exceeds world bounds");
        return new BlockPos(x,0,z);
    }
    record Selection(List<ChunkPos> chunks,ChunkPos source,ChunkPos destination,
                     ChunkPos storefront,Map<String,Object> observations) {}
    record GuardCoverage(boolean covered,Set<ChunkPos> required,Map<String,Object> receipt) {}
    private record Candidate(ChunkPos source,ChunkPos destination,ChunkPos storefront,
                             BlockPos district,List<ChunkPos> chunks,int occupiedColumns,
                             int unknownColumns,Map<String,Integer> nativeTypes) {}
    private record SourceSide(LotInfo source,int dx,int dz,Map<String,Object> receipt){}
    private record SurveyMap(int rank,ChunkPos origin) {}
    private record SurveyChoice(int rank,Candidate candidate,long walkLowerBound) {}
    private record SurveyFallback(int rank,ChunkPos source,ChunkPos storefront,BlockPos district,int occupied,int unknown,long walkLowerBound) {}
    private record SceneAllocation(List<ChunkPos> chunks,List<Integer> requiredBounds) {
        boolean fits(){return !chunks.isEmpty();}
        int width(){return requiredBounds.get(2)-requiredBounds.get(0)+1;}
        int depth(){return requiredBounds.get(3)-requiredBounds.get(1)+1;}
    }
    private final ServerLevel level;
    private final Map<ChunkPos,Optional<LotInfo>> metadata=new LinkedHashMap<>();
    private final Map<String,Object> observations=new LinkedHashMap<>();
    private final List<Map<String,Object>> lotQueryReceipts=new ArrayList<>();
    private final Set<Long> relativeColumns=new LinkedHashSet<>();
    private int additionalQueries,cachedSiteReads,lotQueries,mallNominationReads;
    private long discoveryStarted,discoveryDeadline;
    private NativeRegionalFoodScenePlanner(ServerLevel level){
        this.level=level;
        for(var placement:FoodSavedData.createPlan("regional_native",BlockPos.ZERO).placements()){
            var p=placement.position();relativeColumns.add(key(p.getX(),p.getZ()));
        }
    }
    static Selection discover(ServerLevel level){return new NativeRegionalFoodScenePlanner(level).discover();}
    private Selection discover(){
        if(level.getServer().isSameThread())throw new IllegalStateException("Native metadata discovery must remain off the server thread");
        discoveryStarted=System.nanoTime();discoveryDeadline=discoveryStarted+DISCOVERY_MILLIS*1_000_000L;
        observations.put("scope","original metadata ranking only; physical approval remains mandatory; no terrain edits");
        observations.put("seed",level.getSeed());
        observations.put("discovery_anchor",List.of(DISCOVERY_ANCHOR.getX(),DISCOVERY_ANCHOR.getY(),DISCOVERY_ANCHOR.getZ()));
        observations.put("nearest_city_radius",DISCOVERY_RADIUS);observations.put("nearest_city_budget_ms",DISCOVERY_MILLIS);
        observations.put("complete_metadata_deadline_ms",DISCOVERY_MILLIS);
        observations.put("metadata_deadline_scope","one120s deadline for nearest city, cached reads, survey, both bounded find calls and final footprint; checked before and after each original API call");
        observations.put("lot_search_radius",512);observations.put("maximum_parking_lots",MAX_LOTS);
        observations.put("maximum_storefront_lots",MAX_LOTS);observations.put("maximum_candidate_cases",MAX_CASES);
        observations.put("maximum_additional_metadata_queries",MAX_QUERIES);
        observations.put("additional_query_accounting","one shared1024 budget for cached-site reads, original mall eligibility reads, original lotAt survey and selected-city footprint; survey stops at768 inclusive, leaving256; no separate per-city budget");
        observations.put("original_lot_metadata_observations",lotQueryReceipts);
        try{var selected=discoverBounded();requireDiscoveryTime();recordQueryCounts();return selected;}
        catch(Exception failure){
            observations.put("failure",failure.toString());recordQueryCounts();
            return new Selection(List.of(),null,null,null,Map.copyOf(observations));
        }
    }
    private Selection discoverBounded(){
        var nearest=CityWorldAPI.nearestCity(level,DISCOVERY_ANCHOR,DISCOVERY_RADIUS,remainingDiscoveryMillis(DISCOVERY_MILLIS))
                .orElseThrow(()->new IllegalStateException("Original nearest-city discovery returned no accepted city within4096"));
        requireDiscoveryTime();
        observations.put("original_nearest_city_center",List.of(nearest.getX(),nearest.getY(),nearest.getZ()));
        var center=selectCachedCity();
        observations.put("native_city_center",List.of(center.getX(),center.getY(),center.getZ()));
        long parkingBudget=remainingDiscoveryMillis(60_000L);observations.put("parking_query_count",1);observations.put("parking_query_budget_ms",parkingBudget);
        var parking=CityWorldAPI.findLots(level,center,l->l.lotClass().equals("ParkingLot")&&!l.isSchematic(),512,MAX_LOTS,parkingBudget);
        observations.put("parking_chunks",parking.stream().map(p->coordinates(p.chunk())).toList());requireDiscoveryTime();
        // Spend the same single bounded storefront query around an original
        // parking lot. A city-center query can exhaust its16 results on stores
        // too far from every returned parking lot before reaching the relevant
        // roadside stores. The deterministic medoid favors the whole observed
        // parking cluster, without an additional query or a new city search.
        var storefrontAnchor=parking.isEmpty()?center:parking.stream().min(
                Comparator.comparingLong((LotInfo p)->parking.stream().mapToLong(q->squaredChunkDistance(p.chunk(),q.chunk())).sum())
                        .thenComparingInt(p->p.chunk().x).thenComparingInt(p->p.chunk().z))
                .orElseThrow().chunk().getMiddleBlockPosition(center.getY());
        long storefrontBudget=remainingDiscoveryMillis(60_000L);observations.put("storefront_query_count",1);observations.put("storefront_query_budget_ms",storefrontBudget);
        var shops=CityWorldAPI.findLots(level,storefrontAnchor,l->l.lotClass().equals("StoreBuildingLot")&&l.isShop(),512,MAX_LOTS,storefrontBudget);
        observations.put("storefront_chunks",shops.stream().map(s->coordinates(s.chunk())).toList());requireDiscoveryTime();
        observations.put("storefront_search_anchor",List.of(storefrontAnchor.getX(),storefrontAnchor.getY(),storefrontAnchor.getZ()));
        observations.put("storefront_search_policy","one original query centered on the deterministic medoid of the original parking lots");
        for(var lot:shops)metadata.put(lot.chunk(),Optional.of(lot));
        for(var lot:parking)metadata.put(lot.chunk(),Optional.of(lot));
        if(shops.isEmpty()||parking.size()<2)throw new IllegalStateException("Bounded native metadata has no source parking and receiving parking/storefront");
        observations.put("original_bounded_find_pair_observed",true);
        var nativeRoads=new LinkedHashMap<ChunkPos,List<ChunkPos>>();
        for(var parkingLot:parking){
            var cp=parkingLot.chunk();var roads=new ArrayList<ChunkPos>();
            for(var d:DIRECTIONS){var neighbor=new ChunkPos(cp.x+d[0],cp.z+d[1]);
                if(lot(neighbor).map(LotInfo::isRoad).orElse(false))roads.add(neighbor);}
            nativeRoads.put(cp,List.copyOf(roads));
        }
        var candidates=new ArrayList<Candidate>();
        var sourceSides=new ArrayList<Map<String,Object>>();
        var sourceGroups=new ArrayList<SourceSide>();
        // Retain the original at-most64 returned cardinal source sides.
        for(int[] direction:DIRECTIONS)for(var source:parking){
            if(sourceSides.size()>=MAX_CASES)break;
            var cp=source.chunk();var road=new ChunkPos(cp.x+direction[0],cp.z+direction[1]);
            var originalRoad=lot(road);var side=new LinkedHashMap<String,Object>();
            side.put("source_parking_chunk",coordinates(cp));side.put("adjacent_chunk",coordinates(road));
            side.put("adjacent_native_type",originalRoad.map(LotInfo::lotClass).orElse("unknown"));
            side.put("adjacent_native_road",originalRoad.map(LotInfo::isRoad).orElse(false));sourceSides.add(side);
            if(originalRoad.map(LotInfo::isRoad).orElse(false))
                sourceGroups.add(new SourceSide(source,direction[0],direction[1],side));
        }
        var originRows=new ArrayList<Map<String,Object>>();
        // A different original source side precedes another layout of that
        // side. All three layouts share64 cases and the original1024 queries.
        origins:for(int layout=0;layout<3;layout++)for(var group:sourceGroups){
            if(originRows.size()>=MAX_CASES)break origins;
            requireDiscoveryTime();
            var source=group.source();var cp=source.chunk();
            int x=group.dx()<0?cp.getMinBlockX()+1:group.dx()>0?cp.getMaxBlockX()-1:cp.getMinBlockX()+7;
            int z=group.dz()<0?cp.getMinBlockZ()+1:group.dz()>0?cp.getMaxBlockZ()-1:cp.getMinBlockZ()+7;
            var district=NativeRegionalFoodDistrictOrigins.horizontal(new BlockPos(x,source.streetLevel()+1,z)).get(layout);
            var side=new LinkedHashMap<String,Object>(group.receipt());originRows.add(side);
            side.put("translation",List.of("east_legacy","west","south").get(layout));
            var footprint=columns(district);var types=new TreeMap<String,Integer>();int occupied=0,unknown=0;
            for(var entry:footprint.entrySet()){
                var original=footprintLot(entry.getKey()).orElse(null);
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
        observations.put("district_origin_metadata",originRows);
        observations.put("district_origin_metadata_policy",Map.of("policy","shared_original_translations_v1",
                "translations",List.of("east_legacy","west","south"),"horizontal_layouts",3,
                "physical_height_raises",List.of(1,2),"maximum_origin_cases",MAX_CASES,
                "scope","original horizontal metadata only; unknown remains unknown; actual six-height/layout choices and full physical preflight are unchanged"));
        observations.put("maximum_candidate_cases",MAX_CASES);observations.put("candidates",rows);
        if(candidates.isEmpty())return new Selection(List.of(),null,null,null,observations);
        var chosen=candidates.getFirst();
        return new Selection(chosen.chunks,chosen.source,chosen.destination,chosen.storefront,observations);
    }
    /** Snapshot only verdicts the original discovery already cached. A cache
     * miss never triggers a new city judgement. Original lotAt then surveys
     * accepted sites within the same metadata budget; it reads the native
     * plan, not world blocks. Choose once before spending the two find calls. */
    private BlockPos selectCachedCity(){
        if(!(level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator generator))
            throw new IllegalStateException("Regional discovery requires the original CityWorld generator");
        var sites=generator.citySites();
        if(sites==null||sites.cell()<160)throw new IllegalStateException("Original cached city-site grid is unavailable or unbounded");
        int cell=sites.cell();
        int minX=Math.floorDiv(DISCOVERY_ANCHOR.getX()-DISCOVERY_RADIUS,cell),maxX=Math.floorDiv(DISCOVERY_ANCHOR.getX()+DISCOVERY_RADIUS,cell);
        int minZ=Math.floorDiv(DISCOVERY_ANCHOR.getZ()-DISCOVERY_RADIUS,cell),maxZ=Math.floorDiv(DISCOVERY_ANCHOR.getZ()+DISCOVERY_RADIUS,cell);
        observations.put("cached_site_selection_policy","bounded original lotAt survey of already accepted sites ranks only hypotheses; an observed source road-fronting parking and SHOP may nominate the existing two bounded original find calls when the partial cache lacks a distinct pair; actual pair, unknown columns and every physical approval remain unqualified until observed; already observed source/SHOP proximity within the existing24-block box lower bound ranks first without extra queries; original anchor distance breaks ties");
        observations.put("original_site_cell_size",cell);
        observations.put("cached_site_cell_bounds",List.of(minX,minZ,maxX,maxZ));
        var reads=new ArrayList<Map<String,Object>>();observations.put("cached_site_verdict_reads",reads);
        var accepted=new LinkedHashMap<Long,CitySites.Site>();
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++){
            spendQuery();cachedSiteReads++;
            var verdict=sites.knownVerdictAt(x*cell,z*cell);requireDiscoveryTime();var row=new LinkedHashMap<String,Object>();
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
        if(ranked.isEmpty())throw new IllegalStateException("The unchanged nearest-city search cached no accepted site within4096");
        var selected=surveyCachedCities(ranked,cell);
        var center=new BlockPos(selected.centreX(),selected.level()+1,selected.centreZ());
        observations.put("selected_cached_site_rank",ranked.indexOf(selected));
        observations.put("selected_cached_site",siteReceipt(selected));
        return center;
    }
    private CitySites.Site surveyCachedCities(List<CitySites.Site> sites,int cell){
        var mapRows=new ArrayList<Map<String,Object>>();var mapsBySite=new ArrayList<List<ChunkPos>>();
        observations.put("cached_city_survey",Map.of("inclusive_query_limit",SURVEY_QUERY_LIMIT,"reserved_selected_city_queries",MAX_QUERIES-SURVEY_QUERY_LIMIT,
                "scope","partial original plan survey only; no blocks, chunks, extra city searches or physical acceptance",
                "map_policy","original1.15radius urban envelope, maximum512; actual urban context or original mall nomination selects maps; original road-grid neighbors first, then remaining cells",
                "mall_nomination_policy","one charged original Mall.couldStandNear read for each road-bearing Neighborhood/Farm/Outland map; only true enables its cell survey; no lot, road or physical approval is inferred",
                "map_observations",mapRows));
        for(var site:sites){
            var origins=new ArrayList<ChunkPos>();int extent=(int)Math.min(512,Math.ceil(site.radius()*1.15));int span=PlatMap.Width*16;
            for(int x=Math.floorDiv(site.centreX()-extent,span)*PlatMap.Width;x<=Math.floorDiv(site.centreX()+extent,span)*PlatMap.Width;x+=PlatMap.Width)
                for(int z=Math.floorDiv(site.centreZ()-extent,span)*PlatMap.Width;z<=Math.floorDiv(site.centreZ()+extent,span)*PlatMap.Width;z+=PlatMap.Width){
                    var cp=new ChunkPos(x,z);long dx=(long)(x+PlatMap.Width/2)*16-site.centreX(),dz=(long)(z+PlatMap.Width/2)*16-site.centreZ();
                    if(dx*dx+dz*dz<=(long)extent*extent&&sameSiteCell(site,cp,PlatMap.Width,cell))origins.add(cp);
                }
            origins.sort(Comparator.comparingLong((ChunkPos cp)->mapDistance(site,cp)).thenComparingInt(cp->cp.x).thenComparingInt(cp->cp.z));
            mapsBySite.add(origins);
        }
        var maps=new ArrayList<SurveyMap>();int longest=mapsBySite.stream().mapToInt(List::size).max().orElse(0);
        // Round robin across the original distance-ranked sites; one city's
        // many maps cannot spend the complete survey allowance before another.
        for(int index=0;index<longest;index++)for(int rank=0;rank<sites.size();rank++){
            if(index>=mapsBySite.get(rank).size()||additionalQueries>=SURVEY_QUERY_LIMIT)continue;
            var cp=mapsBySite.get(rank).get(index);var info=surveyLot(new ChunkPos(cp.x+PlatMap.Width/2,cp.z+PlatMap.Width/2));
            boolean eligible=info.filter(l->SURVEY_CONTEXTS.contains(l.contextClass())&&l.roadCount()>0).isPresent();
            var row=new LinkedHashMap<String,Object>();row.put("site_rank",rank);row.put("map_origin",coordinates(cp));
            row.put("known",info.isPresent());row.put("context",info.map(LotInfo::contextClass).orElse("unknown"));
            row.put("original_road_count",info.map(LotInfo::roadCount).orElse(0));row.put("survey_cells",eligible);mapRows.add(row);
            if(info.filter(l->MALL_CONTEXTS.contains(l.contextClass())&&l.roadCount()>0).isPresent()){
                if(additionalQueries<SURVEY_QUERY_LIMIT){
                    spendQuery();mallNominationReads++;row.put("mall_nomination_shared_query",additionalQueries);
                    // nearestCity already initialized this exact original context.
                    // The predicate reads settings and fresh deterministic odds;
                    // it plans no additional lot and changes no generator dice.
                    var generator=(CityWorldChunkGenerator)level.getChunkSource().getGenerator();
                    boolean nominated=Mall.couldStandNear(generator.getContext(level),cp.x,cp.z);
                    row.put("original_mall_eligible",nominated);requireDiscoveryTime();
                    eligible=nominated;row.put("survey_cells",eligible);
                }else row.put("mall_nomination_unread","shared_survey_limit");
            }
            if(eligible)maps.add(new SurveyMap(rank,cp));
        }
        var offsets=new ArrayList<ChunkPos>();for(int x=0;x<PlatMap.Width;x++)for(int z=0;z<PlatMap.Width;z++)offsets.add(new ChunkPos(x,z));
        offsets.sort(Comparator.comparingInt(NativeRegionalFoodScenePlanner::surveyCellOrder).thenComparingInt(c->c.x).thenComparingInt(c->c.z));
        survey:for(var offset:offsets)for(var map:maps){
            if(additionalQueries>=SURVEY_QUERY_LIMIT)break survey;
            var cp=new ChunkPos(map.origin.x+offset.x,map.origin.z+offset.z);var info=surveyLot(cp);
            if(info.filter(NativeRegionalFoodScenePlanner::parkingLot).isPresent())for(var d:DIRECTIONS){
                var neighbor=new ChunkPos(cp.x+d[0],cp.z+d[1]);
                if(sameSiteCell(sites.get(map.rank),neighbor,1,cell))surveyLot(neighbor);
            }
        }
        observations.put("cached_city_survey_query_cut",additionalQueries);recordQueryCounts();
        return chooseSurveyCity(sites,cell);
    }
    private CitySites.Site chooseSurveyCity(List<CitySites.Site> sites,int cell){
        var inventories=new ArrayList<Map<String,Object>>();var parkings=new ArrayList<List<LotInfo>>();var shops=new ArrayList<List<LotInfo>>();
        for(int rank=0;rank<sites.size();rank++){
            var site=sites.get(rank);var known=metadata.values().stream().flatMap(Optional::stream)
                    .filter(l->sameSiteCell(site,l.chunk(),1,cell)&&lotDistance(site,l.chunk())<=512L*512).toList();
            var order=Comparator.comparingLong((LotInfo l)->lotDistance(site,l.chunk())).thenComparingInt(l->l.chunk().x).thenComparingInt(l->l.chunk().z);
            var parking=known.stream().filter(NativeRegionalFoodScenePlanner::parkingLot).sorted(order).limit(MAX_LOTS).toList();
            var stores=known.stream().filter(l->l.lotClass().equals("StoreBuildingLot")&&l.isShop()).sorted(order).limit(MAX_LOTS).toList();
            parkings.add(parking);shops.add(stores);
            inventories.add(Map.of("site_rank",rank,"known_lots",known.size(),"parking",parking.stream().map(l->coordinates(l.chunk())).toList(),
                    "road_fronting_parking",parking.stream().filter(l->!knownRoads(l.chunk()).isEmpty()).map(l->coordinates(l.chunk())).toList(),
                    "stores",stores.stream().map(l->coordinates(l.chunk())).toList()));
        }
        observations.put("cached_city_survey_inventory",inventories);
        var choices=new ArrayList<SurveyChoice>();var fallbacks=new ArrayList<SurveyFallback>();
        int sourceCases=0,protectedRejected=0,walkRejected=0,probeRejected=0;
        var surveyedSourceSides=new HashSet<List<Integer>>();
        // All these are hypotheses over returned metadata. A missing neighbor
        // is never promoted to road; an unread district cell is never called
        // clear. The original physical observer and full preflight decide.
        cases:for(int layout=0;layout<3;layout++)for(int index=0;index<MAX_LOTS;index++)for(var d:DIRECTIONS)for(int rank=0;rank<sites.size();rank++){
            var parking=parkings.get(rank);if(index>=parking.size())continue;var source=parking.get(index);var cp=source.chunk();
            var road=new ChunkPos(cp.x+d[0],cp.z+d[1]);if(!metadata.getOrDefault(road,Optional.empty()).map(LotInfo::isRoad).orElse(false))continue;
            if(sourceCases>=MAX_CASES)break cases;sourceCases++;requireDiscoveryTime();surveyedSourceSides.add(List.of(rank,cp.x,cp.z,road.x,road.z));
            int x=d[0]<0?cp.getMinBlockX()+1:d[0]>0?cp.getMaxBlockX()-1:cp.getMinBlockX()+7;
            int z=d[1]<0?cp.getMinBlockZ()+1:d[1]>0?cp.getMaxBlockZ()-1:cp.getMinBlockZ()+7;
            var district=NativeRegionalFoodDistrictOrigins.horizontal(new BlockPos(x,source.streetLevel()+1,z)).get(layout);var footprint=columns(district);int occupied=0,unknown=0;
            var types=new TreeMap<String,Integer>();
            for(var entry:footprint.entrySet()){
                var info=metadata.getOrDefault(entry.getKey(),Optional.empty()).orElse(null);
                if(info==null){unknown+=entry.getValue();continue;}
                types.merge(info.lotClass(),entry.getValue(),Integer::sum);
                if(!Set.of("NatureLot","VanillaNatureLot").contains(info.lotClass()))occupied+=entry.getValue();
            }
            // The partial cached survey is a ranking aid. An actual original
            // source/road/shop can nominate the already permitted native find
            // calls; it cannot invent the missing second parking or a route.
            if(!footprint.containsKey(cp)){
                // Rank only already observed SHOPs, using the same24-block
                // box lower bound as the eventual receiver. This is a hint:
                // the original two find calls must still reveal a distinct
                // road-fronting endpoint, actual door and physical walk.
                LotInfo nearestShop=null;long nearestWalk=Long.MAX_VALUE;
                for(var shop:shops.get(rank)){
                    if(footprint.containsKey(shop.chunk()))continue;
                    long walk=minimumDeclaredWalkSquared(cp,shop.chunk());
                    if(walk<nearestWalk){nearestShop=shop;nearestWalk=walk;}
                }
                if(nearestShop!=null)fallbacks.add(new SurveyFallback(rank,cp,nearestShop.chunk(),district,occupied,unknown,nearestWalk));
            }
            SurveyChoice best=null;
            for(var destination:parking){
                if(destination.chunk().equals(cp)||distance(cp,destination.chunk())>8||knownRoads(destination.chunk()).isEmpty())continue;
                for(var shop:shops.get(rank)){
                    long walk=minimumDeclaredWalkSquared(destination.chunk(),shop.chunk());if(walk>24L*24){walkRejected++;continue;}
                    if(footprint.containsKey(cp)||footprint.containsKey(destination.chunk())||footprint.containsKey(shop.chunk())){protectedRejected++;continue;}
                    var roads=new ArrayList<>(knownRoads(cp));roads.addAll(knownRoads(destination.chunk()));
                    var allocation=probe(cp,destination.chunk(),shop.chunk(),roads);if(!allocation.fits()){probeRejected++;continue;}
                    var candidate=new Candidate(cp,destination.chunk(),shop.chunk(),district,allocation.chunks,occupied,unknown,Map.copyOf(types));
                    var choice=new SurveyChoice(rank,candidate,walk);
                    if(best==null||walk<best.walkLowerBound||walk==best.walkLowerBound&&distance(cp,destination.chunk())<distance(cp,best.candidate.destination))best=choice;
                }
            }
            if(best!=null)choices.add(best);
        }
        choices.sort(Comparator.comparingInt((SurveyChoice c)->c.candidate.occupiedColumns).thenComparingInt(c->c.candidate.unknownColumns)
                .thenComparingLong(SurveyChoice::walkLowerBound).thenComparingInt(SurveyChoice::rank)
                .thenComparingInt(c->c.candidate.source.x).thenComparingInt(c->c.candidate.source.z));
        observations.put("cached_city_survey_rejections",Map.of("source_sides",surveyedSourceSides.size(),"origin_cases",sourceCases,"protected_footprint",protectedRejected,
                "walk_lower_bound",walkRejected,"initial_probe_budget",probeRejected));
        observations.put("cached_city_survey_hypotheses",choices.stream().map(c->Map.of("site_rank",c.rank,"source",coordinates(c.candidate.source),
                "destination",coordinates(c.candidate.destination),"store",coordinates(c.candidate.storefront),"district_origin",List.of(c.candidate.district.getX(),c.candidate.district.getY(),c.candidate.district.getZ()),"known_occupied_columns",c.candidate.occupiedColumns,
                "unknown_columns",c.candidate.unknownColumns,"walk_lower_bound_squared",c.walkLowerBound)).toList());
        if(!choices.isEmpty()){
            observations.put("cached_city_selection_mode","observed_cached_pair_hypothesis");
            return sites.get(choices.getFirst().rank);
        }
        if(fallbacks.isEmpty())throw new IllegalStateException("Bounded cached-city survey found no original road-fronting source parking and SHOP to nominate its existing native find calls; unread cells remain unknown");
        fallbacks.sort(Comparator.comparingInt((SurveyFallback c)->c.walkLowerBound<=24L*24?0:1)
                .thenComparingInt(SurveyFallback::occupied).thenComparingInt(SurveyFallback::unknown)
                .thenComparingLong(SurveyFallback::walkLowerBound).thenComparingInt(SurveyFallback::rank).thenComparingInt(c->c.source.x).thenComparingInt(c->c.source.z)
                .thenComparingInt(c->c.storefront.x).thenComparingInt(c->c.storefront.z));
        var fallback=fallbacks.getFirst();
        observations.put("cached_city_selection_mode","observed_source_shop_nominate_existing_bounded_find_calls");
        observations.put("cached_city_find_nomination",Map.of("site_rank",fallback.rank,"source",coordinates(fallback.source),
                "store",coordinates(fallback.storefront),"district_origin",List.of(fallback.district.getX(),fallback.district.getY(),fallback.district.getZ()),
                "known_occupied_columns",fallback.occupied,"unknown_columns",fallback.unknown,
                "distinct_parking_pair_observed",false,"physical_scene_approved",false,
                "source_shop_walk_lower_bound_squared",fallback.walkLowerBound,
                "source_shop_within_existing_walk_lower_bound",fallback.walkLowerBound<=24L*24));
        return sites.get(fallback.rank);
    }
    /** Optional footprint observations share the original query ledger. A cut
     * leaves cells unknown and retains already observed candidates. */
    private Optional<LotInfo> footprintLot(ChunkPos cp){
        requireDiscoveryTime();
        if(!metadata.containsKey(cp)&&additionalQueries>=MAX_QUERIES)return Optional.empty();
        return lot(cp);
    }
    private Optional<LotInfo> surveyLot(ChunkPos cp){
        if(!metadata.containsKey(cp)&&additionalQueries>=SURVEY_QUERY_LIMIT)return Optional.empty();
        return lot(cp);
    }
    private List<ChunkPos> knownRoads(ChunkPos cp){
        var result=new ArrayList<ChunkPos>();for(var d:DIRECTIONS){var road=new ChunkPos(cp.x+d[0],cp.z+d[1]);
            if(metadata.getOrDefault(road,Optional.empty()).map(LotInfo::isRoad).orElse(false))result.add(road);}
        return List.copyOf(result);
    }
    private static boolean parkingLot(LotInfo lot){return lot.lotClass().equals("ParkingLot")&&!lot.isSchematic();}
    private static int surveyCellOrder(ChunkPos cp){
        int lo=me.daddychurchill.CityWorld.Plats.RoadLot.PlatMapRoadInset-1,hi=PlatMap.Width-me.daddychurchill.CityWorld.Plats.RoadLot.PlatMapRoadInset;
        if(cp.x==lo||cp.x==hi||cp.z==lo||cp.z==hi)return 2;
        return Math.abs(cp.x-lo)==1||Math.abs(cp.x-hi)==1||Math.abs(cp.z-lo)==1||Math.abs(cp.z-hi)==1?0:1;
    }
    private static boolean sameSiteCell(CitySites.Site site,ChunkPos cp,int chunks,int cell){
        int x=Math.floorDiv(site.centreX(),cell),z=Math.floorDiv(site.centreZ(),cell);
        return Math.floorDiv(cp.getMinBlockX(),cell)==x&&Math.floorDiv(cp.getMinBlockZ(),cell)==z
                &&Math.floorDiv(cp.getMinBlockX()+chunks*16-1,cell)==x&&Math.floorDiv(cp.getMinBlockZ()+chunks*16-1,cell)==z;
    }
    private static long lotDistance(CitySites.Site site,ChunkPos cp){long dx=(long)cp.getMiddleBlockX()-site.centreX(),dz=(long)cp.getMiddleBlockZ()-site.centreZ();return dx*dx+dz*dz;}
    private static long mapDistance(CitySites.Site site,ChunkPos cp){long dx=(long)(cp.x+PlatMap.Width/2)*16-site.centreX(),dz=(long)(cp.z+PlatMap.Width/2)*16-site.centreZ();return dx*dx+dz*dz;}
    private static long siteDistanceSquared(CitySites.Site site){
        long dx=(long)site.centreX()-DISCOVERY_ANCHOR.getX(),dz=(long)site.centreZ()-DISCOVERY_ANCHOR.getZ();
        return dx*dx+dz*dz;
    }
    private static Map<String,Object> siteReceipt(CitySites.Site site){
        return Map.of("center",List.of(site.centreX(),site.level()+1,site.centreZ()),"level",site.level(),
                "radius",site.radius(),"districts",site.districts(),"water",site.water(),"near",site.near());
    }
    private void spendQuery(){
        requireDiscoveryTime();
        if(additionalQueries>=MAX_QUERIES)throw new IllegalStateException("Native regional metadata search exceeded its shared1024-query bound");
        additionalQueries++;
    }
    private void requireDiscoveryTime(){
        if(Thread.currentThread().isInterrupted()||System.nanoTime()>=discoveryDeadline)
            throw new IllegalStateException("Native regional metadata discovery exceeded its shared120-second deadline or was interrupted");
    }
    private long remainingDiscoveryMillis(long maximum){
        requireDiscoveryTime();long remaining=(discoveryDeadline-System.nanoTime())/1_000_000L;
        if(remaining<1)throw new IllegalStateException("Native regional metadata discovery has no remaining call budget");
        return Math.min(maximum,remaining);
    }
    private void recordQueryCounts(){
        observations.put("additional_metadata_queries",additionalQueries);observations.put("cached_site_reads",cachedSiteReads);
        observations.put("original_lot_metadata_queries",lotQueries);
        observations.put("original_mall_nomination_reads",mallNominationReads);
        observations.put("metadata_elapsed_ms",(System.nanoTime()-discoveryStarted)/1_000_000L);
    }
    private Optional<LotInfo> lot(ChunkPos cp){
        var known=metadata.get(cp);if(known!=null)return known;
        spendQuery();lotQueries++;var observed=CityWorldAPI.lotAt(level,cp.getMiddleBlockPosition(64));metadata.put(cp,observed);
        var row=new LinkedHashMap<String,Object>();row.put("query",lotQueries);row.put("shared_query",additionalQueries);row.put("chunk",coordinates(cp));
        row.put("known",observed.isPresent());row.put("native_type",observed.map(LotInfo::lotClass).orElse("unknown"));
        row.put("context",observed.map(LotInfo::contextClass).orElse("unknown"));row.put("road",observed.map(LotInfo::isRoad).orElse(false));
        row.put("shop",observed.map(LotInfo::isShop).orElse(false));row.put("schematic",observed.map(LotInfo::isSchematic).orElse(false));
        lotQueryReceipts.add(row);requireDiscoveryTime();return observed;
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
        var transfer=FoodRegionalTransfer.select(plan,warehouse.loadingDock(),sourceService)
                .orElseThrow(()->new IllegalStateException("The measured source has no original lane transfer within24 blocks"));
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
