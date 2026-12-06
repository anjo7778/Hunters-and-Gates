package com.huntersandgates.families.gate_of_babylon.gametest;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import com.huntersandgates.families.gate_of_babylon.TreasuryController;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.test.extensions.FamilyGameTestProbe.Context;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.loading.FMLPaths;

/** Test-only observations. No eligibility probe, native call, damage or acceptance is synthesized. */
public final class TreasuryDamageObservation {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    private static final int MAX_SESSIONS = 16, MAX_HITS = 128, MAX_HURTS = 256, MAX_DEPTH = 8;
    private static final int MAX_SIDECARS = 64, MAX_BYTES = 512 * 1024;
    private static final Map<LivingEntity, Session> ACTORS = new IdentityHashMap<>(), TARGETS = new IdentityHashMap<>();
    private static final AtomicInteger SIDECARS = new AtomicInteger();

    private record Body(String uuid, int entityId, String type) {}
    private record Vitals(float health, float absorption, int invulnerableTicks,
                          boolean invulnerable, boolean alive, boolean removed) {}
    private record Source(String damageType, Body attacker, Body direct, boolean exactActor,
                          boolean directExactActor, boolean bypassesCooldown, boolean bypassesInvulnerability) {}
    private record HitRow(int call, long beginOrder, long endOrder, long tickBefore, long tickAfter,
                          int ageBefore, int ageAfter, Body target, boolean exactFixtureTarget,
                          double submittedBaseDamage, double distanceSquared, Vitals before, Vitals after,
                          boolean returned, Boolean result, String thrownClass) {}
    private record HurtRow(int call, int parentHurtCall, long beginOrder, long endOrder,
                           long tickBefore, long tickAfter, int activeTreasuryCall,
                           boolean sameTreasuryTarget, Source source, float submittedAmount,
                           float lastHurtBefore, float lastHurtAfter, Vitals before, Vitals after,
                           boolean returned, Boolean result, String thrownClass) {}

    public static Session start(Context context) {
        var session = new Session(context);
        synchronized (ACTORS) {
            if (ACTORS.size() >= MAX_SESSIONS || ACTORS.containsKey(context.actor()) || TARGETS.containsKey(context.target())) {
                session.fault("registration:capacity_or_duplicate_exact_body");
            } else {
                ACTORS.put(context.actor(), session); TARGETS.put(context.target(), session);
                return session;
            }
        }
        session.close("observer_unavailable_before_cast");
        return session;
    }

    public static void cleanup(Context context) {
        Session session;
        synchronized (ACTORS) { session = ACTORS.get(context.actor()); }
        if (session != null && session.context.target() == context.target()
                && session.context.ability().id().equals(context.ability().id()))
            session.close("cleanup_before_probe_terminal");
    }

    /** Called only around the sole original TreasuryController -> FamilyExecution.hit invocation. */
    public static HitCall beginHit(TreasuryController controller, FamilyExecution execution,
                                   LivingEntity target, double damage) {
        Session session;
        synchronized (ACTORS) { session = ACTORS.get(execution.actor()); }
        if (session == null || session.controller != controller || !session.ownerThread()) return null;
        try {
            if (!session.context.ability().id().equals(execution.abilityId())) {
                session.fault("hit:wrong_execution_ability"); return null;
            }
            if (session.pendingHits >= MAX_DEPTH) { session.fault("hit:depth_limit"); return null; }
            int id = ++session.hitCalls;
            var call = new HitCall(session, session.activeHit, target, id, ++session.order,
                    target.level().getGameTime(), controller.controllerAge(), body(target), vitals(target),
                    damage, execution.actor().distanceToSqr(target));
            session.activeHit = call; session.pendingHits++;
            return call;
        } catch (RuntimeException | LinkageError failure) { session.fault("hit_before", failure); return null; }
    }

    public static void endHit(HitCall call, boolean returned, boolean result, Throwable thrown) {
        if (call == null) return;
        var session = call.session;
        try {
            if (!session.ownerThread()) return;
            if (session.activeHit != call) session.fault("hit:unmatched_call");
            if (returned) session.hitReturns++;
            if (returned && result) session.trueHitReturns++;
            var row = new HitRow(call.id, call.order, ++session.order, call.tick,
                    call.target.level().getGameTime(), call.age, session.controller.controllerAge(), call.body,
                    call.target == session.context.target(), call.damage, call.distance, call.before,
                    vitals(call.target), returned, returned ? result : null, thrownClass(thrown));
            if (session.hits.size() < MAX_HITS) session.hits.add(row); else session.omittedHits++;
        } catch (RuntimeException | LinkageError failure) { session.fault("hit_after", failure); }
        finally { session.activeHit = call.previous; session.pendingHits--; }
    }

