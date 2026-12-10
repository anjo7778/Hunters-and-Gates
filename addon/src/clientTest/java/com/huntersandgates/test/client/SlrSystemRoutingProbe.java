package com.huntersandgates.test.client;

import com.huntersandgates.client.appearance.SlsSkillIconBridge;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.PowerProfiles;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.client.gui.system.SystemPanelScreen;
import net.solocraft.network.SololevelingModVariables;

/** Test-only, actual native key/event/renderer path in a disposable saved world. */
public final class SlrSystemRoutingProbe {
    private static final String MANAGER = "com.nexs.sls.client.hud.SystemHudManager";
    private static final String STATUS = "com.nexs.sls.client.hud.StatusWindow";
    private static final String AUTHORITY = "fr.saruki.slrdungeons.progress.SystemAuthority";
    private static final String NETWORK = "fr.saruki.slrdungeons.network.ModNetwork";
    private static final String CLIENT_STATE = "fr.saruki.slrdungeons.network.ClientSystemState";
    private static final String DUNGEON_SCREEN = "fr.saruki.slrdungeons.client.SystemScreen";
    private static final String ORDINARY_SCREEN = "net.solocraft.client.gui.EquippedAbilitiesScreen";
    private static final String AUTHORITY_TAG = "slrdungeons_system_authority";
    private static int statusDraws;
    private static Object renderedStatusWindow;
    private static int frameStatusDraws;
    private static Object frameStatusWindow;
    private final Minecraft mc;
    private final Map<String, Object> observations = new LinkedHashMap<>();
    private Map<String, Object> original;
    private boolean originalSystem, originalAuthority, hadAuthorityTag, restored;
    private KeyMapping key;

