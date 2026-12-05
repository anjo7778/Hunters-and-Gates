package com.huntersandgates.society.life;

import com.huntersandgates.evolution.time.LivingTimeServer;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.mojang.brigadier.CommandDispatcher;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

/** Explicit independent option; this command never enables civil chronology or creates a biography. */
public final class HunterPhysiologyServer {
    public enum Action { ADOPT, PAUSE, RESUME }
    public record Result(boolean ok, String message) {}
    public record Status(boolean healthy, boolean adopted, boolean enabled, List<String> lines) {}
    private HunterPhysiologyServer() {}

    public static Result configure(CommandSourceStack source, Action action) {
        if (!LivingTimeServer.canEdit(source)) return new Result(false,
                "Only the world owner or level-four dedicated operator can configure NPC physiology.");
        MinecraftServer server = source.getServer(); requireThread(server);
        var data = HunterSocietySavedData.get(server.overworld());
        if (!NpcGuildBootstrap.isComplete(server) || !data.isWorldAgeInitialized() || data.getInitialWorldDay() != -1)
            return new Result(false, "Original Society initialization is pending. Physiology was not changed.");
        var carrier = (SocietyServicesCarrier) (Object) data;
        var services = carrier.hg$getServices();
        if (carrier.hg$getQuarantinedServices() != null || services == null)
            return new Result(false, "Readable original life records are required; no replacement was created.");
        if (services.policyRevision() == Long.MAX_VALUE)
            return new Result(false, "The original Society policy revision range is exhausted.");
        var life = services.life(); var policy = life.physiologyPolicy();
        if (action == Action.ADOPT && policy != null)
            return new Result(false, "Physiology is already adopted. Pause or resume its existing record.");
        if (action != Action.ADOPT && policy == null)
            return new Result(false, "Physiology has not been adopted. Original native condition remains active.");
        if (policy != null && policy.enabled() == (action == Action.RESUME))
            return new Result(false, policy.enabled() ? "Physiology is already enabled." : "Physiology is already paused.");

        // This is the original clock observer, with its normal unavailable/discontinuity rules.
        // No calendar, cycle, profile, health, injury or age is advanced by this option.
        CivilAgingServer.tick(server);
        var before = new LinkedHashMap<UUID, Double>();
        for (var person : life.people()) before.put(person.id(), person.physiology() == null ? 1.0 : person.physiology().conditionFactor());
        long cycle = data.getSimulationCycle();
        boolean changed = action == Action.ADOPT
                ? life.adoptPhysiology(UUID.randomUUID(), cycle, id -> NativePhysiologyBridge.availability(data, id))
                : life.physiologyEnabled(action == Action.RESUME, cycle, id -> NativePhysiologyBridge.availability(data, id));
        if (!changed) return new Result(false, "The original physiology policy did not change.");
        services.advancePolicyRevision();
        NativePhysiologyBridge.policyChanged(server, data, before); data.setDirty();
        return new Result(true, switch (action) {
            case ADOPT -> "NPC physiology adopted prospectively. Only future verified civil years after age 60 reduce the original condition multiplier by 0.5 percentage points per year, to a 75% floor. Existing condition is unchanged; no lifespan, death or immortality was granted.";
            case PAUSE -> "Future physiological aging paused. Existing condition is retained; disabled and unavailable intervals are consumed without catch-up.";
            case RESUME -> "Future physiological aging resumed. Existing condition is retained and no disabled interval is banked.";
        });
    }

    /** Read-only policy summary; it creates no services, age, wear or identity records. */
    public static Status status(MinecraftServer server) {
        requireThread(server);
        var data = HunterSocietySavedData.get(server.overworld());
        var carrier = (SocietyServicesCarrier) (Object) data;
        if (carrier.hg$getQuarantinedServices() != null)
            return new Status(false, false, false, List.of("NPC physiology unavailable: original life records remain preserved read-only."));
        var services = carrier.hg$getServices();
        var life = services == null ? null : services.life(); var policy = life == null ? null : life.physiologyPolicy();
        if (policy == null) return new Status(true, false, false, List.of(
                "NPC physiology has not been adopted; original native condition remains active.",
                "A healthy adopted civil clock is required. Adoption never ages an existing person retrospectively.",
                "This option models future condition only. Natural lifespan and immortality remain unknown."));
        long enrolled = life.people().stream().filter(person -> person.physiology() != null).count();
        return new Status(true, true, policy.enabled(), List.of(
                "NPC physiology: " + (policy.enabled() ? "future aging enabled" : "future aging paused; existing condition retained"),
                "Original biographies enrolled: " + enrolled + ". Unknown ages, original story characters and ages recorded at the old limit remain unchanged.",
                "After age 60: 0.5 percentage points per future verified civil year; minimum multiplier 75%.",
                "Original injuries, HP, retirement and death remain authoritative. No age-based death or immortality is added."));
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("hunterphysiology").requires(LivingTimeServer::canEdit)
                .then(Commands.literal("status").executes(context -> {
                    var status = status(context.getSource().getServer());
                    context.getSource().sendSuccess(() -> Component.literal(String.join("\n", status.lines())), false);
                    return status.healthy() ? 1 : 0;
                }))
                .then(Commands.literal("adopt").executes(context -> reply(context.getSource(), Action.ADOPT)))
                .then(Commands.literal("pause").executes(context -> reply(context.getSource(), Action.PAUSE)))
                .then(Commands.literal("resume").executes(context -> reply(context.getSource(), Action.RESUME))));
    }
    private static int reply(CommandSourceStack source, Action action) {
        try {
            var result = configure(source, action);
            if (result.ok()) source.sendSuccess(() -> Component.literal(result.message()), false);
            else source.sendFailure(Component.literal(result.message()));
            return result.ok() ? 1 : 0;
        } catch (IllegalArgumentException | IllegalStateException invalid) {
            source.sendFailure(Component.literal(invalid.getMessage())); return 0;
        }
    }
    private static void requireThread(MinecraftServer server) {
        if (server == null || !server.isSameThread()) throw new IllegalStateException("NPC physiology requires the original server thread");
    }
}
