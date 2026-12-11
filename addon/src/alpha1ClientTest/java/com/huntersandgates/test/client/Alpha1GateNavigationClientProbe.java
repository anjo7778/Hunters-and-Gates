package com.huntersandgates.test.client;

import com.google.gson.GsonBuilder;
import com.huntersandgates.client.GateNavigationClient;
import com.huntersandgates.client.settings.GateAssignmentScreen;
import com.huntersandgates.client.settings.HunterTabletScreen;
import com.huntersandgates.client.settings.NativeHunterHomePanel;
import com.huntersandgates.currency.WorldCredits;
import com.huntersandgates.navigation.GateNavigation;
import com.huntersandgates.navigation.GateNavigationService;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.civic.CivicState;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import com.nexshey.huntersociety.client.HunterSocietyHubScreen;
import com.nexshey.huntersociety.hq.HunterSocietyAccessManager;
import com.nexshey.huntersociety.network.HunterSocietyNetwork;
import com.nexshey.huntersociety.registry.HunterSocietyItems;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.solocraft.guild.GuildGateHelper;
import net.solocraft.init.SololevelingModEntities;
import net.solocraft.network.SololevelingModVariables;

/**
 * Supplemental rendered components after the untouched twelve Alpha baseline
 * frames. A temporary real tablet and native Gate are explicitly declared inputs.
 * Real authorized packets create/cancel the registration; no target NBT, client
 * snapshot, permit, completion, reward or progression value is inserted here.
 * This is not the upstream Find Team journey, combat or natural survival proof.
 */
final class Alpha1GateNavigationClientProbe {
    interface Host {
        void action(String name, Runnable action);
        void waitFor(String name, BooleanSupplier done);
        void serverAction(String name, Consumer<ServerPlayer> action);
        void serverAwait(String name, Function<ServerPlayer, Boolean> done);
        void disconnect();
        boolean closed();
        void reopen();
        boolean joined();
    }

    private static final List<String> FRAMES = List.of("01-tablet-scale2", "02-home-scale2", "03-operations-scale2",
            "04-career-scale2", "05-assignment-scale2", "06-compass-scale2", "07-assignment-compact",
            "08-compass-compact", "09-compass-hidden", "10-reopened-hidden", "11-assignment-unavailable");
    private static final List<String> REQUIRED = List.of("authorized_tablet_open", "native_registration_packet",
            "server_to_client_identity", "scale2_controls_in_bounds", "compact_controls_in_bounds",
            "native_hub_callback", "back_navigation", "server_preference_acknowledged", "unavailable_not_cleared",
            "native_cancel_packet", "inventory_restored", "progression_and_money_unchanged",
            "temporary_gate_removed", "preference_and_scale_restored", "client_target_retired",
            "native_ranker_role", "home_operations_continuation", "home_career_continuation", "assignment_native_routes",
            "logout_clears_client_cache", "logout_cancels_registration", "hidden_preference_survives_reopen", "same_world_component_reopen");
    private final Minecraft mc = Minecraft.getInstance();
    private final Host host;
    private final Path output;
    private final String source, run;
    private final Consumer<Throwable> failHost;
    private final Map<String, Object> captures = new LinkedHashMap<>();
    private final Map<String, Boolean> attestations = new ConcurrentHashMap<>();
    private volatile List<Map<String, Object>> inputs = List.of();
    private volatile Map<String, Object> before = Map.of(), after = Map.of();
    private volatile Map<String, Object> careerChoice = Map.of(), reopen = Map.of();
    private volatile List<Tag> originalInventory = List.of();
    private volatile List<Tag> savedTabletInventory = List.of();
    private volatile String restoredInventoryHash = "";
    private volatile GateNavigation.Target target;
    private volatile UUID playerId;
    private volatile Entity gate;
    private volatile ItemStack originalHand;
    private volatile int originalSlot;
    private volatile boolean originalPreference;
    private volatile Vec3 originalPosition;
    private int originalScale, frames, worldFrames, captureAfter, captureWorldAfter;
    private float originalYaw, originalPitch;
    private ClientLevel previousLevel;
    private ClientPacketListener previousConnection;
    private String capture;
    private boolean captureGui, captureHud, started, finished;

