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

/** Independent bounded city grids. Legacy saved feeds retain their original
 * physical observation contract. New operating grids require currently loaded,
 * burning native cogeneration and intact local distribution equipment. */
public final class MunicipalPowerService {
    public enum Status {
        NOT_ENROLLED("No municipal power connection in this saved plan.",true),
        SOURCE_PENDING("The civic feed has not been commissioned as a public service.",false),
        SOURCE_UNOBSERVED("The civic feed has no current or retained physical observation.",false),
        SOURCE_UNLOADED("The cogeneration plant is outside native ticking range; no current fuel burn can be supplied.",false),
        SOURCE_ONLINE("The civic feed has observed usable capacity.",true),
        SOURCE_OFFLINE("The civic feed has no intact observed modules.",false),
        GENERATION_IDLE("No intact generating bank is burning native fuel. Supply a valid smelting input and fuel to its furnace, and inspect its substation.",false),
        CONNECTION_PENDING("The property or meter has not been commissioned or observed.",false),
        DISCONNECTED("The observed connection meter or local conductor is damaged or disconnected.",false),
        CAPACITY_LIMIT("The civic feed cannot supply this connection after higher-priority services.",false),
        SUPPLIED("The connection has an allocation from its civic feed.",true);
        private final String message;private final boolean available;
        Status(String message,boolean available){this.message=message;this.available=available;}
        public String message(){return message;}
        public boolean available(){return available;}
    }
    public record Reading(Status status,int capacity,int allocated,int demand){
        public boolean available(){return status.available();}
    }
    private record GridReading(Status sourceStatus,int capacity,int allocated,Set<String> supplied){}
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
        if(!MunicipalPowerFixtures.powerConsumer(f))return false;
        // Residential ownership and rental stay with the native property owner;
        // an apartment, house or mansion does not need to become a business.
        return f.kind().residential()||state.business(f.id())!=null;
    }
    static boolean bound(CityLifeState state,InfrastructurePlan plan){
        return state!=null&&plan!=null&&plan.fingerprint().equals(state.infrastructureFingerprint());
    }
    /** Read no unloaded block. Only legacy saved feeds may retain last physical
     * observations. Operating plants and meters always fail closed when unloaded. */
    static void refresh(ServerLevel level,CityLifeState state,InfrastructurePlan plan){
        if(!bound(state,plan)||!level.getServer().isSameThread())return;
        refreshEndpoints(level,state,plan.allPowerFacilities());
        // One allocation per operating city, not one complete grid scan per lamp.
        for(var source:plan.allPowerFacilities())if(source.kind()==FacilityKind.GOVERNMENT&&source.municipalOperatingUtilities()){
            var grid=plan.powerGridAt(source.site());var reading=allocate(level,state,grid);
            for(var facility:grid)if(commissioned(level,state,facility))
                MunicipalGeneration.updateLights(level,facility,reading.supplied());
        }
    }
    private static void refreshEndpoints(ServerLevel level,CityLifeState state,List<InfrastructurePlan.Facility> endpoints){
        boolean changed=false;
        for(var f:endpoints){
            if(!commissioned(level,state,f)){
                if(f.municipalOperatingUtilities())changed|=state.forgetPowerObservation(f.id());
                continue;
            }
            var cells=MunicipalPowerFixtures.cells(f);
            if(cells.isEmpty()||cells.stream().anyMatch(c->!level.hasChunkAt(c.position()))){
                if(f.municipalOperatingUtilities())changed|=state.forgetPowerObservation(f.id());
                continue;
            }
            int mask=f.kind()==FacilityKind.GOVERNMENT?(1<<MunicipalPowerFixtures.FEEDS)-1:1;
            if(f.municipalOperatingUtilities()&&f.kind()==FacilityKind.GOVERNMENT)
                mask=MunicipalGeneration.reading(level,f).activeMask();
            else for(var c:cells)if(!MunicipalPowerFixtures.intact(level.getBlockState(c.position()),c.block()))mask&=~(1<<c.bit());
            changed|=state.recordPowerObservation(f.id(),mask);
        }
        if(changed)SocietyServices.changed(level.getServer());
    }
    /** Explosion observation precedes native destruction. Forget only the
     * affected endpoints (or all enrolled endpoints for an oversized event), then observe
     * the real blocks again when loaded. No damage is fabricated. */
    static void invalidateThreatened(ServerLevel level,CityLifeState state,InfrastructurePlan plan,List<BlockPos> threatened){
        if(!bound(state,plan)||plan.allPowerFacilities().isEmpty()||threatened.isEmpty())return;
        Set<BlockPos> positions=threatened.size()<=512?new HashSet<>(threatened):Set.of();
        boolean changed=false;
        for(var f:plan.allPowerFacilities())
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
        int demand=MunicipalPowerFixtures.powerDemand(facility);
        if(!bound(state,plan)||!level.getServer().isSameThread())return new Reading(Status.SOURCE_PENDING,-1,0,demand);
        var grid=plan.powerGridAt(facility.site());
        // Per-request observation is bounded to this city's admitted endpoints.
        // A distant city's capacity or missing source must not affect this reading.
        refreshEndpoints(level,state,grid);
        var allocation=allocate(level,state,grid);
        Status status;
        if(facility.kind()==FacilityKind.GOVERNMENT||allocation.capacity()<0)status=allocation.sourceStatus();
        else if(!commissioned(level,state,facility)||state.municipalPowerObservation(id)<0)status=Status.CONNECTION_PENDING;
        else if(state.municipalPowerObservation(id)==0)status=Status.DISCONNECTED;
        else if(facility.municipalOperatingUtilities()&&!allocation.sourceStatus().available())status=allocation.sourceStatus();
        else status=allocation.supplied().contains(id)?Status.SUPPLIED:Status.CAPACITY_LIMIT;
        return new Reading(status,allocation.capacity(),allocation.allocated(),demand);
    }
    /** Read-only allocation counts commissioned intact connections in stable
     * priority order, with a fixed operating-plant reserve for pumps/treatment. */
    private static GridReading allocate(ServerLevel level,CityLifeState state,List<InfrastructurePlan.Facility> grid){
        var source=grid.stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).findFirst().orElse(null);
        if(source==null||!commissioned(level,state,source))return new GridReading(Status.SOURCE_PENDING,-1,0,Set.of());
        int mask=state.municipalPowerObservation(source.id());
        if(source.municipalOperatingUtilities()){
            var current=MunicipalGeneration.reading(level,source);
            if(!current.loaded())return new GridReading(Status.SOURCE_UNLOADED,-1,0,Set.of());
            mask=current.activeMask();
        }
        int capacity=mask<0?-1:Integer.bitCount(mask)*MunicipalPowerFixtures.unitsPerFeed(source);
        if(capacity<0)return new GridReading(Status.SOURCE_UNOBSERVED,-1,0,Set.of());
        var ordered=grid.stream().filter(MunicipalPowerFixtures::powerConsumer)
                .sorted(Comparator.comparingInt(MunicipalPowerFixtures::powerPriority).thenComparing(InfrastructurePlan.Facility::id)).toList();
        var requests=ordered.stream().filter(consumer->commissioned(level,state,consumer)
                &&state.municipalPowerObservation(consumer.id())==1)
                .map(consumer->new MunicipalUtilityAllocation.Request(consumer.id(),MunicipalPowerFixtures.powerDemand(consumer))).toList();
        int reserve=source.municipalOperatingUtilities()?Math.min(capacity,MunicipalGeneration.PUMP_UNITS):0;
        var allocation=source.municipalOperatingUtilities()?MunicipalUtilityAllocation.allocateOperatingPower(capacity-reserve,requests)
                :source.municipalEssentialPower()?MunicipalUtilityAllocation.allocateExpandedPower(capacity,requests)
                :MunicipalUtilityAllocation.allocate(capacity,requests);
        Status status=capacity>0?Status.SOURCE_ONLINE:source.municipalOperatingUtilities()?Status.GENERATION_IDLE:Status.SOURCE_OFFLINE;
        return new GridReading(status,capacity,allocation.allocated()+reserve,allocation.served());
    }
}
