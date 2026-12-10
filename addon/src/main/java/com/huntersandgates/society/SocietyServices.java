package com.huntersandgates.society;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.integration.WorldClockDomains;
import com.huntersandgates.integration.IntegrationPerformance;
import com.huntersandgates.integration.IntegrationTickMetrics.Domain;
import com.huntersandgates.integration.SimulationWorkBudget;
import com.huntersandgates.history.NativeChronicleRuntime;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.life.LifeService;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import net.minecraft.server.MinecraftServer;

/** Server-thread service coordination; the native world cycle remains the clock. */
public final class SocietyServices {
    public static final int DOMAIN_BUDGET = SimulationWorkBudget.SOCIETY_DOMAIN_WORK;
    private static final java.util.Map<MinecraftServer, HunterSocietySavedData> PUBLISHED = new java.util.WeakHashMap<>();
    private SocietyServices() {}

    public static HunterSocietySavedData nativeData(MinecraftServer server) {
        CountryServer.requireThread(server);
        var data = HunterSocietySavedData.get(server.overworld());
        PUBLISHED.put(server, data);
        return data;
    }

    /** Only observes records already obtained by their normal owner. Never calls a SavedData getter. */
    public static java.util.Optional<com.huntersandgates.transport.service.TransportDiagnostics.Summary>
    publishedTransportDiagnostics(MinecraftServer server) {
        CountryServer.requireThread(server);
        var services = publishedServices(server);
        return services == null ? java.util.Optional.empty() : java.util.Optional.of(
                com.huntersandgates.transport.service.TransportDiagnostics.summarize(services.transport()));
    }

    public static java.util.Optional<com.huntersandgates.transport.service.TransportDiagnostics.TripView>
    publishedTripDiagnostics(MinecraftServer server, java.util.UUID id) {
        CountryServer.requireThread(server);
        var services = publishedServices(server);
        return services == null ? java.util.Optional.empty()
                : com.huntersandgates.transport.service.TransportDiagnostics.trip(services.transport(), id);
    }

    private static SocietyServicesState publishedServices(MinecraftServer server) {
        var data = PUBLISHED.get(server);
        if (data == null) return null;
        var carrier = (SocietyServicesCarrier) (Object) data;
        return carrier.hg$getQuarantinedServices() == null ? carrier.hg$getServices() : null;
    }

    /** Return only the already published, healthy original native owner. */
    public static java.util.Optional<HunterSocietySavedData> publishedNativeOwner(MinecraftServer server){
        CountryServer.requireThread(server);
        return publishedServices(server)==null?java.util.Optional.empty():java.util.Optional.of(PUBLISHED.get(server));
    }

    /** Existing live city identity only, without starting Society services. */
    public static java.util.Optional<com.huntersandgates.citylife.CityLifeState> publishedCityState(MinecraftServer server){
        CountryServer.requireThread(server);
        var services=publishedServices(server);
        return services==null?java.util.Optional.empty():java.util.Optional.of(services.cityLife());
    }

    /** Read the city checkpoint from the actual already-published native
     * Society owner. Never guess its filename, call a factory, or create a
     * fresh service state. The returned city is detached and read-only
     * evidence for a later coordinator, never a replacement live owner. */
    public static java.util.Optional<com.huntersandgates.citylife.CityLifeState> publishedCityCheckpoint(MinecraftServer server){
        CountryServer.requireThread(server);
        var owner=PUBLISHED.get(server);
        if(owner==null||publishedServices(server)==null)return java.util.Optional.empty();
        try{
            var accessor=(com.huntersandgates.society.mixin.WorkshopDataStorageAccessor)(Object)server.overworld().getDataStorage();
            var names=accessor.huntersgates$cachedData().entrySet().stream()
                    .filter(entry->entry.getValue()==owner).map(java.util.Map.Entry::getKey).toList();
            if(names.size()!=1)return java.util.Optional.empty();
            return SocietyServicesStorage.readPrimaryCity(accessor.huntersgates$dataFile(names.getFirst()).toPath());
        }catch(RuntimeException|LinkageError unavailable){return java.util.Optional.empty();}
    }

