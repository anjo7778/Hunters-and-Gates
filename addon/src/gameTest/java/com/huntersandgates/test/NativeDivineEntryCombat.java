package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.society.NativeNpcAuthorityBridge;
import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.SocietyPowerAccess;
import com.mojang.logging.LogUtils;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.solocraft.entity.HunterEntity;

/** Bounded fixture observations of ordinary entry combat, never an ability or payment producer. */
public final class NativeDivineEntryCombat implements AutoCloseable {
    private static final int MAX_ACTORS = 8, MAX_PAYMENTS = 256, MAX_EFFECTS = 256, MAX_OUTCOMES = 512;
    private static final Map<HunterEntity, NativeDivineEntryCombat> OBSERVERS = new IdentityHashMap<>();
    private static final java.lang.reflect.Field RUNTIMES = field(PowerCombat.class, "STATES");
    private static final Class<?> RUNTIME_TYPE = runtimeType();
    private static final java.lang.reflect.Field SESSION = field(RUNTIME_TYPE, "session"),
            FAMILY = field(RUNTIME_TYPE, "npcFamily"), HUNTER = field(RUNTIME_TYPE, "nativeHunterId"),
            RETIRING = field(RUNTIME_TYPE, "retiring");
    private final NativeSocietyDivineReachabilityGameTests.Fixture fixture;
    private final UUID gate;
    private final long started;
    private final Map<HunterEntity, Actor> actors = new IdentityHashMap<>();
    private final Map<Entity, Effect> effects = new IdentityHashMap<>();
    private final List<Map<String, Object>> payments = new ArrayList<>(), outcomes = new ArrayList<>();
    private final List<Map<String, Object>> residuals = new ArrayList<>();
    private final List<Map<String, Object>> admissions = new ArrayList<>();
    private Map<String, Object> failureFacts = Map.of();
    private Map<String, Object> currentFailureFacts = Map.of();
    private UUID instance, party;
    private long held = -1, drained = -1;
    private boolean closed;
    private RuntimeException observationFailure;

    private static final class Actor {
        final HunterEntity body;
        final SocietyHunterProfile profile;
        UUID session;
        Object runtimeOwner;
        Map<String, Object> sessionBinding = Map.of();
        final long firstTick;
        final int firstEntityTick;
        final Map<String, Object> initial, admission;
        NativeCastCommits.Subscription watch;
        long renewAt;
        long firstWatchTick = -1;
        String firstWatchSource = "";
        Map<String, Object> atHold = Map.of(), atDrain = Map.of();
        Actor(HunterEntity body, SocietyHunterProfile profile, long tick, Map<String, Object> initial,
              Map<String, Object> admission) {
            this.body = body; this.profile = profile;
            firstTick = tick; firstEntityTick = body.tickCount; this.initial = initial; this.admission = admission;
        }
    }
    private record RuntimeView(Object owner, UUID session, String family, UUID hunter, boolean retiring) {}
    private static Class<?> runtimeType() {
        try { return Class.forName(PowerCombat.class.getName() + "$State", false, PowerCombat.class.getClassLoader()); }
        catch (ClassNotFoundException failure) { throw new IllegalStateException("Original combat State type changed", failure); }
    }
    private static java.lang.reflect.Field field(Class<?> owner, String name) {
        try { var value = owner.getDeclaredField(name); value.setAccessible(true); return value; }
        catch (ReflectiveOperationException failure) { throw new IllegalStateException("Original combat observation field changed: " + name, failure); }
    }
    /** Reads the existing native State only; never calls allocating castSession/state or assigns a family. */
    private static RuntimeView runtime(HunterEntity body) {
        try {
            Object owner = ((Map<?, ?>) RUNTIMES.get(null)).get(body);
            if (owner == null) return new RuntimeView(null, null, null, null, false);
            if (owner.getClass() != RUNTIME_TYPE) throw new IllegalStateException("Unknown original combat State owner");
            return new RuntimeView(owner, (UUID) SESSION.get(owner), (String) FAMILY.get(owner),
                    (UUID) HUNTER.get(owner), RETIRING.getBoolean(owner));
        } catch (IllegalAccessException failure) { throw new IllegalStateException("Cannot read original combat State", failure); }
    }
    private static boolean eligibleRuntime(HunterEntity body, SocietyHunterProfile profile, RuntimeView runtime) {
        var power = NativePowerStorage.state(body).orElse(null);
        return runtime.owner() != null && !runtime.retiring() && power != null
                && profile.hunterId.equals(runtime.hunter()) && profile.hunterId.equals(power.hunterId())
                && power.familyId().equals(runtime.family()) && PowerCombat.isCurrentSession(body, runtime.session())
                && PowerCombat.eligible(body, PowerFamily.fromId(runtime.family()).orElse(null));
    }
    private static Map<String, Object> runtimeFacts(HunterEntity body, SocietyHunterProfile profile, RuntimeView runtime) {
        if (runtime.owner() == null) return Map.of("present", false);
        return Map.of("present", true, "session", runtime.session().toString(),
                "family", runtime.family() == null ? "" : runtime.family(), "hunter", runtime.hunter() == null ? "" : runtime.hunter().toString(),
                "retiring", runtime.retiring(), "current", PowerCombat.isCurrentSession(body, runtime.session()),
                "eligible", eligibleRuntime(body, profile, runtime));
    }
    private static final class Effect {
        final Entity body;
        final HunterEntity owner;
        final Map<String, Object> facts;
        long ended = -1;
        String removal = "";
        Effect(Entity body, HunterEntity owner, Map<String, Object> facts) { this.body = body; this.owner = owner; this.facts = facts; }
    }

