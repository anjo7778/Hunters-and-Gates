package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** Repairs only recorded non-container public blocks that an actual explosion removed to air. */
public final class CityReconstruction {
    private CityReconstruction() {}
    public static void observe(ServerLevel level,List<BlockPos> threatened){
        var state=CityLifeService.state(level.getServer());var plan=InfrastructureServer.planFor(level).orElse(null);
        if(state==null||plan==null||state.repairs.size()>=256)return;
        Map<String,List<RepairBlock>> groups=new LinkedHashMap<>();int inspected=0;
        for(BlockPos pos:threatened){
            if(++inspected>512)break;if(!level.hasChunkAt(pos))continue;
            var facility=plan.at(pos.getX(),pos.getY(),pos.getZ()).orElse(null);if(facility==null)continue;
            var property=state.property(facility.id());if(property==null||property.owner.kind()!=OwnerKind.PUBLIC
                    ||property.renter!=null||CityLifeState.RESIDENTIAL.contains(property.kind))continue;
            BlockState previous=level.getBlockState(pos);if(previous.isAir()||previous.hasBlockEntity()||!previous.getFluidState().isEmpty())continue;
            var blocks=groups.computeIfAbsent(facility.id(),ignored->new ArrayList<>());if(blocks.size()>=128)continue;
            Position position=new Position(pos.getX(),pos.getY(),pos.getZ());if(blocks.stream().anyMatch(b->b.position().equals(position)))continue;
            Map<String,String> properties=new java.util.TreeMap<>();previous.getValues().forEach((key,value)->properties.put(key.getName(),propertyValue(key,value)));
            blocks.add(new RepairBlock(position,BuiltInRegistries.BLOCK.getKey(previous.getBlock()).toString(),properties));
        }
        long cycle=CityLifeService.cycle(level.getServer());
        for(var entry:groups.entrySet()){
            if(state.repairs.size()>=256)break;
            var job=new RepairJob(UUID.randomUUID(),entry.getKey(),entry.getValue(),cycle);state.repairs.put(job.id,job);state.changed();
        }
        if(!groups.isEmpty())SocietyServices.changed(level.getServer());
    }
    @SuppressWarnings({"rawtypes","unchecked"}) private static String propertyValue(Property property,Comparable value){return property.getName(value);}
    public static int advance(ServerLevel level,CityLifeState state,long cycle,int budget){
        int written=0,inspected=0;
        for(RepairJob job:List.copyOf(state.repairs.values())){
            if(inspected>=budget)break;if(job.complete()||cycle<=job.observedCycle)continue;
            var property=state.property(job.facility);var facility=InfrastructureServer.facility(level,job.facility).orElse(null);
            int restoredBefore=job.restored;
            if(property==null||facility==null||property.owner.kind()!=OwnerKind.PUBLIC||property.renter!=null){
                job.cursor=job.blocks.size();state.changed();
                CityHistoryRuntime.repair(level,property,job,cycle);
                continue;
            }
            while(job.cursor<job.blocks.size()&&inspected<budget){
                RepairBlock repair=job.blocks.get(job.cursor);Position point=repair.position();BlockPos pos=new BlockPos(point.x(),point.y(),point.z());
                if(!level.hasChunkAt(pos))break;
                inspected++;
                if(!facility.footprint().contains(point.x(),point.z())||!level.getBlockState(pos).isAir()
                        ||level.getBlockEntity(pos)!=null){
                    job.cursor++;state.changed();continue;
                }
                // People and native vehicle collision bodies may move away later. Do not
                // abandon their original block permanently, and do not mistake loose
                // explosion drops for an occupied room or delete those item entities.
                if(!level.getEntities((net.minecraft.world.entity.Entity)null,new net.minecraft.world.phys.AABB(pos),entity->
                        entity instanceof net.minecraft.world.entity.LivingEntity||entity.canBeCollidedWith()).isEmpty())break;
                BlockState previous=restore(repair);if(previous==null||previous.hasBlockEntity()){job.cursor++;state.changed();continue;}
                String workshop=CityLifeService.nearest(state,property.country,property.city,java.util.Set.of("WORKSHOP"),"");
                var company=state.business(workshop);
                if(company==null||state.publicBalance(property.country)<1||company.cash>=CityLifeState.MAX_MONEY)break;
                // Reserve no route chunks and overwrite no replacement block or inventory.
                if(level.setBlock(pos,previous,3)){
                    state.publicFunds.put(property.country,state.publicBalance(property.country)-1);company.cash++;job.restored++;written++;
                }
                job.cursor++;state.changed();
            }
            if(job.restored>restoredBefore||job.complete())
                CityHistoryRuntime.repair(level,property,job,cycle);
        }
        state.repairs.entrySet().removeIf(e->e.getValue().complete()&&cycle-e.getValue().observedCycle>30);
        return written;
    }
    private static BlockState restore(RepairBlock repair){
        ResourceLocation key=ResourceLocation.tryParse(repair.block());if(key==null||!BuiltInRegistries.BLOCK.containsKey(key))return null;
        var block=BuiltInRegistries.BLOCK.get(key);BlockState state=block.defaultBlockState();
        for(var entry:repair.properties().entrySet()){
            var property=block.getStateDefinition().getProperty(entry.getKey());if(property==null)return null;
            state=withValue(state,property,entry.getValue());if(state==null)return null;
        }
        return state;
    }
    private static <T extends Comparable<T>> BlockState withValue(BlockState state,Property<T> property,String value){var decoded=property.getValue(value);return decoded.isPresent()?state.setValue(property,decoded.get()):null;}
}
