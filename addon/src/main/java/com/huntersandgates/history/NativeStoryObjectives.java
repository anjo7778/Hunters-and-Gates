package com.huntersandgates.history;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monster.MonsterDisasters;
import com.huntersandgates.monster.MonsterSocietyServer;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.civic.CivicContractsState;
import com.mojang.logging.LogUtils;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import static com.huntersandgates.history.StoryObjectives.*;
import static com.huntersandgates.history.WorldChronicle.Result;

/** Additional optional objectives with actual physical/native evidence. No additional reward owner. */
public final class NativeStoryObjectives {
    public record FieldOffer(UUID incident, int episode, Type type, String name, String country,
                             int x, int z, Status status, boolean available, boolean surveyable) {}
    public record JournalLine(UUID root, Type type, String name, long cycle, Status status) {}
    private record CivicContext(HunterSocietySavedData data, WorldChronicle history, CountryState countries,
                                CivicState civic, long cycle) {}
    private NativeStoryObjectives() {}

    private static CivicContext civicContext(MinecraftServer server) {
        if (server == null || !server.isSameThread() || !net.neoforged.fml.ModList.get().isLoaded("hunter_society")) return null;
        var data = SocietyServices.nativeData(server);
        var save = ((ChronicleCarrier)(Object)data).hg$getChronicleSnapshot();
        if (save.status() != ChronicleStorage.Status.CONFIGURED || !data.isWorldAgeInitialized()) return null;
        var services = (SocietyServicesCarrier)(Object)data;
        var countries = CountryServer.data(server);
        if (services.hg$getQuarantinedServices() != null || services.hg$getServices() == null || !countries.healthy() ||
                countries.state().seed() != save.chronicle().seed() || data.getSimulationCycle() < save.chronicle().startCycle()) return null;
        return new CivicContext(data, save.chronicle(), countries.state(), services.hg$getServices().civic(),data.getSimulationCycle());
    }

    private static boolean recoveryReady(NativeStoryRuntime.Context ctx, MonsterDisasters.Incident incident) {
        var phase = ctx.monsters().disasters().reportedPhase(incident.id());
        return (phase == MonsterDisasters.Phase.RECOVERY || phase == MonsterDisasters.Phase.RESOLVED) &&
                incident.nativeResolved() && ctx.monsters().disasters().canResolve(ctx.monsters(),incident.id());
    }
    private static boolean recoveryArchived(NativeStoryRuntime.Context ctx, MonsterDisasters.Incident incident) {
        if (!recoveryReady(ctx,incident)) return false;
        boolean resolved=ctx.monsters().disasters().reportedPhase(incident.id())==MonsterDisasters.Phase.RESOLVED;
        return ctx.history().archivedEvent(MonsterChronicleSource.recoveryEvidenceId(incident,resolved)).isPresent();
    }
    private static boolean fieldAvailable(NativeStoryRuntime.Context ctx, MonsterDisasters.Incident incident, Type type) {
        return type == Type.SCOUT ? NativeStoryRuntime.hasTarget(incident) :
                type == Type.RECOVERY && incident.detected();
    }

    public static List<FieldOffer> offers(ServerPlayer player) {
        var ctx = NativeStoryRuntime.context(player.getServer());
        if (ctx == null) return List.of();
        var result = new ArrayList<FieldOffer>();
        for (var incident : MonsterSocietyServer.knownCrises(player)) {
            int country = NativeStoryRuntime.country(ctx,incident);
            if (country < 0 || !NativeStoryRuntime.publicRoot(ctx,incident)) continue;
            for (Type type : List.of(Type.SCOUT,Type.RECOVERY)) {
                UUID root = MonsterChronicleSource.rootId(incident);
                Status status = StoryObjectives.status(ctx.history(),player.getUUID(),root,type);
                boolean possible = fieldAvailable(ctx,incident,type);
                if (status == Status.NOT_STARTED && !possible) continue;
                boolean allowed = NativeStoryRuntime.eligible(player,ctx,incident);
                result.add(new FieldOffer(incident.id(),incident.civilEpisode(),type,incident.name(),
                        ctx.countries().country(country).name(),incident.anchor().x(),incident.anchor().z(),status,
                        status == Status.NOT_STARTED && possible && allowed && ctx.history().archivedCount() < WorldChronicle.MAX_EVENTS,
                        status == Status.ACCEPTED && allowed && (type == Type.SCOUT ? NativeStoryRuntime.hasTarget(incident) : recoveryArchived(ctx,incident))));
                if (result.size() >= 12) return List.copyOf(result);
            }
        }
        return List.copyOf(result);
    }

