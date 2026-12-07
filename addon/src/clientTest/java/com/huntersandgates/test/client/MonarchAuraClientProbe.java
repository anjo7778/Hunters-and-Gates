package com.huntersandgates.test.client;

import com.huntersandgates.families.sans.JudgmentNativeAccess;
import com.huntersandgates.families.sans.JudgmentTrialProgress;
import com.huntersandgates.families.sans.JudgmentTrialStore;
import com.huntersandgates.families.sans.JudgmentVesselClaim;
import com.huntersandgates.families.sans.clienttest.mixin.JudgmentStoreClientTestAccess;
import com.huntersandgates.integration.auras.MonarchAuraBridge;
import com.huntersandgates.integration.auras.SlrAuraPins;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.integration.NativeContributedVesselClaims;
import com.huntersandgates.monarch.MonarchRules;
import com.huntersandgates.monarch.MonarchVessels;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.progression.MasteryEvidence;
import com.huntersandgates.progression.PowerMasteryCatalog;
import com.huntersandgates.progression.PowerProgression;
import net.minecraft.resources.ResourceLocation;
import com.huntersandgates.power.PowerProfiles;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Collections;
import java.util.HexFormat;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.solocraft.api.HunterMana;
import net.solocraft.api.hunter.HunterClassRegistry;
import net.solocraft.api.vessel.Vessel;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.init.SololevelingModGameRules;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.JobChangeQuestManager;
import net.solocraft.util.VesselClaimSavedData;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/** Disposable rendered fixture. The native Job Change owner performs the claim;
 * its prerequisite certificate is explicitly synthetic, never earned evidence.
 * Nothing here is included in the production addon. */
public final class MonarchAuraClientProbe {
    public static final String FIXTURE_SCOPE = "prepared native Fighter, level and Sans ownership; synthetic Job Change certificate; actual guarded native Soul Warden selection; not earned progression";
    public static final String AUTOMATIC_REFRESH_SCOPE = "active registered Soul Warden: native RED to AUTO config change without explicit resync, reload event or new key input";
    private record Target(String id, String label, String family, String palette) {
        boolean original() { return id.equals("huntersgates:soul_warden"); }
        static Target select(String key) {
            return switch (key) {
                case "soul_warden" -> new Target("huntersgates:soul_warden", "Soul Warden", "sans", "BLUE");
                case "iron_body" -> new Target("huntersgates:iron_body", "Iron Body", "super_strength", "WHITE");
                case "plague" -> new Target("huntersgates:plague", "Plague", "poison", "BLOOD");
                case "creation" -> new Target("huntersgates:creation", "Creation", "creation", "YELLOW");
                case "void" -> new Target("huntersgates:void", "Void", "dimensional_manipulation", "PURPLE");
                default -> throw new IllegalArgumentException("Unknown disposable Monarch Aura target: " + key);
            };
        }
    }
    private final Target target = Target.select(System.getProperty("huntersgates.slrMonarchAuraTarget", "soul_warden"));
    private PowerPolicy originalPolicy, preparedPolicy;
    private boolean policyRestored;
    String targetLabel() { return target.label(); }
    boolean supplemental() { return !target.original(); }
    private String fixtureScope() {
        return target.original() ? FIXTURE_SCOPE : "prepared native Fighter, level 100+, " + target.family()
                + " ownership and supplied mastery history; synthetic native Job Change eligibility; actual guarded native "
                + target.label() + " selection; not earned progression";
    }
    private String refreshScope() {
        return target.original() ? AUTOMATIC_REFRESH_SCOPE : "active registered " + target.label()
                + ": native RED to AUTO config change without explicit resync, reload event or new key input";
    }
    String fixtureDescription() {
        return target.original()
                ? "isolated native Soul Warden claim and Aura render/save-rejoin; synthetic native eligibility and trial certificate, actual guarded Job Change selection, restored afterward; not an earned-unlock playthrough or full client acceptance"
                : "isolated native " + target.label() + " claim and Aura render/save-rejoin; supplied mastery history and synthetic native eligibility, actual guarded Job Change selection; disposable policy restored; not an earned-unlock playthrough or full client acceptance";
    }
    private Vessel registered() {
        var result = VesselRegistry.byId(ResourceLocation.parse(target.id())).orElseThrow();
        require(!result.hasLegacyJobId() && result.kind() == Vessel.Kind.MONARCH
                        && (target.original() ? result == JudgmentNativeAccess.definition() : MonarchVessels.contributed(target.id())),
                "Expected exact registered contributed Monarch definition: " + target.id());
        return result;
    }
    private boolean readyToClaim(ServerPlayer player) {
        return target.original() ? JudgmentVesselClaim.ready(player) : MonarchVessels.ready(player, target.id());
    }
    private static final String HUNTER_AURA = "net.slraura.client.aura.HunterAuraClient";
    private static final String TRACKER = "net.slraura.server.AuraTracker";
    private static final String CONFIG = "net.slraura.config.AuraConfig";
    private static final List<String> STAGES = List.of("auto_before", "manual_red", "auto_restored", "auto_rejoined");
    private static final List<String> PALETTES = List.of("BLUE", "PURPLE", "RED", "WHITE", "YELLOW", "BLOOD", "CRIMSON");
    private static final Map<String,Integer> FRAME_WISPS = new LinkedHashMap<>();
    private static final Map<String,Integer> FRAME_SMOKE = new LinkedHashMap<>();
    private static final Set<Object> FRAME_SEEN_WISPS = Collections.newSetFromMap(new IdentityHashMap<>());
    private static UUID frameOwner;
    private static float frameSmokeMinAlpha = Float.POSITIVE_INFINITY;
    private static Throwable drawObservationFailure;
    private static Field wispOwner, wispPalette, smokeOwner, smokeAlpha;