    /** Ordered save of the already published native owner, followed by exact
     * whole native tag and healthy sibling-domain readback. The original
     * primary must already exist. Failure never authorizes physical work. */
    public static boolean checkpointPublishedCity(MinecraftServer server,com.huntersandgates.citylife.CityLifeState city){
        CountryServer.requireThread(server);
        var owner=PUBLISHED.get(server);boolean ok=false;
        if(owner==null||publishedCityState(server).orElse(null)!=city)return false;
        try{
            var level=server.overworld();
            var access=(com.huntersandgates.society.mixin.WorkshopDataStorageAccessor)(Object)level.getDataStorage();
            var names=access.huntersgates$cachedData().entrySet().stream().filter(e->e.getValue()==owner)
                    .map(java.util.Map.Entry::getKey).toList();
            if(names.size()!=1)return false;
            var path=access.huntersgates$dataFile(names.getFirst()).toPath().toAbsolutePath().normalize();
            if(!java.nio.file.Files.isRegularFile(path,java.nio.file.LinkOption.NOFOLLOW_LINKS))return false;
            var expected=owner.save(new net.minecraft.nbt.CompoundTag(),level.registryAccess());
            owner.setDirty();owner.save(path.toFile(),level.registryAccess());
            net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
            if(owner.isDirty()||!java.nio.file.Files.isRegularFile(path,java.nio.file.LinkOption.NOFOLLOW_LINKS))return false;
            try(var channel=java.nio.channels.FileChannel.open(path,java.nio.file.StandardOpenOption.WRITE,java.nio.file.LinkOption.NOFOLLOW_LINKS)){
                channel.force(true);
            }
            var stored=com.huntersandgates.integration.PrimarySavedDataCheckpoint.read(path,768L*1024*1024).orElse(null);
            ok=stored!=null&&expected.equals(stored)&&expected.equals(owner.save(new net.minecraft.nbt.CompoundTag(),level.registryAccess()))
                    &&SocietyServicesStorage.readPrimaryServices(path).isPresent()
                    &&publishedCityState(server).orElse(null)==city;
            return ok;
        }catch(Exception|LinkageError failure){
            if(failure instanceof InterruptedException)Thread.currentThread().interrupt();return false;
        }finally{if(!ok)owner.setDirty();}
    }

    public static void stopPublication(MinecraftServer server) { PUBLISHED.remove(server); }

    /** Null means preserved, unreadable data; callers must not synthesize defaults. */
    public static SocietyServicesState state(MinecraftServer server) {
        var data = nativeData(server);
        var carrier = (SocietyServicesCarrier) (Object) data;
        if (carrier.hg$getQuarantinedServices() != null) return null;
        if (carrier.hg$getServices() == null) {
            carrier.hg$setServices(new SocietyServicesState());
            data.setDirty();
        }
        NativeChronicleRuntime.bind(server, data, carrier.hg$getServices().civic());
        com.huntersandgates.destruction.DestructionService.prepareTransport(server, carrier.hg$getServices().transport());
        return carrier.hg$getServices();
    }

    public static void changed(MinecraftServer server) { nativeData(server).setDirty(); }

    public static void tick(MinecraftServer server) {
        var data = nativeData(server);
        if (!NpcGuildBootstrap.isComplete(server) || !data.isWorldAgeInitialized()) return;
        var state = state(server);
        if (state == null) return;
        long lifeBefore = state.life().changes();
        long civicBefore = state.civic().changes();
        long commerceBefore = state.commerce().changes();
        long cityBefore = state.cityLife().changes();
        long transportBefore = state.transport().changes();
        long cycle = WorldClockDomains.serviceCycle(data.getSimulationCycle());
        IntegrationPerformance.measure(server, Domain.LIFE, () -> LifeService.advance(server, data, state.life(), cycle, DOMAIN_BUDGET));
        IntegrationPerformance.measure(server, Domain.CIVIC, () -> CivicService.advance(server, data, state.civic(), cycle, DOMAIN_BUDGET));
        IntegrationPerformance.measure(server, Domain.COMMERCE, () -> CommerceService.advance(server, data, state.commerce(), cycle, DOMAIN_BUDGET));
        IntegrationPerformance.measure(server, Domain.CITY, () -> com.huntersandgates.citylife.CityLifeService.advance(server,data,state.cityLife(),cycle,DOMAIN_BUDGET));
        IntegrationPerformance.measure(server, Domain.TRANSPORT_LEDGER, () -> com.huntersandgates.transport.service.TransportService.advance(server,data,cycle,DOMAIN_BUDGET));
        IntegrationPerformance.measure(server, Domain.WORKSHOPS, () -> com.huntersandgates.society.commerce.WorkshopScheduler.tick(server,data,state.commerce(),cycle));
        IntegrationPerformance.measure(server, Domain.HISTORY, () -> NativeChronicleRuntime.tick(server, data));
        if (lifeBefore != state.life().changes() || civicBefore != state.civic().changes()
                || commerceBefore != state.commerce().changes() || cityBefore != state.cityLife().changes()
                || transportBefore != state.transport().changes()) data.setDirty();
    }
}