    public static NativeStoryRuntime.Result field(ServerPlayer player, UUID incidentId, int episode, Type type, String action) {
        if ((type != Type.SCOUT && type != Type.RECOVERY) || episode < 0) return fail("Choose a valid field objective and episode.");
        var ctx = NativeStoryRuntime.context(player.getServer());
        if (ctx == null) return fail("Configured history and healthy native incident records are required.");
        var incident = ctx.monsters().disasters().incident(incidentId).orElse(null);
        if (incident == null || incident.civilEpisode() != episode || !NativeStoryRuntime.publicRoot(ctx,incident))
            return fail("This exact public incident episode is no longer available.");
        UUID root = MonsterChronicleSource.rootId(incident);
        UUID actor = player.getUUID();
        if ("abandon".equals(action)) return save(ctx.data(),StoryObjectives.abandon(ctx.history(),actor,root,type,ctx.cycle()),
                "Objective abandoned. Native crisis behavior is unchanged.");
        if (!NativeStoryRuntime.eligible(player,ctx,incident)) return fail("An active awakened Hunter with valid civic authorization is required.");
        if ("accept".equals(action)) {
            if (!fieldAvailable(ctx,incident,type)) return fail("No eligible objective remains for this episode.");
            return save(ctx.data(),StoryObjectives.accept(ctx.history(),actor,root,type,ctx.cycle()),
                    type == Type.SCOUT ? "Accepted scouting. Observe an actual living escaped monster from this incident within 32 blocks, then survey."
                            : "Accepted recovery survey. Return to the public incident origin after native clearance, then survey.");
        }
        if (!"survey".equals(action) || StoryObjectives.status(ctx.history(),actor,root,type) != Status.ACCEPTED ||
                !Level.OVERWORLD.equals(player.level().dimension())) return fail("Accept this objective and visit the actual overworld incident first.");
        UUID proof = null;
        if (type == Type.SCOUT) {
            if (!NativeStoryRuntime.hasTarget(incident)) return fail("There is no original active escaped target.");
            for (var member : incident.members()) {
                if (member.status() != MonsterDisasters.MemberStatus.TRACKED) continue;
                var entity = player.serverLevel().getEntity(member.id());
                if (entity instanceof Mob mob && mob.isAlive() && !mob.isRemoved() &&
                        mob.getPersistentData().hasUUID("hs_gate_break_id") &&
                        incident.id().equals(mob.getPersistentData().getUUID("hs_gate_break_id")) &&
                        mob.distanceToSqr(player) <= 32 * 32 && PowerCombat.hasLoadedLineOfSight(player,mob)) {
                    proof = member.id(); break;
                }
            }
            if (proof == null) return fail("Observe a real loaded original escapee within 32 blocks and clear line of sight.");
        } else {
            if (!recoveryReady(ctx,incident)) return fail("Native clearance and recovery have not been confirmed.");
            var pos = new BlockPos(incident.anchor().x(),incident.anchor().y(),incident.anchor().z());
            if (!player.serverLevel().hasChunkAt(pos) ||
                    player.distanceToSqr(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5) > 32 * 32)
                return fail("Visit the loaded public breach origin within 32 blocks.");
            boolean resolved = ctx.monsters().disasters().reportedPhase(incident.id()) == MonsterDisasters.Phase.RESOLVED;
            proof = MonsterChronicleSource.recoveryEvidenceId(incident,resolved);
            if (ctx.history().archivedEvent(proof).isEmpty()) return fail("Wait for the actual public recovery observation to be recorded.");
        }
        return save(ctx.data(),StoryObjectives.surveyed(ctx.history(),actor,root,type,proof,ctx.cycle()),
                type == Type.SCOUT ? "Scouting completed: a living native escaped monster was observed."
                        : "Recovery survey completed: native clearance verified at the actual incident origin. No reconstruction is claimed.");
    }

