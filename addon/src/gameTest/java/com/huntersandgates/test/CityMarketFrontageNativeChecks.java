package com.huntersandgates.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Clipboard.Clipboard;
import me.daddychurchill.CityWorld.Clipboard.ClipboardLot;
import me.daddychurchill.CityWorld.Clipboard.PasteProvider.SchematicFamily;
import me.daddychurchill.CityWorld.Clipboard.SchematicLibrary;
import me.daddychurchill.CityWorld.Context.LowriseContext;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plats.RoadLot;
import me.daddychurchill.CityWorld.Plats.Urban.ConcreteLot;
import me.daddychurchill.CityWorld.Plats.Urban.RoundaboutCenterLot;
import me.daddychurchill.CityWorld.Plugins.ShapeProvider_Normal;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData;
import me.daddychurchill.CityWorld.worldgen.ReservedSites;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;

/** Public native placement on detached plans. No terrain chunks, replacement matcher, or player save. */
final class CityMarketFrontageNativeChecks {
    static final String POLICY="hg_market_native_road_frontage_v1";
    private static final String MARKET="hg_market_lane_homes_01";
    private static final long SEED=9L;
    private static final List<BlockFace> SIDES=List.of(BlockFace.NORTH,BlockFace.SOUTH,BlockFace.EAST,BlockFace.WEST);
    private CityMarketFrontageNativeChecks(){}