    /** Exact target only; a matching attacker UUID alone never attributes damage to Treasury. */
    public static HurtCall beginHurt(LivingEntity target, DamageSource source, float amount, float lastHurt) {
        Session session;
        synchronized (ACTORS) { session = TARGETS.get(target); }
        if (session == null || !session.ownerThread()) return null;
        try {
            if (session.pendingHurts >= MAX_DEPTH) { session.fault("hurt:depth_limit"); return null; }
            var active = session.activeHit;
            int id = ++session.hurtCalls;
            var call = new HurtCall(session, session.activeHurt, id, ++session.order, target.level().getGameTime(),
                    active == null ? 0 : active.id, active != null && active.target == target,
                    source(source, session.context.actor()), amount, lastHurt, vitals(target));
            session.activeHurt = call; session.pendingHurts++;
            return call;
        } catch (RuntimeException | LinkageError failure) { session.fault("hurt_before", failure); return null; }
    }

    public static void endHurt(HurtCall call, float lastHurt, boolean returned, boolean result, Throwable thrown) {
        if (call == null) return;
        var session = call.session;
        try {
            if (!session.ownerThread()) return;
            if (session.activeHurt != call) session.fault("hurt:unmatched_call");
            if (returned) session.hurtReturns++;
            if (returned && result) session.trueHurtReturns++;
            var row = new HurtRow(call.id, call.previous == null ? 0 : call.previous.id,
                    call.order, ++session.order, call.tick, session.context.target().level().getGameTime(),
                    call.treasuryCall, call.sameTarget, call.source, call.amount, call.lastHurt,
                    lastHurt, call.before, vitals(session.context.target()), returned,
                    returned ? result : null, thrownClass(thrown));
            if (session.hurts.size() < MAX_HURTS) session.hurts.add(row); else session.omittedHurts++;
        } catch (RuntimeException | LinkageError failure) { session.fault("hurt_after", failure); }
        finally { session.activeHurt = call.previous; session.pendingHurts--; }
    }

    public static final class HitCall {
        private final Session session; private final HitCall previous; private final LivingEntity target;
        private final int id, age; private final long order, tick; private final Body body;
        private final Vitals before; private final double damage, distance;
        private HitCall(Session session, HitCall previous, LivingEntity target, int id, long order,
                        long tick, int age, Body body, Vitals before, double damage, double distance) {
            this.session=session;this.previous=previous;this.target=target;this.id=id;this.order=order;
            this.tick=tick;this.age=age;this.body=body;this.before=before;this.damage=damage;this.distance=distance;
        }
    }
    public static final class HurtCall {
        private final Session session; private final HurtCall previous; private final int id, treasuryCall;
        private final long order, tick; private final boolean sameTarget; private final Source source;
        private final float amount, lastHurt; private final Vitals before;
        private HurtCall(Session session, HurtCall previous, int id, long order, long tick,
                         int treasuryCall, boolean sameTarget, Source source, float amount, float lastHurt, Vitals before) {
            this.session=session;this.previous=previous;this.id=id;this.order=order;this.tick=tick;
            this.treasuryCall=treasuryCall;this.sameTarget=sameTarget;this.source=source;
            this.amount=amount;this.lastHurt=lastHurt;this.before=before;
        }
    }

