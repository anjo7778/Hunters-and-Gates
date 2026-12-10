package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.MunicipalPowerFixtures;
import com.huntersandgates.city.infrastructure.MunicipalWaterFixtures;
import com.huntersandgates.society.SocietyServices;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/** Saved legacy service ratings and finite operating water networks share
 * the existing city/property owner. Every decision is local to one city. */
public final class MunicipalWaterService {
    public enum Status {
        NOT_ENROLLED("No municipal water pilot connection in this saved plan.",true),
        SOURCE_PENDING("The civic cistern source has not been commissioned.",false),
        SOURCE_UNOBSERVED("The civic cistern source has no retained physical observation.",false),
        SOURCE_ONLINE("The civic cistern source has observed usable capacity.",true),
        SOURCE_OFFLINE("The civic cistern source is dry or disconnected.",false),
        SOURCE_UNLOADED("The waterworks wait for their actual source and tanks to be loaded.",false),
        POWER_OFFLINE("The water pumps require a working fuelled generator and substation.",false),
        PUMP_DAMAGED("The water pump or its conductor is damaged.",false),
        SEWER_FULL("The sewage tanks are full or disconnected; treatment must restore capacity.",false),
        CONNECTION_PENDING("The property or water valve has not been commissioned or observed.",false),
        DISCONNECTED("The observed water valve is damaged or disconnected.",false),
        CAPACITY_LIMIT("The cistern supply is reserved for higher priority connections.",false),
        SUPPLIED("The water connection has an allocation from the civic cisterns.",true);
        private final String message;private final boolean available;
        Status(String message,boolean available){this.message=message;this.available=available;}
        public String message(){return message;}
        public boolean available(){return available;}
    }
    public record Reading(Status status,int capacity,int allocated,int demand){
        public boolean available(){return status.available();}
    }
    private MunicipalWaterService(){}
    /** Do not load chunks merely to manufacture a current observation. */
    static void refresh(ServerLevel level,CityLifeState state,InfrastructurePlan plan){
        if(!MunicipalPowerService.bound(state,plan)||!level.getServer().isSameThread())return;
        refreshGrid(level,state,plan.allWaterFacilities());
    }
    static void refreshGrid(ServerLevel level,CityLifeState state,List<InfrastructurePlan.Facility> grid){
        boolean changed=false;
        for(var f:grid){
            if(!MunicipalPowerService.commissioned(level,state,f))continue;
            var cells=MunicipalWaterFixtures.cells(f);
            if(cells.isEmpty()||cells.stream().anyMatch(c->!level.hasChunkAt(c.position()))){
                if(f.municipalOperatingUtilities())changed|=state.forgetWaterObservation(f.id());
                continue;
            }
            int value;
            if(f.kind()==FacilityKind.GOVERNMENT){
                int[] contents=new int[MunicipalWaterFixtures.cisterns(f)];
                boolean[] connected=new boolean[MunicipalWaterFixtures.cisterns(f)];
                for(var cell:cells){
                    var actual=level.getBlockState(cell.position());
                    if(cell.block()==Blocks.WATER_CAULDRON)contents[cell.module()]=MunicipalWaterFixtures.waterLevel(actual);
                    else connected[cell.module()]=actual.is(cell.block());
                }
                value=0;for(int i=0;i<contents.length;i++)if(connected[i])value+=contents[i];
            }else value=cells.stream().allMatch(c->MunicipalPowerFixtures.intact(level.getBlockState(c.position()),c.block()))?1:0;
            changed|=state.recordWaterObservation(f.id(),value);
        }
        if(changed)SocietyServices.changed(level.getServer());
    }
    static void invalidateThreatened(ServerLevel level,CityLifeState state,InfrastructurePlan plan,List<BlockPos> threatened){
        if(!MunicipalPowerService.bound(state,plan)||plan.allWaterFacilities().isEmpty()||threatened.isEmpty())return;
        Set<BlockPos> positions=threatened.size()<=512?new HashSet<>(threatened):Set.of();
        boolean changed=false;
        for(var f:plan.allWaterFacilities())
            if(threatened.size()>512||MunicipalWaterFixtures.cells(f).stream().anyMatch(c->positions.contains(c.position()))
                    ||MunicipalWaterFixtures.operatingPositions(f).stream().anyMatch(positions::contains))
                changed|=state.forgetWaterObservation(f.id());
        if(changed)SocietyServices.changed(level.getServer());
    }
    public static Reading reading(MinecraftServer server,String facility){
        var level=server.overworld();var plan=InfrastructureServer.planFor(level).orElse(null);
        return reading(level,CityLifeService.state(server),plan,facility);
    }
    static boolean allowsOrdinaryRetail(ServerLevel level,CityLifeState state,InfrastructurePlan plan,String facility){
        return reading(level,state,plan,facility).available();
    }
    private static Reading reading(ServerLevel level,CityLifeState state,InfrastructurePlan plan,String id){
        var facility=plan==null?null:plan.facility(id).orElse(null);
        if(facility==null||!facility.municipalWaterPilot())return new Reading(Status.NOT_ENROLLED,-1,0,0);
        int demand=MunicipalWaterFixtures.demand(facility);
        if(!MunicipalPowerService.bound(state,plan)||!level.getServer().isSameThread())return new Reading(Status.SOURCE_PENDING,-1,0,demand);
        var grid=plan.waterGridAt(facility.site());
        refreshGrid(level,state,grid);
        var source=grid.stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).findFirst().orElse(null);
        if(source==null||!MunicipalPowerService.commissioned(level,state,source))return new Reading(Status.SOURCE_PENDING,-1,0,demand);
        if(source.municipalOperatingUtilities()){
            if(!MunicipalWaterWorks.loaded(level,source))return new Reading(Status.SOURCE_UNLOADED,-1,0,demand);
            if(!MunicipalPowerService.reading(level.getServer(),source.id()).available())return new Reading(Status.POWER_OFFLINE,0,0,demand);
            if(!MunicipalWaterWorks.pumpIntact(level,source))return new Reading(Status.PUMP_DAMAGED,0,0,demand);
            if(MunicipalWaterWorks.wastewaterSpace(level,source)==0)return new Reading(Status.SEWER_FULL,0,0,demand);
        }
        int capacity=state.municipalWaterObservation(source.id());
        if(capacity<0)return new Reading(Status.SOURCE_UNOBSERVED,-1,0,demand);
        if(source.municipalOperatingUtilities())capacity=Math.min(capacity,MunicipalWaterWorks.wastewaterSpace(level,source));
        else if(capacity>MunicipalWaterFixtures.MAX_CAPACITY)return new Reading(Status.SOURCE_UNOBSERVED,-1,0,demand);
        var requests=grid.stream().filter(f->MunicipalPowerFixtures.powerConsumer(f)
                &&MunicipalPowerService.commissioned(level,state,f)&&state.municipalWaterObservation(f.id())==1)
                .sorted(Comparator.comparingInt(MunicipalPowerFixtures::powerPriority).thenComparing(InfrastructurePlan.Facility::id))
                .map(f->new MunicipalUtilityAllocation.Request(f.id(),MunicipalWaterFixtures.demand(f))).toList();
        var allocation=source.municipalOperatingUtilities()?MunicipalUtilityAllocation.allocateOperatingWater(capacity,requests)
                :MunicipalUtilityAllocation.allocate(capacity,requests);
        Status status;
        if(facility.kind()==FacilityKind.GOVERNMENT)status=capacity==0?Status.SOURCE_OFFLINE:Status.SOURCE_ONLINE;
        else if(!MunicipalPowerService.commissioned(level,state,facility)||state.municipalWaterObservation(id)<0)status=Status.CONNECTION_PENDING;
        else if(state.municipalWaterObservation(id)==0)status=Status.DISCONNECTED;
        else status=allocation.served().contains(id)?Status.SUPPLIED:Status.CAPACITY_LIMIT;
        return new Reading(status,capacity,allocation.allocated(),demand);
    }
    /** The callback is the existing service settlement. Merely opening the
     * terminal or inspecting availability never consumes a tank level. */
    static boolean settle(MinecraftServer server,String id,BooleanSupplier settlement){
        var level=server.overworld();var plan=InfrastructureServer.planFor(level).orElse(null);
        var facility=plan==null?null:plan.facility(id).orElse(null);
        if(facility==null||!facility.municipalOperatingUtilities())return settlement.getAsBoolean();
        var state=CityLifeService.state(server);
        if(!reading(level,state,plan,id).available())return false;
        var source=plan.waterGridAt(facility.site()).stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).findFirst().orElse(null);
        return MunicipalWaterWorks.use(level,state,plan,source,()->{
            if(CityLifeService.state(server)!=state||InfrastructureServer.planFor(level).orElse(null)!=plan
                    ||!MunicipalPowerService.commissioned(level,state,facility))return false;
            return MunicipalWaterFixtures.cells(facility).stream().allMatch(c->level.hasChunkAt(c.position())
                    &&MunicipalPowerFixtures.intact(level.getBlockState(c.position()),c.block()));
        },settlement);
    }
}