    static void run(List<Map<String,Object>> checks)throws Exception{
        var assets=verifiedAssets();
        var matches=SchematicLibrary.family(SchematicFamily.LOWRISE).stream().filter(clip->MARKET.equals(clip.name)).toList();
        require(matches.size()==1,"The isolated library must contain exactly one canonical Lowrise market");
        var market=matches.getFirst();
        require(market.sizeX==32&&market.sizeY==18&&market.sizeZ==32&&market.chunkX==2&&market.chunkZ==2
                &&market.keepAir&&!market.ocean&&!market.driveways.isEmpty()&&!market.flipableX&&!market.flipableZ,
                "Installed native market metadata differs from the original architecture");
        record(checks,"owned_market_manifest_verified",Map.of("schematic",market.name,"family",market.family.name(),
                "size",List.of(market.sizeX,market.sizeY,market.sizeZ),"nbt_sha256",sha(assets.nbt),"sidecar_sha256",sha(assets.yml),
                "native_public_api","PlatMap.placeSpecificClip(CityWorldGenerator,Odds,Clipboard)","fixture_seed",SEED,
                "terrain_fixture","detached native ShapeProvider_Normal subclass; river and deep-ocean extensions are not active"));

        var discovered=discoverLayout(market);
        var base=new Fixture(CityWorldSettingsData.DEFAULT);
        // Give the refused role to the site the real native control selects. Consecutive fresh seeds do
        // not guarantee selection of a preassigned site; no private fit-list or RNG model is substituted.
        long selectingSeed=0L;
        var candidates=List.of(discovered.first,discovered.second);
        var control=arrange(base,discovered,candidates,true);
        var controlBefore=Snapshot.capture(control);
        require(control.placeSpecificClip(control.generator,new Odds(selectingSeed),market),"Two legal native candidates were not selectable");
        var selected=selectedSite(control,market);
        placed(control,controlBefore,market,selected,true);
        require(selected.equals(discovered.first)||selected.equals(discovered.second),"Native selection escaped the two prepared candidates");
        var other=selected.equals(discovered.first)?discovered.second:discovered.first;
        var layout=new Layout(discovered.originX,discovered.originZ,selected,other);
        var noRoad=arrange(base,layout,List.of(layout.first),false);
        require(count(noRoad,RoadLot.class)==0&&count(noRoad,RoundaboutCenterLot.class)==0,"No-road control contains a native road");
        rejected(checks,"no_road_rejected_without_mutation",noRoad,market,layout.first,Map.of("actual_road_lots",0,"roundabout_centers",0));

        var roundabout=arrange(base,layout,List.of(layout.first),false);
        var north=layout.first.north();
        require(roundabout.setLot(north.x,north.z,new RoundaboutCenterLot(roundabout,roundabout.originX+north.x,roundabout.originZ+north.z)),"Cannot arrange native roundabout center");
        require(count(roundabout,RoadLot.class)==0&&count(roundabout,RoundaboutCenterLot.class)==1,"Roundabout control must contain only the real center type");
        rejected(checks,"roundabout_center_rejected_without_mutation",roundabout,market,layout.first,Map.of("actual_road_lots",0,"roundabout_centers",1));

        var reserved=new Fixture(CityWorldSettingsData.DEFAULT);
        var reservedMap=arrange(reserved,layout,List.of(layout.first),true);
        try(var reservation=reserve(reserved,layout,layout.first.last())){
            require(refusedCount(reservedMap,layout.first,2)==1,"Reservation must refuse exactly one footprint cell");
            refusedCell(reservedMap,market,layout.first.last());
            rejected(checks,"reserved_cell_rejected_without_mutation",reservedMap,market,layout.first,
                    Map.of("refused_cells",1,"refusal","native ReservedSites","refused_chunk",absolute(reservedMap,layout.first.last())));
        }

        var radiusSettings=settings(false,layout.originX+layout.first.x,layout.originZ+layout.first.z);
        var range=new Fixture(radiusSettings);
        var rangeMap=arrange(range,layout,List.of(layout.first),true);
        require(refusedCount(rangeMap,layout.first,0)==1,"City radius must refuse exactly the far corner of the footprint");
        refusedCell(rangeMap,market,layout.first.last());
        rejected(checks,"city_range_cell_rejected_without_mutation",rangeMap,market,layout.first,
                Map.of("refused_cells",1,"refusal","native inCityRange","refused_chunk",absolute(rangeMap,layout.first.last())));

        var shape=new Fixture(CityWorldSettingsData.DEFAULT);
        var shapeMap=arrange(shape,layout,List.of(layout.first),true);
        shape.shape.refused=new Site(layout.originX+layout.first.x+1,layout.originZ+layout.first.z+1);
        require(refusedCount(shapeMap,layout.first,1)==1,"Shape provider must refuse exactly one footprint cell");
        refusedCell(shapeMap,market,layout.first.last());
        rejected(checks,"shape_refusal_rejected_without_mutation",shapeMap,market,layout.first,
                Map.of("refused_cells",1,"refusal","ShapeProvider_Normal with one controlled refusesLotAt result","refused_chunk",absolute(shapeMap,layout.first.last())));

        var legal=arrange(base,layout,List.of(layout.first),true);
        var legalBefore=Snapshot.capture(legal);
        require(legal.placeSpecificClip(legal.generator,new Odds(0),market),"Legal actual-road market placement returned false");
        record(checks,"actual_road_places_complete_market",placed(legal,legalBefore,market,layout.first,true));

        // Repeat the observed native selection with the same seed, making only its selected site
        // unavailable. The other candidate must pass the original complete-footprint/mutation checks.
        var competing=new Fixture(CityWorldSettingsData.DEFAULT);
        var competition=arrange(competing,layout,candidates,true);
        try(var reservation=reserve(competing,layout,layout.first.last())){
            require(refusedCount(competition,layout.first,2)==1&&refusedCount(competition,layout.second,2)==0,"Competition must retain one fully unreserved native candidate");
            var before=Snapshot.capture(competition);
            require(competition.placeSpecificClip(competition.generator,new Odds(selectingSeed),market),"A refused candidate hid the remaining legal native candidate");
            var result=placed(competition,before,market,layout.second,true);
            result.put("control_seed",selectingSeed);result.put("control_selected_chunk",absolute(competition,layout.first));
            result.put("refused_candidate_chunk",absolute(competition,layout.first));
            record(checks,"invalid_candidate_does_not_hide_valid_candidate",result);
        }

        // Same basename, family, metadata and structure bytes; the caller supplies an unowned source path.
        var thirdPartyPath=FMLPaths.GAMEDIR.get().toAbsolutePath().resolve("unowned-frontage-control").resolve(MARKET+".nbt");
        var unowned=Clipboard.load(MARKET,SchematicFamily.LOWRISE,thirdPartyPath.toString(),
                new ByteArrayInputStream(assets.nbt),new ByteArrayInputStream(assets.yml));
        require(unowned!=market&&unowned.name.equals(market.name),"Scope control must be a separately loaded native Clipboard of the same name");
        Map<String,Object> fallback=null;
        for(int seed=0;seed<64&&fallback==null;seed++){
            var map=arrange(base,layout,List.of(layout.first),false);var before=Snapshot.capture(map);
            if(map.placeSpecificClip(map.generator,new Odds(seed),unowned)){
                fallback=placed(map,before,unowned,layout.first,false);fallback.put("control_seed",seed);
            }else before.requireUnchanged(map);
        }
        require(fallback!=null,"Unowned same-name schematic lost the native no-road fallback");
        fallback.put("same_name",true);fallback.put("same_asset_bytes",true);fallback.put("actual_road_lots",0);
        fallback.put("source_outside_owned_library",true);
        record(checks,"unowned_same_name_keeps_native_fallback",fallback);

        constructorCheck(checks,layout,market,0);
        constructorCheck(checks,layout,market,1);
        constructorCheck(checks,layout,market,2);
    }

