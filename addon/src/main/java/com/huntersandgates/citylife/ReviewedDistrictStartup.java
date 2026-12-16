package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.destruction.DestructionLedger;
import com.huntersandgates.destruction.DestructionService;
import com.huntersandgates.society.SocietyServices;
import com.mojang.logging.LogUtils;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.server.ServerStartingEvent;

/** Explicit opt-in by a trusted server integration for one start. Never read approval from a world or packet. */
public final class ReviewedDistrictStartup {
    private ReviewedDistrictStartup() {}

    public record Review(String infrastructure, Map<String,DistrictSurveyCapture.Request> requests,
                         Map<String,InstalledCounters.Pin> pins, List<InstalledInstitutions.Binding> offices,
                         Map<String,Predicate<ImportedPremises.Site>> operating,
                         BiPredicate<String,DestructionLedger.Entry> repair, Predicate<ServerLevel> authorized) {
        public Review {
            Objects.requireNonNull(infrastructure);
            Objects.requireNonNull(repair);
            Objects.requireNonNull(authorized);
            requests=Map.copyOf(requests);
            pins=Map.copyOf(pins);
            offices=List.copyOf(offices);
            operating=Map.copyOf(operating);
            var officesById=InstalledInstitutions.index(offices);
            var remaining=new TreeMap<>(officesById);
            if (requests.isEmpty() || requests.size()>256 || !pins.keySet().equals(requests.keySet())
                    || !pins.keySet().equals(operating.keySet()))
                throw new IllegalArgumentException("Provide reviewed districts with independent pins and policies");
            int count=0;
            for (var e:requests.entrySet()) {
                var id=e.getKey();
                var q=e.getValue();
                var pin=pins.get(id);
                count+=q.targets().size();
                if (count>256 || !id.equals(q.district()) || !q.indexSha256().equals(pin.indexSha256())
                        || !pin.siteDigests().keySet().equals(q.targets().keySet()))
                    throw new IllegalArgumentException("Recheck reviewed sites in "+id);
                var index=ImportedPremises.reopen(q.indexJson(),pin.indexSha256());
                if (!id.equals(index.districtId()) || !index.infrastructure().equals(infrastructure)
                        || !index.sites().keySet().equals(q.targets().keySet()))
                    throw new IllegalArgumentException("Recheck surveyed index in "+id);
                if (pin.premisesSha256()==null || !pin.premisesSha256().matches("[a-f0-9]{64}")
                        || pin.siteDigests().values().stream().anyMatch(hash->!hash.matches("[a-f0-9]{64}")))
                    throw new IllegalArgumentException("Missing physical review in "+id);
                // A malformed review must never reserve a different terminal, even temporarily.
                index.sites().forEach((site,spec)->{
                    var office=q.targets().get(site).office();
                    switch (spec.kind()) {
                        case ASSOCIATION, GUILD_HQ, WORKSHOP ->
                                InstalledInstitutions.checkOffice(remaining,site,office,spec.kind(),pin);
                        case DEALERSHIP -> {
                            if (office==null || office.isBlank() || officesById.containsKey(office))
                                throw new IllegalArgumentException("Check the independent dealership at "+site);
                        }
                        default -> {
                            if (office!=null) throw new IllegalArgumentException("Unexpected office at "+site);
                        }
                    }
                });
            }
            if (!remaining.isEmpty()) throw new IllegalArgumentException("Unmatched office "+remaining.firstKey());
        }
    }

    private static final Map<MinecraftServer,Session> SESSIONS=new ConcurrentHashMap<>();

    /** The review owner must authenticate the server, save and independent records afresh on every start. */
    public static void configure(ServerStartingEvent event, Review review) {
        var server=event.getServer();
        CountryServer.requireThread(server);
        if (server.getPlayerList().getPlayerCount()!=0 || server.getTickCount()!=0)
            throw new IllegalStateException("Register the district before the first login and tick");
        var world=server.overworld();
        var plan=InfrastructureServer.planFor(world).orElseThrow();
        if (!ModernWorldServer.enabled(world) || !review.infrastructure().equals(plan.fingerprint())
                || !review.authorized().test(world))
            throw new IllegalArgumentException("The current world has no matching district authorization");
        var session=new Session(world,plan,review);
        if (SESSIONS.putIfAbsent(server,session)!=null)
            throw new IllegalStateException("A district review already exists for this server");
    }

    public static void start(MinecraftServer server) {
        var s=SESSIONS.get(server);
        if (s==null) return;
        CountryServer.requireThread(server);
        if (!s.current() || s.institutions!=null) throw new IllegalStateException("Stale or repeated district start");
        // Reserve before the first player. A later survey refusal keeps generated fallbacks closed.
        s.institutions=new InstalledInstitutions(s.world,s.review.offices());
    }

