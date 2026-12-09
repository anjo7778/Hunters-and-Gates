package com.huntersandgates.test;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ResidentialFixtures;
import com.huntersandgates.city.ui.CityTerminalAccess;
import com.huntersandgates.citylife.CityLifeService;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** Observes original FULL generation, ordinary Society registration and real
 * disk reopen. No block writer, plan replacement, population grant or clock
 * adjustment is used. Paid actions and physical journeys have separate tests. */
final class NativeFunctionalBuildingTrial {
    static final boolean ENABLED=Boolean.getBoolean("huntersgates.cityFunctionalBuildingProof");
    private static final List<FacilityKind> KINDS=List.of(FacilityKind.APARTMENT,FacilityKind.HOUSE,
            FacilityKind.BUS_TERMINAL,FacilityKind.TRAINING_CENTER);
    private final ServerLevel level;
    private final InfrastructurePlan plan;
    private final JsonObject previous;
    private final List<InfrastructurePlan.Facility> facilities=new ArrayList<>();
    private final List<List<ChunkPos>> chunks=new ArrayList<>();
    private final List<Map<String,Object>> observations=new ArrayList<>();
    private int facilityCursor,chunkCursor,waiting;
    private Map<String,Object> result;

    NativeFunctionalBuildingTrial(ServerLevel level,JsonObject previous){
        this.level=level;this.previous=previous;
        require(net.neoforged.fml.ModList.get().isLoaded("hunter_society"),"Functional observation needs the original Society owner");
        plan=InfrastructureServer.planFor(level).orElseThrow();
        if(previous!=null){
            require(previous.get("schema").getAsInt()==1&&previous.get("plan_sha256").getAsString().equals(plan.fingerprint()),
                    "Reopen must retain the original functional infrastructure plan");
            require(previous.getAsJsonArray("facilities").size()==KINDS.size(),"Missing original generated facilities");
        }
        for(int index=0;index<KINDS.size();index++){
            var kind=KINDS.get(index);
            var facility=previous==null?plan.facilities().stream().filter(f->f.kind()==kind
                    &&(!kind.residential()||InfrastructurePlan.RESIDENTIAL_TEMPLATE_POLICY.equals(f.templateId()))
                    &&(kind!=FacilityKind.HOUSE||f.id().endsWith("/1"))
                    &&!InfrastructureServer.isReady(level,f.id())).findFirst().orElseThrow(
                            ()->new IllegalStateException("No genuinely unbuilt original "+kind+" for functional observation")):
                    plan.facility(previous.getAsJsonArray("facilities").get(index).getAsJsonObject().get("facility").getAsString()).orElseThrow();
            require(facility.kind()==kind&&(!kind.residential()||InfrastructurePlan.RESIDENTIAL_TEMPLATE_POLICY.equals(facility.templateId())),
                    "The selected original household or service template changed");
            require(InfrastructureServer.isReady(level,facility.id())==(previous!=null),
                    "Fresh metadata must be unready; reopened real construction must already be ready");
            var box=facility.footprint();var required=new ArrayList<ChunkPos>();
            for(int z=Math.floorDiv(box.minZ(),16);z<=Math.floorDiv(box.maxZ(),16);z++)
                for(int x=Math.floorDiv(box.minX(),16);x<=Math.floorDiv(box.maxX(),16);x++)required.add(new ChunkPos(x,z));
            require(!required.isEmpty()&&required.size()<=16,"Functional observation must stay inside the original finite footprint");
            facilities.add(facility);chunks.add(List.copyOf(required));
        }
    }

    boolean tick()throws Exception{
        if(result!=null)return true;
        require(InfrastructureServer.planFor(level).orElseThrow().fingerprint().equals(plan.fingerprint()),
                "Functional observation cannot replace its original facility owner");
        if(facilityCursor<facilities.size()){
            var facility=facilities.get(facilityCursor);var required=chunks.get(facilityCursor);
            if(chunkCursor<required.size()){
                var position=required.get(chunkCursor++);
                if(previous!=null){
                    // Check the original native disk payload before requesting
                    // FULL. Missing terrain must fail, never regenerate an
                    // identical empty template and masquerade as persistence.
                    var stored=level.getChunkSource().chunkMap.read(position).join().orElseThrow(
                            ()->new IllegalStateException("Reopen is missing original generated terrain: "+position));
                    require(stored.getString("Status").equals("minecraft:full")
                            &&stored.getInt("xPos")==position.x&&stored.getInt("zPos")==position.z,
                            "Reopen requires the original complete native chunk payload: "+position);
                }
                var chunk=level.getChunk(position.x,position.z,ChunkStatus.FULL,true);
                require(chunk.hasData(InfrastructureServer.GENERATION_PROOF)
                        &&"committed".equals(chunk.getData(InfrastructureServer.GENERATION_PROOF))
                        &&chunk.hasData(InfrastructureServer.CHUNK_PROOF)
                        &&plan.fingerprint().equals(chunk.getData(InfrastructureServer.CHUNK_PROOF)),
                        "The real generator must commit the original infrastructure receipt for "+facility.id());
                return false;
            }
            if(!InfrastructureServer.isReady(level,facility.id())){
                require(++waiting<=100,"Original construction readiness did not follow actual FULL chunks");return false;
            }
            // Do not register the property or population in the observer. The
            // existing Society cursor must admit it at its normal cadence.
            var city=CityLifeService.state(level.getServer());
            if(city==null||city.property(facility.id())==null)return false;
            observations.add(observe(facility,required));facilityCursor++;chunkCursor=0;waiting=0;return false;
        }
        var record=new LinkedHashMap<String,Object>();record.put("schema",1);record.put("plan_sha256",plan.fingerprint());
        record.put("mode",previous==null?"fresh":"reopen");record.put("pid",ProcessHandle.current().pid());
        record.put("process_started",ProcessHandle.current().info().startInstant().orElseThrow().toString());
        record.put("fresh_unready",previous==null);record.put("facilities",List.copyOf(observations));
        require(previous==null||new Gson().toJsonTree(observations).equals(previous.get("facilities")),
                "Actual generated furniture, native inventories, households or service identity changed across real reopen");
        result=Map.copyOf(record);return true;
    }

