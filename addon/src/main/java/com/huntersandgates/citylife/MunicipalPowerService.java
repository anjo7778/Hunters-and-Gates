package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.MunicipalPowerFixtures;
import com.huntersandgates.society.SocietyServices;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/** A bounded municipal grid-feed pilot. Native blocks establish the physical
 * ends; the immutable same-site plan owns logical links and the existing
 * Society save retains the last loaded observations. No forced chunks,
 * new clock, currency, synthetic generation receipt or new repair authority. */
public final class MunicipalPowerService {
    public enum Status {
        NOT_ENROLLED("No municipal power pilot connection in this saved plan.",true),
        SOURCE_PENDING("The civic feed has not been commissioned.",false),
        SOURCE_UNOBSERVED("The civic feed has no current or retained physical observation.",false),
        SOURCE_ONLINE("The civic feed has observed usable capacity.",true),
        SOURCE_OFFLINE("The civic feed has no intact observed modules.",false),
        CONNECTION_PENDING("The facility or meter has not been commissioned or observed.",false),
        DISCONNECTED("The observed facility meter is damaged or disconnected.",false),
        CAPACITY_LIMIT("The observed civic feed cannot supply this connection at its current capacity.",false),
        SUPPLIED("The facility connection has an allocation from the observed civic feed.",true);
        private final String message;private final boolean available;
        Status(String message,boolean available){this.message=message;this.available=available;}
        public String message(){return message;}
        public boolean available(){return available;}
    }
    public record Reading(Status status,int capacity,int allocated,int demand){
        public boolean available(){return status.available();}
    }
    private MunicipalPowerService(){}