    private static void constructorCheck(List<Map<String,Object>> checks,Layout layout,Clipboard market,int sabotage){
        // Disable only automatic schematic selection. validateLots below calls the real public placement API.
        // Native ShapeProvider.populateLots itself catches the deliberate post-placement exception; the map
        // constructor must still reject the damaged plan after that native catch has returned.
        var fixture=new Fixture(settings(true,null,null));fixture.shape.nativePopulation=true;
        var observation=new LinkedHashMap<String,Object>();
        fixture.shape.validation=map->{
            prepare(map,List.of(layout.first),true);
            var before=Snapshot.capture(map);
            require(map.placeSpecificClip(map.generator,new Odds(0),market),"Constructor control could not place the native market");
            observation.putAll(placed(map,before,market,layout.first,true));
            if(sabotage!=0){
                var at=sabotage==1?layout.first:layout.first.north();
                require(map.setLot(at.x,at.z,new ConcreteLot(map,map.originX+at.x,map.originZ+at.z)),"Native constructor sabotage did not replace its target");
                observation.put("replacement_chunk",absolute(map,at));
                fixture.shape.sabotageReached=true;
                throw new IllegalStateException("Intentional native market publication control");
            }
        };
        PlatMap published=null;IllegalStateException rejected=null;
        try{published=fixture.map(layout.originX,layout.originZ);}catch(IllegalStateException failure){rejected=failure;}
        String name=sabotage==0?"constructor_accepts_complete_market":sabotage==1?"constructor_rejects_replaced_market_slice":"constructor_rejects_replaced_frontage_road";
        if(sabotage==0){
            require(rejected==null&&published!=null&&!observation.isEmpty(),"Valid constructor publication was rejected: "+rejected);
            require(selectedSite(published,market).equals(layout.first),"Published constructor lost the selected native market");
            require(contacts(published,market).size()>0,"Published constructor lost the actual native frontage");
            observation.put("published",true);
        }else{
            require(fixture.shape.sabotageReached&&fixture.shape.nativePopulationReturned,"Native ShapeProvider did not swallow the intentional validation exception");
            require(published==null&&rejected!=null,"Damaged market plan escaped the native constructor");
            String expected=sabotage==1?"Native market footprint changed before plan publication":"Native market has no authored opening to an adjacent RoadLot";
            require(rejected.getMessage()!=null&&rejected.getMessage().contains(expected),"Constructor failed for an unrelated reason: "+rejected);
            observation.put("published",false);observation.put("native_population_returned_after_exception",true);
            observation.put("placement_observation_stage","before_native_validation_sabotage");
            observation.put("rejection",rejected.toString());
        }
        record(checks,name,observation);
    }

