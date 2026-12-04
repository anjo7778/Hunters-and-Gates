package com.huntersandgates.monster;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import com.huntersandgates.entity.PowerSounds;
import net.minecraft.sounds.SoundSource;

/** Delegates civilian evacuation/recovery to the existing city owner when that optional lane is installed.
 * Without city life, the Association still publishes actual threat advisories; no civilians are invented. */
public final class MonsterCivilDefense {
    private record Area(UUID id, int episode, MonsterDisasters.BlockAnchor anchor, boolean active) {}
    private static final class Session {
        int cursor;
        final Map<UUID,MonsterCivilRelay.Progress> progress = new HashMap<>();
        final GateEmergencyAdvisory.History alerts = new GateEmergencyAdvisory.History();
        final GateWarningAudio warningAudio = new GateWarningAudio();
        List<GateEmergencyAdvisory.Report> publicReports = List.of();
        long reportedTick = -1;
    }
    private static final Map<MinecraftServer,Session> SESSIONS = new WeakHashMap<>();
    private static Method observe, resolve, cityState, cityIncident, nativeResolved;
    private static boolean discovered;
    private MonsterCivilDefense() {}
    public static boolean cityIntegrationAvailable() {
        if (!discovered) {
            discovered = true;
            try {
                Class<?> service = Class.forName("com.huntersandgates.citylife.CityLifeService",false,MonsterCivilDefense.class.getClassLoader());
                observe = service.getMethod("observedGateBreak",ServerLevel.class,UUID.class,BlockPos.class);
                resolve = service.getMethod("resolvedGateBreak",MinecraftServer.class,UUID.class);
                cityState = service.getMethod("state",MinecraftServer.class);
                cityIncident = cityState.getReturnType().getMethod("incident",UUID.class);
                nativeResolved = cityIncident.getReturnType().getMethod("nativeResolved");
            } catch (ClassNotFoundException absent) {
                // City life is optional; ordinary native Hunter Society remains the response owner.
            } catch (ReflectiveOperationException incompatible) {
                LogUtils.getLogger().warn("Hunters & Gates city evacuation adapter is unavailable: {}",incompatible.toString());
            }
        }
        return observe != null && resolve != null && cityState != null && cityIncident != null && nativeResolved != null;
    }
    /**
     * Share the existing bounded public advisory projection with local responders.
     * Missing/stale snapshots are not evidence that an incident is resolved.
     */
    public static Optional<List<GateEmergencyAdvisory.Report>> currentPublicReports(MinecraftServer server) {
        if (server == null || !server.isSameThread() || server.overworld() == null) return Optional.empty();
        Session session = SESSIONS.get(server);
        long now = server.overworld().getGameTime();
        if (session == null || session.reportedTick < 0 || now < session.reportedTick
                || now - session.reportedTick > 40) return Optional.empty();
        return Optional.of(session.publicReports);
    }

    public static void tick(MinecraftServer server, MonsterSocietyState state) {
        if (!server.isSameThread()) throw new IllegalStateException("Civil defense requires server thread");
        Session session = SESSIONS.computeIfAbsent(server,ignored -> new Session());
        List<Area> areas = new ArrayList<>();
        for (var incident : state.disasters().incidents()) {
            if (!incident.detected()) continue;
            boolean active = !state.disasters().canResolve(state,incident.id());
            areas.add(new Area(incident.id(),incident.civilEpisode(),incident.anchor(),active));
            for (var home : state.disasters().knownTerritories(incident.id())) {
                if (home.equals(incident.anchor().region())) continue;
                UUID id = UUID.nameUUIDFromBytes(("hg-civil-evacuation-1:" + incident.id() + ":" + home.x() + ":" + home.z()).getBytes(StandardCharsets.UTF_8));
                var anchor = state.disasters().anchor(home).orElseThrow();
                areas.add(new Area(id,incident.civilEpisode(),anchor,state.totalRegionPopulation(home) > 0));
            }
        }
        // Keep the city relay and its existing incident IDs untouched. Only the
        // public notification channel changes; recipients who arrive later are included.
        var reports = GateEmergencyAdvisory.activeReports(state);
        session.publicReports = reports;
        session.reportedTick = server.overworld().getGameTime();
        var online = new HashSet<UUID>();
        for (var player : server.overworld().players()) online.add(player.getUUID());
        session.alerts.prune(online,reports);
        session.warningAudio.prune(online);
        for (var player : server.overworld().players()) {
            if (!player.isAlive() || player.isSpectator()) continue;
            session.alerts.next(player.getUUID(),player.getX(),player.getZ(),reports).ifPresent(report -> {
                player.displayClientMessage(Component.literal(report.message()),false);
                // Only the recipient hears the warning; text is never suppressed
                // when simultaneous incident updates share the audio interval.
                if (session.warningAudio.allow(player.getUUID(),server.overworld().getGameTime()))
                    player.playNotifySound(PowerSounds.GATE_WARNING.get(), SoundSource.BLOCKS, .7f, 1f);
                session.alerts.delivered(player.getUUID(),report);
            });
        }
        if (areas.isEmpty() || !cityIntegrationAvailable()) return;
        final Object city;
        try { city = cityState.invoke(null,server); }
        catch (ReflectiveOperationException failure) {
            LogUtils.getLogger().warn("Hunters & Gates could not read city incident state: {}",failure.toString());
            return;
        }
        if (city == null) return;
        var relay = new MonsterCivilRelay.City() {
            public MonsterCivilRelay.Status status(UUID id) throws ReflectiveOperationException {
                Object incident = cityIncident.invoke(city,id);
                return incident == null ? MonsterCivilRelay.Status.MISSING
                        : (boolean)nativeResolved.invoke(incident) ? MonsterCivilRelay.Status.RESOLVED : MonsterCivilRelay.Status.ACTIVE;
            }
            public void observe(UUID id, MonsterDisasters.BlockAnchor anchor) throws ReflectiveOperationException {
                observe.invoke(null,server.overworld(),id,new BlockPos(anchor.x(),anchor.y(),anchor.z()));
            }
            public void resolve(UUID id) throws ReflectiveOperationException { resolve.invoke(null,server,id); }
        };
        // Read the city's saved acknowledgement on every visit. A missing plan or a full city ledger
        // can make a void callback a no-op, so both evacuation and recovery remain retryable.
        for (int work = 0; work < Math.min(8,areas.size()); work++) {
            if (session.cursor >= areas.size()) session.cursor = 0;
            Area area = areas.get(session.cursor++);
            try {
                MonsterCivilRelay.sync(session.progress.computeIfAbsent(area.id(),ignored -> new MonsterCivilRelay.Progress()),
                        area.id(),area.episode(),area.anchor(),area.active(),relay);
            } catch (ReflectiveOperationException failure) {
                // Retry later: a failed callback never becomes a claim that evacuation or recovery occurred.
                LogUtils.getLogger().warn("Hunters & Gates could not update city incident {}: {}",area.id(),failure.toString());
            }
        }
    }
    public static void stopped(MinecraftServer server) { SESSIONS.remove(server); }
}