    private static boolean matches(CityLifeState state,InfrastructurePlan.Facility f){
        var p=state.property(f.id());
        return p!=null&&p.kind().equals(f.kind().name())&&p.country()==f.countryId()&&p.city()==f.cityId();
    }
    static boolean commissioned(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility f){
        if(!matches(state,f)||!InfrastructureServer.isReady(level,f.id()))return false;
        var property=state.property(f.id());
        if(f.kind()==FacilityKind.GOVERNMENT)
            return property.owner().equals(CityLifeState.Owner.publicOwner(property.country()))&&!property.locked()&&property.renter()==null;
        return MunicipalPowerFixtures.consumer(f)&&(f.municipalServices()||f.municipalHousingLot()||state.business(f.id())!=null);
    }
    static boolean bound(CityLifeState state,InfrastructurePlan plan){
        return state!=null&&plan!=null&&plan.fingerprint().equals(state.infrastructureFingerprint());
    }
    /** Read no unloaded block. An unloaded facility retains its last physical
     * observation; unknown is not automatically commissioned or powered. */
    static void refresh(ServerLevel level,CityLifeState state,InfrastructurePlan plan){
        if(plan!=null)refresh(level,state,plan,plan.powerFacilities());
    }
    static void refresh(ServerLevel level,CityLifeState state,InfrastructurePlan plan,com.huntersandgates.transport.RoadNetworkPlan.SiteKey site){
        if(plan!=null)refresh(level,state,plan,plan.powerFacilities(site));
    }
    private static void refresh(ServerLevel level,CityLifeState state,InfrastructurePlan plan,List<InfrastructurePlan.Facility> facilities){
        if(!bound(state,plan)||!level.getServer().isSameThread())return;
        boolean changed=false;
        for(var f:facilities){
            if(!commissioned(level,state,f))continue;
            var cells=MunicipalPowerFixtures.cells(f);
            if(cells.isEmpty()||cells.stream().anyMatch(c->!level.hasChunkAt(c.position())))continue;
            int mask=f.kind()==FacilityKind.GOVERNMENT?MunicipalPowerFixtures.sourceMask(f):1;
            for(var c:cells)if(!MunicipalPowerFixtures.intact(level.getBlockState(c.position()),c.block()))mask&=~(1<<c.bit());
            changed|=state.recordPowerObservation(f.id(),mask);
        }
        if(changed)SocietyServices.changed(level.getServer());
    }
    /** Explosion observation precedes native destruction. Forget only the
     * affected endpoints (or all four for an oversized event), then observe
     * the real blocks again when loaded. No damage is fabricated. */
    static void invalidateThreatened(ServerLevel level,CityLifeState state,InfrastructurePlan plan,List<BlockPos> threatened){
        if(!bound(state,plan)||plan.powerFacilities().isEmpty()||threatened.isEmpty())return;
        Set<BlockPos> positions=threatened.size()<=512?new HashSet<>(threatened):Set.of();
        boolean changed=false;
        for(var f:plan.powerFacilities())
            if(threatened.size()>512||MunicipalPowerFixtures.cells(f).stream().anyMatch(c->positions.contains(c.position())))
                changed|=state.forgetPowerObservation(f.id());
        if(changed)SocietyServices.changed(level.getServer());
    }
    static int capacity(int sourceMask){return sourceMask<0?-1:Integer.bitCount(sourceMask)*MunicipalPowerFixtures.UNITS_PER_FEED;}
    /** Read-only decisions use one stable priority order, never allocate more
     * than the observed physical feed, and count only commissioned intact meters. */
    public static Reading reading(MinecraftServer server,String facility){
        var level=server.overworld();var plan=InfrastructureServer.planFor(level).orElse(null);
        return reading(level,CityLifeService.state(server),plan,facility);
    }
    static boolean allowsOrdinaryRetail(ServerLevel level,CityLifeState state,InfrastructurePlan plan,String facility){
        return reading(level,state,plan,facility).available();
    }
    private static Reading reading(ServerLevel level,CityLifeState state,InfrastructurePlan plan,String id){
        var facility=plan==null?null:plan.facility(id).orElse(null);
        if(facility==null||!facility.municipalPowerPilot())return new Reading(Status.NOT_ENROLLED,-1,0,0);
        int demand=MunicipalPowerFixtures.demand(facility);
        if(!bound(state,plan)||!level.getServer().isSameThread())return new Reading(Status.SOURCE_PENDING,-1,0,demand);
        refresh(level,state,plan,facility.site());
        var group=plan.powerFacilities(facility.site());
        var source=group.stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).findFirst().orElse(null);
        if(source==null||!commissioned(level,state,source))return new Reading(Status.SOURCE_PENDING,-1,0,demand);
        var physical=facility.municipalDistribution()?MunicipalDistributionServer.observation(level,state):null;
        int capacity=facility.municipalDistribution()?(physical==null?-1:physical.powerCapacity(source,state.municipalPowerObservation(source.id()))):capacity(state.municipalPowerObservation(source.id()));
        if(capacity<0){if(physical!=null)physical.finish();return new Reading(Status.SOURCE_UNOBSERVED,-1,0,demand);}
        var ordered=group.stream().filter(f->MunicipalPowerFixtures.consumer(f))
                .sorted(Comparator.comparingInt((InfrastructurePlan.Facility f)->MunicipalPowerFixtures.priority(f)).thenComparing(InfrastructurePlan.Facility::id)).toList();
        var requests=ordered.stream().filter(consumer->commissioned(level,state,consumer)
                &&state.municipalPowerObservation(consumer.id())==1&&(!facility.municipalDistribution()||physical.connection(consumer.id(),com.huntersandgates.city.infrastructure.MunicipalConduitGeometry.Channel.ELECTRICITY)==1))
                .map(consumer->new MunicipalUtilityAllocation.Request(consumer.id(),MunicipalPowerFixtures.demand(consumer))).toList();
        var allocation=facility.municipalServices()?MunicipalUtilityAllocation.allocateServices(capacity,requests):MunicipalUtilityAllocation.allocate(capacity,requests,group.stream().anyMatch(InfrastructurePlan.Facility::municipalHousingPilot));
        Status status;
        if(facility.kind()==FacilityKind.GOVERNMENT)status=capacity==0?Status.SOURCE_OFFLINE:Status.SOURCE_ONLINE;
        else if(!commissioned(level,state,facility)||state.municipalPowerObservation(id)<0)status=Status.CONNECTION_PENDING;
        else if(state.municipalPowerObservation(id)==0)status=Status.DISCONNECTED;
        else if(facility.municipalDistribution()&&physical.connection(id,com.huntersandgates.city.infrastructure.MunicipalConduitGeometry.Channel.ELECTRICITY)<0)status=Status.CONNECTION_PENDING;
        else if(facility.municipalDistribution()&&physical.connection(id,com.huntersandgates.city.infrastructure.MunicipalConduitGeometry.Channel.ELECTRICITY)==0)status=Status.DISCONNECTED;
        else status=allocation.served().contains(id)?Status.SUPPLIED:Status.CAPACITY_LIMIT;
        if(physical!=null)physical.finish();
        return new Reading(status,capacity,allocation.allocated(),demand);
    }
}