    public static void tick(MinecraftServer server) {
        if (SESSIONS.isEmpty() || server.getTickCount()%10!=0) return;
        var s=SESSIONS.get(server);
        if (s==null || s.institutions==null) return;
        CountryServer.requireThread(server);
        try { s.pass.poll(); }
        catch (RuntimeException rejected) {
            LogUtils.getLogger().error("Reviewed district unavailable. Verify the original sites before restarting.",rejected);
        }
    }

    /** A transient view of a currently installed counter. Never cached in a phone lease. */
    public static boolean atStaffedShop(ServerPlayer player) {
        CountryServer.requireThread(player.server);
        var s = SESSIONS.get(player.server);
        return s != null && s.world == player.serverLevel() && s.generation != null && s.counters != null
                && s.current() && s.counters.staffedShop(player) && s.current();
    }

    static boolean retainsShopClerk(ServerLevel level, InfrastructurePlan plan, CityLifeState state,
                                    CityLifeState.Civilian clerk, net.minecraft.world.entity.npc.Villager body) {
        var server = level.getServer();
        CountryServer.requireThread(server);
        var s = SESSIONS.get(server);
        return s != null && s.world == level && s.plan == plan && s.generation != null && s.counters != null
                && plan.facility(clerk.location()).isEmpty() && s.current()
                && s.counters.retainsShopClerk(state, clerk, body) && s.current();
    }

    public static void stop(MinecraftServer server) {
        var s=SESSIONS.remove(server);
        if (s!=null) s.pass.close();
    }

    private static final class Session implements DistrictStartupPass.Owner {
        final ServerLevel world;
        final InfrastructurePlan plan;
        final Review review;
        final DistrictStartupPass pass;
        final Map<String,String> districtBySite=new HashMap<>();
        final Map<String,LoadedPremisesSurvey.ReviewVisits> visits=new HashMap<>();
        final List<ImportedAssociation> opened=new ArrayList<>();
        SocietyServices.CitySurveyGeneration generation;
        InstalledInstitutions institutions;
        InstalledCounters counters;
        boolean stopped;

        Session(ServerLevel world,InfrastructurePlan plan,Review review) {
            this.world=world;
            this.plan=plan;
            this.review=review;
            review.requests().forEach((district,q)->q.targets().keySet().forEach(site->{
                if (districtBySite.putIfAbsent(site,district)!=null)
                    throw new IllegalArgumentException("Ambiguous district for "+site);
            }));
            pass=new DistrictStartupPass(this,districtBySite.keySet(),review.offices().stream()
                    .filter(b->b.kind()==FacilityKind.ASSOCIATION).map(InstalledInstitutions.Binding::office).toList());
        }
        public boolean current() {
            var server=world.getServer();
            return !stopped && server.overworld()==world && ModernWorldServer.enabled(world)
                    && InfrastructureServer.planFor(world).orElse(null)==plan
                    && (generation==null || generation.current(server))
                    && (counters==null || DestructionService.boundInstallation(server)==counters)
                    && review.authorized().test(world);
        }
        public boolean published() {
            if (generation==null) generation=SocietyServices.publishedCitySurvey(world.getServer()).orElse(null);
            if (generation==null) return false;
            if (!generation.fingerprint().equals(review.infrastructure()))
                throw new IllegalArgumentException("Saved infrastructure differs from the reviewed plan");
            return true;
        }
        public boolean visit(String site) {
            var district=districtBySite.get(site);
            var capture=visits.computeIfAbsent(district,id->new LoadedPremisesSurvey.ReviewVisits(world,review.requests().get(id)));
            try { capture.visit(site); return true; }
            catch (LoadedPremisesSurvey.UnloadedSite unavailable) { return false; }
        }
        public void bind() {
            var policies=new HashMap<String,Predicate<ImportedPremises.Site>>();
            review.operating().forEach((id,policy)->policies.put(id,site->current() && policy.test(site)));
            counters=institutions.installReviewed(review.infrastructure(),review.pins(),visits,policies,
                    (site,damage)->current() && review.repair().test(site,damage));
            visits.clear();
        }
        public boolean open(String office) {
            var facility=plan.facility(office).orElseThrow();
            var at=facility.terminal();
            if (world.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4)==null
                    || !InfrastructureServer.isReady(world,office)) return false;
            opened.add(institutions.association(counters,office));
            return true;
        }
        public void release() {
            stopped=true;
            visits.clear();
            for (var desk:opened) institutions.close(desk);
            opened.clear();
        }
    }
}
