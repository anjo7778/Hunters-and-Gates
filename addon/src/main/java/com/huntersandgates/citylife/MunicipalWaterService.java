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
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/** Physical cistern levels and valves establish observed capacity. These
 * abstract service units do not certify water treatment, pipes or throughput. */
public final class MunicipalWaterService {
    public enum Status {
        NOT_ENROLLED("No municipal water pilot connection in this saved plan.",true),
        SOURCE_PENDING("The civic cistern source has not been commissioned.",false),
        SOURCE_UNOBSERVED("The civic cistern source has no retained physical observation.",false),
        SOURCE_ONLINE("The civic cistern source has observed usable capacity.",true),
        SOURCE_OFFLINE("The civic cistern source is dry or disconnected.",false),
        CONNECTION_PENDING("The facility or water valve has not been commissioned or observed.",false),
        DISCONNECTED("The observed facility water valve is damaged or disconnected.",false),
        CAPACITY_LIMIT("The observed cistern capacity cannot supply this facility connection.",false),
        SUPPLIED("The facility water connection has an allocation from the observed civic cisterns.",true);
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
        if(plan!=null)refresh(level,state,plan,plan.waterFacilities());
    }
    static void refresh(ServerLevel level,CityLifeState state,InfrastructurePlan plan,com.huntersandgates.transport.RoadNetworkPlan.SiteKey site){
        if(plan!=null)refresh(level,state,plan,plan.powerFacilities(site).stream().filter(InfrastructurePlan.Facility::municipalWaterPilot).toList());
    }
    private static void refresh(ServerLevel level,CityLifeState state,InfrastructurePlan plan,List<InfrastructurePlan.Facility> facilities){
        if(!MunicipalPowerService.bound(state,plan)||!level.getServer().isSameThread())return;
        boolean changed=false;
        for(var f:facilities){
            if(!MunicipalPowerService.commissioned(level,state,f))continue;
            var cells=MunicipalWaterFixtures.cells(f);
            if(cells.isEmpty()||cells.stream().anyMatch(c->!level.hasChunkAt(c.position())))continue;
            int value;
            if(f.kind()==FacilityKind.GOVERNMENT){
                int[] contents=new int[MunicipalWaterFixtures.cisterns(f)];
                boolean[] connected=new boolean[MunicipalWaterFixtures.cisterns(f)];
                for(var cell:cells){
                    var actual=level.getBlockState(cell.position());
                    if(cell.block()==Blocks.WATER_CAULDRON)contents[cell.module()]=MunicipalWaterFixtures.waterLevel(actual);
                    else connected[cell.module()]=actual.is(cell.block());
                }
                value=0;long levels=0;for(int i=0;i<contents.length;i++)if(connected[i]){value+=contents[i];levels|=(long)contents[i]<<(2*i);}
                if(f.municipalDistribution()&&state.conduitNetwork!=null)changed|=state.conduitNetwork.recordTanks(f.id(),levels);
            }else value=cells.stream().allMatch(c->MunicipalPowerFixtures.intact(level.getBlockState(c.position()),c.block()))?1:0;
            changed|=state.recordWaterObservation(f.id(),value);
        }
        if(changed)SocietyServices.changed(level.getServer());
    }
    static void invalidateThreatened(ServerLevel level,CityLifeState state,InfrastructurePlan plan,List<BlockPos> threatened){
        if(!MunicipalPowerService.bound(state,plan)||plan.waterFacilities().isEmpty()||threatened.isEmpty())return;
        Set<BlockPos> positions=threatened.size()<=512?new HashSet<>(threatened):Set.of();
        boolean changed=false;
        for(var f:plan.waterFacilities())
            if(threatened.size()>512||MunicipalWaterFixtures.cells(f).stream().anyMatch(c->positions.contains(c.position())))
                {changed|=state.forgetWaterObservation(f.id());if(state.conduitNetwork!=null)changed|=state.conduitNetwork.forgetTanks(f.id());}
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
        refresh(level,state,plan,facility.site());
        var group=plan.powerFacilities(facility.site()).stream().filter(InfrastructurePlan.Facility::municipalWaterPilot).toList();
        var source=group.stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).findFirst().orElse(null);
        if(source==null||!MunicipalPowerService.commissioned(level,state,source))return new Reading(Status.SOURCE_PENDING,-1,0,demand);
        var physical=facility.municipalDistribution()?MunicipalDistributionServer.observation(level,state):null;
        int capacity=facility.municipalDistribution()?(physical==null?-1:physical.waterCapacity(source)):state.municipalWaterObservation(source.id());
        if(capacity<0){if(physical!=null)physical.finish();return new Reading(Status.SOURCE_UNOBSERVED,-1,0,demand);}
        var requests=group.stream().filter(f->MunicipalPowerFixtures.consumer(f)
                &&MunicipalPowerService.commissioned(level,state,f)&&state.municipalWaterObservation(f.id())==1&&(!facility.municipalDistribution()||physical.connection(f.id(),com.huntersandgates.city.infrastructure.MunicipalConduitGeometry.Channel.WATER)==1))
                .sorted(Comparator.comparingInt((InfrastructurePlan.Facility f)->MunicipalPowerFixtures.priority(f)).thenComparing(InfrastructurePlan.Facility::id))
                .map(f->new MunicipalUtilityAllocation.Request(f.id(),MunicipalWaterFixtures.demand(f))).toList();
        var allocation=facility.municipalServices()?MunicipalUtilityAllocation.allocateServices(capacity,requests):MunicipalUtilityAllocation.allocate(capacity,requests,group.stream().anyMatch(InfrastructurePlan.Facility::municipalHousingPilot));
        Status status;
        if(facility.kind()==FacilityKind.GOVERNMENT)status=capacity==0?Status.SOURCE_OFFLINE:Status.SOURCE_ONLINE;
        else if(!MunicipalPowerService.commissioned(level,state,facility)||state.municipalWaterObservation(id)<0)status=Status.CONNECTION_PENDING;
        else if(state.municipalWaterObservation(id)==0)status=Status.DISCONNECTED;
        else if(facility.municipalDistribution()&&physical.connection(id,com.huntersandgates.city.infrastructure.MunicipalConduitGeometry.Channel.WATER)<0)status=Status.CONNECTION_PENDING;
        else if(facility.municipalDistribution()&&physical.connection(id,com.huntersandgates.city.infrastructure.MunicipalConduitGeometry.Channel.WATER)==0)status=Status.DISCONNECTED;
        else status=allocation.served().contains(id)?Status.SUPPLIED:Status.CAPACITY_LIMIT;
        if(physical!=null)physical.finish();
        return new Reading(status,capacity,allocation.allocated(),demand);
    }
}
