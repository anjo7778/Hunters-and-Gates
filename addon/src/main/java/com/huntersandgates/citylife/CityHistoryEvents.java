package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.history.CityChronicleSource;
import com.huntersandgates.integration.WorldIntegrationEvent.HistoryEvent;
import com.huntersandgates.integration.WorldIntegrationEvent.IncidentObserved;
import com.huntersandgates.integration.WorldIntegrationEvent.RepairObserved;
import com.huntersandgates.integration.WorldIntegrationEvents;
import com.huntersandgates.country.CountryServer;
import com.mojang.logging.LogUtils;
import net.minecraft.server.MinecraftServer;

/**
 * History consumes current observations from the existing city owner, never
 * mutating the incident or paying for repair. Re-resolve the source identity
 * before passing it to the existing history and memorial implementation.
 */
public final class CityHistoryEvents {
    private CityHistoryEvents() {}

    static IncidentObserved snapshot(CityLifeState.Incident incident, long cycle) {
        return new IncidentObserved(incident.id(), incident.country(), incident.city(),
                CityChronicleSource.IncidentType.valueOf(incident.kind().name()),
                CityChronicleSource.Stage.valueOf(incident.status().name()), incident.nativeResolved(), cycle);
    }

    static RepairObserved snapshot(CityLifeState.Property property, CityLifeState.RepairJob job, long cycle) {
        if (property == null || job.restored() == 0 || !job.facility().equals(property.id())) return null;
        return new RepairObserved(job.id(), job.facility(), property.country(),
                job.restored(), job.cursor(), job.blocks().size(), cycle);
    }

    static boolean current(IncidentObserved event, CityLifeState.Incident incident, long cycle) {
        return incident != null && event.cycle() == cycle && event.equals(snapshot(incident, cycle));
    }

    static boolean current(RepairObserved event, CityLifeState.Property property, CityLifeState.RepairJob job, long cycle) {
        return job != null && event.cycle() == cycle && event.equals(snapshot(property, job, cycle));
    }

    static void incident(MinecraftServer server, CityLifeState.Incident incident, long cycle) {
        WorldIntegrationEvents.publish(server, snapshot(incident, cycle));
    }

    static void repair(MinecraftServer server, CityLifeState.Property property, CityLifeState.RepairJob job, long cycle) {
        var event = snapshot(property, job, cycle);
        if (event != null) WorldIntegrationEvents.publish(server, event);
    }

    /** Preserve the historical observer's failure isolation: civic work is never rolled back by history. */
    public static void consume(MinecraftServer server, HistoryEvent event) {
        CountryServer.requireThread(server);
        try {
            var level = server.overworld();
            var plan = InfrastructureServer.planFor(level).orElse(null);
            if (plan == null) return;
            var state = CityLifeService.state(server);
            if (state == null || !plan.fingerprint().equals(state.infrastructureFingerprint())) return;
            long cycle = CityLifeService.cycle(server);
            switch (event) {
                case IncidentObserved observation -> {
                    var source = state.incident(observation.incidentId());
                    if (current(observation, source, cycle))
                        CityHistoryRuntime.incident(level, state, plan, source, cycle);
                }
                case RepairObserved observation -> {
                    var source = state.repairs.get(observation.jobId());
                    var property = state.property(observation.facilityId());
                    if (current(observation, property, source, cycle))
                        CityHistoryRuntime.repair(level, property, source, cycle);
                }
            }
        } catch (RuntimeException failure) {
            LogUtils.getLogger().warn("City history event observation failed; native civic work retained", failure);
        }
    }
}
