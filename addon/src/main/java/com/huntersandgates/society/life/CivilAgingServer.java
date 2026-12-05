package com.huntersandgates.society.life;

import com.huntersandgates.evolution.time.LivingTimeServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.mojang.brigadier.CommandDispatcher;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import java.util.List;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameRules;

/** Existing server-post owner observes the committed calendar before native life consumers run. */
public final class CivilAgingServer {
    public enum Action { ADOPT, PAUSE, RESUME }
    public record Result(boolean ok, String message) {}
    public record Status(boolean healthy, boolean adopted, boolean enabled, List<String> lines) {}
    private CivilAgingServer() {}

    /** Read-only before adoption; pending Society initialization consumes, rather than banks, chronology. */
    public static void tick(MinecraftServer server) {
        requireThread(server);
        var data = HunterSocietySavedData.get(server.overworld());
        var carrier = (SocietyServicesCarrier) (Object) data;
        if (carrier.hg$getQuarantinedServices() != null || carrier.hg$getServices() == null) return;
        var life = carrier.hg$getServices().life(); var aging = life.civilAging();
        if (aging == null) return;
        long before = aging.changes();
        if (!ready(server, data)) aging.unavailable(CivilAgingState.Status.OWNER_NOT_READY);
        else observe(server, data, aging);
        if (before != aging.changes()) data.setDirty();
    }
    private static void observe(MinecraftServer server, HunterSocietySavedData data, CivilAgingState aging) {
        var point = point(server, data);
        if (point == null) aging.unavailable(CivilAgingState.Status.CLOCK_UNAVAILABLE);
        else aging.observe(point);
    }
    private static CivilAgingState.Observation point(MinecraftServer server, HunterSocietySavedData data) {
        var clock = LivingTimeServer.status(server);
        if (!clock.healthy() || !clock.enabled() || clock.paused() || clock.epoch() == null || clock.position() == null
                || !server.overworld().getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)
                || server.overworld().getGameTime() < 0 || data.getSimulationCycle() < 0) return null;
        return new CivilAgingState.Observation(clock.epoch(), clock.settingsRevision(), clock.settings(), clock.position(),
                server.overworld().getGameTime(), data.getSimulationCycle());
    }
    private static boolean ready(MinecraftServer server, HunterSocietySavedData data) {
        return NpcGuildBootstrap.isComplete(server) && data.isWorldAgeInitialized() && data.getInitialWorldDay() == -1;
    }

    public static Result configure(CommandSourceStack source, Action action) {
        if (!LivingTimeServer.canEdit(source)) return new Result(false, "Only the world owner or level-four dedicated operator can configure civil aging.");
        MinecraftServer server = source.getServer(); requireThread(server);
        var data = HunterSocietySavedData.get(server.overworld());
        if (!ready(server, data)) return new Result(false, "Original Society initialization is pending. Civil aging was not adopted.");
        SocietyServicesState services = SocietyServices.state(server);
        if (services == null) return new Result(false, "Original life records are unreadable and remain preserved read-only.");
        if (services.policyRevision() == Long.MAX_VALUE) return new Result(false, "The original Society policy revision range is exhausted.");
        var life = services.life(); var aging = life.civilAging();
        if (action == Action.ADOPT) {
            if (aging != null) return new Result(false, "Civil aging is already adopted. Pause or resume its existing chronology.");
            String issue = CivilAgingAdoption.issue(life, id -> {
                var profile = data.getHunterProfile(id); if (profile == null) return null;
                boolean dead = profile.status == HunterLifeStatus.DEAD;
                return new CivilAgingAdoption.NativeStatus(!dead && profile.status != HunterLifeStatus.RETIRED && !profile.retirementRequested, dead);
            });
            if (!issue.isEmpty()) return new Result(false, issue);
            var point = point(server, data);
            if (point == null) return new Result(false, "Enable a healthy, unpaused Living Time clock and daylight progression before adopting civil aging.");
            life.adoptCivilAging(UUID.randomUUID(), point);
            services.advancePolicyRevision(); data.setDirty();
            return new Result(true, "Civil aging adopted prospectively: 365 admitted calendar days per year. Recorded ages and partial years are preserved; historical birthdays remain unknown.");
        }
        if (aging == null) return new Result(false, "Civil aging has not been adopted. Existing ages still use their original native-cycle rules.");
        long before = aging.changes(); observe(server, data, aging);
        if (before != aging.changes()) data.setDirty();
        boolean enable = action == Action.RESUME;
        if (aging.enabled() == enable) return new Result(false, enable ? "Civil aging is already enabled." : "Civil aging is already paused.");
        aging.enabled(enable, point(server, data)); services.advancePolicyRevision(); data.setDirty();
        return new Result(true, enable
                ? "Civil aging resumed prospectively. Disabled and unverified intervals were excluded; earned ages are retained."
                : "Civil aging paused. Future disabled intervals will be excluded without banked aging or birthday catch-up.");
    }
    /** Reading status never enrolls identities, creates history, or adopts a calendar. */
    public static Status status(MinecraftServer server) {
        requireThread(server);
        var data = HunterSocietySavedData.get(server.overworld()); var carrier = (SocietyServicesCarrier) (Object) data;
        if (carrier.hg$getQuarantinedServices() != null) return new Status(false, false, false,
                List.of("Civil aging unavailable: original life records are preserved read-only."));
        var services = carrier.hg$getServices(); var aging = services == null ? null : services.life().civilAging();
        if (aging == null) return new Status(true, false, false, List.of(
                "Civil aging has not been adopted; original native-cycle ages remain active.",
                "Adoption preserves recorded ages and partial years, then uses 365 admitted calendar days per year.",
                "Earlier birthdays remain unknown. Cap-saturated legacy records start at their recorded age 100."));
        return new Status(true, true, aging.enabled(), List.of(
                "Civil aging: " + (aging.enabled() ? "enabled" : "paused") + " · " + describe(aging.status()),
                "365 admitted calendar days per year · accepted days: " + aging.acceptedDays(),
                "Excluded intervals: " + aging.excludedIntervals() + " · excluded observed native ticks: " + aging.excludedNativeTicks(),
                "Last exclusion: " + (aging.lastExclusion() == null ? "none" : describe(aging.lastExclusion())),
                "Unverified/offline discontinuities are excluded. Health, retirement and lifespan keep their original rules."));
    }
    private static String describe(CivilAgingState.Status status) {
        return switch (status) {
            case ADOPTED -> "future progress is enabled";
            case ADVANCING -> "verified calendar progress";
            case DISABLED -> "disabled interval excluded";
            case CLOCK_UNAVAILABLE -> "calendar unavailable; interval excluded";
            case OWNER_NOT_READY -> "original Society initialization pending; interval excluded";
            case CLOCK_CHANGED -> "calendar epoch or settings changed; interval excluded";
            case TIME_DISCONTINUITY -> "native elapsed time did not explain the calendar change";
            case NUMERIC_LIMIT -> "supported exact chronology range exhausted; earned ages retained";
        };
    }
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("hunterage").requires(LivingTimeServer::canEdit)
                .then(Commands.literal("status").executes(context -> {
                    Status status = status(context.getSource().getServer());
                    context.getSource().sendSuccess(() -> Component.literal(String.join("\n", status.lines())), false); return status.healthy() ? 1 : 0;
                }))
                .then(Commands.literal("adopt").executes(context -> reply(context.getSource(), Action.ADOPT)))
                .then(Commands.literal("pause").executes(context -> reply(context.getSource(), Action.PAUSE)))
                .then(Commands.literal("resume").executes(context -> reply(context.getSource(), Action.RESUME))));
    }
    private static int reply(CommandSourceStack source, Action action) {
        try {
            Result result = configure(source, action);
            if (result.ok()) source.sendSuccess(() -> Component.literal(result.message()), false);
            else source.sendFailure(Component.literal(result.message()));
            return result.ok() ? 1 : 0;
        } catch (IllegalArgumentException | IllegalStateException invalid) {
            source.sendFailure(Component.literal(invalid.getMessage())); return 0;
        }
    }
    private static void requireThread(MinecraftServer server) {
        if (server == null || !server.isSameThread()) throw new IllegalStateException("Civil aging requires the original server thread");
    }
}