    private Alpha1GateNavigationClientProbe(Host host, Path output, String source, String run, Consumer<Throwable> failHost) {
        this.host = host; this.output = output; this.source = source; this.run = run; this.failHost = failHost;
        NeoForge.EVENT_BUS.addListener(this::frame);
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent event) -> {
            if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) worldFrames++;
        });
    }

    static void schedule(Host host, Path output, String source, String run, Consumer<Throwable> failHost) {
        new Alpha1GateNavigationClientProbe(host, output, source, run, failHost).schedule();
    }

    private void schedule() {
        host.action("navigation begin supplemental rendered component", () -> {
            check(Boolean.getBoolean("huntersgates.alpha1Client") && mc.player != null && mc.level != null && mc.screen == null,
                    "Navigation component requires the original joined Alpha client");
            check(!Files.exists(output.resolve("result.json")), "Navigation evidence must be fresh");
            originalScale = mc.options.guiScale().get(); originalYaw = mc.player.getYRot(); originalPitch = mc.player.getXRot();
            check(originalScale == 2 && !mc.options.hideGui, "Retain the original scale-2 visible-HUD baseline");
            started = true; report("running", null);
        });
        host.serverAwait("navigation declare temporary native tablet and Gate", this::prepare);
        host.waitFor("navigation temporary tablet synchronized", () -> mc.player != null
                && mc.player.getMainHandItem().is(HunterSocietyItems.HUNTER_TABLET.get()) && GateNavigationClient.hasFreshView());
        openTablet("first");
        host.serverAction("navigation observe real tablet authorization", p -> {
            check("TABLET".equals(HunterSocietyAccessManager.currentMode(p)), "Native inventory access did not authorize the tablet");
            attest("authorized_tablet_open");
        });
        host.action("navigation verify scale-2 tablet controls", () -> {
            check(((HunterTabletScreen) mc.screen).hasFramedAppGrid(), "Fourteen app tiles must fit at GUI scale 2");
            bounds(); check(widget("My assignment") != null, "My assignment must be an actual app control");
            attest("scale2_controls_in_bounds");
        });
        capture("01-tablet-scale2", true, false);
        openAssignment();
        host.action("navigation verify empty assignment and open original Hub", () -> {
            check(GateNavigationClient.current().status() == GateNavigation.Status.NONE, "No assignment exists before native registration");
            click("Open Hunter Hub");
        });
        host.waitFor("navigation original Hub intro ready", this::nativeReady);
        host.action("navigation choose original Ranker path if needed", this::chooseRanker);
        host.waitFor("navigation real Ranker Home ready", () -> {
            if (!nativeTab("overview") || !newHomeSupported()) return false;
            check("RANKER".equals(nativeSnapshot().getString("hubMode")), "Native role choice did not return a Ranker");
            attest("native_ranker_role"); attest("native_hub_callback"); return true;
        });
        capture("02-home-scale2", true, false);
        host.action("navigation use Home Operations continuation", () -> clickHome(0));
        host.waitFor("navigation Home Operations returned native Raids", () -> {
            if (!nativeTab("raids")) return false; attest("home_operations_continuation"); return true;
        });
        capture("03-operations-scale2", true, false);
        host.action("navigation request original Home view", () -> HunterSocietyNetwork.request("overview", 1, ""));
        host.waitFor("navigation original Home returned", () -> nativeTab("overview") && newHomeSupported());
        host.action("navigation use Home Career continuation", () -> clickHome(1));
        host.waitFor("navigation Home Career returned native career", () -> {
            if (!nativeTab("career")) return false; attest("home_career_continuation"); return true;
        });
        capture("04-career-scale2", true, false);
        host.action("navigation submit actual native registration packet", () -> {
            // This explicitly exercises the native packet boundary. It does not
            // pretend that a guildless FIND_TEAM row was clicked as REGISTER.
            HunterSocietyNetwork.action("RAID_FINDER_REGISTER", target.gate().toString(), 0L, "", "raids", 1, "");
        });
        host.serverAwait("navigation exact native registration committed", p -> {
            if (!p.getPersistentData().hasUUID("hs_raid_finder_gate")) return false;
            check(target.gate().equals(p.getPersistentData().getUUID("hs_raid_finder_gate")), "Registration selected another Gate");
            check(!p.getPersistentData().hasUUID("hs_active_gate") && before.equals(state(p)),
                    "Registration must not enter, reward or change progression/money");
            attest("native_registration_packet"); return true;
        });
        host.waitFor("navigation registered destination received through production packets", () -> clientState(GateNavigation.Status.REGISTERED, true));
        host.action("navigation retain server-to-client identity and close Hub", () -> {
            attest("server_to_client_identity"); check(mc.screen instanceof HunterSocietyHubScreen, "Original Hub closed unexpectedly"); mc.screen.onClose();
            check(mc.screen == null, "Original Hub close did not restore the world");
        });
        openTablet("registered"); openAssignment();
        capture("05-assignment-scale2", true, false);
        host.action("navigation assignment Career native route", () -> click("Career record"));
        host.waitFor("navigation assignment Career returned native view", () -> nativeTab("career"));
        closeHub("assignment career"); openTablet("assignment operations"); openAssignment();
        host.action("navigation assignment Operations native route", () -> click("Operations / Raids"));
        host.waitFor("navigation assignment Operations returned native view", () -> {
            if (!nativeTab("raids")) return false; attest("assignment_native_routes"); return true;
        });
        closeHub("assignment operations"); openTablet("assignment compass"); openAssignment();
        closeAssignment();
        capture("06-compass-scale2", false, true);

        openTablet("compact"); openAssignment();
        host.action("navigation use real compact GUI scale", () -> {
            mc.options.guiScale().set(3); mc.resizeDisplay();
            check(mc.screen instanceof GateAssignmentScreen && mc.screen.width == 427 && mc.screen.height == 240,
                    "Compact assignment must use the actual scale-3 viewport");
            bounds(); attest("compact_controls_in_bounds");
        });
        capture("07-assignment-compact", true, false);
        host.action("navigation assignment Return to world", () -> click("Return to world"));
        host.waitFor("navigation assignment returned to world", () -> mc.screen == null && mc.player != null && mc.player.isAlive());
        capture("08-compass-compact", false, true);

        openTablet("hide compass"); openAssignment();
        host.waitFor("navigation hide control ready", () -> ready("Hide compass"));
        host.action("navigation hide compass through actual widget", () -> click("Hide compass"));
        host.waitFor("navigation hide preference acknowledged in page", () -> clientState(GateNavigation.Status.REGISTERED, false) && ready("Show compass"));
        host.serverAction("navigation observe persisted hidden preference", p -> {
            check(!p.getData(GateNavigationService.HUD_ENABLED)
                            && target.gate().equals(p.getPersistentData().getUUID("hs_raid_finder_gate")) && before.equals(state(p)),
                    "Preference acknowledgment must preserve native assignment, progression and funds");
            attest("server_preference_acknowledged");
        });
        closeAssignment();
        host.action("navigation restore actual scale 2", () -> { mc.options.guiScale().set(2); mc.resizeDisplay(); });
        capture("09-compass-hidden", false, false);
        host.action("navigation save hidden registered state and leave world", () -> {
            previousLevel = mc.level; previousConnection = mc.getConnection();
            check(clientState(GateNavigation.Status.REGISTERED, false), "Native registered/hidden state must precede real logout");
            host.disconnect();
        });
        host.waitFor("navigation supplemental native server fully closed", host::closed);
        host.action("navigation verify logout retired client cache", () -> {
            check(!GateNavigationClient.hasFreshView() && GateNavigationClient.current().target() == null,
                    "A disconnected client retained the previous assignment"); attest("logout_clears_client_cache");
        });
        host.action("navigation reopen exact original world", host::reopen);
        host.waitFor("navigation supplemental same world joined", host::joined);
        host.serverAwait("navigation saved Gate and original owners restored", this::reopened);
        host.waitFor("navigation fresh cancelled hidden view received", () -> {
            if (mc.level == previousLevel || mc.getConnection() == previousConnection || !clientState(GateNavigation.Status.NONE, false)) return false;
            attest("hidden_preference_survives_reopen"); attest("same_world_component_reopen"); return true;
        });
        capture("10-reopened-hidden", false, false);
        openTablet("reopened registration"); openAssignment();
        host.action("navigation restore original Hub after reopen", () -> click("Open Hunter Hub"));
        host.waitFor("navigation reopened Hub ready", this::nativeReady);
        host.action("navigation re-register same saved Gate through original packet", () ->
                HunterSocietyNetwork.action("RAID_FINDER_REGISTER", target.gate().toString(), 0L, "", "raids", 1, ""));
        host.serverAwait("navigation same saved Gate registered", p -> {
            if (!p.getPersistentData().hasUUID("hs_raid_finder_gate")) return false;
            check(target.gate().equals(p.getPersistentData().getUUID("hs_raid_finder_gate")), "Re-registration changed Gate identity"); return true;
        });
        host.waitFor("navigation re-registered hidden target received", () -> clientState(GateNavigation.Status.REGISTERED, false));
        closeHub("reopened registration");
        openTablet("restore compass"); openAssignment();
        host.waitFor("navigation show control ready", () -> ready("Show compass"));
        host.action("navigation show compass through actual widget", () -> click("Show compass"));
        host.waitFor("navigation show preference acknowledged", () -> clientState(GateNavigation.Status.REGISTERED, true) && ready("Hide compass"));
        host.serverAction("navigation remove only the declared temporary Gate", p -> {
            check(gate != null && p.serverLevel().getEntity(target.gate()) == gate, "Temporary Gate identity changed before removal");
            gate.discard();
        });
        host.waitFor("navigation unavailable destination received", () -> clientState(GateNavigation.Status.UNAVAILABLE, true));
        host.action("navigation confirm removal is not a successful clear", () -> {
            check(!GateNavigation.canGuide(GateNavigationClient.current(), mc.level.dimension().location().toString()),
                    "A removed destination cannot retain a compass arrow"); attest("unavailable_not_cleared"); bounds();
        });
        capture("11-assignment-unavailable", true, false);
        host.action("navigation reopen original Hub for cancellation", () -> click("Open Hunter Hub"));
        host.waitFor("navigation original Hub ready for cancellation", () -> mc.screen instanceof HunterSocietyHubScreen);
        host.action("navigation submit actual native cancellation packet", () ->
                HunterSocietyNetwork.action("RAID_FINDER_CANCEL", "", 0L, "", "raids", 1, ""));
        host.serverAwait("navigation native cancellation committed", p -> {
            if (p.getPersistentData().hasUUID("hs_raid_finder_gate")) return false;
            check(!p.getPersistentData().hasUUID("hs_active_gate"), "Component must leave no entered raid");
            attest("native_cancel_packet"); return true;
        });
        host.waitFor("navigation client has no cancelled destination", () -> clientState(GateNavigation.Status.NONE, true));
        host.action("navigation close cancelled Hub", () -> {
            check(mc.screen instanceof HunterSocietyHubScreen, "Original Hub absent"); mc.screen.onClose();
            check(mc.screen == null, "Original Hub close did not restore the world after cancellation");
        });
        host.serverAction("navigation restore declared component inputs", this::restore);
        host.waitFor("navigation restored native inventory synchronized", () -> mc.player != null
                && ItemStack.matches(mc.player.getMainHandItem(), originalHand) && clientState(GateNavigation.Status.NONE, originalPreference));
        host.action("navigation finish supplemental rendered evidence", () -> {
            mc.options.guiScale().set(originalScale); mc.resizeDisplay();
            mc.player.setYRot(originalYaw); mc.player.setXRot(originalPitch);
            check(mc.options.guiScale().get() == originalScale, "Original GUI scale was not restored");
            attest("preference_and_scale_restored"); attest("client_target_retired");
            check(captures.keySet().equals(new java.util.LinkedHashSet<>(FRAMES)), "Navigation capture inventory differs");
            check(REQUIRED.stream().allMatch(key -> Boolean.TRUE.equals(attestations.get(key))), "Navigation evidence is incomplete");
            report("passed", null); finished = true;
            LogUtils.getLogger().info("HUNTERS_GATES_ALPHA1_GATE_NAVIGATION_CLIENT_PASSED: {} frames, controlled component only", captures.size());
        });
    }

    private boolean prepare(ServerPlayer p) {
        check(p.serverLevel().dimension().equals(Level.OVERWORLD) && p.gameMode.getGameModeForPlayer() == GameType.SURVIVAL && !p.hasPermissions(2),
                "Retain the baseline ordinary Survival player and dimension");
        var registration = SocietyServices.state(p.server).civic().registration(p.getUUID());
        var variables = variables(p);
        check(variables.Classes > 0 && variables.HunterRank > 0 && registration != null && registration.status() == CivicState.LicenseStatus.ACTIVE,
                "Baseline evaluation and Association registration must precede this component");
        check(!p.getPersistentData().hasUUID("hs_raid_finder_gate") && !p.getPersistentData().hasUUID("hs_active_gate"),
                "Do not replace an existing assignment or raid");
        var position = loadedFixtureSite(p);
        // Reopen readiness uses the existing step deadline; inspecting a site
        // must not request chunks or mutate any fixture input while it waits.
        if (position == null) return false;
        originalPreference = p.getData(GateNavigationService.HUD_ENABLED);
        check(originalPreference, "A fresh baseline player must retain the default enabled preference");
        playerId = p.getUUID(); originalPosition = p.position(); before = state(p);
        originalInventory = inventory(p); originalSlot = p.getInventory().selected; originalHand = p.getMainHandItem().copy();
        check(p.serverLevel().hasChunkAt(position) && p.serverLevel().isPositionEntityTicking(position),
                "Use an already loaded nearby fixture site without a chunk request");
        Alpha1NaturalJourneyObservation.recordFixtureInput(p,
                "Supplemental rendered navigation: temporarily supply one native Hunter Tablet in the original selected slot, then restore its exact original stack; not earned progression.");
        Alpha1NaturalJourneyObservation.recordFixtureInput(p,
                "Supplemental rendered navigation: create one temporary native Gate at " + position.toShortString()
                        + ", register it through native authorized packets, then remove it; not natural Gate generation or hunting.");
        gate = SololevelingModEntities.PORTAL_1.get().create(p.serverLevel());
        check(gate != null, "Pinned native Gate factory unavailable");
        gate.setPos(position.getX() + .5, position.getY(), position.getZ() + .5);
        gate.setNoGravity(true); if (gate instanceof Mob mob) mob.setNoAi(true);
        check(p.serverLevel().addFreshEntity(gate) && GuildGateHelper.findGate(p.serverLevel(), gate.getUUID()) == gate,
                "Declared native Gate must enter actual loaded UUID lookup");
        target = new GateNavigation.Target(gate.getUUID(), Level.OVERWORLD.location().toString(), position.getX(), position.getY(), position.getZ());
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(HunterSocietyItems.HUNTER_TABLET.get()));
        p.inventoryMenu.broadcastChanges();
        savedTabletInventory = inventory(p);
        inputs = List.of(
                Map.of("kind", "temporary_native_tablet", "item", BuiltInRegistries.ITEM.getKey(HunterSocietyItems.HUNTER_TABLET.get()).toString(),
                        "count", 1, "slot", originalSlot, "earned", false, "restoration_required", true),
                Map.of("kind", "temporary_native_gate", "entity", BuiltInRegistries.ENTITY_TYPE.getKey(gate.getType()).toString(),
                        "gate", target.gate().toString(), "position", position(target), "naturally_generated", false, "removal_required", true));
        return true;
    }

    private static BlockPos loadedFixtureSite(ServerPlayer p) {
        var origin = p.blockPosition();
        int inwardX = (origin.getX() & 15) < 8 ? 1 : -1;
        int inwardZ = (origin.getZ() & 15) < 8 ? 1 : -1;
        // At most four nearby candidates; the first stays in the player's own
        // chunk even when the reopened position is at a chunk boundary.
        for (int dx : new int[] { 8 * inwardX, -8 * inwardX }) {
            for (int dz : new int[] { 6 * inwardZ, -6 * inwardZ }) {
                var position = origin.offset(dx, 0, dz);
                if (p.serverLevel().getChunkSource().getChunkNow(position.getX() >> 4, position.getZ() >> 4) != null
                        && p.serverLevel().hasChunkAt(position) && p.serverLevel().isPositionEntityTicking(position)) return position;
            }
        }
        return null;
    }

    private boolean reopened(ServerPlayer p) {
        check(playerId.equals(p.getUUID()) && p.serverLevel().dimension().equals(Level.OVERWORLD)
                        && p.gameMode.getGameModeForPlayer() == GameType.SURVIVAL && !p.hasPermissions(2),
                "Supplemental reopen must retain the actual ordinary player/world");
        check(!p.getData(GateNavigationService.HUD_ENABLED), "Server-acknowledged hidden preference was not saved");
        check(!p.getPersistentData().hasUUID("hs_raid_finder_gate") && !p.getPersistentData().hasUUID("hs_active_gate"),
                "Native logout must cancel registration without reviving a raid");
        check(before.equals(state(p)) && savedTabletInventory.equals(inventory(p)),
                "Actual save/reopen changed the original native owners or temporary tablet inventory");
        var restoredGate = p.serverLevel().getEntity(target.gate());
        if (restoredGate == null) return false;
        check(restoredGate.getType() == SololevelingModEntities.PORTAL_1.get()
                        && restoredGate.blockPosition().getX() == target.x() && restoredGate.blockPosition().getY() == target.y()
                        && restoredGate.blockPosition().getZ() == target.z(), "Saved native Gate identity/location changed");
        gate = restoredGate; // Resolve the actual new world's entity; never reuse the closed world's instance.
        reopen = Map.of("native_registration_present", false, "server_enabled", false,
                "fresh_status", "NONE", "fresh_enabled", false, "gate_identity_retained", true,
                "inventory_components_retained", true, "player_identity_retained", true);
        attest("logout_cancels_registration"); return true;
    }

    private void restore(ServerPlayer p) {
        check(p.getInventory().selected == originalSlot && p.getMainHandItem().is(HunterSocietyItems.HUNTER_TABLET.get())
                        && p.getMainHandItem().getCount() == 1, "Temporary tablet slot changed unexpectedly");
        check(p.getData(GateNavigationService.HUD_ENABLED) == originalPreference, "Actual preference buttons must restore the original choice");
        check(gate.isRemoved() && p.serverLevel().getEntity(target.gate()) == null, "Temporary Gate remains after removal");
        check(!p.getPersistentData().hasUUID("hs_raid_finder_gate") && !p.getPersistentData().hasUUID("hs_active_gate"),
                "Native cancellation must finish before cleanup");
        p.setItemInHand(InteractionHand.MAIN_HAND, originalHand.copy()); p.inventoryMenu.broadcastChanges();
        var restoredInventory = inventory(p);
        check(originalInventory.equals(restoredInventory), "Every original inventory stack and component must be restored");
        restoredInventoryHash = digest(restoredInventory.toString().getBytes(StandardCharsets.UTF_8));
        after = state(p);
        check(before.equals(after) && p.position().distanceToSqr(originalPosition) <= .25,
                "Navigation cannot grant progression/money or move the player");
        attest("inventory_restored"); attest("progression_and_money_unchanged"); attest("temporary_gate_removed");
    }

    private void openTablet(String label) {
        host.action("navigation request authorized tablet " + label, () -> {
            check(mc.screen == null, "Tablet open must begin from the world"); HunterSocietyNetwork.requestTabletOpen();
        });
        host.waitFor("navigation authorized tablet ready " + label, () -> mc.screen instanceof HunterTabletScreen tablet
                && tablet.hasFramedAppGrid() && ready("My assignment"));
    }

    private void openAssignment() {
        host.action("navigation click My assignment", () -> click("My assignment"));
        host.waitFor("navigation actual assignment page ready", () -> mc.screen instanceof GateAssignmentScreen && GateNavigationClient.hasFreshView());
    }

    private void closeHub(String label) {
        host.action("navigation close original Hub " + label, () -> {
            check(mc.screen instanceof HunterSocietyHubScreen, "The original Hub must own its close action"); mc.screen.onClose();
            check(mc.screen == null, "Original Hub close did not restore the world");
        });
    }

    private void closeAssignment() {
        host.action("navigation Back restores original tablet", () -> { click("Back"); check(mc.screen instanceof HunterTabletScreen, "Back lost the tablet parent"); attest("back_navigation"); bounds(); });
        host.action("navigation close tablet to world", () -> {
            click("Close tablet");
            check(mc.screen == null && mc.player != null && mc.player.isAlive(), "Original tablet close did not restore the live world");
        });
    }

    private boolean clientState(GateNavigation.Status status, boolean enabled) {
        if (!GateNavigationClient.hasFreshView()) return false;
        var current = GateNavigationClient.current();
        if (current.status() != status || current.enabled() != enabled) return false;
        check(status == GateNavigation.Status.NONE ? current.target() == null : target.equals(current.target()),
                "Client must receive the exact native target through production packets");
        return true;
    }

    private void capture(String name, boolean gui, boolean hud) {
        host.action("navigation request frame " + name, () -> {
            capture = name; captureGui = gui; captureHud = hud; captureAfter = frames + 4; captureWorldAfter = worldFrames + 4;
        });
        host.waitFor("navigation saved frame " + name, () -> captures.containsKey(name));
    }

    private void frame(RenderFrameEvent.Post event) {
        frames++;
        if (!started || finished || capture == null || frames < captureAfter || mc.player == null || mc.level == null) return;
        if (captureGui ? mc.screen == null : mc.screen != null || worldFrames < captureWorldAfter) return;
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            check(image.getWidth() == 1280 && image.getHeight() == 720, "Original 1280x720 framebuffer must remain unchanged");
            check(GateNavigationClient.hasFreshView(), "Do not capture expired navigation state");
            if (captureGui) bounds();
            int scale = mc.options.guiScale().get();
            check(scale == 2 || scale == 3, "Only declared ordinary and compact scales are accepted");
            int guiWidth = mc.getWindow().getGuiScaledWidth();
            int hudX = guiWidth - Math.min(184, guiWidth - 254) - 8;
            int hudY = mc.getWindow().getGuiScaledHeight() / 3 + 8;
            int accent = 0;
            for (int y = hudY * scale; y < (hudY + 48) * scale; y++) for (int x = hudX * scale; x < (hudX + 2) * scale; x++) {
                int rgba = image.getPixelRGBA(x, y);
                if ((rgba & 0xffffff) == 0xe9d977) accent++;
            }
            int area = 96 * scale * scale;
            if (!captureGui) check(captureHud ? accent * 10 >= area * 9 : accent * 10 < area,
                    "Actual framebuffer disagrees with compass visibility: " + capture + " pixels=" + accent);
            var colors = new HashSet<Integer>();
            for (int y = 0; y < image.getHeight(); y += 11) for (int x = 0; x < image.getWidth(); x += 11) colors.add(image.getPixelRGBA(x, y));
            check(colors.size() > 32, "Navigation framebuffer lacks actual rendered detail");
            Files.createDirectories(output); Path file = output.resolve(capture + ".png"); image.writeToFile(file);
            var row = new LinkedHashMap<String, Object>();
            row.put("filename", file.getFileName().toString()); row.put("sha256", digest(Files.readAllBytes(file)));
            row.put("width", image.getWidth()); row.put("height", image.getHeight()); row.put("sampled_colors", colors.size());
            row.put("gui_scale", scale); row.put("gui_width", mc.getWindow().getGuiScaledWidth()); row.put("gui_height", mc.getWindow().getGuiScaledHeight());
            row.put("screen", mc.screen == null ? "native_world" : mc.screen.getClass().getName());
            row.put("native_tab", mc.screen instanceof HunterSocietyHubScreen hub ? hub.currentTab() : "");
            row.put("native_hub_mode", mc.screen instanceof HunterSocietyHubScreen ? nativeSnapshot().getString("hubMode") : "");
            row.put("home_supported", mc.screen instanceof HunterSocietyHubScreen hub && hub.currentTab().equals("overview") && newHomeSupported());
            row.put("render_frame", frames); row.put("world_frame", worldFrames);
            row.put("hud_expected", captureHud); row.put("hud_accent_pixels", accent); row.put("hud_accent_area", area);
            var current = GateNavigationClient.current();
            row.put("status", current.status().name()); row.put("enabled", current.enabled());
            row.put("target", current.target() == null ? Map.of() : target(current.target()));
            row.put("viewer_dimension", mc.level.dimension().location().toString());
            row.put("player_position", List.of(mc.player.getX(), mc.player.getY(), mc.player.getZ()));
            row.put("player_yaw", mc.player.getYRot()); row.put("widgets_in_bounds", captureGui);
            captures.put(capture, Map.copyOf(row)); capture = null; report("running", null);
        } catch (Throwable error) {
            report("failed", error.toString()); finished = true; failHost.accept(error);
        }
    }

    private AbstractWidget widget(String label) {
        if (mc.screen == null) return null;
        return widgets(mc.screen.children()).stream().filter(w -> w.visible && w.getMessage().getString().equals(label)).findFirst().orElse(null);
    }
    private boolean ready(String label) { var widget = widget(label); return widget != null && widget.active; }
    private void click(String label) {
        var widget = widget(label); check(widget != null && widget.active, "Missing actual native control: " + label);
        Screen screen = mc.screen; double x = widget.getX() + widget.getWidth() / 2d, y = widget.getY() + widget.getHeight() / 2d;
        check(screen.mouseClicked(x, y, 0), "Native control did not handle its real hit target: " + label); screen.mouseReleased(x, y, 0);
    }
    private void bounds() {
        check(mc.screen != null && !mc.screen.isPauseScreen(), "Navigation must remain a non-pausing game screen");
        for (var widget : widgets(mc.screen.children())) if (widget.visible)
            check(widget.getX() >= 0 && widget.getY() >= 0 && widget.getRight() <= mc.screen.width && widget.getBottom() <= mc.screen.height,
                    "Navigation widget is outside the actual viewport: " + widget.getMessage().getString());
        if (mc.screen instanceof HunterSocietyHubScreen hub && hub.currentTab().equals("overview") && newHomeSupported()) {
            int x = nativeInt("contentX") + 10, y = nativeInt("contentY") + 10, width = nativeInt("contentW") - 20;
            int bottom = nativeInt("panelY") + nativeInt("panelH") - 38, button = (width - 36) / 3;
            for (int i = 0; i < 3; i++) nativeBounds(x + 10 + i * (button + 8), y + 86, button, 20);
            int leftWidth = (width - 10) / 2, lower = y + 126;
            nativeBounds(x, y, width, 116); nativeBounds(x, lower, leftWidth, bottom - lower);
            nativeBounds(x + leftWidth + 10, lower, width - leftWidth - 10, bottom - lower);
        }
    }

    private boolean nativeReady() {
        return mc.screen instanceof HunterSocietyHubScreen && !((Boolean) nativeField("loading"))
                && nativeSnapshot().contains("view", 10) && ((String) nativeField("modalMode")).isEmpty()
                && ((Boolean) nativeField("introSkipped") || System.currentTimeMillis() - ((Long) nativeField("openedAtMs")) >= 1100L);
    }
    private boolean nativeTab(String tab) {
        return nativeReady() && ((HunterSocietyHubScreen) mc.screen).currentTab().equals(tab);
    }
    private CompoundTag nativeSnapshot() { return (CompoundTag) nativeField("snapshot"); }
    private int nativeInt(String name) { return (Integer) nativeField(name); }
    private Object nativeField(String name) {
        check(mc.screen instanceof HunterSocietyHubScreen, "Pinned native Hub must be current for read-only observation");
        try {
            var field = HunterSocietyHubScreen.class.getDeclaredField(name);
            check(field.trySetAccessible(), "Cannot observe pinned native Hub field: " + name);
            return field.get(mc.screen);
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot observe pinned native Hub field: " + name, error); }
    }
    private boolean newHomeSupported() {
        int y = nativeInt("contentY") + 10, bottom = nativeInt("panelY") + nativeInt("panelH") - 38;
        return NativeHunterHomePanel.supports(mc.screen, nativeSnapshot(), nativeInt("contentW") - 20, bottom - y);
    }
    private void chooseRanker() {
        check(nativeReady(), "Original native intro/choice must be ready");
        String role = nativeSnapshot().getString("hubMode");
        check(role.equals("CHOICE") || role.equals("RANKER"), "Do not overwrite another native career role");
        if (role.equals("CHOICE")) {
            check(((HunterSocietyHubScreen) mc.screen).currentTab().equals("path"), "Original career choice did not expose its native path view");
            int x = nativeInt("contentX") + 10, y = nativeInt("contentY") + 10;
            int cardWidth = Math.max(110, (nativeInt("contentW") - 30) / 2);
            int cardHeight = Math.max(138, Math.min(220, nativeInt("panelY") + nativeInt("panelH") - 18 - y));
            clickNative(x + cardWidth + 24, y + cardHeight - 30, cardWidth - 28, 20);
        }
        careerChoice = Map.of("before", role, "after", "RANKER", "method", role.equals("CHOICE")
                ? "original BECOME A RANKER button" : "existing native Ranker role retained");
    }
    private void clickHome(int index) {
        check(nativeTab("overview") && newHomeSupported() && GateNavigationClient.current().status() == GateNavigation.Status.NONE,
                "Home continuation requires actual bound Ranker/NONE presentation");
        int width = nativeInt("contentW") - 20, button = (width - 36) / 3;
        clickNative(nativeInt("contentX") + 20 + index * (button + 8), nativeInt("contentY") + 96, button, 20);
    }
    private void nativeBounds(int x, int y, int width, int height) {
        float scale = (Float) nativeField("uiScale");
        check(scale > 0 && width > 0 && height > 0 && x * scale >= 0 && y * scale >= 0
                        && (x + width) * scale <= mc.screen.width + .01 && (y + height) * scale <= mc.screen.height + .01,
                "Native Home/control bounds escaped the real scaled viewport");
    }
    private void clickNative(int x, int y, int width, int height) {
        nativeBounds(x, y, width, height);
        float scale = (Float) nativeField("uiScale");
        Screen screen = mc.screen; double mouseX = (x + width / 2d) * scale, mouseY = (y + height / 2d) * scale;
        check(screen.mouseClicked(mouseX, mouseY, 0), "Original native hit target did not handle its click");
        screen.mouseReleased(mouseX, mouseY, 0);
    }
    private static List<AbstractWidget> widgets(List<? extends GuiEventListener> children) {
        var result = new ArrayList<AbstractWidget>();
        for (var child : children) { if (child instanceof AbstractWidget widget) result.add(widget); if (child instanceof ContainerEventHandler container) result.addAll(widgets(container.children())); }
        return result;
    }
    private void attest(String key) { attestations.put(key, true); }
    private static List<Integer> position(GateNavigation.Target target) { return List.of(target.x(), target.y(), target.z()); }
    private static Map<String, Object> target(GateNavigation.Target target) { return Map.of("gate", target.gate().toString(), "dimension", target.dimension(), "position", position(target)); }
    private static SololevelingModVariables.PlayerVariables variables(ServerPlayer p) { return p.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null).orElseThrow(); }
    private static Map<String, Object> state(ServerPlayer p) {
        var v = variables(p);
        return Map.of("native_class", (int) v.Classes, "native_rank", (int) v.HunterRank, "level", v.Level, "xp", v.Xp,
                "private_gold", v.golds, "public_credits", WorldCredits.balance(p), "system", v.Player, "job", v.JOB);
    }
    private static List<Tag> inventory(ServerPlayer p) {
        var result = new ArrayList<Tag>();
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            var stack = p.getInventory().getItem(i); result.add(stack.isEmpty() ? new CompoundTag() : stack.save(p.registryAccess()).copy());
        }
        return List.copyOf(result);
    }
    private static String digest(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
    private void report(String status, String error) {
        if (!started) return;
        try {
            var result = new LinkedHashMap<String, Object>();
            result.put("schema", 1); result.put("kind", "alpha1_gate_navigation_rendered_v1"); result.put("status", status);
            result.put("source_commit", source); result.put("run_id", run); result.put("recorded_at", Instant.now().toString());
            result.put("natural_progression", "not_claimed"); result.put("human_visual_acceptance", "pending");
            result.put("scope", "Controlled tablet and native Gate after original twelve baseline frames; original Ranker choice, authorized Home/routes and registration/cancel packets, assignment controls, real HUD pixels and genuine save/reopen of hidden preference with cancelled registration. No native Find Team journey, combat, clear or natural-survival claim.");
            result.put("player", playerId == null ? "" : playerId.toString()); result.put("gate", target == null ? Map.of() : target(target));
            result.put("fixture_inputs", inputs); result.put("before", before); result.put("after", after);
            result.put("native_career_choice", careerChoice); result.put("reopen", reopen);
            result.put("inventory_before_sha256", digest(originalInventory.toString().getBytes(StandardCharsets.UTF_8)));
            result.put("inventory_after_sha256", restoredInventoryHash);
            result.put("required_attestations", REQUIRED); result.put("attestations", Map.copyOf(attestations));
            result.put("required_frames", FRAMES); result.put("screenshots", Map.copyOf(captures));
            if (error != null) result.put("error", error);
            Files.createDirectories(output); Files.writeString(output.resolve("result.json"), new GsonBuilder().setPrettyPrinting().create().toJson(result));
        } catch (Exception failure) { throw new IllegalStateException("Cannot retain supplemental navigation evidence", failure); }
    }
    private static void check(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }
}
