package com.huntersandgates.story;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.story.campaign.CampaignCatalog;
import com.huntersandgates.story.campaign.CampaignCodec;
import com.huntersandgates.story.campaign.CampaignRules;
import com.huntersandgates.story.campaign.CampaignState;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import static com.huntersandgates.story.campaign.CampaignState.*;

/** One private journal per player. Observes native encounters; owns no game rewards or world eras. */
public final class StoryJournal {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HuntersGates.ID);
    public static final Supplier<AttachmentType<String>> HISTORY = ATTACHMENTS.register("story_journal",
            () -> AttachmentType.builder(() -> "").serialize(Codec.STRING).copyOnDeath().build());
    public static final Supplier<AttachmentType<String>> GATE_MEMORY = ATTACHMENTS.register("story_gate_memory",
            () -> AttachmentType.builder(() -> "").serialize(Codec.STRING).copyOnDeath().build());
    private record LastReply(long tick, StoryView view) {}
    private static final Map<ServerPlayer, LastReply> LAST_REPLY = new WeakHashMap<>();
    private StoryJournal() {}

    public static Optional<CampaignState> read(ServerPlayer player) {
        return CampaignCodec.read(player.hasData(HISTORY) ? player.getData(HISTORY) : "")
                .filter(state -> state.revision() <= Long.MAX_VALUE - 32);
    }
    private static void save(ServerPlayer player, CampaignState before, CampaignState next) {
        if (!before.equals(next)) player.setData(HISTORY, CampaignCodec.write(next));
    }
    private static long day(ServerPlayer player) { return Math.max(0, player.server.overworld().getGameTime() / 24_000); }

    public static StoryNetwork.Reply handle(ServerPlayer player, StoryNetwork.Request request) {
        if (!player.server.isSameThread() || !player.isAlive() || player.isSpectator())
            return new StoryNetwork.Reply(request.requestId(), false, "The journal is unavailable right now.", StoryView.unavailable());
        long tick = player.server.overworld().getGameTime();
        LastReply previous = LAST_REPLY.get(player);
        if (previous != null && tick >= previous.tick() && tick - previous.tick() < 4)
            return new StoryNetwork.Reply(request.requestId(), false, "Please wait a moment before another journal action.", previous.view());
        var result = handleCurrent(player, request);
        LAST_REPLY.put(player, new LastReply(tick, result.view()));
        return result;
    }

    private static StoryNetwork.Reply handleCurrent(ServerPlayer player, StoryNetwork.Request request) {
        var saved = read(player);
        if (saved.isEmpty())
            return new StoryNetwork.Reply(request.requestId(), false, "Saved journal retained unchanged.", StoryView.unavailable());
        CampaignState before = saved.get();
        var nativeState = NativeStoryBridge.observe(player);
        CampaignState current = reconcile(player, before, nativeState);
        save(player, before, current);
        if (request.action() != StoryNetwork.Action.READ && request.expectedRevision() != current.revision())
            return new StoryNetwork.Reply(request.requestId(), false, "Your journal has changed. Review it and try again.",
                    project(player, current, nativeState));
        CampaignState next = current;
        long now = day(player);
        switch (request.action()) {
            case TRACK -> next = CampaignRules.start(current, nativeState.eraId().orElse(""), now);
            case PAUSE -> next = CampaignRules.setEnabled(current, false, now);
            case RESUME -> next = CampaignRules.setEnabled(current, true, now);
            case ACCEPT, DEFER, REOPEN, CAUTIOUS, BOLD ->
                    next = CampaignRules.choose(current, CampaignRules.Choice.valueOf(request.action().name()), now);
            default -> {}
        }
        boolean actionApplied = !current.equals(next);
        next = reconcile(player, next, nativeState);
        save(player, current, next);
        String message = request.action() == StoryNetwork.Action.READ ? "Journal refreshed."
                : actionApplied ? "Journal updated." : "That choice is not available now.";
        return new StoryNetwork.Reply(request.requestId(), request.action() == StoryNetwork.Action.READ || actionApplied,
                message, project(player, next, nativeState));
    }

    public static StoryView view(ServerPlayer player) {
        var saved = read(player);
        if (saved.isEmpty()) return StoryView.unavailable();
        var nativeState = NativeStoryBridge.observe(player);
        var next = reconcile(player, saved.get(), nativeState);
        save(player, saved.get(), next);
        return project(player, next, nativeState);
    }

    /** No random generation, forced chunks, global entity search or claimed offline completions. */
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 100 != 0
                || !player.isAlive() || player.isSpectator() || !player.hasData(HISTORY)) return;
        var saved = read(player);
        if (saved.isEmpty() || !saved.get().started() || !saved.get().enabled()) return;
        var nativeState = NativeStoryBridge.observe(player);
        var next = reconcile(player, saved.get(), nativeState);
        save(player, saved.get(), next);
        if (!saved.get().has(Milestone.CARTENON_GATE_DISCOVERED) && next.has(Milestone.CARTENON_GATE_DISCOVERED)
                && !nativeState.nativeStoryIntroActive())
            player.displayClientMessage(Component.literal("A hidden gate is nearby. Its location is in your Story journal."), true);
    }

    private static CampaignState reconcile(ServerPlayer player, CampaignState state, NativeStoryBridge.Snapshot nativeState) {
        if (!state.started() || !state.enabled() || !nativeState.available()) return state;
        long now = day(player);
        state = CampaignRules.bindEra(state, nativeState.eraId().orElse(""), now);
        String owner = player.getUUID().toString();
        if (nativeState.awakened()) state = observe(state, Milestone.AWAKENED, "native/awakening/" + owner, now, Provenance.NATIVE_SNAPSHOT);
        if (nativeState.nearbyGate().isPresent()) {
            var gate = nativeState.nearbyGate().get();
            remember(player, gate, now);
            state = observe(state, Milestone.CARTENON_GATE_DISCOVERED, "native/cartenon/gate/" + gate.id(), now, Provenance.LIVE_OBSERVATION);
        }
        if (nativeState.inTemple())
            state = observe(state, Milestone.CARTENON_TEMPLE_ENTERED, "native/cartenon/instance/" + nativeState.nativeTempleInstance(), now, Provenance.LIVE_OBSERVATION);
        if (nativeState.nativeTempleResolved() && !nativeState.nativeTempleAccepted())
            state = observe(state, Milestone.NATIVE_SYSTEM_DECLINED, "native/cartenon/declined/" + owner, now, Provenance.NATIVE_SNAPSHOT);
        if (nativeState.systemPlayer())
            state = observe(state, Milestone.NATIVE_SYSTEM_OBSERVED, "native/system/" + owner, now, Provenance.NATIVE_SNAPSHOT);
        if (nativeState.returnTrial().inTrial())
            state = observe(state, Milestone.RETURN_TEMPLE_ENTERED, "native/return_temple/" + owner, now, Provenance.LIVE_OBSERVATION);
        if (nativeState.returnTrial().cleared())
            state = observe(state, Milestone.RETURN_TEMPLE_CLEARED, "native/return_temple/cleared/" + owner, now, Provenance.NATIVE_SNAPSHOT);
        return state;
    }

    private static CampaignState observe(CampaignState state, Milestone milestone, String source, long day, Provenance provenance) {
        return CampaignRules.observe(state, new CampaignRules.Observation(milestone, source, day, provenance));
    }

    private static void remember(ServerPlayer player, NativeStoryBridge.GateSight gate, long day) {
        String raw = player.hasData(GATE_MEMORY) ? player.getData(GATE_MEMORY) : "";
        // A future or corrupt landmark is not silently replaced by a new schema.
        if (!raw.isEmpty() && StoryGateMemory.read(raw).isEmpty()) return;
        var next = new StoryGateMemory(1, gate.id(), gate.dimension(), gate.x(), gate.y(), gate.z(), gate.instance(), day);
        String encoded = next.write();
        if (!encoded.equals(raw)) player.setData(GATE_MEMORY, encoded);
    }

    private static StoryView project(ServerPlayer player, CampaignState state, NativeStoryBridge.Snapshot nativeState) {
        String eraId = state.eraId().isEmpty() ? nativeState.eraId().orElse("") : state.eraId();
        String era = switch (eraId) {
            case "FIRST_AWAKENING" -> "First Awakening";
            case "DEVELOPING" -> "Developing";
            case "ESTABLISHED" -> "Established";
            case "VETERAN" -> "Veteran";
            default -> "Starting era not recorded";
        };
        var scene = state.started() ? CampaignCatalog.currentScene(state) : CampaignCatalog.introduction(eraId);
        List<StoryView.Line> lines = scene.lines().stream().map(line ->
                new StoryView.Line(line.id(), line.speaker(), line.text(),
                        line.voiceProfileId().contains(":") ? line.voiceProfileId() : "huntersgates:" + line.voiceProfileId(),
                        "huntersgates:story." + scene.id() + "." + line.id())).toList();
        var entries = new ArrayList<String>();
        for (var entry : state.journal().reversed())
            entries.add("Day " + entry.worldDay() + " - " + CampaignCatalog.journalText(state, entry));
        String location = "";
        if (!nativeState.nativeTempleResolved() && nativeState.nearbyGate().isPresent()) {
            var gate = nativeState.nearbyGate().get();
            location = "Visible gate: " + gate.x() + ", " + gate.y() + ", " + gate.z() + " (" + gate.dimension() + ").";
        } else if (!nativeState.nativeTempleResolved() && player.hasData(GATE_MEMORY)) {
            var memory = StoryGateMemory.read(player.getData(GATE_MEMORY));
            if (memory.isPresent() && memory.get().instance() == nativeState.nativeTempleInstance())
                location = "Last seen: " + memory.get().location() + ", day " + memory.get().lastSeenDay()
                        + ". Return to that area to check the gate.";
        }
        String objective = !state.started() ? "Start a private journal to follow your Hunter story."
                : !state.enabled() ? "Journal tracking is paused. You can resume whenever you choose."
                : CampaignCatalog.nextObjective(state);
        return new StoryView(true, state.started(), state.enabled(), state.revision(), era, scene.title(), objective,
                route(nativeState), location, state.offer().name(), state.approach().name(), scene.id(),
                lines, entries, List.of());
    }

    private static String route(NativeStoryBridge.Snapshot nativeState) {
        if (!nativeState.available()) return "Your current encounter information is unavailable. Check again after rejoining.";
        if (nativeState.nativeAwakeningChoicePending())
            return "The temple is waiting for your choice. Use its own selection prompt. Choosing Later in this journal does not decline that offer.";
        if (nativeState.nativeStoryIntroActive())
            return "Your temple introduction is already in progress. Continue the expedition and follow its current objectives.";
        if (nativeState.systemPlayer()) {
            var trial = nativeState.returnTrial();
            if (trial.cleared()) return "Your System is active and the return trial is recorded as cleared. Your awakened power remains your own.";
            if (trial.available() && trial.inTrial()) return "You are in the return trial. Follow the temple encounter; the journal does not control its outcome.";
            if (trial.available() && trial.unlocked()) return "Your System is active. The later temple trial is unlocked; use your Commandments Tablet to follow that invitation.";
            if (trial.available()) return "Your System is active. The later temple trial normally opens at native level "
                    + trial.requiredLevel() + "; follow its invitation when it arrives. It is separate from your first System selection.";
            return "Your System is active. Continue your Hunter career and your power-family mastery.";
        }
        if (nativeState.nativeTempleResolved() && !nativeState.nativeTempleAccepted())
            return "You declined the temple's System offer. Your normal Hunter career remains available. Reopening this journal cannot reverse the temple's decision.";
        if (nativeState.nativeTempleAccepted())
            return "Your temple choice is recorded, but your System is not currently active. The temple remains the authority for that transition.";
        if (nativeState.inTemple())
            return "You are inside your Cartenon encounter. Follow the temple's encounter and make your own choice when it is offered.";
        if (nativeState.nativeTempleInstance() > 0)
            return "A Cartenon invitation is recorded for you. Follow your discovered gate or its last-seen location. A gate outside your view may still be waiting there.";
        if (!nativeState.awakened())
            return "Begin with your awakening. Your story can develop during any starting era; there is no need to wait for the world to grow older.";
        return "On the normal route, complete eligible native dungeon runs: D-, C-, B-, A-, S-rank or snow. The dungeon system tracks qualifying boss clears and offers your Cartenon invitation. Not every expansion dungeon counts, and you do not need to wait for an era change.";
    }
}