    public static final class Session {
        private final Context context; private final Thread thread = Thread.currentThread();
        private final long startedTick; private final Vitals initialTarget;
        private final List<HitRow> hits = new ArrayList<>(); private final List<HurtRow> hurts = new ArrayList<>();
        private final AtomicInteger faults = new AtomicInteger(); private final AtomicReference<String> firstFault = new AtomicReference<>("");
        private TreasuryController controller; private HitCall activeHit; private HurtCall activeHurt;
        private int hitCalls, hitReturns, trueHitReturns, hurtCalls, hurtReturns, trueHurtReturns;
        private int omittedHits, omittedHurts, pendingHits, pendingHurts; private long order; private boolean closed;
        private Map<String,Object> predicate = Map.of();
        private Session(Context context) {
            this.context = context;
            long tick=-1;Vitals initial=null;
            try { tick=context.target().level().getGameTime();initial=vitals(context.target()); }
            catch (RuntimeException | LinkageError failure) { fault("initial_snapshot",failure); }
            startedTick=tick;initialTarget=initial;
        }
        private boolean ownerThread() {
            if (Thread.currentThread() == thread) return true;
            fault("observation:wrong_thread"); return false;
        }
        private void fault(String where, Throwable error) { fault(where+":"+error.getClass().getName()+":"+error.getMessage()); }
        private void fault(String reason) { faults.incrementAndGet(); firstFault.compareAndSet("", bounded(reason, 256)); }
        public void bind(TreasuryController value) {
            try {
                if (closed) return;
                if (!ownerThread() || controller != null || !value.ownedBy(context.actor())
                        || !value.sourceAbility().equals(context.ability().id())) {
                    fault("bind:wrong_or_duplicate_controller"); return;
                }
                controller = value;
            } catch (RuntimeException | LinkageError failure) { fault("bind", failure); }
        }
        public void predicate(int hits, float before, float after, boolean confirmed) {
            // Copy the original assertion inputs; never evaluate an alternate success rule.
            try { predicate = Map.of("hits", hits, "target_health_before", before, "target_health_after", after,
                    "confirmed", confirmed, "authority", "Unchanged original hits > 0 && target health loss assertion"); }
            catch (RuntimeException | LinkageError failure) { fault("predicate_snapshot",failure); }
        }
        public void close(String terminal) {
            if (closed) return;
            closed = true;
            synchronized (ACTORS) {
                ACTORS.remove(context.actor(), this); TARGETS.remove(context.target(), this);
            }
            if (pendingHits != 0 || pendingHurts != 0 || activeHit != null || activeHurt != null) fault("close:incomplete_original_call");
            try {
                var result = new LinkedHashMap<String,Object>();
                result.put("schema",1);result.put("kind","native_treasury_attribution_v1");
                result.put("scope","OBSERVATION_ONLY_NO_ACCEPTANCE");
                result.put("terminal_outcome_authority","Original GameTest XML; probe completion does not certify the enclosing matrix case");
                result.put("status",terminal);result.put("test_name",context.helper().testInfo.getTestName());
                result.put("ability",context.ability().id());result.put("npc",context.npc());
                try { sourceStamp(result); }
                catch (IOException | RuntimeException | LinkageError failure) {
                    fault("source_stamp",failure);result.put("source_stamp_unavailable",bounded(failure.getClass().getName()+":"+failure.getMessage(),256));
                }
                result.put("actor",body(context.actor()));result.put("target",body(context.target()));
                result.put("dimension",context.target().level().dimension().location().toString());
                result.put("started_native_tick",startedTick);result.put("closed_native_tick",context.target().level().getGameTime());
                result.put("original_observation_ticks",85);result.put("initial_target",initialTarget);result.put("final_target",vitals(context.target()));
                result.put("original_damage_predicate",predicate);
                if (controller != null) {
                    result.put("controller",Map.of("body",body(controller),"age",controller.controllerAge(),
                            "hits",controller.hits(),"removed",controller.isRemoved(),"same_exact_actor",controller.ownedBy(context.actor())));
                    if (controller.hits()!=trueHitReturns) fault("close:original_controller_hit_count_mismatch");
                }
                else result.put("controller_unavailable",true);
                result.put("attribution_rule","activeTreasuryCall links synchronous hurt calls only; zero means outside the exact observed Treasury hit call. Health change and attacker identity alone do not attribute a Treasury hit.");
                result.put("hurt_observation_scope","Original LivingEntity.hurt input/result; before/after health spans any nested calls identified by parentHurtCall. Direct health writes outside hurt are not observed, and return false alone does not identify the rejecting guard.");
                result.put("capture_limits",Map.of("hit_rows",MAX_HITS,"hurt_rows",MAX_HURTS,"nested_calls",MAX_DEPTH,
                        "bytes",MAX_BYTES,"sidecars_per_process",MAX_SIDECARS,"active_sessions",MAX_SESSIONS));
                result.put("hit_calls",hitCalls);result.put("hit_returns",hitReturns);result.put("true_hit_returns",trueHitReturns);
                result.put("hurt_calls",hurtCalls);result.put("hurt_returns",hurtReturns);result.put("true_hurt_returns",trueHurtReturns);
                result.put("omitted_hit_rows",omittedHits);result.put("omitted_hurt_rows",omittedHurts);
                result.put("pending_hit_calls",pendingHits);result.put("pending_hurt_calls",pendingHurts);
                result.put("fault_count",faults.get());result.put("first_fault",firstFault.get());
                result.put("diagnostics_complete",faults.get()==0&&omittedHits==0&&omittedHurts==0);
                result.put("hit_rows",List.copyOf(hits));result.put("hurt_rows",List.copyOf(hurts));
                byte[] bytes=(new Gson().toJson(result)+"\n").getBytes(StandardCharsets.UTF_8);
                if (bytes.length>MAX_BYTES) throw new IOException("sidecar_byte_limit");
                if (SIDECARS.incrementAndGet()>MAX_SIDECARS) throw new IOException("sidecar_count_limit");
                Path gameDirectory=FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();
                String profile=switch(gameDirectory.getFileName().toString()) {
                    case "gametest-world"->"full";case "gametest-without-society"->"without-society";
                    case "city-test-world"->"city";case "modern-test-world"->"modern";default->"other";
                };
                Path directory=gameDirectory.getParent().resolve("modern-native-evidence");
                if (Files.isSymbolicLink(directory)) throw new IOException("linked_sidecar_directory");
                Files.createDirectories(directory);
                String ability=context.ability().id();
                if (!ability.matches("[a-z0-9_]{1,120}")) throw new IOException("invalid_ability_filename");
                Path path=directory.resolve(profile+"-treasury-"+(context.npc()?"npc-":"player-")+ability+"-attribution.json");
                Files.write(path,bytes,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);
                try { LOGGER.info("HG_NATIVE_TREASURY_ATTRIBUTION status={} ability={} npc={} hits={} hurts={} faults={} omitted={}/{} bytes={}",
                        terminal,ability,context.npc(),hitCalls,hurtCalls,faults.get(),omittedHits,omittedHurts,bytes.length); }
                catch (RuntimeException | LinkageError failure) { fault("summary_log",failure); }
            } catch (IOException | RuntimeException | LinkageError failure) {
                fault("sidecar",failure);
                try { LOGGER.warn("HG_NATIVE_TREASURY_ATTRIBUTION_UNAVAILABLE ability={} npc={} reason={}",
                        context.ability().id(),context.npc(),bounded(failure.getClass().getName()+":"+failure.getMessage(),256)); }
                catch (RuntimeException | LinkageError loggingFailure) { fault("unavailable_log",loggingFailure); }
            } finally { activeHit=null;activeHurt=null; }
        }
        private void sourceStamp(Map<String,Object> result) throws IOException {
            String environment=System.getenv().getOrDefault("EXACT_SOURCE",System.getenv().getOrDefault("GITHUB_SHA","local"));
            result.put("source_commit",bounded(environment,160));result.put("source_stamp_kind","environment_only");
            if (!environment.equals("local")&&!environment.matches("[0-9a-f]{40}")) fault("source:invalid_environment_source");
            Path manifest=FMLPaths.GAMEDIR.get().resolve("native-weapon-contract-run.json");
            if (!Files.exists(manifest)) return;
            if (Files.isSymbolicLink(manifest)||!Files.isRegularFile(manifest)||Files.size(manifest)>16*1024)
                throw new IOException("invalid_existing_run_manifest");
            byte[] bytes=Files.readAllBytes(manifest);
            var run=JsonParser.parseString(new String(bytes,StandardCharsets.UTF_8)).getAsJsonObject();
            if (run.get("schema").getAsInt()!=1||!run.get("kind").getAsString().equals("native_weapon_contract_run_v1"))
                throw new IOException("invalid_existing_run_manifest_schema");
            String source=run.get("source_commit").getAsString();
            if (!source.equals("local")&&!source.matches("[0-9a-f]{40}")) throw new IOException("invalid_manifest_source");
            String nonce=run.get("run_nonce").getAsString();java.util.UUID.fromString(nonce);
            String runtime=run.get("runtime_profile").getAsString();
            if (!runtime.matches("[a-z0-9_-]{1,160}")) throw new IOException("invalid_manifest_profile");
            if (!environment.equals("local")&&!environment.equals(source)) fault("source:manifest_environment_mismatch");
            result.put("source_commit",source);result.put("environment_source_commit",environment);
            result.put("source_stamp_kind","existing_native_weapon_run_manifest");
            result.put("runtime_profile",runtime);
            result.put("run_nonce",nonce);
            try { result.put("run_manifest_sha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))); }
            catch (java.security.NoSuchAlgorithmException unavailable) { throw new IOException(unavailable); }
        }
    }

    private static Body body(Entity entity) {
        return entity==null?null:new Body(entity.getUUID().toString(),entity.getId(),
                bounded(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString(),160));
    }
    private static Vitals vitals(LivingEntity entity) {
        return new Vitals(entity.getHealth(),entity.getAbsorptionAmount(),entity.invulnerableTime,
                entity.isInvulnerable(),entity.isAlive(),entity.isRemoved());
    }
    private static Source source(DamageSource source, LivingEntity actor) {
        return new Source(bounded(source.typeHolder().unwrapKey().map(key->key.location().toString()).orElse(source.getMsgId()),160),
                body(source.getEntity()),body(source.getDirectEntity()),source.getEntity()==actor,source.getDirectEntity()==actor,
                source.is(DamageTypeTags.BYPASSES_COOLDOWN),source.is(DamageTypeTags.BYPASSES_INVULNERABILITY));
    }
    private static String thrownClass(Throwable thrown) { return thrown==null?"":bounded(thrown.getClass().getName(),160); }
    private static String bounded(String value,int limit) { return value.length()<=limit?value:value.substring(0,limit); }
    private TreasuryDamageObservation() {}
}
