package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.citylife.ArchipelagoRecovery.Kind;
import com.huntersandgates.citylife.ArchipelagoRecovery.Site;
import com.huntersandgates.country.CountryServer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent;

/** Only installed, independently verified city sites are eligible for routing.
 * No order, shop, lease or treatment is created during recovery.
 */
public final class InstalledRecovery {
    public interface Protection {
        /** Live region, threat, egress and occupancy checks. Must not load chunks. */
        boolean safeNow(ServerPlayer original, Site site);
        /** The installation must protect and maintain its own public fallback. */
        boolean publicSpawnActive(ServerLevel world, BlockPos feet);
        /** Selected home according to the current server property owner, never a client claim. */
        Optional<String> home(ServerPlayer original);
    }
    private final ServerLevel level;
    private final Protection protection;
    private final Site fallback;
    private final Map<String, Site> sites;
    private final Map<String, ImportedServiceAccess> services;

    public InstalledRecovery(InstalledCounters installation, BlockPos spawn, Protection protection) {
        this.level = installation.world();
        CountryServer.requireThread(level.getServer());
        this.protection = Objects.requireNonNull(protection);
        fallback = new Site("recovery:public", Kind.PUBLIC, spawn);
        if (!protection.publicSpawnActive(level, spawn))
            throw new IllegalArgumentException("Unprotected fallback");
        var positions = new java.util.HashSet<BlockPos>();
        positions.add(fallback.feet());
        var destinations = new HashMap<String, Site>();
        var bindings = new HashMap<String, ImportedServiceAccess>();
        for (var district : installation.verifiedDistricts()) {
            var access = new ImportedServiceAccess(level, district.index(), district.survey());
            district.index().sites().forEach((id, site) -> {
                Kind kind;
                if (site.kind() == FacilityKind.HOSPITAL) kind = Kind.HOSPITAL;
                else if (CityLifeState.RESIDENTIAL.contains(site.kind().name())) kind = Kind.HOME;
                else return;
                var pos = site.destination();
                var feet = new BlockPos(pos.x(), pos.y(), pos.z());
                if (id.equals(fallback.id()) || !positions.add(feet) || bindings.putIfAbsent(id, access) != null)
                    throw new IllegalArgumentException("Duplicate recovery site");
                destinations.put(id, new Site(id, kind, feet));
            });
        }
        sites = Map.copyOf(destinations);
        services = Map.copyOf(bindings);
    }

    private List<Site> candidates(ServerPlayer dead) {
        var list = new ArrayList<Site>();
        sites.values().stream().filter(s -> s.kind() == Kind.HOSPITAL).forEach(list::add);
        protection.home(dead).map(sites::get).filter(s -> s.kind() == Kind.HOME).ifPresent(list::add);
        list.add(fallback);
        return list;
    }

    private boolean eligible(ServerPlayer dead, ServerLevel world, Site site) {
        if (world != level || !original(dead)) return false;
        if (site.kind() == Kind.PUBLIC)
            return fallback.equals(site) && protection.publicSpawnActive(level, site.feet()) && protection.safeNow(dead,site);
        if (!site.equals(sites.get(site.id()))) return false;
        var purpose = ServiceArrival.HOSPITAL;
        if (site.kind() == Kind.HOME) {
            if (protection.home(dead).filter(site.id()::equals).isEmpty()) return false;
            purpose = ServiceArrival.HOME;
        }
        return services.get(site.id()).arrival(purpose, dead.getUUID(), site.id(),
                pos -> site.feet().equals(new BlockPos(pos.x(),pos.y(),pos.z())) && protection.safeNow(dead,site)).isPresent();
    }

    private boolean original(ServerPlayer dead) {
        CountryServer.requireThread(level.getServer());
        return dead != null && dead.server == level.getServer() && dead.isDeadOrDying()
                && level.getServer().getPlayerList().getPlayer(dead.getUUID()) == dead;
    }

    /** Store only on the current death. Close on logout, cancellation or server stop as well as return. */
    public Pending begin(ServerPlayer dead, Optional<BlockPos> enteredOrigin) {
        if (!original(dead)) throw new IllegalArgumentException("Expected original connected dying player");
        return new Pending(dead, enteredOrigin.map(BlockPos::immutable));
    }

    public final class Pending implements AutoCloseable {
        private final ServerPlayer dead;
        private final Optional<BlockPos> origin;
        private RecoveryHold hold;
        private Pending(ServerPlayer dead, Optional<BlockPos> origin) {
            this.dead = dead;
            this.origin = origin;
            hold = RecoveryHold.begin(dead, candidates(dead), origin);
        }
        public Optional<Site> respawn(PlayerRespawnPositionEvent event) {
            if (event.getEntity() != dead || hold == null) return Optional.empty();
            try {
                if (!original(dead)) return Optional.empty();
                return ArchipelagoRecovery.apply(event,candidates(dead),origin,InstalledRecovery.this::eligible);
            } finally { close(); }
        }
        @Override public void close() {
            if (hold != null) {
                hold.close();
                hold = null;
            }
        }
    }
}