    private Map<String,Object> observe(InfrastructurePlan.Facility facility,List<ChunkPos> required){
        var city=CityLifeService.state(level.getServer());var property=city.property(facility.id());
        require(city.infrastructureFingerprint().equals(plan.fingerprint())&&property.kind().equals(facility.kind().name())
                &&property.country()==facility.countryId()&&property.city()==facility.cityId(),
                "The ordinary property registration must match the exact generated facility");
        var fixtures=new ArrayList<Map<String,Object>>();var units=ResidentialFixtures.units(facility);
        for(var unit:units){
            for(var head:unit.beds()){
                var state=level.getBlockState(head);
                require(state.getBlock() instanceof BedBlock&&state.getValue(BedBlock.PART)==BedPart.HEAD
                        &&!state.getValue(BedBlock.OCCUPIED),"Generated household has no free native bed head");
                var foot=head.relative(state.getValue(BedBlock.FACING).getOpposite());var partner=level.getBlockState(foot);
                require(partner.is(state.getBlock())&&partner.getValue(BedBlock.PART)==BedPart.FOOT
                        &&partner.getValue(BedBlock.FACING)==state.getValue(BedBlock.FACING)
                        &&!partner.getValue(BedBlock.OCCUPIED),"Generated household has no matching free native foot");
                fixtures.add(fixture("bed_head",head));fixtures.add(fixture("bed_foot",foot));
            }
            for(var at:unit.storage()){
                require(level.getBlockState(at).is(Blocks.BARREL)&&level.getBlockEntity(at) instanceof BarrelBlockEntity barrel
                        &&barrel.isEmpty(),"Fresh generated storage must remain the original empty native barrel");
                fixtures.add(fixture("barrel",at));
            }
        }
        List<BlockPos> desks=facility.kind()==FacilityKind.BUS_TERMINAL?CityTerminalAccess.travelCounterPositions(facility):
                facility.kind()==FacilityKind.TRAINING_CENTER?List.of(CityTerminalAccess.trainingConsolePosition(facility).orElseThrow()):List.of();
        for(var at:desks){
            require(level.getBlockState(at).is(Blocks.LECTERN)&&level.getBlockEntity(at)!=null,
                    "The real generated service is missing its exact authored native lectern");
            fixtures.add(fixture("lectern",at));
        }
        var households=city.households().stream().filter(h->h.home().equals(facility.id()))
                .sorted(java.util.Comparator.comparing(h->h.id().toString()))
                .map(h->{
                    require(h.members().size()==2&&h.members().stream().allMatch(id->{
                        var person=city.civilian(id);return person!=null&&person.home().equals(facility.id())
                                &&person.household().equals(h.id());}),"Generated household lost an original member or home");
                    return Map.<String,Object>of("id",h.id().toString(),"members",h.members().stream().map(Object::toString).toList());
                }).toList();
        int expected=facility.kind()==FacilityKind.APARTMENT?12:facility.kind()==FacilityKind.HOUSE?1:0;
        require(units.size()==expected&&households.size()==expected&&desks.size()==(expected==0?1:0),
                "The original generated residence or service capacity is incomplete");
        var row=new LinkedHashMap<String,Object>();row.put("facility",facility.id());row.put("kind",facility.kind().name());
        row.put("template",facility.templateId());row.put("country",facility.countryId());row.put("city",facility.cityId());
        row.put("ready",true);row.put("property_registered",true);row.put("native_chunks",required.stream().map(c->List.of(c.x,c.z)).toList());
        row.put("households",households);row.put("fixtures",fixtures);return Map.copyOf(row);
    }

    private Map<String,Object> fixture(String kind,BlockPos position){
        var state=level.getBlockState(position);var properties=new TreeMap<String,String>();
        state.getValues().forEach((property,value)->properties.put(property.getName(),value.toString().toLowerCase(java.util.Locale.ROOT)));
        return Map.of("kind",kind,"position",List.of(position.getX(),position.getY(),position.getZ()),
                "block",BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(),"properties",properties);
    }
    Map<String,Object> record(){return result==null?Map.of():result;}
    private static void require(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
}