    /** Accept only a currently visible case for which the native Association offers funding. */
    public static NativeStoryRuntime.Result acceptCase(ServerPlayer player, UUID caseId) {
        var ctx = civicContext(player.getServer());
        if (ctx == null || !player.isAlive() || player.isRemoved() || player.isCreative() || player.isSpectator() ||
                !NativeHunterAccess.isAwakened(player)) return fail("An active awakened Hunter and readable history are required.");
        var person = ctx.civic().registration(player.getUUID());
        if (person == null || person.status() != CivicState.LicenseStatus.ACTIVE) return fail("Register an active Hunter license.");
        var visible = CivicService.reviewableCases(player,ctx.civic()).stream()
                .filter(c -> c.id().equals(caseId) && c.canFund()).findFirst().orElse(null);
        if (visible == null) return fail("Choose an authorized reported case that can still accept investigation funding.");
        if (visible.country() < 0 || visible.country() >= ctx.countries().config().countryCount()) return fail("No recorded region for the case.");
        UUID region = CivicChronicleSource.countryRegion(ctx.countries().seed(),visible.country());
        if (!ctx.history().containsRegion(region) || ctx.history().archivedCount() > WorldChronicle.MAX_EVENTS-2)
            return fail("The case region or archive capacity is unavailable.");
        UUID actor = player.getUUID(), root = StoryObjectives.caseRoot(actor,caseId);
        Result context = StoryObjectives.caseContext(ctx.history(),actor,caseId,region,ctx.cycle());
        if (context == Result.ADDED) ctx.data().setDirty();
        if (context != Result.ADDED && context != Result.DUPLICATE) return fail("The authorized case context could not be retained.");
        return save(ctx.data(),StoryObjectives.accept(ctx.history(),actor,root,Type.INVESTIGATION,ctx.cycle()),
                "Accepted investigation sponsorship. Use the existing Fund investigation action to fund actual work. Completion requires that escrow to pay an investigator.");
    }

    public static NativeStoryRuntime.Result abandonCase(ServerPlayer player, UUID caseId) {
        var ctx = civicContext(player.getServer()); if (ctx == null) return fail("History unavailable.");
        return save(ctx.data(),StoryObjectives.abandon(ctx.history(),player.getUUID(),
                StoryObjectives.caseRoot(player.getUUID(),caseId),Type.INVESTIGATION,ctx.cycle()),
                "Story tracking abandoned. Native investigation funds remain under the existing contract/refund rules.");
    }

    public static Status caseStatus(ServerPlayer player, UUID caseId) {
        var ctx = civicContext(player.getServer());
        return ctx == null ? Status.INCONSISTENT : StoryObjectives.status(ctx.history(),player.getUUID(),
                StoryObjectives.caseRoot(player.getUUID(),caseId),Type.INVESTIGATION);
    }

