package com.huntersandgates.test.client;

import com.google.gson.GsonBuilder;
import com.huntersandgates.currency.CreditsLedger;
import com.huntersandgates.currency.WorldCreditsSavedData;
import com.huntersandgates.currency.WorldCurrencyConfig;
import com.huntersandgates.currency.compat.LightmanCredits;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.navigation.GateNavigationService;
import com.huntersandgates.release.Alpha1Profile;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.CommandEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.CartenonProgressSavedData;
import net.solocraft.util.GateCompletionTokens;
import net.solocraft.util.JobChangeQuestManager;

/** Optional read-only witness in the Alpha 1 client test source set only.
 * It never starts quests, changes actors/worlds, awards resources, completes a
 * milestone, or certifies that a changed balance was earned. It records native
 * state and actual lifecycle events for an independently reviewed survival run.
 * A state observation is not proof of the causal action that produced it. */
@EventBusSubscriber(modid = "huntersgates_client_test", value = Dist.CLIENT)
public final class Alpha1NaturalJourneyObservation {
    private static final Map<String, Trace> TRACES = new LinkedHashMap<>();
    private static final int MAX_EVENTS = 4_000;
    private static final int MAX_PAYOUT_RECEIPTS_PER_SAMPLE = 32;
    private static final int MAX_OBSERVED_GATE_IDS = 64;
    private static final SavedData.Factory<WorldCreditsSavedData> EXISTING_CREDITS =
            new SavedData.Factory<>(WorldCreditsSavedData::unreadableFile, WorldCreditsSavedData::load, null);
    private static final String CARTENON_OWNER = "sololeveling_cartenon_progress";
    private static final SavedData.Factory<CartenonProgressSavedData> EXISTING_CARTENON = cartenonFactory();
    private Alpha1NaturalJourneyObservation() {}

    private static boolean enabled() {
        return Boolean.getBoolean("huntersgates.alpha1NaturalObservation")
                || Boolean.getBoolean("huntersgates.alpha1Client");
    }

