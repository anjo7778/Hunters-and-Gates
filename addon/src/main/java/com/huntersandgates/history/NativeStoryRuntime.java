package com.huntersandgates.history;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monster.MonsterDisasters;
import com.huntersandgates.monster.MonsterSocietyServer;
import com.huntersandgates.monster.MonsterSocietyState;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.civic.CivicState;
import com.mojang.logging.LogUtils;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/** Optional player journal; native monster and civic owners retain all gameplay authority. */
public final class NativeStoryRuntime {
    public record Result(boolean ok, String message) {}
    public record Offer(UUID incident, int episode, String name, String country, int x, int z,
                        StoryDefense.Status status, boolean liveTarget, boolean available) {}
    public record JournalLine(long cycle, String name, String status) {}
    /** Transient only: captured before final death resolution, never accepted from a client. */
    public record PendingDeath(UUID incident, int episode, StoryDefense.Claim claim) {}
    private record Context(HunterSocietySavedData data, WorldChronicle history, CountryState countries,
                           CivicState civic, MonsterSocietyState monsters, long cycle) {}
    private NativeStoryRuntime() {}

    private static Context context(MinecraftServer server) {
        if (server == null || !server.isSameThread() || server.overworld() == null ||
                !ModList.get().isLoaded("hunter_society")) return null;
        var data = SocietyServices.nativeData(server);
        var archive = ((ChronicleCarrier) (Object) data).hg$getChronicleSnapshot();
        if (archive.status() != ChronicleStorage.Status.CONFIGURED || !data.isWorldAgeInitialized()) return null;
        var services = (SocietyServicesCarrier) (Object) data;
        var countries = CountryServer.data(server);
        var monsters = MonsterSocietyServer.existingData(server);
        if (services.hg$getQuarantinedServices() != null || services.hg$getServices() == null ||
                !countries.healthy() || monsters == null) return null;
        var history = archive.chronicle();
        long cycle = data.getSimulationCycle();
        if (history.seed() != countries.state().seed() || cycle < history.startCycle()) return null;
        return new Context(data, history, countries.state(), services.hg$getServices().civic(), monsters.state(), cycle);
    }

    private static int country(Context ctx, MonsterDisasters.Incident incident) {
        return ctx.countries().countryAt(incident.anchor().x(), incident.anchor().z());
    }

    private static boolean hasTarget(MonsterDisasters.Incident incident) {
        return incident.detected() && incident.tracked() > 0 && !incident.nativeResolved();
    }

    private static boolean eligible(ServerPlayer player, Context ctx, MonsterDisasters.Incident incident) {
        if (!player.isAlive() || player.isRemoved() || player.isSpectator() || player.isCreative() ||
                !NativeHunterAccess.isAwakened(player) || !incident.detected()) return false;
        var person = ctx.civic().registration(player.getUUID());
        int country = country(ctx, incident);
        if (person == null || person.status() != CivicState.LicenseStatus.ACTIVE || country < 0 ||
                ctx.countries().citizen(player.getUUID()) == null ||
                !ctx.history().containsRegion(CivicChronicleSource.countryRegion(ctx.countries().seed(), country))) return false;
        return ctx.civic().authorize(player.getUUID(), country, ctx.countries(), true, ctx.cycle()).allowed();
    }

    private static boolean publicRoot(Context ctx, MonsterDisasters.Incident incident) {
        int country = country(ctx, incident);
        if (country < 0) return false;
        UUID root = MonsterChronicleSource.rootId(incident);
        UUID region = CivicChronicleSource.countryRegion(ctx.countries().seed(), country);
        return ctx.history().retainedEvent(root).filter(e -> e.region().equals(region) &&
                e.kind() == WorldChronicle.Kind.MONSTER_INCIDENT_OBSERVED &&
                e.origin() == WorldChronicle.Origin.COMMITTED && e.visibility() == WorldChronicle.Visibility.PUBLIC &&
                e.subjects().isEmpty()).isPresent();
    }

    public static List<Offer> offers(ServerPlayer player) {
        var ctx = context(player.getServer());
        if (ctx == null) return List.of();
        var result = new ArrayList<Offer>();
        for (var incident : MonsterSocietyServer.knownCrises(player)) {
            int country = country(ctx, incident);
            if (country < 0 || !publicRoot(ctx, incident)) continue;
            var status = StoryDefense.status(ctx.history(), player.getUUID(), MonsterChronicleSource.rootId(incident));
            if (status == StoryDefense.Status.NOT_STARTED && !hasTarget(incident)) continue;
            result.add(new Offer(incident.id(), incident.civilEpisode(), incident.name(),
                    ctx.countries().country(country).name(), incident.anchor().x(), incident.anchor().z(), status, hasTarget(incident),
                    status == StoryDefense.Status.NOT_STARTED && hasTarget(incident) &&
                            eligible(player, ctx, incident) && ctx.history().archivedCount() < WorldChronicle.MAX_EVENTS));
            if (result.size() == 8) break;
        }
        return List.copyOf(result);
    }

    public static Result accept(ServerPlayer player, UUID incidentId, int expectedEpisode) {
        var ctx = context(player.getServer());
        if (ctx == null) return fail("Configured history and healthy native records are required.");
        var incident = ctx.monsters().disasters().incident(incidentId).orElse(null);
        if (incident == null || incident.civilEpisode() != expectedEpisode || !incident.detected() || !hasTarget(incident) || !publicRoot(ctx, incident))
            return fail("No eligible public escaped-monster defense objective for that incident.");
        if (!eligible(player, ctx, incident))
            return fail("An active awakened Hunter, valid civic authorization and survival/adventure play are required.");
        var result = StoryDefense.accept(ctx.history(), player.getUUID(), MonsterChronicleSource.rootId(incident), ctx.cycle());
        if (result != StoryDefense.Action.RECORDED) return fail(message(result));
        ctx.data().setDirty();
        return new Result(true, "Accepted optional defense. Defeat one of this incident's original escaped monsters while the episode remains open. No extra XP, gold or items.");
    }