    private final Minecraft mc;
    private final Map<String,Object> observations = new LinkedHashMap<>();
    private final Map<String,String> serverPalettes = new LinkedHashMap<>();
    private KeyMapping key;
    private CameraType originalCamera;
    private Object originalColor, originalSmoke;
    private CompoundTag originalVariables, originalPersistent, originalProgression, originalClaims, originalRules;
    private CompoundTag claimedClaims;
    private String originalFamily, originalTrial;
    private boolean hadFamily, hadProgression, hadTrial, serverRestored, clientRestored;
    private UUID owner;
    private Map<String,Object> claimedProgression;
    private float originalHealth, originalMaxHealth, originalMaxStamina, originalStamina;
    private double originalMaximumMana;
    private String currentStage;

    MonarchAuraClientProbe(Minecraft mc) { this.mc = mc; }

    static boolean requested() { return Boolean.getBoolean("huntersgates.slrMonarchAuraOnly"); }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }

    private static Object invoke(String owner, String method, Class<?>[] arguments, Object... values) {
        try { return Class.forName(owner).getMethod(method, arguments).invoke(null, values); }
        catch (ReflectiveOperationException error) { throw new IllegalStateException("Native Aura observation unavailable: " + owner + "." + method, error); }
    }

    private static SololevelingModVariables.PlayerVariables vars(ServerPlayer player) {
        return player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null).orElseThrow();
    }

    private static String name(Object value) {
        require(value instanceof Enum<?>, "Expected original native Aura enum");
        return ((Enum<?>) value).name();
    }

    private static Object nativePalette(String value) {
        try {
            Object[] constants = Class.forName(MonarchAuraBridge.PALETTE_CLASS).getEnumConstants();
            return Arrays.stream(constants).filter(v -> name(v).equals(value)).findFirst().orElseThrow();
        } catch (ClassNotFoundException error) { throw new IllegalStateException(error); }
    }

    @SuppressWarnings("unchecked")
    private static ModConfigSpec.ConfigValue<Object> config(String field) {
        try { return (ModConfigSpec.ConfigValue<Object>) Class.forName(CONFIG).getField(field).get(null); }
        catch (ReflectiveOperationException error) { throw new IllegalStateException("Native Aura config unavailable", error); }
    }

    private static void setConfig(String field, String value) {
        var option = config(field);
        Object current = option.get();
        require(current instanceof Enum<?>, "Unexpected native Aura config type");
        Object selected = Arrays.stream(((Enum<?>) current).getDeclaringClass().getEnumConstants())
                .filter(v -> name(v).equals(value)).findFirst().orElseThrow();
        option.set(selected);
    }

    private static Object lookup(Entity entity) {
        return invoke(SlrAuraPins.TARGET, "palette", new Class<?>[]{Entity.class}, entity);
    }

    private static CompoundTag claims(ServerPlayer player) {
        return VesselClaimSavedData.get(player.serverLevel()).save(new CompoundTag(), player.registryAccess()).copy();
    }

    /** Ordinary prepared native hunter, established before the temporary claim snapshot. */
    void prepareBaseline(ServerPlayer player) {
        require(requested() && player.server.isSameThread() && player.level().dimension().equals(Level.OVERWORLD)
                && !player.isCreative() && !player.isSpectator() && player.isAlive(), "Expected disposable survival Overworld hunter");
        require(VesselRegistry.of(player).isEmpty() && vars(player).JOB == 0
                && JobChangeQuestManager.activeAttemptId(player) == null, "Focused Aura fixture requires no native job or active attempt");
        require(HunterClassRegistry.assign(player, HunterClassRegistry.FIGHTER), "Native Fighter fixture setup failed");
        var state = vars(player);
        state.Level = Math.max(target.original() ? 40 : 100, player.level().getGameRules().getInt(SololevelingModGameRules.SOLO_LEVELING_JOB_CHANGE_LEVEL));
        state.prevLevel = state.Level;
        state.Player = false;
        state.combatmode = false;
        if (supplemental()) {
            originalPolicy = PowerPolicyServer.policy(player.server);
            preparedPolicy = originalPolicy.withMonarchs(new MonarchRules(MonarchRules.Mode.UNIQUE, false, 0));
            var applied = PowerPolicyServer.update(player.server, PowerPolicyServer.revision(player.server), preparedPolicy);
            require(applied.status().equals("applied") && PowerPolicyServer.policy(player.server).equals(preparedPolicy),
                    "Disposable active Monarch policy must be applied by its original owner");
        }
        PowerProfiles.assignForTest(player, PowerFamily.fromId(target.family()).orElseThrow());
        if (supplemental()) prepareMasteryHistory(player);
        PowerProfiles.ensureAwakening(player);
        var combat = EpicFightCapabilities.getServerPlayerPatch(player);
        require(combat != null, "Actual Epic Fight player owner is required");
        combat.toEpicFightMode(true);
        state.syncPlayerVariables(player);
        observations.put("fixture_scope", fixtureScope());
        observations.put("earned_progression_playthrough", false);
        observations.put("unregistered_monarchs_qualified", false);
        observations.put("automatic_identity_death_or_respawn_refresh_qualified", false);
    }

    /** Supply authored milestone observations using the same bounded production
     * progression route as the native selection fixture, not an earned playthrough. */
    private void prepareMasteryHistory(ServerPlayer player) {
        var challenges = PowerMasteryCatalog.challenges(target.family());
        long tick = 100;
        for (var challenge : challenges) {
            if (challenge.unlocks().ordinal() > PowerMastery.MASTER.ordinal()) continue;
            for (int outcome = 0; outcome < challenge.outcomes(); outcome++) {
                tick += Math.max(1, challenge.minimumInterval());
                require(PowerProgression.observe(player, target.family(), challenges, new MasteryEvidence(
                        UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), challenge.abilities().iterator().next(),
                        challenge.kinds().iterator().next(), tick, 10, true, false, false, challenge.tactics())),
                        "Supplied fixture history must satisfy each authored mastery challenge: " + target.family());
            }
        }
        require(PowerProgression.earned(player, target.family()) == PowerMastery.MASTER,
                "Supplemental fixture requires the actual Master certificate");
        observations.put("synthetic_mastery_history_setup", true);
        observations.put("supplemental_family", target.family());
        observations.put("disposable_monarch_policy", "UNIQUE");
    }

    void snapshot(ServerPlayer player) {
        require(originalVariables == null && requested(), "Monarch Aura snapshot reused");
        var state = vars(player);
        require(VesselRegistry.of(player).isEmpty() && state.JOB == 0 && !state.Player
                && state.vesselIdentity.isBlank() && JobChangeQuestManager.activeAttemptId(player) == null,
                "Expected ordinary, unclaimed native eligibility baseline");
        owner = player.getUUID();
        originalVariables = state.serializeNBT(player.registryAccess()).copy();
        originalPersistent = player.getPersistentData().copy();
        originalClaims = claims(player);
        originalRules = player.level().getGameRules().createTag();
        hadFamily = player.hasData(PowerProfiles.FAMILY);
        originalFamily = hadFamily ? player.getData(PowerProfiles.FAMILY) : null;
        hadProgression = player.hasData(PowerProfiles.PROGRESSION);
        originalProgression = hadProgression ? player.getData(PowerProfiles.PROGRESSION).copy() : null;
        var trial = JudgmentStoreClientTestAccess.state().get();
        hadTrial = player.hasData(trial);
        originalTrial = hadTrial ? player.getData(trial) : null;
        originalHealth = player.getHealth();
        originalMaxHealth = player.getMaxHealth();
        originalMaximumMana = HunterMana.maximum(player);
        var combat = EpicFightCapabilities.getServerPlayerPatch(player);
        originalMaxStamina = combat.getMaxStamina();
        originalStamina = combat.getStamina();
        require(!MonarchAuraBridge.mappedIdentity(player).isPresent(), "An ordinary family alone must not claim a native Monarch palette");
        observations.put("prepared_level", state.Level);
        observations.put("ordinary_family_does_not_supply_vessel", true);
    }

    KeyMapping mapping() {
        if (key == null) {
            var keys = Arrays.stream(mc.options.keyMappings).filter(k -> k.getName().equals("key.sololeveling.ability_4")).toList();
            require(keys.size() == 1 && !keys.getFirst().isUnbound(), "Expected exact registered native Aura key");
            key = keys.getFirst();
        }
        return key;
    }

    void prepareClient() {
        require(originalVariables != null && mc.player != null && mc.screen == null && !visible(), "Native Aura client fixture not ready");
        mapping();
        originalCamera = mc.options.getCameraType();
        originalColor = config("FORCE_COLOR").get();
        originalSmoke = config("SMOKE_COLOR").get();
        observations.put("original_force_color", name(originalColor));
        observations.put("original_smoke_color", name(originalSmoke));
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        setConfig("FORCE_COLOR", "AUTO");
        setConfig("SMOKE_COLOR", "MATCH_AURA");
        require(name(lookup(mc.player)).equals("BLUE") && SlrAuraPins.supported(), "Exact installed native palette injection is required");
        observations.put("native_key", key.getName());
        observations.put("archive_pins", proveArchives());
        observations.put("injection_installed", true);
    }

    private static Map<String,Object> proveArchives() {
        var result = new LinkedHashMap<String,Object>();
        for (String id : List.of("slr_aura", "sololeveling")) {
            var mod = ModList.get().getModContainerById(id).orElseThrow().getModInfo();
            var file = mod.getOwningFile().getFile().getFilePath();
            String version = mod.getVersion().toString();
            require(SlrAuraPins.reviewed(id, version, file), "Unreviewed loaded native Aura provider: " + id);
            try {
                var digest = MessageDigest.getInstance("SHA-256");
                try (var input = Files.newInputStream(file)) {
                    byte[] buffer = new byte[65536]; int count;
                    while ((count = input.read(buffer)) != -1) digest.update(buffer, 0, count);
                }
                result.put(id, Map.of("filename", file.getFileName().toString(), "version", version,
                        "size", Files.size(file), "sha256", HexFormat.of().formatHex(digest.digest())));
            } catch (Exception error) { throw new IllegalStateException("Cannot retain exact loaded native provider", error); }
        }
        return result;
    }

    void prepareEligibility(ServerPlayer player) {
        require(owner.equals(player.getUUID()) && !serverRestored && originalVariables != null
                && JobChangeQuestManager.activeAttemptId(player) == null, "Unexpected native selection fixture owner");
        var state = vars(player);
        require(VesselRegistry.of(player).isEmpty() && state.JOB == 0, "Native vessel assignment must remain vacant");
        state.Player = true;
        state.jobtimer = JobChangeQuestManager.STATE_SELECTION;
        state.jobadvpoint = JobChangeQuestManager.requiredPoints(player);
        if (target.original()) {
            player.setData(JudgmentStoreClientTestAccess.state().get(), new JudgmentTrialProgress(player.getUUID(),
                    JudgmentTrialProgress.Trial.JOB_CHANGE.bit(), null, null, 0).encode());
        }
        state.syncPlayerVariables(player);
        require((!target.original() || JudgmentTrialStore.canRequestNativeJob(player)) && readyToClaim(player),
                "Disclosed synthetic eligibility does not satisfy the original native selection guard");
        if (target.original()) observations.put("synthetic_certificate_setup", true);
        else {
            require(!VesselRegistry.assign(player, registered()) && VesselRegistry.of(player).isEmpty()
                            && !NativeContributedVesselClaims.ownsCanonicalClaim(player),
                    "Direct native assignment must not bypass guarded selection");
            observations.put("synthetic_native_job_selection_setup", true);
            observations.put("direct_assignment_rejected", true);
        }
    }

    void claimNative(ServerPlayer player) {
        require(readyToClaim(player), "Actual native Monarch guard is not ready: " + target.id());
        var registered = registered();
        JobChangeQuestManager.selectVessel(player, Vessel.Kind.MONARCH.legacyType(), target.id());
        require(VesselRegistry.of(player).orElse(null) == registered && JobChangeQuestManager.isFinished(player)
                && !JobChangeQuestManager.isSelectionPending(player), "Original native Job Change owner did not perform and finish the guarded claim");
        require(MonarchAuraBridge.mappedIdentity(player).orElse("").equals(target.id())
                && MonarchAuraBridge.paletteName(player).orElse("").equals(target.palette()), "Canonical native Monarch mapping is absent");
        require(name(lookup(player)).equals(target.palette()) && SlrAuraPins.supported(), "Actual transformed native lookup rejected the registered claim");
        require(MonarchAuraBridge.overridePalette(player, nativePalette("RED")) == nativePalette(target.palette()),
                "Canonical override branch must not be confused with upstream's ordinary fallback");
        if (supplemental()) require(NativeContributedVesselClaims.ownsCanonicalClaim(player),
                "The original native selection must own its exact registered claim");
        claimedProgression = progression(player);
        claimedClaims = claims(player);
        observations.put("native_claim_owner", "net.solocraft.util.JobChangeQuestManager.selectVessel");
        observations.put("native_claim_performed", true);
        observations.put("canonical_override_control", true);
    }

    boolean clientClaimReady() {
        if (mc.player == null || !owner.equals(mc.player.getUUID())) return false;
        var vessel = VesselRegistry.of(mc.player);
        return vessel.isPresent() && vessel.get() == registered()
                && vessel.get().kind() == Vessel.Kind.MONARCH && target.id().equals(MonarchAuraBridge.mappedIdentity(mc.player).orElse(""))
                && name(lookup(mc.player)).equals(target.palette()) && SlrAuraPins.supported();
    }

    void settleClaimed(ServerPlayer player) {
        require(owner.equals(player.getUUID()) && VesselRegistry.of(player).orElse(null) == registered()
                && claimedClaims.equals(claims(player)) && JobChangeQuestManager.isFinished(player),
                "Actual native claim changed while its ordinary owner ticks settled");
        claimedProgression = progression(player);
        observations.put("native_claim_settled_before_aura_input", true);
    }

    boolean visible() {
        return mc.player != null && Boolean.TRUE.equals(invoke(HUNTER_AURA, "isAuraVisible", new Class<?>[]{Player.class}, mc.player));
    }

    void selectConfig(String color, String smoke) {
        require(clientClaimReady() && visible(), "Native configuration change requires the active, registered claimed owner");
        setConfig("FORCE_COLOR", color);
        setConfig("SMOKE_COLOR", smoke);
        // This is the original native configuration-reload callback's resync method.
        // Its original payload and server tracker remain the only Aura state owners.
        invoke(HUNTER_AURA, "resyncOwnColor", new Class<?>[0]);
    }

    /** ConfigValue.set changes only the original owner's in-memory value. It
     * does not save, emit a reload event, toggle the key or send an Aura payload.
     * The production observer must carry this effective color to the server. */
    void selectAutomaticConfig() {
        require(clientClaimReady() && visible() && !mapping().isDown() && observations.containsKey("manual_red")
                && "RED".equals(serverPalettes.get("manual_red")) && "RED".equals(activeServerPalette(owner))
                && name(config("FORCE_COLOR").get()).equals("RED") && name(config("SMOKE_COLOR").get()).equals("WHITE"),
                "Automatic refresh requires a released native key and an actual active RED server owner");
        observations.put("automatic_refresh_scope", refreshScope());
        observations.put("automatic_config_prior_server_palette", "RED");
        setConfig("FORCE_COLOR", "AUTO");
        setConfig("SMOKE_COLOR", "MATCH_AURA");
        observations.put("automatic_config_change_without_explicit_resync", true);
        observations.put("automatic_config_change_without_new_key_or_reload_event", true);
    }

    void prepareStage(String stage) {
        require(STAGES.contains(stage) && !observations.containsKey(stage) && clientClaimReady() && visible(), "Invalid native Monarch Aura stage");
        require(STAGES.indexOf(stage) == observations.keySet().stream().filter(STAGES::contains).count(), "Native Monarch stages must remain ordered");
        currentStage = stage;
        serverPalettes.remove(stage);
    }

    private String expectedPalette(String stage) { return stage.equals("manual_red") ? "RED" : target.palette(); }
    private String expectedSmoke(String stage) { return stage.equals("manual_red") ? "WHITE" : target.palette(); }

    boolean serverPalette(ServerPlayer player, String stage) {
        require(stage.equals(currentStage) && owner.equals(player.getUUID()), "Wrong native Aura observation owner/stage");
        String palette = activeServerPalette(player.getUUID());
        if (stage.equals("auto_restored")) {
            require(Boolean.TRUE.equals(observations.get("automatic_config_change_without_explicit_resync"))
                    && Boolean.TRUE.equals(observations.get("automatic_config_change_without_new_key_or_reload_event"))
                    && palette != null, "The silent native config transition must retain an active server Aura");
        }
        if (!expectedPalette(stage).equals(palette)) return false;
        serverPalettes.put(stage, palette);
        if (stage.equals("auto_restored")) observations.put("automatic_effective_config_refresh_observed", true);
        return true;
    }

    /** Exact pinned AuraTracker.get reads its ConcurrentHashMap and returns an
     * immutable State, permitting a fresh read before the silent client change. */
    private static String activeServerPalette(UUID owner) {
        Object state = invoke(TRACKER, "get", new Class<?>[]{UUID.class}, owner);
        if (state == null) return null;
        try {
            boolean on = (Boolean) state.getClass().getMethod("on").invoke(state);
            int palette = ((Number) state.getClass().getMethod("palette").invoke(state)).intValue();
            return on && palette >= 0 && palette < PALETTES.size() ? PALETTES.get(palette) : null;
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Original native Aura tracker state unreadable", error); }
    }

    boolean serverInactive(ServerPlayer player) {
        require(owner.equals(player.getUUID()), "Wrong native Aura tracker owner");
        return invoke(TRACKER, "get", new Class<?>[]{UUID.class}, player.getUUID()) == null;
    }

    boolean stageReady(String stage) {
        if (drawObservationFailure != null) throw new IllegalStateException("Actual native Aura draw observation failed", drawObservationFailure);
        if (!stage.equals(currentStage) || !clientClaimReady() || !visible() || mc.screen != null || mc.getOverlay() != null
                || mc.options.getCameraType().isFirstPerson() || !owner.equals(frameOwner)) return false;
        String palette = expectedPalette(stage), smoke = expectedSmoke(stage);
        var combat = EpicFightCapabilities.getLocalPlayerPatch(mc.player);
        return combat != null && !combat.isVanillaMode() && !mapping().isDown() && palette.equals(serverPalettes.get(stage))
                && palette.equals(name(invoke(HUNTER_AURA, "palette", new Class<?>[]{Player.class}, mc.player)))
                && smoke.equals(name(invoke(HUNTER_AURA, "smokePalette", new Class<?>[]{Player.class}, mc.player)))
                && name(config("FORCE_COLOR").get()).equals(stage.equals("manual_red") ? "RED" : "AUTO")
                && name(config("SMOKE_COLOR").get()).equals(stage.equals("manual_red") ? "WHITE" : "MATCH_AURA")
                && FRAME_WISPS.size() == 1 && FRAME_WISPS.getOrDefault(palette, 0) > 0
                && FRAME_SMOKE.size() == 1 && FRAME_SMOKE.getOrDefault(smoke, 0) > 0;
    }

    void observe(String stage) { observations.put(stage, stageEvidence(stage)); }

    private Map<String,Object> stageEvidence(String stage) {
        require(stageReady(stage), "Native owner, synchronization or actual donor draw missing: " + stage);
        var result = new LinkedHashMap<String,Object>();
        result.put("stage", stage);
        result.put("player_uuid", owner.toString());
        result.put("native_vessel_id", target.id());
        result.put("native_vessel_kind", "MONARCH");
        result.put("registered_object", true);
        result.put("palette", expectedPalette(stage));
        result.put("smoke_palette", expectedSmoke(stage));
        result.put("force_color", name(config("FORCE_COLOR").get()));
        result.put("smoke_color", name(config("SMOKE_COLOR").get()));
        result.put("server_palette", serverPalettes.get(stage));
        result.put("server_received", true);
        result.put("gameplay_focus", true);
        result.put("third_person", true);
        result.put("epic_fight_mode", true);
        result.put("frame_owner_uuid", frameOwner.toString());
        result.put("frame_wisp_draws", FRAME_WISPS.getOrDefault(expectedPalette(stage), 0));
        result.put("frame_smoke_draws", FRAME_SMOKE.getOrDefault(expectedSmoke(stage), 0));
        result.put("frame_smoke_min_alpha", frameSmokeMinAlpha);
        result.put("wisp_renderer", "net.slraura.client.aura.HunterAuraFlameRenderer.drawRibbon:submitted_vertex");
        result.put("smoke_renderer", "net.slraura.client.particle.BlueSmokeParticle.render");
        return Map.copyOf(result);
    }

    Map<String,Object> captureEvidence(String stage) {
        require(observations.containsKey(stage), "Native Aura capture lacks preceding stage observation");
        return stageEvidence(stage);
    }

    private static Map<String,Object> progression(ServerPlayer player) {
        var state = vars(player);
        var result = new LinkedHashMap<String,Object>();
        result.put("level", state.Level); result.put("system", state.Player);
        result.put("job", state.JOB); result.put("vessel_type", state.vesselType); result.put("vessel_identity", state.vesselIdentity);
        result.put("skills", state.abilities); result.put("job_skills", state.JobSkills); result.put("class", state.hunterClassId);
        result.put("job_timer", state.jobtimer); result.put("job_points", state.jobadvpoint);
        result.put("unlocked_quests", state.unlocked_quests); result.put("finished_quests", state.finished_quests);
        result.put("combat_mode", state.combatmode);
        result.put("family", player.hasData(PowerProfiles.FAMILY) ? player.getData(PowerProfiles.FAMILY) : "<absent>");
        result.put("progression", player.hasData(PowerProfiles.PROGRESSION) ? player.getData(PowerProfiles.PROGRESSION).copy() : "<absent>");
        var trial = JudgmentStoreClientTestAccess.state().get();
        result.put("trial", player.hasData(trial) ? player.getData(trial) : "<absent>");
        return Map.copyOf(result);
    }

    /** Diagnostic serialization only; equality below still uses the original values and registered object. */
    private static void describeDifference(Map<String,Object> differences, String path, Object expected, Object actual) {
        if (Objects.equals(expected, actual)) return;
        if (expected instanceof CompoundTag expectedTag && actual instanceof CompoundTag actualTag) {
            var keys = new TreeSet<>(expectedTag.getAllKeys());
            keys.addAll(actualTag.getAllKeys());
            for (String key : keys) describeDifference(differences, path + "." + key, expectedTag.get(key), actualTag.get(key));
            return;
        }
        differences.put(path, Map.of(
                "expected", expected == null ? "<absent>" : expected.toString(),
                "actual", actual == null ? "<absent>" : actual.toString(),
                "expected_type", expected == null ? "<absent>" : expected.getClass().getName(),
                "actual_type", actual == null ? "<absent>" : actual.getClass().getName()));
    }

    private static Map<String,Object> describeVessel(Vessel vessel) {
        return vessel == null ? Map.of("present", false) : Map.of(
                "present", true, "id", vessel.id().toString(), "kind", vessel.kind().name(),
                "class", vessel.getClass().getName());
    }

    void verifyAuraUnchanged(ServerPlayer player) {
        var actualProgression = progression(player);
        var actualClaims = claims(player);
        var actualVessel = VesselRegistry.of(player).orElse(null);
        var expectedVessel = registered();
        boolean unchanged = claimedProgression != null && claimedProgression.equals(actualProgression) && claimedClaims.equals(actualClaims)
                && actualVessel == expectedVessel;
        Map<String,Object> failure = new LinkedHashMap<>();
        if (!unchanged) {
            var differences = new LinkedHashMap<String,Object>();
            if (claimedProgression == null) describeDifference(differences, "progression", null, actualProgression);
            else {
                var keys = new TreeSet<>(claimedProgression.keySet());
                keys.addAll(actualProgression.keySet());
                for (String key : keys) describeDifference(differences, "progression." + key, claimedProgression.get(key), actualProgression.get(key));
            }
            describeDifference(differences, "claim_ledger", claimedClaims, actualClaims);
            failure.put("player_uuid", player.getUUID().toString());
            failure.put("changed_fields", differences);
            failure.put("expected_native_vessel", describeVessel(expectedVessel));
            failure.put("actual_native_vessel", describeVessel(actualVessel));
            failure.put("registered_object_identity_matches", actualVessel == expectedVessel);
            observations.put("unchanged_invariant_failure", failure);
        }
        require(unchanged, "Aura input/configuration changed native ownership, qualification, skills or claim ledger"
                + (unchanged ? "" : ": " + failure));
        require(Double.isFinite(HunterMana.current(player)) && HunterMana.current(player) >= 0
                && HunterMana.current(player) <= HunterMana.maximum(player) && player.getHealth() > 0 && player.getHealth() <= player.getMaxHealth(),
                "Native resources left their actual owner bounds");
        observations.put("claimed_progression_preserved", true);
        observations.put("natural_resource_and_clock_ticks_retained", true);
    }

    void beforeSave(ServerPlayer player) {
        verifyAuraUnchanged(player);
        require(serverInactive(player), "Save must follow native server Aura deactivation");
        observations.put("saved_player_uuid", owner.toString());
        observations.put("native_server_aura_cleared_before_save", true);
    }

    void afterRejoin(ServerPlayer player) {
        require(owner.equals(player.getUUID()) && owner.toString().equals(observations.get("saved_player_uuid")), "Saved native owner UUID changed");
        verifyAuraUnchanged(player);
        require(serverInactive(player), "Native logout/rejoin must not fabricate a new active Aura");
        if (supplemental()) {
            require(preparedPolicy.equals(PowerPolicyServer.policy(player.server))
                            && NativeContributedVesselClaims.ownsCanonicalClaim(player),
                    "Actual saved-world reload must preserve the prepared policy and canonical claim");
            observations.put("supplemental_policy_and_claim_survived_rejoin", true);
        }
        observations.put("actual_saved_world_reopened", true);
        observations.put("native_claim_survived_rejoin", true);
    }

    void restore(ServerPlayer player) {
        if (originalVariables == null || serverRestored) return;
        require(owner.equals(player.getUUID()) && serverInactive(player), "Native Aura must be inactive before claim-fixture restoration");
        require(JobChangeQuestManager.activeAttemptId(player) == null, "Fixture unexpectedly created a native dungeon attempt");
        VesselClaimSavedData.get(player.serverLevel()).release(owner);
        require(originalClaims.equals(claims(player)), "Releasing only the fixture UUID did not restore the complete native claim ledger");
        if (hadFamily) player.setData(PowerProfiles.FAMILY, originalFamily); else player.removeData(PowerProfiles.FAMILY);
        if (hadProgression) player.setData(PowerProfiles.PROGRESSION, originalProgression.copy()); else player.removeData(PowerProfiles.PROGRESSION);
        var trial = JudgmentStoreClientTestAccess.state().get();
        if (hadTrial) player.setData(trial, originalTrial); else player.removeData(trial);
        var persistent = player.getPersistentData();
        for (String name : List.copyOf(persistent.getAllKeys())) persistent.remove(name);
        persistent.merge(originalPersistent.copy());
        vars(player).deserializeNBT(player.registryAccess(), originalVariables.copy());
        player.setHealth(Math.min(originalHealth, player.getMaxHealth()));
        EpicFightCapabilities.getServerPlayerPatch(player).setStamina(originalStamina);
        require(originalVariables.equals(vars(player).serializeNBT(player.registryAccess()))
                && originalPersistent.equals(player.getPersistentData()) && originalRules.equals(player.level().getGameRules().createTag())
                && player.hasData(PowerProfiles.FAMILY) == hadFamily && (!hadFamily || originalFamily.equals(player.getData(PowerProfiles.FAMILY)))
                && player.hasData(PowerProfiles.PROGRESSION) == hadProgression && (!hadProgression || originalProgression.equals(player.getData(PowerProfiles.PROGRESSION)))
                && player.hasData(trial) == hadTrial && (!hadTrial || originalTrial.equals(player.getData(trial)))
                && VesselRegistry.of(player).isEmpty() && MonarchAuraBridge.mappedIdentity(player).isEmpty(),
                "Native variables, persistent data, registered attachments or rules were not exactly restored");
        vars(player).syncPlayerVariables(player);
        serverRestored = true;
        observations.put("native_server_aura_cleared_after_rejoin", Boolean.TRUE.equals(observations.get("actual_saved_world_reopened")));
        observations.put("complete_native_variables_restored", true);
        observations.put("complete_native_claim_ledger_restored", true);
        observations.put("fixture_attachments_and_persistent_data_restored", true);
        observations.put("native_gamerules_unchanged", true);
        observations.put("fixture_state_restored", true);
    }

    boolean clientRestored() {
        if (!serverRestored || mc.player == null || !owner.equals(mc.player.getUUID()) || visible()) return false;
        var state = mc.player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null).orElse(null);
        var combat = EpicFightCapabilities.getLocalPlayerPatch(mc.player);
        boolean restored = state != null && !state.Player && state.JOB == 0 && state.vesselIdentity.isBlank()
                && VesselRegistry.of(mc.player).isEmpty() && MonarchAuraBridge.mappedIdentity(mc.player).isEmpty()
                && name(lookup(mc.player)).equals("BLUE") && Math.abs(mc.player.getMaxHealth() - originalMaxHealth) < .01
                && combat != null && Math.abs(combat.getMaxStamina() - originalMaxStamina) < .01
                && Double.isFinite(state.Mana) && Math.abs(state.Mana - originalMaximumMana) < .01;
        if (restored) {
            observations.put("ordinary_fallback_restored", true);
            observations.put("native_derived_maxima_restored", true);
        }
        return restored;
    }

    void restorePolicy(ServerPlayer player) {
        restorePolicy(player.server);
    }

    private void restorePolicy(net.minecraft.server.MinecraftServer server) {
        if (!supplemental() || originalPolicy == null || policyRestored) return;
        require(preparedPolicy.equals(PowerPolicyServer.policy(server)), "Unexpected change to disposable Monarch policy");
        var applied = PowerPolicyServer.update(server, PowerPolicyServer.revision(server), originalPolicy);
        require(applied.status().equals("applied") && originalPolicy.equals(PowerPolicyServer.policy(server)),
                "Original disposable world policy value was not restored");
        policyRestored = true;
        observations.put("supplemental_policy_value_restored", true);
    }

    void restoreClient() {
        if (key != null) key.setDown(false);
        if (originalColor != null) config("FORCE_COLOR").set(originalColor);
        if (originalSmoke != null) config("SMOKE_COLOR").set(originalSmoke);
        if (originalCamera != null) mc.options.setCameraType(originalCamera);
        if (originalColor != null && originalSmoke != null && originalCamera != null) {
            require(config("FORCE_COLOR").get() == originalColor && config("SMOKE_COLOR").get() == originalSmoke
                    && mc.options.getCameraType() == originalCamera, "Original native Aura config/camera was not restored");
            clientRestored = true;
            observations.put("original_native_config_and_camera_restored", true);
        }
    }

    /** Bounded failure cleanup, never a replacement for the failed native/frame verifier. */
    void failureCleanup(Throwable primary) {
        if (!requested()) return;
        try { restoreClient(); } catch (Throwable error) { primary.addSuppressed(error); }
        var server = mc.getSingleplayerServer();
        if (server == null || (originalVariables == null || serverRestored) && (!supplemental() || originalPolicy == null || policyRestored)) return;
        try {
            server.submit(() -> {
                if (originalVariables != null && !serverRestored) {
                    var player = server.getPlayerList().getPlayer(owner);
                    require(player != null, "Failed fixture's original native owner is unavailable for cleanup");
                    if (!serverInactive(player)) invoke(TRACKER, "toggleFromClient", new Class<?>[]{Player.class, boolean.class, byte.class}, player, false, (byte)-1);
                    restore(player);
                }
                restorePolicy(server);
            }).get(5, TimeUnit.SECONDS);
        } catch (Throwable error) { primary.addSuppressed(error); }
    }

    Map<String,Object> evidence() {
        var result = new LinkedHashMap<>(observations);
        result.put("schema", 1);
        result.put("target_native_vessels", List.of(target.id()));
        result.put("original_client_state_restored", clientRestored);
        return result;
    }

    public static void beginFrame() {
        FRAME_WISPS.clear(); FRAME_SMOKE.clear(); FRAME_SEEN_WISPS.clear(); frameOwner = null;
        frameSmokeMinAlpha = Float.POSITIVE_INFINITY;
    }

    public static void observeNativeWisp(Object wisp) {
        if (!requested() || !FRAME_SEEN_WISPS.add(wisp)) return;
        try {
            if (wispOwner == null) {
                wispOwner = wisp.getClass().getDeclaredField("owner"); wispOwner.setAccessible(true);
                wispPalette = wisp.getClass().getDeclaredField("palette"); wispPalette.setAccessible(true);
            }
            var mc = Minecraft.getInstance(); Object owner = wispOwner.get(wisp);
            if (mc.player != null && mc.player.getUUID().equals(owner) && !mc.options.getCameraType().isFirstPerson()) {
                frameOwner = mc.player.getUUID();
                FRAME_WISPS.merge(name(wispPalette.get(wisp)), 1, Integer::sum);
            }
        } catch (Throwable error) { drawObservationFailure = error; }
    }

    public static void observeNativeSmoke(Object particle, int palette) {
        if (!requested()) return;
        try {
            if (smokeOwner == null) {
                smokeOwner = particle.getClass().getDeclaredField("followId"); smokeOwner.setAccessible(true);
                smokeAlpha = Particle.class.getDeclaredField("alpha");
                require(smokeAlpha.getType() == float.class, "Original native particle opacity field changed");
                smokeAlpha.setAccessible(true);
            }
            float alpha = smokeAlpha.getFloat(particle);
            if (!Float.isFinite(alpha) || alpha <= .01F) return;
            var mc = Minecraft.getInstance(); Object owner = smokeOwner.get(particle);
            if (mc.player != null && mc.player.getUUID().equals(owner) && !mc.options.getCameraType().isFirstPerson()) {
                require(palette >= 0 && palette < PALETTES.size(), "Original native smoke palette was invalid");
                frameOwner = mc.player.getUUID();
                FRAME_SMOKE.merge(PALETTES.get(palette), 1, Integer::sum);
                frameSmokeMinAlpha = Math.min(frameSmokeMinAlpha, alpha);
            }
        } catch (Throwable error) { drawObservationFailure = error; }
    }
}