    private static boolean eligible(ServerPlayer player) {
        return enabled() && Alpha1Profile.enabled() && !player.server.isDedicatedServer();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !eligible(player)) return;
        String key = key(player);
        var trace = TRACES.computeIfAbsent(key, ignored -> new Trace(player));
        trace.sessions++;
        trace.server = player.server;
        trace.event(player, "native_player_login", Map.of("session", trace.sessions));
        trace.sample(player, true);
        trace.write();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !eligible(player)
                || player.tickCount % 20 != 0) return;
        var trace = TRACES.get(key(player));
        if (trace != null) trace.sample(player, false);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var trace = TRACES.get(key(player));
        if (trace == null) return;
        trace.sample(player, true);
        trace.event(player, "native_player_logout", Map.of("session", trace.sessions));
        trace.write();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var trace = TRACES.get(key(player));
        if (trace == null) return;
        trace.event(player, "native_player_respawn", Map.of());
        trace.sample(player, true);
        trace.write();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var trace = TRACES.get(key(player));
        if (trace == null) return;
        trace.event(player, "native_player_changed_dimension", Map.of(
                "from", event.getFrom().location().toString(), "to", event.getTo().location().toString()));
        trace.sample(player, true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void death(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            var trace = TRACES.get(key(player));
            if (trace != null) {
                trace.event(player, "native_player_death", Map.of("damage_type", event.getSource().getMsgId()));
                trace.write();
            }
        } else if (event.getSource().getEntity() instanceof ServerPlayer player) {
            var trace = TRACES.get(key(player));
            if (trace != null) {
                trace.event(player, "native_attributed_entity_death", Map.of(
                        "entity", event.getEntity().getType().toShortString(), "entity_uuid", event.getEntity().getUUID().toString(),
                        "damage_type", event.getSource().getMsgId(),
                        "limit", "Death attribution alone does not prove normal damage, gate completion or earned rewards"));
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void command(CommandEvent event) {
        if (!enabled()) return;
        var source = event.getParseResults().getContext().getSource();
        var server = source.getServer();
        String command = event.getParseResults().getReader().getString().strip();
        String token = command.split("\\s+", 2)[0];
        String root = token.matches("[A-Za-z0-9_.:/-]{1,96}") ? token : "<unparsed>";
        for (var trace : TRACES.values()) if (trace.server == server) {
            // Root only: do not collect names, chat text, arguments or arbitrary commands.
            if (trace.commandRoots.size() < 128) trace.commandRoots.add(root);
            else trace.commandRoots.add("<further_roots_omitted>");
            trace.append(Map.of("kind", "command_observed", "root", root,
                    "canceled", event.isCanceled(), "limit", "Observed command requires review; execution success is not inferred"));
            trace.write();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void stop(ServerStoppingEvent event) {
        for (var trace : TRACES.values()) if (trace.server == event.getServer()) {
            trace.append(Map.of("kind", "native_server_stopping", "session", trace.sessions));
            trace.write();
        }
    }

    /** An automated component must disclose its supplied setup before applying it.
     * This annotates only the evidence. It does not apply or authorize that setup. */
    public static void recordFixtureInput(ServerPlayer player, String description) {
        var trace = TRACES.get(key(player));
        if (trace == null) throw new IllegalStateException("No active Alpha 1 natural-state observation for this player");
        if (description == null || description.isBlank()) throw new IllegalArgumentException("A concrete fixture input must be named");
        String bounded = description.length() > 400 ? description.substring(0, 400) : description;
        trace.fixtureInputs.add(bounded);
        trace.event(player, "declared_component_fixture_input", Map.of("description", bounded));
        trace.write();
    }

    private static String key(ServerPlayer player) {
        return player.server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize() + ":" + player.getUUID();
    }

    private static Map<String, Object> state(ServerPlayer player, Set<UUID> observedGates) {
        var nativeState = player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null)
                .orElseThrow(() -> new IllegalStateException("Actual SLR capability missing during the survival observation"));
        var evaluation = player.getPersistentData().getCompound("PlayerPersisted").getCompound("slr_evaluation");
        var cartenon = EXISTING_CARTENON == null ? null
                : player.server.overworld().getDataStorage().get(EXISTING_CARTENON, CARTENON_OWNER);
        var attempt = JobChangeQuestManager.activeAttemptId(player);
        var result = new LinkedHashMap<String, Object>();
        result.put("game_mode", player.gameMode.getGameModeForPlayer().getName());
        result.put("native_class", NativeHunterAccess.hunterClass(player).toString());
        result.put("native_rank", nativeState.HunterRank);
        result.put("initial_evaluation_complete", evaluation.getBoolean("InitialComplete"));
        result.put("initial_rewards_applied", evaluation.getBoolean("RewardsApplied"));
        result.put("native_system", nativeState.Player);
        result.put("native_level", nativeState.Level);
        result.put("native_xp", nativeState.Xp);
        result.put("native_gold", nativeState.golds);
        result.put("public_currency", publicCurrency(player));
        result.put("native_job", nativeState.JOB);
        result.put("native_vessel", VesselRegistry.of(player).map(vessel -> vessel.id().toString()).orElse(""));
        result.put("native_dungeoning", NativeHunterAccess.isInDungeon(player));
        result.put("native_dungeon_instance", player.getPersistentData().getString("slr_dungeon_instance"));
        result.put("native_gate_journey", gateJourney(player, observedGates));
        result.put("cartenon_observation", EXISTING_CARTENON == null ? "native_factory_unavailable"
                : cartenon == null ? "no_readable_saved_owner" : "existing_saved_owner");
        if (cartenon != null) {
            result.put("cartenon_resolved", cartenon.isResolved(player.getUUID()));
            result.put("cartenon_accepted", cartenon.accepted(player.getUUID()));
        }
        result.put("job_change_unlocked", JobChangeQuestManager.isUnlocked(player));
        result.put("job_change_attempt", attempt == null ? "" : attempt.toString());
        result.put("job_change_points", JobChangeQuestManager.advancementPoints(player));
        result.put("job_change_required_points", JobChangeQuestManager.requiredPoints(player));
        result.put("job_change_selection", JobChangeQuestManager.isSelectionPending(player));
        result.put("job_change_presentation", JobChangeQuestManager.isShadowPresentation(player));
        result.put("job_change_finished", JobChangeQuestManager.isFinished(player));
        result.put("inventory_sha256", digest(player.getInventory().save(new ListTag()).toString()));
        result.put("dimension", player.level().dimension().location().toString());
        return result;
    }

    /** Read original fields only. Never call finder snapshots, navigation projections,
     * readiness checks, registration actions or lazy native saved-data owners. */
    private static Map<String, Object> gateJourney(ServerPlayer player, Set<UUID> observedGates) {
        var result = new LinkedHashMap<String, Object>();
        var data = player.getPersistentData();
        var candidates = new LinkedHashSet<>(observedGates);
        for (String field : List.of("hs_raid_finder_gate", "hs_active_gate")) {
            result.put(field + "_present", data.contains(field));
            if (!data.hasUUID(field)) continue;
            UUID id = data.getUUID(field);
            result.put(field, id.toString());
            candidates.add(id);
            if (observedGates.size() < MAX_OBSERVED_GATE_IDS) observedGates.add(id);
        }
        boolean enteredPresent = data.contains("hs_active_gate_entered", Tag.TAG_BYTE);
        result.put("entered_flag_observed", enteredPresent);
        if (enteredPresent) result.put("hs_active_gate_entered", data.getBoolean("hs_active_gate_entered"));
        if (data.contains("dungeon_tag", Tag.TAG_STRING)) {
            String tag = data.getString("dungeon_tag");
            if (tag.length() <= 160) result.put("dungeon_tag", tag);
            else result.put("dungeon_tag_observation", "native_value_exceeds_160_characters");
        }
        boolean preferencePresent = player.hasData(GateNavigationService.HUD_ENABLED);
        result.put("hud_preference_observed", preferencePresent);
        if (preferencePresent) result.put("hud_enabled", player.getData(GateNavigationService.HUD_ENABLED));
        result.put("remembered_gate_ids", observedGates.size());
        result.put("remembered_gate_capacity", MAX_OBSERVED_GATE_IDS);
        result.put("current_gate_ids_not_retained", candidates.stream().filter(id -> !observedGates.contains(id)).count());

        // The native field contract has terms and an acceptance cycle, not a
        // unique contract UUID or a payout receipt. Preserve only present fields.
        var contract = new LinkedHashMap<String, Object>();
        if (data.contains("hs_ranker_field_contract_type", Tag.TAG_STRING))
            contract.put("type", data.getString("hs_ranker_field_contract_type"));
        for (String field : List.of("target_rank", "fame", "reputation")) {
            String key = "hs_ranker_field_contract_" + field;
            if (data.contains(key, Tag.TAG_INT)) contract.put(field, data.getInt(key));
        }
        for (String field : List.of("accepted_cycle", "expires_cycle", "reward")) {
            String key = "hs_ranker_field_contract_" + field;
            if (data.contains(key, Tag.TAG_LONG)) contract.put(field, data.getLong(key));
        }
        result.put("field_contract_fields", contract);
        result.put("field_contract_type_observed", contract.containsKey("type"));

        Object storage = player.server.overworld().getDataStorage();
        if (!(storage instanceof WorkshopDataStorageAccessor access)) {
            result.put("completion_tokens", Map.of("status", "loaded_owner_cache_unavailable"));
            result.put("society_progress", Map.of("status", "loaded_owner_cache_unavailable"));
            return result;
        }
        var cache = access.huntersgates$cachedData();
        var completion = new LinkedHashMap<String, Object>();
        var mapOwner = cache.get(SololevelingModVariables.MapVariables.DATA_NAME);
        if (mapOwner instanceof SololevelingModVariables.MapVariables original && original.GatesCleared != null) {
            completion.put("status", "existing_loaded_native_owner");
            completion.put("gate_tokens", candidates.stream().map(id -> Map.of(
                    "gate_uuid", id.toString(),
                    "exact_token_present", GateCompletionTokens.contains(original.GatesCleared, id.toString()))).toList());
        } else completion.put("status", mapOwner == null ? "native_owner_not_loaded_or_unreadable" : "native_owner_or_field_unavailable");
        result.put("completion_tokens", completion);
        result.put("society_progress", ModList.get().isLoaded("hunter_society")
                ? ExistingSocietyProgress.read(player, cache.get("hunter_society"))
                : Map.of("status", "native_society_absent"));
        return result;
    }

    /** Link optional Society classes only behind the provider guard. The pinned
     * getPlayerProfile is a plain map lookup; getOrCreate/reconcile are not used. */
    private static final class ExistingSocietyProgress {
        private static Map<String, Object> read(ServerPlayer player, SavedData existing) {
            var result = new LinkedHashMap<String, Object>();
            if (!(existing instanceof com.nexshey.huntersociety.data.HunterSocietySavedData owner)) {
                result.put("status", "native_owner_not_loaded_or_unreadable");
                return result;
            }
            var profile = owner.getPlayerProfile(player.getUUID());
            if (profile == null) {
                result.put("status", "no_existing_player_profile");
                return result;
            }
            result.put("status", "existing_loaded_player_profile");
            result.put("simulation_cycle", owner.getSimulationCycle());
            result.put("solo_gate_clears", profile.soloGateClears);
            result.put("party_gate_clears", profile.partyGateClears);
            result.put("ranker_raids", profile.rankerRaids);
            result.put("ranker_raid_successes", profile.rankerRaidSuccesses);
            result.put("ranker_career_earnings", profile.rankerCareerEarnings);
            if (profile.careerPath != null) result.put("career_path", profile.careerPath.name());
            if (profile.rankerContractGuildId != null)
                result.put("ranker_contract_guild_uuid", profile.rankerContractGuildId.toString());
            return result;
        }
    }

    /** SLR 1.3.3 exposes only a creating get(). Read its original factory once,
     * without replacing it or invoking its private decoder ourselves. If the
     * pinned field is inaccessible, observation stays explicitly unavailable. */
    @SuppressWarnings("unchecked")
    private static SavedData.Factory<CartenonProgressSavedData> cartenonFactory() {
        try {
            var field = CartenonProgressSavedData.class.getDeclaredField("FACTORY");
            if (!field.trySetAccessible() || !(field.get(null) instanceof SavedData.Factory<?> factory)) return null;
            return (SavedData.Factory<CartenonProgressSavedData>) factory;
        } catch (ReflectiveOperationException | RuntimeException inaccessible) {
            return null;
        }
    }

    /** Read an existing owner only. WorldCredits.balance/available can initialize
     * its saved owner, and the optional bank getter can create an empty account.
     * Neither belongs in this observer. Missing data is not a zero balance. */
    private static Map<String, Object> publicCurrency(ServerPlayer player) {
        var result = new LinkedHashMap<String, Object>();
        result.put("owner", WorldCreditsSavedData.NAME);
        result.put("balance_observed", false);
        // get, unlike computeIfAbsent/readExisting, never creates or replaces a
        // currency owner. Its factory constructor is not invoked for absence.
        var saved = player.server.overworld().getDataStorage().get(EXISTING_CREDITS, WorldCreditsSavedData.NAME);
        if (saved == null) {
            result.put("status", "no_readable_saved_owner");
            return result;
        }
        if (!saved.healthy()) {
            result.put("status", "preserved_unreadable_owner");
            return result;
        }
        var ledger = saved.ledger();
        result.put("status", "existing_saved_owner");
        result.put("backend", ledger.backend().id());
        boolean configured = WorldCurrencyConfig.SPEC.isLoaded();
        result.put("configuration_observed", configured);
        boolean matches = configured && saved.usable(WorldCurrencyConfig.configuredFor(ledger.backend()));
        if (configured) result.put("configuration_matches", matches);
        if (ledger.backend() == CreditsLedger.Backend.BUILTIN) {
            result.put("balance_observed", true);
            result.put("balance", ledger.balance(player.getUUID()));
            result.put("unit", WorldCreditsSavedData.UNIT);
            result.put("payments_available", matches);
        } else if (ledger.backend() == CreditsLedger.Backend.LIGHTMANS_CURRENCY) {
            boolean pinned = ModList.get().getModContainerById(LightmanCredits.MOD_ID)
                    .map(mod -> LightmanCredits.VERSION.equals(mod.getModInfo().getVersion().toString())).orElse(false);
            result.put("pinned_bank_provider_present", pinned);
            OptionalLong balance = pinned ? ExistingBankObservation.balance(player) : OptionalLong.empty();
            if (balance.isPresent()) {
                result.put("balance_observed", true);
                result.put("balance", balance.getAsLong());
                result.put("unit", WorldCreditsSavedData.UNIT);
                result.put("balance_source", "existing_lightman_main_chain_account");
            } else result.put("balance_limit", "No readable existing personal account on the pinned bank provider; no account was created");
        } else {
            result.put("balance_limit", "Legacy public wallet not read through potentially initializing provider APIs; private native Gold is recorded separately");
        }
        var receipts = ledger.receipts().stream().filter(receipt -> receipt.owner().equals(player.getUUID()))
                .sorted(java.util.Comparator.comparing(CreditsLedger.Receipt::id)).toList();
        result.put("native_payout_receipt_count", receipts.size());
        result.put("native_payout_receipts_omitted", Math.max(0, receipts.size() - MAX_PAYOUT_RECEIPTS_PER_SAMPLE));
        result.put("native_payout_receipts", receipts.stream().limit(MAX_PAYOUT_RECEIPTS_PER_SAMPLE)
                .map(receipt -> Map.of("id", receipt.id(), "owner", receipt.owner().toString(), "amount", receipt.amount(),
                        "reason", receipt.reason(), "paid", receipt.paid())).toList());
        return result;
    }

    /** Link optional bank types only after the exact provider version is present.
     * In that binary, TYPE.get reads an existing server cache and getAccount
     * returns its existing entry after hasAccount. Both checks and the read run
     * on the owning server thread, so no lazy empty account is ever created. */
    private static final class ExistingBankObservation {
        private static OptionalLong balance(ServerPlayer player) {
            if (!player.server.isSameThread()) return OptionalLong.empty();
            try {
                var type = io.github.lightman314.lightmanscurrency.common.data.types.BankDataCache.TYPE;
                if (!type.isLoaded(false)) return OptionalLong.empty();
                var cache = type.get(false);
                if (cache == null || !cache.hasAccount(player.getUUID())) return OptionalLong.empty();
                var account = cache.getAccount(player.getUUID());
                if (account == null || account.isClient()) return OptionalLong.empty();
                var unit = io.github.lightman314.lightmanscurrency.api.money.value.builtin.CoinValue.fromNumber(LightmanCredits.CHAIN, 1);
                if (unit.isInvalid() || unit.isFree() || unit.getCoreValue() != 1) return OptionalLong.empty();
                var value = account.getMoneyStorage().valueOf(unit.getUniqueName());
                if (value.isEmpty()) return OptionalLong.of(0);
                if (!(value instanceof io.github.lightman314.lightmanscurrency.api.money.value.builtin.CoinValue coins)
                        || !LightmanCredits.CHAIN.equals(coins.getChain()) || coins.isInvalid() || coins.isFree())
                    return OptionalLong.empty();
                long amount = coins.getCoreValue();
                return CreditsLedger.validAmount(amount) && amount <= LightmanCredits.NATIVE_EXACT_MAXIMUM
                        ? OptionalLong.of(amount) : OptionalLong.empty();
            } catch (RuntimeException | LinkageError unavailable) {
                return OptionalLong.empty();
            }
        }
    }

    private static String digest(String text) {
        try { return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8))); }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    private static final class Trace {
        private final UUID playerId;
        private final String source = System.getProperty("huntersgates.alpha1Source", "unbound");
        private final String run = System.getProperty("huntersgates.alpha1Run", "manual");
        private final String created = Instant.now().toString();
        private final Path file;
        private final long seed;
        private final boolean initiallyUnawakened;
        private final String worldFingerprint;
        private final Map<String, Object> initial;
        private final List<Map<String, Object>> events = new ArrayList<>();
        private final Set<String> fixtureInputs = new LinkedHashSet<>(), commandRoots = new LinkedHashSet<>();
        private final Set<UUID> observedGates = new LinkedHashSet<>();
        private MinecraftServer server;
        private Map<String, Object> previous;
        private int sessions, droppedEvents;
        private long lastFlushTick = Long.MIN_VALUE;
        private boolean observedNonSurvival;

        Trace(ServerPlayer player) {
            playerId = player.getUUID(); server = player.server; seed = player.server.overworld().getSeed();
            initiallyUnawakened = !NativeHunterAccess.isAwakened(player) && !NativeHunterAccess.isSystemPlayer(player);
            worldFingerprint = digest(key(player)); initial = state(player, observedGates); previous = initial;
            // Unique output is outside the save; never overwrite an earlier run or native player data.
            file = Minecraft.getInstance().gameDirectory.toPath().resolve("alpha1-natural-evidence")
                    .resolve("observation-" + UUID.randomUUID() + ".json");
        }

        void sample(ServerPlayer player, boolean force) {
            var next = state(player, observedGates);
            if (!"survival".equals(next.get("game_mode"))) observedNonSurvival = true;
            if (!force && next.equals(previous)) return;
            event(player, "native_state_observed", next);
            previous = next;
            long tick = player.server.overworld().getGameTime();
            // Keep the observer from rewriting a growing evidence document every
            // changed player tick. Lifecycle events still flush immediately.
            if (force || lastFlushTick == Long.MIN_VALUE || tick - lastFlushTick >= 200) {
                write(); lastFlushTick = tick;
            }
        }

        void event(ServerPlayer player, String kind, Map<String, Object> details) {
            var value = new LinkedHashMap<String, Object>();
            value.put("kind", kind); value.put("session", sessions); value.put("game_tick", player.serverLevel().getGameTime());
            value.put("dimension", player.level().dimension().location().toString());
            value.put("position", List.of(player.getX(), player.getY(), player.getZ())); value.put("details", details);
            append(value);
        }

        void append(Map<String, Object> event) {
            if (events.size() == MAX_EVENTS) { droppedEvents++; return; }
            events.add(event);
        }

        void write() {
            var report = new LinkedHashMap<String, Object>();
            report.put("schema", 1); report.put("status", "observations_only_not_accepted");
            report.put("natural_survival_accepted", false); report.put("profile", "alpha1-awakening-v1");
            report.put("source", source); report.put("run", run); report.put("created_utc", created);
            report.put("player_uuid", playerId.toString()); report.put("world_path_and_player_sha256", worldFingerprint);
            report.put("seed", seed); report.put("same_process_login_sessions", sessions);
            report.put("initially_unawakened", initiallyUnawakened); report.put("fresh_world_proven", false);
            report.put("initial_native_state", initial); report.put("last_native_state", previous);
            report.put("declared_fixture_inputs", fixtureInputs); report.put("observed_command_roots", commandRoots);
            report.put("observed_non_survival", observedNonSurvival); report.put("dropped_events", droppedEvents);
            report.put("events", events);
            report.put("public_currency_observation_scope", "Existing builtin or pinned Lightman personal-account public Credits balance and up to 32 owner-matched native payout receipts per sample. These receipt identities cover only payouts recorded by that owner, not every trade, Gate reward or source of funds. Missing, inaccessible or legacy wallet balances are not inferred; a bank balance does not certify payment availability.");
            report.put("gate_journey_observation_scope", "Original finder/active UUIDs, entered flag, existing HUD attachment, present native contract terms and already-loaded completion/career owners only. Exact completion tokens are checked for at most 64 remembered UUIDs actually observed for this player, plus current finder/active UUIDs. No target, registration, readiness, saved owner or profile is created. Twenty-tick samples and real lifecycle/dimension events can miss short-lived tokens; token absence is not a failed-run verdict. Native field-contract terms have no unique contract/payout receipt ID; clear counters and earnings do not prove a particular reward transaction.");
            report.put("acceptance_still_required", List.of(
                    "Independently inspect fresh normal Survival world and all actual inputs; final state is insufficient",
                    "Native Gate entry, normal combat, boss/drop/quest reward and permitted return with causal evidence",
                    "Association, mission/guild choice, earned purchases and crafting through their original owners",
                    "Native Cartenon offer, Temple survival and accepted original System choice",
                    "Naturally earned level 40, actual Igris attempt and advancement kills, Shadow selection and finished presentation",
                    "Original Waystone discovery, travel guards, normal death/recovery and identical native identities after a whole-process reopen",
                    "Rendered controls, physical player input, Windows delivery and measured target-platform performance"));
            report.put("limits", "Read-only observations cannot distinguish every external grant from a real reward; fixture declarations and commands are disclosures, not a complete tamper detector. No pass receipt is produced.");
            try {
                Files.createDirectories(file.getParent());
                Path pending = file.resolveSibling(file.getFileName() + ".pending");
                Files.writeString(pending, new GsonBuilder().setPrettyPrinting().create().toJson(report), StandardCharsets.UTF_8);
                try { Files.move(pending, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
                catch (java.nio.file.AtomicMoveNotSupportedException unsupported) { Files.move(pending, file, StandardCopyOption.REPLACE_EXISTING); }
            } catch (IOException failure) {
                throw new IllegalStateException("Could not preserve the read-only Alpha 1 journey evidence", failure);
            }
        }
    }
}