    NativeDivineEntryCombat(NativeSocietyDivineReachabilityGameTests.Fixture fixture) {
        this.fixture = fixture; gate = fixture.gate.getUUID(); started = now(); NeoForge.EVENT_BUS.register(this);
    }
    private long now() { return fixture.home.getGameTime(); }
    private void check(boolean value, String message) { fixture.helper.assertTrue(value, message); }
    private static String bounded(String value, int maximum) {
        if (value == null) return "";
        return value.length() <= maximum ? value : value.substring(0, maximum);
    }
    private void observe(String callback, Entity body, Runnable observation) {
        if (closed || observationFailure != null) return;
        try { observation.run(); }
        catch (RuntimeException failure) {
            if (observationFailure != null) return;
            observationFailure = failure;
            failureFacts = Map.of("callback", callback, "tick", now(), "body", body == null ? "" : body.getStringUUID(),
                    "exception", failure.getClass().getName(), "message", bounded(failure.getMessage(), 1024),
                    "stack", java.util.Arrays.stream(failure.getStackTrace()).limit(24).map(frame -> bounded(frame.toString(), 512)).toList(),
                    "current_check", currentFailureFacts);
            LogUtils.getLogger().error("HG_DIVINE_HALL_OBSERVATION_FAILURE {}", new GsonBuilder().create().toJson(failureFacts));
        }
    }
    private boolean current(Actor actor) {
        var body = actor.body; var tags = body.getPersistentData(); var active = fixture.hunter.player.getPersistentData();
        var runtime = runtime(body); var facts = new LinkedHashMap<String, Boolean>(); boolean bound = actor.session != null;
        facts.put("observer_open", !closed); facts.put("body_not_removed", !body.isRemoved()); facts.put("body_alive", body.isAlive());
        facts.put("body_dimension_same", body.level() == fixture.dungeon);
        facts.put("body_loaded_object_same", fixture.dungeon != null && fixture.dungeon.getEntity(body.getUUID()) == body);
        facts.put("helper_join_current", fixture.nativeHelpers.contains(body));
        facts.put("canonical_profile_same", fixture.civic.data.getHunterProfile(actor.profile.hunterId) == actor.profile);
        facts.put("body_profile_same", HunterPresenceManager.profileFor(fixture.civic.data, body) == actor.profile);
        facts.put("session_binding_coherent", bound ? actor.runtimeOwner != null && actor.firstWatchTick >= 0
                && actor.watch != null && !actor.sessionBinding.isEmpty() : actor.runtimeOwner == null && actor.firstWatchTick == -1
                && actor.watch == null && actor.sessionBinding.isEmpty());
        facts.put("bound_runtime_owner_same", !bound || runtime.owner() == actor.runtimeOwner);
        facts.put("bound_session_same", !bound || actor.session.equals(runtime.session()));
        facts.put("bound_session_current", !bound || PowerCombat.isCurrentSession(body, actor.session));
        facts.put("bound_runtime_eligible", !bound || eligibleRuntime(body, actor.profile, runtime));
        facts.put("raid_helper_true", tags.getBoolean("hs_raid_helper")); facts.put("raid_helper_typed", tags.contains("hs_raid_helper", Tag.TAG_BYTE));
        facts.put("body_profile_typed", tags.contains("hs_profile_id", Tag.TAG_STRING));
        facts.put("body_profile_id_same", tags.getString("hs_profile_id").equals(actor.profile.hunterId.toString()));
        facts.put("owner_uuid_present", tags.hasUUID("hs_party_owner"));
        facts.put("owner_same", tags.hasUUID("hs_party_owner") && tags.getUUID("hs_party_owner").equals(fixture.hunter.player.getUUID()));
        facts.put("gate_uuid_present", active.hasUUID("hs_active_gate"));
        facts.put("gate_same", active.hasUUID("hs_active_gate") && gate.equals(active.getUUID("hs_active_gate")));
        facts.put("party_uuid_present", active.hasUUID("hs_active_gate_party_id"));
        facts.put("party_same", party != null && active.hasUUID("hs_active_gate_party_id") && party.equals(active.getUUID("hs_active_gate_party_id")));
        facts.put("instance_typed", active.contains("slr_dungeon_instance", Tag.TAG_STRING));
        facts.put("instance_same", instance != null && instance.toString().equals(active.getString("slr_dungeon_instance")));
        var rows = active.getList("hs_active_gate_npcs", Tag.TAG_COMPOUND); int matches = 0, bodyMatches = 0;
        facts.put("roster_size_eight", rows.size() == MAX_ACTORS);
        for (int i = 0; i < Math.min(rows.size(), MAX_ACTORS + 1); i++) {
            var row = rows.getCompound(i);
            if (row.hasUUID("id") && row.getUUID("id").equals(body.getUUID())) {
                bodyMatches++;
                if (row.hasUUID("profile") && row.getUUID("profile").equals(actor.profile.hunterId)
                        && !row.getBoolean("dead")) matches++;
            }
        }
        facts.put("one_live_profile_row", matches == 1); facts.put("one_body_row", bodyMatches == 1);
        boolean valid = facts.values().stream().allMatch(Boolean::booleanValue);
        if (!valid && currentFailureFacts.isEmpty()) {
            var failure = new LinkedHashMap<String, Object>(); failure.put("tick", now()); failure.put("body", body.getStringUUID());
            failure.put("hunter", actor.profile.hunterId.toString()); failure.put("session_bound", bound);
            failure.put("captured_session", bound ? actor.session.toString() : ""); failure.put("runtime", runtimeFacts(body, actor.profile, runtime));
            failure.put("conjuncts", Map.copyOf(facts)); failure.put("actual_native_bindings", admission(body, actor.profile, active));
            failure.put("native_state", state(body, actor.profile));
            failure.put("profile_status", String.valueOf(actor.profile.status)); failure.put("profile_retirement_requested", actor.profile.retirementRequested);
            failure.put("profile_injury_days", actor.profile.injuryDaysRemaining); failure.put("profile_operational_state", String.valueOf(actor.profile.operationalState));
            currentFailureFacts = Map.copyOf(failure);
        }
        return valid;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void beforeBody(EntityTickEvent.Pre event) {
        observe("entity_tick_pre", event.getEntity(), () -> beforeBodyObserved(event));
    }
    private void beforeBodyObserved(EntityTickEvent.Pre event) {
        if (closed || drained >= 0 || !(event.getEntity() instanceof HunterEntity body)
                || body.level() != fixture.dungeon || !fixture.nativeHelpers.contains(body)) return;
        var actor = actors.get(body);
        if (actor == null) {
            var profile = HunterPresenceManager.profileFor(fixture.civic.data, body);
            var active = fixture.hunter.player.getPersistentData();
            var admission = admission(body, profile, active);
            if (admissions.size() <= MAX_ACTORS) admissions.add(admission);
            LogUtils.getLogger().info("HG_DIVINE_HALL_HELPER_ADMISSION {}", new GsonBuilder().create().toJson(admission));
            check(profile != null && actors.size() < MAX_ACTORS && body.tickCount <= 1
                            && active.hasUUID("hs_active_gate_party_id"),
                    "Entry observation starts before the exact newly spawned native helper's first AI tick");
            UUID originalInstance = UUID.fromString(active.getString("slr_dungeon_instance"));
            UUID originalParty = active.getUUID("hs_active_gate_party_id");
            if (instance == null) { instance = originalInstance; party = originalParty; }
            check(instance.equals(originalInstance) && party.equals(originalParty), "One entry observer cannot cross native parties or instances");
            actor = new Actor(body, profile, now(), state(body, profile), admission);
            check(current(actor), "Initial hall observation requires the actual canonical native helper/profile/owner/party roster");
            check(OBSERVERS.size() < MAX_ACTORS && !OBSERVERS.containsKey(body), "One bounded hall observer owns the exact original body");
            actors.put(body, actor); OBSERVERS.put(body, this);
        }
        check(current(actor), "The original native helper/profile/party/session stays current during hall observation");
        observePayments(actor, actor.firstTick == now() ? "first_entity_pre" : "entity_tick_pre", null, null, null);
    }
    /** Test-only Frame observer, after its original session acquisition and before its receipt-audience read. */
    public static void beforeFrameAudience(LivingEntity source, UUID session, PowerHolder holder, Object nativeOwner,
                                          NativeCastCommits.PaymentKind payment) {
        if (!(source instanceof HunterEntity body) || !(body.level() instanceof net.minecraft.server.level.ServerLevel level)
                || !level.getServer().isSameThread()) return;
        var observer = OBSERVERS.get(body);
        if (observer == null || observer.drained >= 0) return;
        observer.observe("native_frame_audience", body, () -> {
            var actor = observer.actors.get(body);
            observer.check(actor != null && nativeOwner == actor.profile && observer.current(actor)
                            && payment == NativeCastCommits.PaymentKind.MANAGED_FATIGUE
                            && PowerHolder.nativeHunter(actor.profile.hunterId).equals(holder),
                    "The original managed Frame keeps its actual captured native owner, holder and payment kind");
            observer.observePayments(actor, "native_frame_audience", session, holder, nativeOwner);
        });
    }
    private void observePayments(Actor actor, String source, UUID frameSession, PowerHolder frameHolder, Object frameOwner) {
        check(current(actor), "Payment observation cannot repair an already retired original runtime");
        var existing = runtime(actor.body);
        // No native runtime or an ineligible owner is explicit absence, never a reason to create a State.
        // A bound owner cannot enter this branch: current() already latches its actual retirement.
        if (!eligibleRuntime(actor.body, actor.profile, existing)) return;
        var holder = SocietyPowerAccess.holder(actor.body);
        check(PowerHolder.nativeHunter(actor.profile.hunterId).equals(holder), "A payment watch requires its actual native power holder");
        if (source.equals("native_frame_audience")) check(frameOwner == actor.profile && holder.equals(frameHolder)
                        && existing.session().equals(frameSession),
                "The original Frame session, holder and canonical profile precede this exact audience observation");
        if (actor.watch == null || now() >= actor.renewAt) {
            if (actor.watch != null) actor.watch.close();
            var before = state(actor.body, actor.profile);
            var observed = actor;
            actor.watch = NativeCastCommits.observe(actor.body, 200, () -> qualifiedWatch(observed),
                    receipt -> observe("native_paid_commit", observed.body, () -> committed(observed, receipt))).orElseThrow();
            var after = runtime(actor.body);
            check(after.owner() == existing.owner() && existing.session().equals(after.session())
                            && eligibleRuntime(actor.body, actor.profile, after),
                    "A diagnostic watch cannot create or replace its original eligible combat runtime");
            if (actor.session == null) {
                check(actor.runtimeOwner == null && actor.firstWatchTick == -1 && actor.sessionBinding.isEmpty(),
                        "An observed combat session can bind once, without restoring a retired predecessor");
                actor.session = existing.session(); actor.runtimeOwner = existing.owner();
                actor.firstWatchTick = now(); actor.firstWatchSource = source;
                var binding = new LinkedHashMap<String, Object>(); binding.put("tick", now()); binding.put("source", source);
                binding.put("body", actor.body.getStringUUID()); binding.put("hunter", actor.profile.hunterId.toString());
                binding.put("session", actor.session.toString()); binding.put("holder", holder.key());
                binding.put("native_owner_same", HunterPresenceManager.profileFor(fixture.civic.data, actor.body) == actor.profile);
                binding.put("runtime_owner_unchanged_after_watch", true); binding.put("original_state", before);
                if (source.equals("native_frame_audience")) {
                    binding.put("frame_session", frameSession.toString()); binding.put("frame_holder", frameHolder.key());
                    binding.put("frame_owner_same", frameOwner == actor.profile);
                }
                actor.sessionBinding = Map.copyOf(binding);
            }
            actor.renewAt = now() + 190;
            check(current(actor), "The first or renewed native watch retains its one original session owner");
        }
    }
    private boolean qualifiedWatch(Actor actor) {
        if (closed || drained >= 0 || observationFailure != null) return false;
        observe("native_watch_qualification", actor.body, () -> check(current(actor),
                "A live hall watch observed loss of its exact native helper/profile/party/session"));
        return observationFailure == null;
    }
    private Map<String, Object> admission(HunterEntity body, SocietyHunterProfile profile, CompoundTag active) {
        var tags = body.getPersistentData(); var row = new LinkedHashMap<String, Object>();
        row.put("tick", now()); row.put("body", body.getStringUUID()); row.put("hunter", profile == null ? "" : profile.hunterId.toString());
        row.put("body_tick", body.tickCount); row.put("profile_present", profile != null);
        row.put("controlled_profile", fixture.profiles.contains(profile)); row.put("capacity_before", actors.size());
        row.put("canonical_profile", profile != null && fixture.civic.data.getHunterProfile(profile.hunterId) == profile);
        row.put("body_profile_same", profile != null && HunterPresenceManager.profileFor(fixture.civic.data, body) == profile);
        row.put("helper_join_seen", fixture.nativeHelpers.contains(body));
        row.put("live_loaded_body", body.isAlive() && !body.isRemoved() && body.level() == fixture.dungeon && fixture.dungeon.getEntity(body.getUUID()) == body);
        row.put("name", bounded(body.getName().getString(), 256)); row.put("profile_name", bounded(profile == null ? "" : profile.name, 256));
        row.put("raid_helper", tags.getBoolean("hs_raid_helper")); row.put("raid_helper_type", tags.getTagType("hs_raid_helper"));
        row.put("body_profile", bounded(tags.getString("hs_profile_id"), 160)); row.put("body_profile_type", tags.getTagType("hs_profile_id"));
        uuidTag(row, "owner", tags, "hs_party_owner"); uuidTag(row, "gate", active, "hs_active_gate");
        uuidTag(row, "party", active, "hs_active_gate_party_id");
        row.put("instance", bounded(active.getString("slr_dungeon_instance"), 160)); row.put("instance_type", active.getTagType("slr_dungeon_instance"));
        var raw = active.get("hs_active_gate_npcs"); var rows = active.getList("hs_active_gate_npcs", Tag.TAG_COMPOUND);
        row.put("roster_type", active.getTagType("hs_active_gate_npcs"));
        row.put("roster_element_type", raw instanceof ListTag list ? list.getElementType() : -1); row.put("roster_size", rows.size());
        int bodyRows = 0, liveRows = 0;
        for (int i = 0; i < Math.min(rows.size(), 16); i++) {
            var entry = rows.getCompound(i);
            if (entry.hasUUID("id") && entry.getUUID("id").equals(body.getUUID())) {
                bodyRows++;
                if (profile != null && entry.hasUUID("profile") && entry.getUUID("profile").equals(profile.hunterId) && !entry.getBoolean("dead")) liveRows++;
            }
        }
        row.put("body_rows", bodyRows); row.put("live_profile_rows", liveRows);
        return Map.copyOf(row);
    }
    private static void uuidTag(Map<String, Object> row, String name, CompoundTag tag, String key) {
        row.put(name, tag.hasUUID(key) ? tag.getUUID(key).toString() : "");
        row.put(name + "_uuid_present", tag.hasUUID(key)); row.put(name + "_type", tag.getTagType(key));
    }
    private void committed(Actor actor, NativeCastCommits.Receipt receipt) {
        check(drained < 0 && current(actor) && payments.size() < MAX_PAYMENTS && receipt.level() == fixture.dungeon
                        && receipt.actorId().equals(actor.body.getUUID()) && receipt.castSession().equals(actor.session)
                        && receipt.holder().equals(PowerHolder.nativeHunter(actor.profile.hunterId))
                        && receipt.paymentKind() == NativeCastCommits.PaymentKind.MANAGED_FATIGUE && receipt.paidAmount() > 0
                        && !receipt.borrowed() && payments.stream().noneMatch(row -> row.get("id").equals(receipt.eventId().toString())),
                "Every earlier hall receipt is a distinct real current native payment, never a boss measurement");
        var row = new LinkedHashMap<String, Object>(NativeDivineAuthorityTrials.receipt(receipt));
        row.put("phase", held < 0 ? "navigation" : "residual_wait");
        check(held < 0 || actor.body != fixture.raidBody, "The held selected actor cannot start another automatic measurement-period cast");
        row.put("cast_session", receipt.castSession().toString()); row.put("catalogue_fingerprint", receipt.catalogueFingerprint());
        row.put("ability_family", receipt.ability().family());
        row.put("authority", NativeNpcAuthorityBridge.activeStage(actor.body, "divine_energy").name());
        row.put("current_native_target", entity(actor.body.getTarget())); row.put("original_state_after", state(actor.body, actor.profile));
        payments.add(Map.copyOf(row));
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void spawned(EntityJoinLevelEvent event) {
        observe("entity_join", event.getEntity(), () -> spawnedObserved(event));
    }
    private void spawnedObserved(EntityJoinLevelEvent event) {
        if (closed || drained >= 0 || event.getLevel() != fixture.dungeon) return;
        Entity body = event.getEntity(); HunterEntity owner = null; UUID paid = null;
        if (body instanceof PowerConstructEntity construct) {
            for (var actor : actors.values()) if (construct.ownedBy(actor.body)) { owner = actor.body; break; }
            var lease = NativeSocietyDivineReachabilityGameTests.Fixture.lease(construct);
            if (lease != null) paid = lease.nativeCastIdentity();
        } else if (body instanceof Projectile projectile && projectile.getOwner() instanceof HunterEntity hunter && actors.containsKey(hunter)) owner = hunter;
        if (owner == null) return;
        check(effects.size() < MAX_EFFECTS && !effects.containsKey(body), "Original earlier effect observations remain bounded and unique");
        var row = new LinkedHashMap<String, Object>(); row.put("id", body.getStringUUID()); row.put("owner", owner.getStringUUID());
        row.put("type", BuiltInRegistries.ENTITY_TYPE.getKey(body.getType()).toString()); row.put("spawn_tick", now());
        row.put("kind", body instanceof PowerConstructEntity ? "power_construct" : "native_projectile");
        row.put("cast", paid == null ? "" : paid.toString()); effects.put(body, new Effect(body, owner, Map.copyOf(row)));
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void left(EntityLeaveLevelEvent event) {
        observe("entity_leave", event.getEntity(), () -> leftObserved(event));
    }
    private void leftObserved(EntityLeaveLevelEvent event) {
        var effect = effects.get(event.getEntity()); if (closed || effect == null || effect.ended >= 0) return;
        effect.ended = now(); effect.removal = String.valueOf(event.getEntity().getRemovalReason());
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void damaged(LivingDamageEvent.Post event) {
        observe("damage_post", event.getEntity(), () -> damagedObserved(event));
    }
    private void damagedObserved(LivingDamageEvent.Post event) {
        if (closed || drained >= 0 || !(event.getSource().getEntity() instanceof HunterEntity source)
                || !actors.containsKey(source) || event.getNewDamage() <= 0 || event.getEntity().level() != fixture.dungeon) return;
        check(outcomes.size() < MAX_OUTCOMES, "Original hall damage observations remain bounded");
        outcomes.add(Map.of("sequence", outcomes.size(), "kind", "damage", "tick", now(), "source", source.getStringUUID(),
                "target", entity(event.getEntity()), "damage", event.getNewDamage(), "damage_type", event.getSource().getMsgId()));
    }
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public void died(LivingDeathEvent event) {
        observe("living_death", event.getEntity(), () -> diedObserved(event));
    }
    private void diedObserved(LivingDeathEvent event) {
        if (closed || drained >= 0 || !(event.getSource().getEntity() instanceof HunterEntity source)
                || !actors.containsKey(source) || event.getEntity().level() != fixture.dungeon) return;
        check(outcomes.size() < MAX_OUTCOMES, "Original hall death observations remain bounded");
        outcomes.add(Map.of("sequence", outcomes.size(), "kind", "death", "tick", now(), "source", source.getStringUUID(),
                "target", entity(event.getEntity()), "cancelled", event.isCanceled(), "damage_type", event.getSource().getMsgId()));
    }

    /** Called only after the original route's actual completion, before the pre-existing boss hold. */
    void hold() {
        healthy();
        check(held < 0 && fixture.instance != null && fixture.instance.id().equals(instance)
                        && actors.containsKey(fixture.raidBody) && actors.size() == MAX_ACTORS,
                "Completed entry freezes this instance's actual observed original party once");
        held = now();
        for (var actor : actors.values()) {
            check(current(actor), "The exact hall actor remains current at the boss-measurement boundary");
            actor.atHold = state(actor.body, actor.profile);
        }
        check(fixture.raidBody.getPersistentData().getLong(HunterCombatAIManager.TAG_GLOBAL_READY) != Long.MAX_VALUE,
                "Ordinary stage-two combat was not suppressed by the fixture's boss hold");
    }
    void healthy() { if (observationFailure != null) throw new IllegalStateException("Original hall observation failed", observationFailure); }
    boolean measurementReady() { return drained >= 0; }
    boolean drained() {
        healthy();
        check(held >= 0 && now() - held < 400, "Prior native hall effects must finish within the existing400-tick boss activation bound");
        if (drained >= 0) return true;
        var counts = new ArrayList<Map<String, Object>>(); boolean empty = true;
        for (var actor : actors.values()) {
            check(current(actor), "Waiting for original effects cannot replace a hall actor or native owner");
            int timed = PowerRuntime.activeCount(actor.body), operations = PowerOperations.activeCount(actor.body), sources = 0;
            for (var effect : effects.values()) if (effect.owner == actor.body
                    && !(effect.ended >= 0 && effect.body.isRemoved() && (effect.removal.equals("DISCARDED") || effect.removal.equals("KILLED")))) sources++;
            counts.add(Map.of("body", actor.body.getStringUUID(), "timed", timed, "operations", operations, "sources", sources));
            empty &= timed == 0 && operations == 0 && sources == 0;
        }
        counts.sort(java.util.Comparator.comparing(row -> (String) row.get("body")));
        if (residuals.isEmpty() || !residuals.getLast().get("counts").equals(counts)) {
            check(residuals.size() < 400, "Residual observations stay within the unchanged activation bound");
            residuals.add(Map.of("tick", now(), "counts", List.copyOf(counts)));
        }
        if (empty) {
            drained = now();
            for (var actor : actors.values()) {
                actor.atDrain = state(actor.body, actor.profile); if (actor.watch != null) actor.watch.close();
            }
        }
        return empty;
    }
    Map<String, Object> evidence() {
        check(drained >= 0, "Hall observations cannot claim a completed boss-measurement boundary before actual effects end");
        return snapshot();
    }
    private Map<String, Object> snapshot() {
        var row = new LinkedHashMap<String, Object>(); row.put("schema", 3); row.put("scope", "original_hall_combat_before_controlled_boss_measurement");
        row.put("instance", instance == null ? "" : instance.toString()); row.put("gate", gate.toString());
        row.put("party", party == null ? "" : party.toString()); row.put("player", fixture.hunter.player.getStringUUID());
        row.put("selected_body", fixture.raidBody == null ? "" : fixture.raidBody.getStringUUID());
        row.put("started_tick", started); row.put("held_tick", held); row.put("drained_tick", drained);
        row.put("actors", actors.values().stream().sorted(java.util.Comparator.comparing(a -> a.body.getStringUUID())).map(a ->
                Map.ofEntries(Map.entry("body", a.body.getStringUUID()), Map.entry("hunter", a.profile.hunterId.toString()),
                        Map.entry("cast_session", a.session == null ? "" : a.session.toString()), Map.entry("session_bound", a.session != null),
                        Map.entry("session_binding", a.sessionBinding),
                        Map.entry("first_tick", a.firstTick), Map.entry("first_entity_tick", a.firstEntityTick), Map.entry("admission", a.admission),
                        Map.entry("watch_started_tick", a.firstWatchTick), Map.entry("watch_started_at", a.firstWatchSource),
                        Map.entry("initial", a.initial), Map.entry("at_hold", a.atHold), Map.entry("at_drain", a.atDrain))).toList());
        row.put("payments", List.copyOf(payments)); row.put("outcomes", List.copyOf(outcomes)); row.put("residuals", List.copyOf(residuals));
        row.put("effects", effects.values().stream().sorted(java.util.Comparator.comparing(e -> e.body.getStringUUID())).map(e -> {
            var facts = new LinkedHashMap<String, Object>(e.facts); facts.put("ended_tick", e.ended); facts.put("removal", e.removal); return Map.copyOf(facts);
        }).toList());
        return Map.copyOf(row);
    }
    private Map<String, Object> state(HunterEntity body, SocietyHunterProfile profile) {
        var tags = body.getPersistentData(); var power = NativePowerStorage.state(body).orElse(null);
        var row = new LinkedHashMap<String, Object>(); row.put("tick", now()); row.put("body", body.getStringUUID());
        row.put("hunter", profile.hunterId.toString()); row.put("skills_used", profile.combatSkillsUsed);
        row.put("native_ready", tags.getLong(HunterCombatAIManager.TAG_GLOBAL_READY)); row.put("native_ready_type", tags.getTagType(HunterCombatAIManager.TAG_GLOBAL_READY));
        row.put("fatigue", tags.getInt(HunterCombatAIManager.TAG_FATIGUE)); row.put("fatigue_type", tags.getTagType(HunterCombatAIManager.TAG_FATIGUE));
        row.put("last_skill", tags.getString(HunterCombatAIManager.TAG_LAST_SKILL)); row.put("last_skill_type", tags.getTagType(HunterCombatAIManager.TAG_LAST_SKILL));
        row.put("power_present", power != null);
        if (power != null) {
            row.put("power_hunter", power.hunterId().toString()); row.put("power_family", power.familyId());
            var families = new java.util.TreeSet<>(power.portfolio().families().keySet()); families.add(power.familyId());
            row.put("power_families", List.copyOf(families)); row.put("power_ready", power.globalReadyAt()); row.put("cooldowns", power.readyAt());
        }
        row.put("runtime", runtimeFacts(body, profile, runtime(body)));
        var observed = actors.get(body);
        row.put("observer_session", observed == null || observed.session == null ? "" : observed.session.toString());
        row.put("authority", NativeNpcAuthorityBridge.activeStage(body, "divine_energy").name()); row.put("no_ai", body.isNoAi());
        return Map.copyOf(row);
    }
    private Map<String, Object> entity(LivingEntity body) {
        if (body == null) return Map.of("present", false);
        var tag = body.getPersistentData(); var row = new LinkedHashMap<String, Object>(); row.put("present", true);
        row.put("id", body.getStringUUID()); row.put("type", BuiltInRegistries.ENTITY_TYPE.getKey(body.getType()).toString());
        row.put("health", body.getHealth()); row.put("alive", body.isAlive()); row.put("same_level", body.level() == fixture.dungeon);
        row.put("current_loaded_object", body.level() == fixture.dungeon && fixture.dungeon.getEntity(body.getUUID()) == body);
        row.put("position", List.of(body.getX(), body.getY(), body.getZ()));
        for (String key : List.of("slr_dungeon_instance", "slr_dungeon_encounter", "slr_dungeon_marker", "slr_dungeon_role")) {
            row.put(key, tag.getString(key)); row.put(key + "_type", tag.getTagType(key));
        }
        return Map.copyOf(row);
    }
    @Override public void close() {
        if (closed) return;
        try {
            var file = fixture.evidenceFile().getFileName().toString().replace(".json", "-hall-combat-" + (instance == null ? gate : instance) + ".json");
            var row = new LinkedHashMap<String, Object>(); row.put("status", "observations_only"); row.put("entry_combat", snapshot());
            row.put("helper_admissions", List.copyOf(admissions)); row.put("observation_failure", failureFacts);
            row.put("current_failure", currentFailureFacts);
            Files.writeString(Path.of(file), new GsonBuilder().setPrettyPrinting().create().toJson(row) + "\n");
            LogUtils.getLogger().info("HG_DIVINE_HALL_OBSERVATIONS file={} payments={} outcomes={} held={} drained={}", file, payments.size(), outcomes.size(), held, drained);
        } catch (java.io.IOException failure) { throw new IllegalStateException("Cannot preserve original hall observations", failure); }
        finally {
            closed = true;
            for (var actor : actors.values()) { if (actor.watch != null) actor.watch.close(); OBSERVERS.remove(actor.body, this); }
            NeoForge.EVENT_BUS.unregister(this);
        }
    }
}
