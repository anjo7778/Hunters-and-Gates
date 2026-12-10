package com.huntersandgates.test.client;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.network.SololevelingModVariables;

/** Optional rendered fixture only. Uses native key input, never grants a vessel or writes aura state. */
final class SlrAuraClientProbe {
    private final Minecraft mc;
    private CameraType originalCamera;
    private KeyMapping key;
    private Map<String, Object> before;
    private boolean on, off, unchanged;
    private String palette = "";

    SlrAuraClientProbe(Minecraft mc) { this.mc = mc; }

    static boolean requested() {
        return System.getProperty("huntersgates.slrAddonRuntimeProof", "").contains("slr_aura=");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }

    KeyMapping mapping() {
        if (key != null) return key;
        // Exact registered ID from the retained original client control
        // inventory (run 47695665922, artifact 16007057013). The native
        // translation is "Quick Skill: Aura"; the ID has no "aura" substring.
        // Follow the actual mapping, including any user-selected key code.
        var matches = Arrays.stream(mc.options.keyMappings)
                .filter(mapping -> mapping.getName().equals("key.sololeveling.ability_4"))
                .toList();
        require(matches.size() == 1, "Expected one registered SLR Quick Skill: Aura, found " + matches.size());
        key = matches.getFirst();
        require(!key.isUnbound(), "Native aura mapping is unbound in disposable fixture");
        return key;
    }

    private Object invoke(String method) {
        require(requested() && ModList.get().isLoaded("slr_aura") && mc.player != null,
                "Exact Auras fixture is not active");
        try {
            return Class.forName("net.slraura.client.aura.HunterAuraClient")
                    .getMethod(method, Player.class).invoke(null, mc.player);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Reviewed native Auras method unavailable: " + method, e);
        }
    }

    boolean visible() { return Boolean.TRUE.equals(invoke("isAuraVisible")); }

    private static Map<String, Object> progression(ServerPlayer player) {
        var state = player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null).orElseThrow();
        // Natural recovery and time-dependent resources must keep ticking.
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("level", state.Level);
        result.put("system", state.Player);
        result.put("job", state.JOB);
        result.put("skills", Objects.toString(state.abilities));
        result.put("vessel", VesselRegistry.of(player));
        result.put("combat_mode", state.combatmode);
        return result;
    }

    void snapshot(ServerPlayer player) { before = progression(player); }

    void prepare() {
        require(mc.screen == null && before != null, "Aura fixture not ready");
        mapping();
        originalCamera = mc.options.getCameraType();
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        require(!visible(), "Fresh native aura should be inactive before input");
    }

    void observeOn() {
        require(visible(), "Native aura did not activate");
        Object observed = invoke("palette");
        require(observed instanceof Enum<?>, "Expected actual upstream aura palette");
        palette = ((Enum<?>) observed).name();
        on = true;
    }

    void observeOff() {
        require(on && !visible(), "Native aura did not deactivate");
        off = true;
    }

    void restoreCamera() {
        if (key != null) key.setDown(false);
        if (originalCamera != null) {
            mc.options.setCameraType(originalCamera);
            originalCamera = null;
        }
    }

    void verifyUnchanged(ServerPlayer player) {
        require(on && off && before.equals(progression(player)),
                "Native aura input changed vessel, level, skills, System or combat-mode custody");
        unchanged = true;
    }

    Map<String, Object> evidence() {
        return Map.of("native_key", key == null ? "" : key.getName(), "palette", palette,
                "active_observed", on, "inactive_observed", off, "progression_unchanged", unchanged,
                "scope", "native-key-and-client-visibility-only");
    }
}