    private static void rejected(List<Map<String,Object>> checks,String name,PlatMap map,Clipboard clip,Site site,Map<String,Object> details){
        require(map.isNaturalLots(site.x,site.z,2,2)&&map.isBuildableLots(site.x,site.z,2,2)
                &&map.footprintInBiome(map.generator,clip,site.x,site.z,2,2),"Rejection control lacks otherwise eligible native ground: "+name);
        var before=Snapshot.capture(map);
        boolean returned=map.placeSpecificClip(map.generator,new Odds(0),clip);
        require(!returned,"Rejected native market placement falsely returned success: "+name);
        before.requireUnchanged(map);
        var result=new LinkedHashMap<String,Object>(details);result.put("returned",false);
        result.put("candidate_nw_chunk",absolute(map,site));result.put("otherwise_buildable",true);
        result.put("map_cells_compared",100);result.put("unchanged_cells",100);
        result.put("map_before_sha256",before.digest());result.put("map_after_sha256",Snapshot.capture(map).digest());
        result.put("nature_before",before.nature);result.put("nature_after",map.getNaturePercent());
        result.put("natural_cells_before",before.naturalCells);result.put("natural_cells_after",naturalCells(map));
        record(checks,name,result);
    }

    private static Map<String,Object> placed(PlatMap map,Snapshot before,Clipboard clip,Site expected,boolean needsRoad){
        var selected=selectedSite(map,clip);require(selected.equals(expected),"Native market was placed at an unexpected candidate");
        int pieces=0,unchanged=0;var actualPieces=new ArrayList<Map<String,Object>>();
        for(int x=0;x<PlatMap.Width;x++)for(int z=0;z<PlatMap.Width;z++){
            var lot=map.getLot(x,z);
            if(x>=expected.x&&x<expected.x+2&&z>=expected.z&&z<expected.z+2){
                require(lot instanceof ClipboardLot part&&part.getClip()==clip&&lot.style==PlatLot.LotStyle.STRUCTURE
                        &&lot.getChunkX()==map.originX+x&&lot.getChunkZ()==map.originZ+z,"Native market footprint has a missing or foreign slice");
                require(before.cells.get(x*PlatMap.Width+z).lot!=lot,"Native placement did not replace its original cell");pieces++;
                actualPieces.add(Map.of("chunk",List.of(lot.getChunkX(),lot.getChunkZ()),"native_class",lot.getClass().getSimpleName(),
                        "lot_identity",Integer.toHexString(System.identityHashCode(lot)),"clipboard_identity",Integer.toHexString(System.identityHashCode(clip))));
            }else{
                before.cells.get(x*PlatMap.Width+z).requireSame(lot);unchanged++;
            }
        }
        require(pieces==4&&unchanged==96&&before.naturalCells-naturalCells(map)==4,"Native placement changed more than its complete four-cell footprint");
        require(Math.abs((before.nature-map.getNaturePercent())-.04)<.000001,"Native placement did not preserve the native nature count");
        var opening=contacts(map,clip);require(!needsRoad||!opening.isEmpty(),"Placed native market lacks an actual RoadLot opening");
        var result=new LinkedHashMap<String,Object>();result.put("returned",true);result.put("placed_slices",pieces);
        result.put("unchanged_other_cells",unchanged);result.put("candidate_nw_chunk",absolute(map,selected));
        result.put("map_cells_compared",100);result.put("changed_cells",4);result.put("pieces",actualPieces);
        result.put("clipboard_identity",Integer.toHexString(System.identityHashCode(clip)));
        result.put("map_before_sha256",before.digest());result.put("map_after_sha256",Snapshot.capture(map).digest());
        result.put("nature_before",before.nature);result.put("nature_after",map.getNaturePercent());
        result.put("natural_cells_before",before.naturalCells);result.put("natural_cells_after",naturalCells(map));
        result.put("road_opening_contacts",opening.size());result.put("contacts",opening);return result;
    }

    private static Site selectedSite(PlatMap map,Clipboard clip){
        int minX=PlatMap.Width,minZ=PlatMap.Width,count=0;
        for(int x=0;x<PlatMap.Width;x++)for(int z=0;z<PlatMap.Width;z++)
            if(map.getLot(x,z) instanceof ClipboardLot part&&part.getClip()==clip){minX=Math.min(minX,x);minZ=Math.min(minZ,z);count++;}
        require(count==4,"Native result must contain exactly four actual slices of the selected Clipboard: "+count);
        return new Site(minX,minZ);
    }