    SlrSystemRoutingProbe(Minecraft mc) { this.mc = mc; }
    static boolean requested() { return Boolean.getBoolean("huntersgates.slrSystemRoutingOnly"); }
    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
    private static Object invoke(String owner, String method, Class<?>[] parameters, Object... args) {
        try { return Class.forName(owner).getMethod(method, parameters).invoke(null, args); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(owner + "." + method, e); }
    }
    private static Object manager(String method, Class<?>[] parameters, Object... args) {
        Object manager = invoke(MANAGER, "get", new Class<?>[0]);
        try { return manager.getClass().getMethod(method, parameters).invoke(manager, args); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException("Native SLS " + method, e); }
    }
    private static SololevelingModVariables.PlayerVariables vars(ServerPlayer player) {
        return player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null).orElseThrow();
    }
    private static boolean authority(Player player) {
        return Boolean.TRUE.equals(invoke(AUTHORITY, "held", new Class<?>[]{Player.class}, player));
    }
    boolean clientAuthority() {
        return Boolean.TRUE.equals(invoke(CLIENT_STATE, "held", new Class<?>[0]));
    }
    private static Map<String, Object> progression(ServerPlayer player) {
        var v = vars(player);
        return Map.of("level", v.Level, "job", Objects.toString(v.JOB),
                "skills", Objects.toString(v.abilities), "vessel", Objects.toString(VesselRegistry.of(player)),
                "class", NativeHunterAccess.hunterClass(player).toString(),
                "rank", NativeHunterAccess.rank(player), "family", player.getData(PowerProfiles.FAMILY));
    }
    void snapshot(ServerPlayer player) {
        require(original == null, "System routing fixture reused");
        original = progression(player);
        originalSystem = vars(player).Player;
        originalAuthority = authority(player);
        hadAuthorityTag = player.getPersistentData().getCompound("PlayerPersisted").contains(AUTHORITY_TAG);
        require(!originalSystem && !originalAuthority, "Expected fresh disposable native System state");
    }
    void prepareClient() {
        require(original != null && SlsSkillIconBridge.isSupported(), "Exact inspected SLS is required");
        key();
        close();
        observations.put("native_key", key.getName());
        observations.put("fixture_scope", "test-only System flag and native Dungeon authority grant; no earned-unlock claim");
    }
    KeyMapping key() {
        if (key == null) {
            var matches = Arrays.stream(mc.options.keyMappings)
                    .filter(k -> k.getName().equals("key.sololeveling.open_panel")).toList();
            require(matches.size() == 1 && !matches.getFirst().isUnbound(), "Exact native System panel key unavailable");
            key = matches.getFirst();
        }
        return key;
    }
    boolean access(boolean expected) {
        return mc.player != null && NativeHunterAccess.isSystemPlayer(mc.player) == expected;
    }
    void ordinaryEvent() {
        require(access(false) && !clientAuthority(), "Ordinary hunter fixture is not synchronized");
        var panel = new SystemPanelScreen();
        var event = new ScreenEvent.Opening(null, panel);
        NeoForge.EVENT_BUS.post(event);
        require(!event.isCanceled() && event.getNewScreen() == panel, "Ordinary native panel route was intercepted");
        require(closed(), "Ordinary hunter acquired an SLS window");
        observations.put(restored ? "restored_ordinary_event_unchanged" : "ordinary_event_unchanged", true);
    }
    void ordinaryKeyObserved() {
        require(access(false) && closed(), "Ordinary native panel key granted System access or SLS window");
        require(mc.screen != null && mc.screen.getClass().getName().equals(ORDINARY_SCREEN),
                "Ordinary native panel key did not retain its actual SLR screen");
        observations.put("ordinary_key_screen", mc.screen.getClass().getName());
        mc.screen.onClose();
    }
    void grantSystemFixture(ServerPlayer player) {
        require(original != null && !vars(player).Player, "Unexpected native System fixture state");
        vars(player).Player = true; // Disposable route fixture only; restore before completion.
        vars(player).syncPlayerVariables(player);
    }
    void grantAuthorityFixture(ServerPlayer player) {
        require(vars(player).Player && !authority(player), "Unexpected native authority fixture state");
        invoke(AUTHORITY, "grant", new Class<?>[]{ServerPlayer.class}, player);
        require(authority(player), "Native authority grant refused; do not bypass its original gamerule");
        require(original.equals(progression(player)), "Native authority fixture changed unrelated progression");
    }
    boolean cinematicFinished() {
        try {
            var field = Class.forName("fr.saruki.slrdungeons.client.cinematic.ClientCinematics").getDeclaredField("current");
            field.setAccessible(true); // Read-only observation of the native scene, no timing/state writes.
            return field.get(null) == null;
        } catch (ReflectiveOperationException e) { throw new IllegalStateException("Native cinematic observation unavailable", e); }
    }
    void beginKey() {
        require(access(true) && mc.screen == null && closed(), "Native status input requires ordinary gameplay focus");
        statusDraws = 0;
        renderedStatusWindow = null;
    }
    boolean ready() {
        try {
            return access(true) && mc.screen == null && statusDraws > 0
                    && Integer.valueOf(1).equals(manager("getOpenWindowCount", new Class<?>[0]))
                    && renderedStatusWindow != null
                    && manager("findOpenWindow", new Class<?>[]{Class.class}, Class.forName(STATUS)) == renderedStatusWindow
                    && Boolean.TRUE.equals(manager("shouldRender", new Class<?>[0]))
                    && mc.player.containerMenu == mc.player.inventoryMenu;
        } catch (ClassNotFoundException e) { throw new IllegalStateException(e); }
    }
    void observe(String stage) {
        require(!observations.containsKey(stage), "Native status stage observed more than once: " + stage);
        observations.put(stage, frameState(stage));
    }
    private Map<String, Object> frameState(String stage) {
        require(java.util.Set.of("before_architect", "after_architect", "reopened", "after_rejoin").contains(stage),
                "Unknown native status stage: " + stage);
        require(ready(), "Native key did not render exactly one status window: " + stage);
        require(clientAuthority() == !stage.equals("before_architect"), "Wrong native authority state: " + stage);
        return Map.of("stage", stage, "window", STATUS, "windows", 1, "render_calls", statusDraws,
                "dungeon_authority", clientAuthority(), "gameplay_focus", true);
    }
    Map<String, Object> captureEvidence(String stage) {
        require(observations.containsKey(stage), "Native status capture lacks the preceding key observation: " + stage);
        require(captureReady(), "Native status renderer did not draw the actual capture frame: " + stage);
        var result = new LinkedHashMap<>(frameState(stage));
        result.put("frame_render_calls", frameStatusDraws);
        return Map.copyOf(result);
    }
    boolean captureReady() {
        return ready() && frameStatusDraws > 0 && frameStatusWindow == renderedStatusWindow;
    }
    void unchanged(ServerPlayer player) {
        require(original.equals(progression(player)), "System routing changed native level, class, rank, skills, vessel or family");
    }
    void close() {
        if (key != null) key.setDown(false);
        manager("close", new Class<?>[0]);
        manager("closeAllWindows", new Class<?>[0]);
        if (mc.screen != null) mc.screen.onClose();
    }
    boolean closed() { return Integer.valueOf(0).equals(manager("getOpenWindowCount", new Class<?>[0])); }
    void unrelatedScreen() {
        require(access(true) && clientAuthority() && closed(), "Post-Architect screen fixture not ready");
        try {
            Screen screen = (Screen) Class.forName(DUNGEON_SCREEN).getConstructor().newInstance();
            var event = new ScreenEvent.Opening(null, screen);
            NeoForge.EVENT_BUS.post(event);
            require(!event.isCanceled() && event.getNewScreen() == screen, "Explicit Dungeon Expansion screen was changed");
            require(closed(), "Explicit Dungeon Expansion screen queued SLS instead");
            observations.put("explicit_dungeon_screen_unchanged", true);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    void beforeSave(ServerPlayer player) {
        unchanged(player);
        require(vars(player).Player && authority(player), "Saved fixture lacks native System state");
        observations.put("saved_player_uuid", player.getUUID().toString());
    }
    void afterRejoin(ServerPlayer player) {
        unchanged(player);
        require(player.getUUID().toString().equals(observations.get("saved_player_uuid"))
                && vars(player).Player && authority(player), "Native saved authority/player identity did not survive rejoin");
        observations.put("actual_saved_world_reopened", true);
    }
    void restore(ServerPlayer player) {
        if (original == null || restored) return;
        require(!originalAuthority, "Fresh disposable authority expectation changed");
        invoke(AUTHORITY, "revoke", new Class<?>[]{ServerPlayer.class}, player);
        if (!hadAuthorityTag) player.getPersistentData().getCompound("PlayerPersisted").remove(AUTHORITY_TAG);
        vars(player).Player = originalSystem;
        vars(player).syncPlayerVariables(player);
        invoke(NETWORK, "sendSystemTo", new Class<?>[]{ServerPlayer.class}, player);
        unchanged(player);
        require(authority(player) == originalAuthority && vars(player).Player == originalSystem
                && player.getPersistentData().getCompound("PlayerPersisted").contains(AUTHORITY_TAG) == hadAuthorityTag,
                "Native authority fixture was not restored");
        restored = true;
        observations.put("native_progression_preserved", true);
        observations.put("fixture_state_restored", true);
    }
    public static void beginFrame() {
        frameStatusDraws = 0;
        frameStatusWindow = null;
    }
    public static void observeStatusRender(Object window) {
        if ((requested() || UncappedProgressionHudProbe.active()) && window != null && STATUS.equals(window.getClass().getName())) {
            renderedStatusWindow = window;
            frameStatusWindow = window;
            if (statusDraws < Integer.MAX_VALUE) statusDraws++;
            if (frameStatusDraws < Integer.MAX_VALUE) frameStatusDraws++;
        }
    }
    Map<String, Object> evidence() { return Map.copyOf(observations); }
}