    /** Native funding and settlement callers supply only the actual bounty identity, never a client success flag. */
    public static void investigationChanged(MinecraftServer server, UUID bountyId) {
        try {
            var ctx = civicContext(server); if (ctx == null) return;
            var bounty = ctx.civic().contracts().bounty(bountyId); if (bounty == null) return;
            UUID actor = bounty.sponsor(), caseId = bounty.caseId(), root = StoryObjectives.caseRoot(actor,caseId);
            Status prior = StoryObjectives.status(ctx.history(),actor,root,Type.INVESTIGATION);
            Result result = null;
            if (bounty.status() == CivicContractsState.Status.OPEN && prior == Status.ACCEPTED)
                result = StoryObjectives.funded(ctx.history(),actor,caseId,bounty.id(),ctx.cycle());
            else if (bounty.status() == CivicContractsState.Status.PAID && StoryObjectives.boundTo(ctx.history(),actor,caseId,bounty.id()))
                result = StoryObjectives.paid(ctx.history(),actor,caseId,bounty.id(),ctx.cycle());
            else if (bounty.status() == CivicContractsState.Status.REFUNDED && StoryObjectives.boundTo(ctx.history(),actor,caseId,bounty.id()))
                result = StoryObjectives.abandon(ctx.history(),actor,root,Type.INVESTIGATION,ctx.cycle());
            if (result == Result.ADDED) ctx.data().setDirty();
            else if (result == Result.FULL || result == Result.CONFLICT) {
                ctx.history().noteCaptureFailure(bounty.id(),ctx.cycle()); ctx.data().setDirty();
            }
        } catch (RuntimeException failure) {
            LogUtils.getLogger().warn("Optional investigation story observation failed; native escrow unchanged",failure);
        }
    }

    public static List<JournalLine> journal(ServerPlayer player) {
        var found = NativeChronicleRuntime.configured(player.getServer());
        if (found.isEmpty()) return List.of();
        var monsters = MonsterSocietyServer.existingData(player.getServer());
        var rows = new ArrayList<JournalLine>();
        for (var entry : StoryObjectives.journal(found.get(),player.getUUID(),16)) {
            String name = switch(entry.type()){
                case INVESTIGATION -> "Your authorized investigation";
                case CIVILIAN_AID -> "Recorded civilian aid";
                case CIVILIAN_RESCUE -> "Recorded civilian evacuation";
                case RECONSTRUCTION -> "Recorded reconstruction contribution";
                default -> "Recorded crisis episode";
            };
            if ((entry.type()==Type.SCOUT||entry.type()==Type.RECOVERY) && monsters != null) {
                var incident = monsters.state().disasters().incidents().stream().filter(i -> i.detected() &&
                        MonsterChronicleSource.rootId(i).equals(entry.root())).findFirst().orElse(null);
                if (incident != null) name = incident.name();
            }
            rows.add(new JournalLine(entry.root(),entry.type(),name,entry.cycle(),entry.status()));
        }
        return List.copyOf(rows);
    }

    /** Abandon an owned retained record even if the original incident or case has disappeared. */
    public static NativeStoryRuntime.Result abandonJournal(ServerPlayer player, UUID root, Type type) {
        var server = player.getServer();
        if (server == null || !server.isSameThread() || !net.neoforged.fml.ModList.get().isLoaded("hunter_society"))
            return fail("History unavailable.");
        var found = NativeChronicleRuntime.configured(server);
        if (found.isEmpty()) return fail("History unavailable.");
        var data = SocietyServices.nativeData(server);
        return save(data,StoryObjectives.abandon(found.get(),player.getUUID(),root,type,data.getSimulationCycle()),
                "Story tracking abandoned. Existing native activities and escrow are unchanged.");
    }

    private static NativeStoryRuntime.Result save(HunterSocietySavedData data, Result result, String success) {
        if (result == Result.ADDED) { data.setDirty(); return new NativeStoryRuntime.Result(true,success); }
        return fail(switch (result) {
            case FULL -> "The history archive is full. No objective change was made.";
            case MISSING_CAUSE -> "Required historical evidence is not archived yet.";
            default -> "This objective is unavailable, already completed, or no longer eligible.";
        });
    }
    private static NativeStoryRuntime.Result fail(String message) { return new NativeStoryRuntime.Result(false,message); }
}