    private static List<Map<String,Object>> contacts(PlatMap map,Clipboard clip){
        var result=new ArrayList<Map<String,Object>>();
        for(int x=0;x<PlatMap.Width;x++)for(int z=0;z<PlatMap.Width;z++){
            if(!(map.getLot(x,z) instanceof ClipboardLot part)||part.getClip()!=clip)continue;
            for(var side:SIDES){
                int nx=x+switch(side){case EAST->1;case WEST->-1;default->0;};
                int nz=z+switch(side){case SOUTH->1;case NORTH->-1;default->0;};
                if(!(map.getLot(nx,nz) instanceof RoadLot))continue;
                var opening=part.roadOpening(map.generator,side);if(opening==null)continue;
                var columns=new ArrayList<Integer>();for(int i=0;i<opening.length;i++)if(opening[i])columns.add(i);
                if(!columns.isEmpty())result.add(Map.of("market_chunk",absolute(map,new Site(x,z)),"road_chunk",absolute(map,new Site(nx,nz)),
                        "road_class",map.getLot(nx,nz).getClass().getSimpleName(),"side",side.name(),"open_columns",columns));
            }
        }
        return List.copyOf(result);
    }

    private static void refusedCell(PlatMap map,Clipboard clip,Site cell){
        var before=Snapshot.capture(map);
        require(!map.setLot(cell.x,cell.z,new ClipboardLot(map,map.originX+cell.x,map.originZ+cell.z,clip,1,1)),"Native setLot did not refuse the configured single-cell control");
        before.requireUnchanged(map);
    }
    private static int refusedCount(PlatMap map,Site site,int kind){
        int count=0;for(int x=site.x;x<site.x+2;x++)for(int z=site.z;z<site.z+2;z++)
            if(switch(kind){case 0->!map.generator.getSettings().inCityRange(map.originX+x,map.originZ+z);case 1->map.generator.shapeProvider.refusesLotAt(map.originX+x,map.originZ+z);default->map.generator.isStructureReserved(map.originX+x,map.originZ+z);})count++;
        return count;
    }
    private static PlatMap arrange(Fixture fixture,Layout layout,List<Site> sites,boolean roads){
        var map=fixture.map(layout.originX,layout.originZ);prepare(map,sites,roads);return map;
    }
    private static void prepare(PlatMap map,List<Site> sites,boolean roads){
        map.context=new LowriseContext(map.generator);
        for(int x=0;x<PlatMap.Width;x++)for(int z=0;z<PlatMap.Width;z++){
            // Roundabout centers obey road range, so they can block cells outside the narrow city-radius
            // control without introducing any actual RoadLot. Ordinary controls use native ConcreteLots.
            var blocker=map.generator.getSettings().inCityRange(map.originX+x,map.originZ+z)
                    ?new ConcreteLot(map,map.originX+x,map.originZ+z):new RoundaboutCenterLot(map,map.originX+x,map.originZ+z);
            require(map.setLot(x,z,blocker),"Native fixture blocker was refused");
        }
        for(var site:sites){
            for(int x=site.x;x<site.x+2;x++)for(int z=site.z;z<site.z+2;z++)map.recycleLot(x,z);
            require(map.isNaturalLots(site.x,site.z,2,2)&&map.isBuildableLots(site.x,site.z,2,2),"Fixture footprint is not actual native buildable ground");
            if(roads){var at=site.north();require(map.setLot(at.x,at.z,new RoadLot(map,map.originX+at.x,map.originZ+at.z,map.generator.connectedKeyForPavedRoads,false)),"Cannot arrange the actual native road");}
        }
    }
    private static Layout discoverLayout(Clipboard clip){
        var fixture=new Fixture(CityWorldSettingsData.DEFAULT);
        // At most 64 detached 10x10 plans. Only real native height/biome queries; no level/chunk API.
        for(int index=0;index<64;index++){
            int ox=(index%8-4)*PlatMap.Width,oz=(index/8-4)*PlatMap.Width;var map=fixture.map(ox,oz);
            var sites=new ArrayList<Site>();
            for(int x=1;x<=7;x++)for(int z=1;z<=7;z++)
                if(map.isNaturalLots(x,z,2,2)&&map.isBuildableLots(x,z,2,2)&&map.footprintInBiome(map.generator,clip,x,z,2,2)){
                    var next=new Site(x,z);
                    for(var first:sites)if(Math.abs(first.x-x)>=4||Math.abs(first.z-z)>=4)return new Layout(ox,oz,first,next);
                    sites.add(next);
                }
        }
        throw new IllegalStateException("No two separated native buildable market controls within 64 detached plans");
    }