    public static Result abandon(ServerPlayer player, UUID incidentId, int expectedEpisode) {
        var ctx = context(player.getServer());
        if (ctx == null) return fail("Configured history and healthy native records are required.");
        var incident = ctx.monsters().disasters().incident(incidentId).orElse(null);
        if (incident == null || incident.civilEpisode() != expectedEpisode || !incident.detected() || !publicRoot(ctx, incident)) return fail("No public objective for that episode. Refresh the offers.");
        var result = StoryDefense.abandon(ctx.history(), player.getUUID(), MonsterChronicleSource.rootId(incident), ctx.cycle());
        if (result != StoryDefense.Action.RECORDED) return fail(message(result));
        ctx.data().setDirty();
        return new Result(true, "Defense objective abandoned. The native crisis continues unchanged.");
    }

    public static List<JournalLine> journal(ServerPlayer player) {
        var server = player.getServer();
        if (server == null || !server.isSameThread() || !ModList.get().isLoaded("hunter_society")) return List.of();
        var found = NativeChronicleRuntime.configured(server);
        if (found.isEmpty()) return List.of();
        var saved = MonsterSocietyServer.existingData(server);
        var lines = new ArrayList<JournalLine>();
        for (var entry : StoryDefense.journal(found.get(), player.getUUID(), 8)) {
            var incident = saved == null ? null : saved.state().disasters().incidents().stream()
                    .filter(i -> i.detected() && MonsterChronicleSource.rootId(i).equals(entry.root()))
                    .findFirst().orElse(null);
            String status = entry.status().name();
            if (entry.status() == StoryDefense.Status.ACCEPTED) {
                if (saved == null) status = "ACCEPTED - CURRENT STATUS UNAVAILABLE";
                else if (incident == null || !hasTarget(incident)) status = "NO CURRENT ELIGIBLE TARGET - NO VERIFIED CONTRIBUTION";
            }
            lines.add(new JournalLine(entry.acceptedCycle(), incident == null ? "Recorded crisis episode" : incident.name(), status));
        }
        return List.copyOf(lines);
    }

    /** Capture an eligible already-accepted objective at the actual lethal event, before cancellation settles. */
    public static PendingDeath prepare(ServerPlayer actor, UUID incidentId, UUID creature) {
        try {
            var ctx = context(actor.getServer());
            if (ctx == null || !Level.OVERWORLD.equals(actor.level().dimension())) return null;
            var incident = ctx.monsters().disasters().incident(incidentId).orElse(null);
            if (incident == null || !hasTarget(incident) || !publicRoot(ctx, incident) || !eligible(actor, ctx, incident) ||
                    incident.members().stream().noneMatch(m -> m.id().equals(creature) &&
                            m.status() == MonsterDisasters.MemberStatus.TRACKED)) return null;
            return StoryDefense.prepare(ctx.history(), actor.getUUID(), MonsterChronicleSource.rootId(incident), creature)
                    .map(claim -> new PendingDeath(incidentId, incident.civilEpisode(), claim)).orElse(null);
        } catch (RuntimeException failure) {
            LogUtils.getLogger().warn("Optional story eligibility observation failed; native combat continues", failure);
            return null;
        }
    }

    /** Call only after final uncancelled death and the existing native death recorder. */
    public static void confirmed(MinecraftServer server, PendingDeath pending) {
        if (pending == null) return;
        try {
            var ctx = context(server);
            if (ctx == null) return;
            var incident = ctx.monsters().disasters().incident(pending.incident()).orElse(null);
            var claim = pending.claim();
            if (incident == null || !incident.detected() || incident.civilEpisode() != pending.episode() ||
                    !MonsterChronicleSource.rootId(incident).equals(claim.root()) ||
                    !incident.hasConfirmedLoss(claim.creature()) ||
                    incident.members().stream().noneMatch(m -> m.id().equals(claim.creature()) &&
                            m.status() == MonsterDisasters.MemberStatus.DEAD)) return;
            var result = StoryDefense.complete(ctx.history(), claim, ctx.cycle());
            if (result == StoryDefense.Action.RECORDED || result == StoryDefense.Action.QUEUED) {
                ctx.data().setDirty();
                var player = server.getPlayerList().getPlayer(claim.player());
                if (player != null) player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "Optional story objective completed: verified defense contribution. No additional reward."), false);
            } else if (result == StoryDefense.Action.FULL || result == StoryDefense.Action.CONFLICT) {
                ctx.history().noteCaptureFailure(claim.creature(), ctx.cycle());
                ctx.data().setDirty();
                LogUtils.getLogger().warn("Verified crisis contribution could not be retained in the story archive");
            }
        } catch (RuntimeException failure) {
            LogUtils.getLogger().warn("Optional story completion observation failed; native death remains authoritative", failure);
        }
    }

    private static Result fail(String message) { return new Result(false, message); }
    private static String message(StoryDefense.Action action) {
        return switch (action) {
            case ALREADY_STARTED -> "This episode has already been accepted, completed or abandoned.";
            case NOT_ACTIVE -> "No accepted defense objective for this episode.";
            case WAITING -> "The public incident record is not archived yet. Try again after the native history tick.";
            case FULL -> "The history archive is full; no objective change was made.";
            default -> "The objective could not be changed safely.";
        };
    }
}