    private static CityWorldSettingsData settings(boolean noAutomaticSchematics,Integer centerX,Integer centerZ){
        var json=new JsonObject();
        if(noAutomaticSchematics){var features=new JsonObject();features.addProperty("includeSchematics",false);json.add("features",features);}
        if(centerX!=null){var radius=new JsonObject();radius.addProperty("centerPointOfChunkRadiusX",centerX);radius.addProperty("centerPointOfChunkRadiusZ",centerZ);radius.addProperty("cityChunkRadius",1);json.add("radius",radius);}
        return CityWorldSettingsData.CODEC.parse(JsonOps.INSTANCE,json).getOrThrow();
    }
    private static Reservation reserve(Fixture fixture,Layout layout,Site local)throws Exception{
        Path directory=Files.createTempDirectory(FMLPaths.GAMEDIR.get(),"market-frontage-reservation-");
        Path file=directory.resolve("sites.json");var sites=ReservedSites.load(file,"huntersgates:detached_market_frontage");
        sites.add(new ReservedSites.Site(layout.originX+local.x,layout.originZ+local.z,0,fixture.generator.streetLevel,0,false));
        fixture.generator.reservedSites=sites;
        require(fixture.generator.isStructureReserved(layout.originX+local.x,layout.originZ+local.z),"Native reservation control did not bind");
        return new Reservation(fixture,file,directory);
    }
    private record Reservation(Fixture fixture,Path file,Path directory)implements AutoCloseable{
        @Override public void close()throws Exception{fixture.generator.reservedSites=null;Files.deleteIfExists(file);Files.deleteIfExists(directory);}
    }
    private record Assets(byte[] nbt,byte[] yml){}
    private static Assets verifiedAssets()throws Exception{
        var mod=ModList.get().getModFileById("huntersgates_city_architecture");require(mod!=null,"Original architecture module is absent");
        var manifest=JsonParser.parseString(Files.readString(mod.getFile().findResource("city-architecture","manifest.json"))).getAsJsonObject();
        require(manifest.get("schema").getAsInt()==1&&"hg_city_architecture_3".equals(manifest.get("policy").getAsString()),"Unexpected original architecture manifest");
        var found=new LinkedHashMap<String,byte[]>();
        for(var item:manifest.getAsJsonArray("files")){
            var entry=item.getAsJsonObject();String name=entry.get("path").getAsString();
            if(!name.equals("Lowrise/"+MARKET+".nbt")&&!name.equals("Lowrise/"+MARKET+".nbt.yml"))continue;
            var path=FMLPaths.CONFIGDIR.get().resolve("cityworld/schematics").resolve(name);
            require(!Files.isSymbolicLink(path)&&Files.isRegularFile(path)&&Files.size(path)<=2_097_152,"Missing or invalid canonical native market asset");
            byte[] bytes=Files.readAllBytes(path);
            require(bytes.length==entry.get("size").getAsInt()&&sha(bytes).equals(entry.get("sha256").getAsString())&&found.put(name,bytes)==null,"Installed market bytes disagree with the original manifest");
        }
        require(found.size()==2,"Manifest lacks the canonical native market structure or sidecar");
        return new Assets(found.get("Lowrise/"+MARKET+".nbt"),found.get("Lowrise/"+MARKET+".nbt.yml"));
    }
    private static String sha(byte[] bytes)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}
    private static int count(PlatMap map,Class<?> type){int count=0;for(int x=0;x<PlatMap.Width;x++)for(int z=0;z<PlatMap.Width;z++)if(type.isInstance(map.getLot(x,z)))count++;return count;}
    private static int naturalCells(PlatMap map){int count=0;for(int x=0;x<PlatMap.Width;x++)for(int z=0;z<PlatMap.Width;z++)if(map.getLot(x,z)!=null&&map.getLot(x,z).style==PlatLot.LotStyle.NATURE)count++;return count;}
    private static List<Integer> absolute(PlatMap map,Site site){return List.of(map.originX+site.x,map.originZ+site.z);}
    private static void record(List<Map<String,Object>> checks,String name,Map<String,Object> evidence){var result=new LinkedHashMap<String,Object>(evidence);result.put("name",name);result.put("status","passed");checks.add(result);}
    private static void require(boolean value,String message){if(!value)throw new IllegalStateException(message);}
    private record Site(int x,int z){Site north(){return new Site(x,z-1);}Site last(){return new Site(x+1,z+1);}}
    private record Layout(int originX,int originZ,Site first,Site second){}
    private record Cell(PlatLot lot,PlatLot.LotStyle style,int x,int z){
        static Cell capture(PlatLot lot){return lot==null?new Cell(null,null,0,0):new Cell(lot,lot.style,lot.getChunkX(),lot.getChunkZ());}
        void requireSame(PlatLot actual){require(actual==lot&&(actual==null||(actual.style==style&&actual.getChunkX()==x&&actual.getChunkZ()==z)),"Native placement mutated a protected map cell");}
    }
    private record Snapshot(List<Cell> cells,double nature,int naturalCells){
        static Snapshot capture(PlatMap map){var cells=new ArrayList<Cell>();for(int x=0;x<PlatMap.Width;x++)for(int z=0;z<PlatMap.Width;z++)cells.add(Cell.capture(map.getLot(x,z)));return new Snapshot(List.copyOf(cells),map.getNaturePercent(),CityMarketFrontageNativeChecks.naturalCells(map));}
        void requireUnchanged(PlatMap map){for(int x=0;x<PlatMap.Width;x++)for(int z=0;z<PlatMap.Width;z++)cells.get(x*PlatMap.Width+z).requireSame(map.getLot(x,z));require(Double.compare(nature,map.getNaturePercent())==0&&naturalCells==CityMarketFrontageNativeChecks.naturalCells(map),"Rejected native placement changed the nature count");}
        String digest(){
            var value=new StringBuilder().append(nature).append('|').append(naturalCells);
            for(var cell:cells)value.append('\n').append(cell.lot==null?"null":cell.lot.getClass().getName())
                    .append('|').append(System.identityHashCode(cell.lot)).append('|').append(cell.style).append('|').append(cell.x).append('|').append(cell.z);
            try{return sha(value.toString().getBytes(StandardCharsets.UTF_8));}catch(Exception impossible){throw new AssertionError(impossible);}
        }
    }
    private static final class Fixture{
        final CityWorldGenerator generator;final ControlledShape shape;
        Fixture(CityWorldSettingsData settings){generator=new CityWorldGenerator(SEED,256,63,CityWorldGenerator.WorldStyle.MODERN,-64,320,Optional.empty(),settings);shape=new ControlledShape(generator);generator.shapeProvider=shape;}
        PlatMap map(int originX,int originZ){return new PlatMap(generator,shape,originX,originZ);}
    }
    /**
     * Controlled admission fixture, not terrain acceptance. Native height methods, lot classes, Odds and
     * placement are inherited; CityWorld's optional river/deep-ocean models exclude provider subclasses.
     */
    private static final class ControlledShape extends ShapeProvider_Normal{
        Site refused;boolean nativePopulation,sabotageReached,nativePopulationReturned;Consumer<PlatMap> validation;
        // CityWorld constructs its shape provider first, with the first related seed (world seed + 1).
        ControlledShape(CityWorldGenerator generator){super(generator,new Odds(generator.getWorldSeed()+1L));}
        @Override public void populateLots(CityWorldGenerator generator,PlatMap map){
            if(nativePopulation){super.populateLots(generator,map);nativePopulationReturned=true;}
            else{allocateContexts(generator);map.context=new LowriseContext(generator);}
        }
        @Override public boolean refusesLotAt(int chunkX,int chunkZ){return refused!=null&&refused.x==chunkX&&refused.z==chunkZ||super.refusesLotAt(chunkX,chunkZ);}
        @Override protected void validateLots(CityWorldGenerator generator,PlatMap map){if(validation!=null)validation.accept(map);else super.validateLots(generator,map);}
    }
}
