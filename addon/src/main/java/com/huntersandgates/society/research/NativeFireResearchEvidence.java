package com.huntersandgates.society.research;

import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.families.fire.FireResearchAccess;
import com.huntersandgates.families.fire.FireResearchDefinition;
import com.huntersandgates.families.fire.PowerFieldEntity;
import com.huntersandgates.families.fire.PowerMarks;
import com.huntersandgates.platform.EntityDepartureCleanup;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.FamilyProgress;
import com.huntersandgates.progression.NpcFireResearch;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeSocietyPowerBridge;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;

/**
 * Prospective, transient observations of two actual paid Fire actions and one
 * original native mark consumption. Only successful samples enter the existing
 * family portfolio. This class cannot cast, debit, create a target or write HP.
 */
public final class NativeFireResearchEvidence {
    private static final int MAX_ACTORS = 256, MAX_SOURCES = 512, MAX_ACTOR_MARKS = 32, MAX_HIT_DEPTH = 16;
    private static final Map<MinecraftServer, World> WORLDS = new IdentityHashMap<>();
    private static final ThreadLocal<Hit> HIT = new ThreadLocal<>();
    private static final StackWalker WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private NativeFireResearchEvidence() {}

    private static final class World {
        final Map<HunterEntity, NativeResearchParty> admitted = new IdentityHashMap<>();
        final Map<PowerEngine.StepLease, Mark> marks = new IdentityHashMap<>();
        final Map<PowerFieldEntity, Field> fields = new IdentityHashMap<>();
    }

    private abstract static class Source {
        final World world;
        final NativeResearchParty party;
        final PowerEngine.StepLease lease;
        final PowerCatalog.Ability definition;
        final PowerHolder holder;
        final PowerPolicyServer.Scope powerScope;
        final String fingerprint;
        final long created, evolutionRevision;
        NativeCastCommits.Receipt payment;
        boolean retired;

        Source(World world, NativeResearchParty party, PowerEngine.StepLease lease) {
            this.world = world; this.party = party; this.lease = lease;
            definition = PowerCatalog.get().abilities().get(lease.abilityId());
            holder = PowerHolder.nativeHunter(party.profile.hunterId);
            powerScope = PowerPolicyServer.captureScope(party.level.getServer(), holder);
            fingerprint = PowerCatalog.fingerprint(); created = party.level.getGameTime();
            evolutionRevision = EvolutionPolicyServer.snapshot(party.level.getServer()).policy().revision();
        }

        final boolean live() {
            if (retired) return false;
            var server = party.level.getServer(); long now = party.level.getGameTime();
            if (now < created || now - created >= NpcFireResearch.MARK_TICKS || !party.live()
                    || !EvolutionPolicyServer.npcResearchEnabled(server)
                    || EvolutionPolicyServer.snapshot(server).policy().revision() != evolutionRevision
                    || PowerCatalog.get().abilities().get(definition.id()) != definition
                    || !fingerprint.equals(PowerCatalog.fingerprint()) || !FireResearchDefinition.ready()
                    || !PowerPolicyServer.currentScope(server, powerScope)
                    || eligibleOwner(party.body) != party.profile || !lease.valid(party.body)
                    || !current() || payment != null && !PowerCombat.isCurrentSession(party.body, payment.castSession())) retired = true;
            return !retired;
        }

        abstract boolean current();

        final void committed(NativeCastCommits.Receipt actual) {
            if (payment != null || !live() || actual == null || actual.paymentKind() != NativeCastCommits.PaymentKind.MANAGED_FATIGUE
                    || actual.paidAmount() < 1 || actual.paidAmount() > 100 || actual.borrowed()
                    || actual.level() != party.level || actual.tick() != created || !actual.actorId().equals(party.body.getUUID())
                    || !Objects.equals(actual.eventId(), lease.nativeCastIdentity()) || actual.ability() != definition
                    || !actual.holder().equals(holder) || !actual.catalogueFingerprint().equals(fingerprint)
                    || !PowerCombat.isCurrentSession(party.body, actual.castSession())) { retired = true; return; }
            payment = actual;
        }

        final boolean paid() { return live() && payment != null; }
    }

    private static final class Mark extends Source {
        final NativeResearchParty.Target target;
        Mark(World world, NativeResearchParty party, PowerEngine.StepLease lease, NativeResearchParty.Target target) {
            super(world, party, lease); this.target = target;
        }
        @Override boolean current() { return party.current(target); }
        boolean present() { return paid() && PowerMarks.matches(party.body, target.body(), lease); }
    }

    private static final class Field extends Source {
        final PowerFieldEntity entity;
        Outcome primary, secondary;
        Field(World world, NativeResearchParty party, PowerEngine.StepLease lease, PowerFieldEntity entity) {
            super(world, party, lease); this.entity = entity;
        }
        @Override boolean current() {
            return party.level.getGameTime() - created <= NpcFireResearch.FIELD_TICKS
                    && entity.researchSource(party.body, lease);
        }
    }

    private record Outcome(Mark mark, NativeResearchParty.Target target, NpcFireResearch.Health health, long tick) {}

    private static final class Hit {
        final Hit parent;
        final Field field;
        final Mark mark;
        final NativeResearchParty.Target target;
        final LivingEntity primary;
        final long tick;
        final int depth;
        DamageSource nativeSource;
        int hurtCalls, writes;
        boolean inNativeHurt, nativeAccepted, invalid;
        float before, after;
        Hit(Hit parent, Field field, Mark mark, NativeResearchParty.Target target, LivingEntity primary) {
            this.parent = parent; this.field = field; this.mark = mark; this.target = target; this.primary = primary;
            tick = field.party.level.getGameTime(); depth = parent == null ? 1 : parent.depth + 1;
        }
    }

    private static boolean boundary(Class<?> expected) {
        return WALKER.walk(frames -> frames.map(StackWalker.StackFrame::getDeclaringClass)
                .filter(type -> !type.getName().startsWith(NativeFireResearchEvidence.class.getName()) && type != FireResearchAccess.class)
                .findFirst().orElse(null)) == expected;
    }

    private static World world(LivingEntity actor) {
        return actor != null && actor.level() instanceof ServerLevel level && level.getServer().isSameThread()
                ? WORLDS.get(level.getServer()) : null;
    }

    /** Observation precedes ordinary eligibility short circuits, including restored same-actor callbacks. */
    private static void observe(World world, LivingEntity actor) {
        if (world == null) return;
        for (var mark : List.copyOf(world.marks.values())) if (mark.party.body == actor) mark.live();
        for (var field : List.copyOf(world.fields.values())) if (field.party.body == actor) field.live();
        world.marks.values().removeIf(source -> source.retired);
        world.fields.values().removeIf(source -> source.retired);
    }

    private static SocietyHunterProfile eligibleOwner(LivingEntity actor) {
        if (!(actor instanceof HunterEntity body) || !(body.level() instanceof ServerLevel level)
                || !level.getServer().isSameThread() || body.isRemoved() || !body.isAlive() || body.isNoAi()
                || level.getEntity(body.getUUID()) != body || EntityDepartureCleanup.pending(body)) return null;
        var owner = HunterSocietySavedData.get(level.getServer().overworld());
        var profile = HunterPresenceManager.profileFor(owner, body);
        if (profile == null || owner.getHunterProfile(profile.hunterId) != profile
                || owner.getPlayerProfile(profile.hunterId) != null || level.getServer().getPlayerList().getPlayer(profile.hunterId) != null) return null;
        var carrier = (NativeGrowthCarrier) (Object) profile; var state = carrier.hg$getPowers();
        if (carrier.hg$getGrowth() == null || carrier.hg$getQuarantinedGrowth() != null || carrier.hg$getPendingPowers() != null
                || carrier.hg$getQuarantinedPowers() != null || state == null || !state.hunterId().equals(profile.hunterId)
                || !state.familyId().equals("fire") || !state.portfolio().owns("fire")
                || !NpcFireResearch.eligible(state.portfolio().families().get("fire"))
                || !NpcFireResearch.healthy(state.portfolio().families().get("fire"))
                || !NativeSocietyPowerBridge.eligible(body)
                || NativeSocietyPowerBridge.effectiveMastery(body, "fire").orElse(PowerMastery.BEGINNER).ordinal()
                    < PowerMastery.ADVANCED.ordinal()) return null;
        return profile;
    }

    /** The additional exact-ID gate is consulted before all ordinary mastery/legacy fallbacks. */
    public static boolean permits(LivingEntity actor) {
        observe(world(actor), actor);
        var profile = eligibleOwner(actor);
        return profile != null && EvolutionPolicyServer.npcResearchEnabled(actor.getServer()) && FireResearchDefinition.ready()
                && NpcFireResearch.certified(((NativeGrowthCarrier) (Object) profile).hg$getPowers().portfolio().families().get("fire"));
    }

    public static String status(MinecraftServer server, UUID hunter) {
        if (server == null || !server.isSameThread() || hunter == null) return "Fire research is unavailable.";
        var profile = HunterSocietySavedData.get(server.overworld()).getHunterProfile(hunter);
        if (profile == null) return "No original Hunter owns that identity.";
        var carrier = (NativeGrowthCarrier) (Object) profile;
        if (carrier.hg$getQuarantinedGrowth() != null || carrier.hg$getQuarantinedPowers() != null || carrier.hg$getPendingPowers() != null)
            return "Original progression is preserved read-only; research is unavailable.";
        var state = carrier.hg$getPowers(); FamilyProgress progress = state == null ? null : state.portfolio().families().get("fire");
        if (!NpcFireResearch.eligible(progress)) return "Fire research requires the earned Intermediate and Advanced Fire milestones.";
        if (!NpcFireResearch.healthy(progress)) return "Fire research evidence is unsupported and is preserved unchanged.";
        return "Fire field research: " + NpcFireResearch.samples(progress) + "/3 distinct native encounters; "
                + (NpcFireResearch.certified(progress) ? "Forked Flame Pillar earned" : "Forked Flame Pillar not yet earned")
                + (EvolutionPolicyServer.npcResearchEnabled(server) ? "." : "; option paused.");
    }

    public static void nativeHelpersSpawned(ServerPlayer player) {
        if (!boundary(GateEntryManager.class) || player == null || !player.server.isSameThread()
                || !EvolutionPolicyServer.npcResearchEnabled(player.server) || !FireResearchDefinition.ready()) return;
        var world = WORLDS.computeIfAbsent(player.server, ignored -> new World());
        for (var entry : NativeResearchParty.capture(player).entrySet()) {
            if (world.admitted.size() >= MAX_ACTORS && !world.admitted.containsKey(entry.getKey())) break;
            world.admitted.putIfAbsent(entry.getKey(), entry.getValue());
        }
    }

    private static NativeResearchParty sourceParty(World world, LivingEntity actor, PowerEngine.StepLease lease, String ability) {
        observe(world, actor);
        if (world == null || !(actor instanceof HunterEntity body) || lease == null || !ability.equals(lease.abilityId())
                || lease.nativeCastIdentity() == null || !lease.valid(actor) || !FireResearchDefinition.ready()
                || !EvolutionPolicyServer.npcResearchEnabled(actor.getServer())
                || world.marks.size() + world.fields.size() >= MAX_SOURCES) return null;
        var party = world.admitted.get(body);
        return party != null && party.live() && eligibleOwner(actor) == party.profile ? party : null;
    }

    public static void markCreated(LivingEntity actor, LivingEntity target, PowerEngine.StepLease lease) {
        if (!boundary(PowerMarks.class)) return;
        var world = world(actor); var party = sourceParty(world, actor, lease, NpcFireResearch.MARK);
        if (party == null || world.marks.containsKey(lease)
                || world.marks.values().stream().filter(mark -> mark.party.body == actor).count() >= MAX_ACTOR_MARKS
                || !PowerMarks.matches(actor, target, lease)) return;
        var originalTarget = party.target(target); if (originalTarget == null) return;
        var source = new Mark(world, party, lease, originalTarget); if (!source.live()) return;
        world.marks.put(lease, source);
        if (!NativeCastCommits.afterCommit(actor, lease, receipt -> {
            source.committed(receipt);
            if (!PowerMarks.matches(actor, target, lease)) source.retired = true;
        })) { source.retired = true; world.marks.remove(lease); }
    }

    public static void fieldCreated(LivingEntity actor, PowerFieldEntity entity, PowerEngine.StepLease lease) {
        if (!boundary(PowerFieldEntity.class)) return;
        var world = world(actor); var party = sourceParty(world, actor, lease, NpcFireResearch.PILLAR);
        if (party == null || world.fields.containsKey(entity) || !entity.researchSource(actor, lease)) return;
        var source = new Field(world, party, lease, entity); if (!source.live()) return;
        world.fields.put(entity, source);
        if (!NativeCastCommits.afterCommit(actor, lease, source::committed)) { source.retired = true; world.fields.remove(entity); }
    }

    /** Every wrapped field hit executes its original callback exactly once, even when no experiment qualifies. */
    public static boolean hit(LivingEntity actor, PowerFieldEntity entity, LivingEntity primary,
                              LivingEntity target, PowerEngine.StepLease lease, BooleanSupplier original) {
        Objects.requireNonNull(original); var previous = HIT.get(); Hit observed = null;
        var world = world(actor); observe(world, actor);
        if (boundary(PowerFieldEntity.class) && world != null) {
            var field = world.fields.get(entity);
            if (field != null && field.lease == lease && field.paid()) {
                if (primary == target) {
                    field.primary = null; field.secondary = null;
                    var mark = world.marks.values().stream().filter(value -> value.party == field.party
                            && value.target.body() == primary && value.present()).findFirst().orElse(null);
                    if (mark != null && field.created > mark.created) observed = new Hit(previous, field, mark, mark.target, primary);
                } else if (field.primary != null && field.primary.tick() == field.party.level.getGameTime()
                        && field.primary.target().body() == primary && field.primary.mark().present()) {
                    field.secondary = null;
                    var exact = field.party.target(target);
                    if (exact != null && exact.encounter() == field.primary.target().encounter()
                            && exact.room().equals(field.primary.target().room()))
                        observed = new Hit(previous, field, field.primary.mark(), exact, primary);
                }
            }
        }
        if (observed != null && observed.depth > MAX_HIT_DEPTH) observed = null;
        HIT.set(observed); boolean accepted = false;
        try { accepted = original.getAsBoolean(); return accepted; }
        finally {
            try { if (observed != null) finish(observed, accepted); }
            finally { if (previous == null) HIT.remove(); else HIT.set(previous); }
        }
    }

    /** Exact original hurt invocation and return, including nested rejection; no damage input is changed. */
    public static boolean nativeHurt(LivingEntity target, DamageSource source, BooleanSupplier original) {
        var hit = HIT.get();
        if (hit == null || hit.target.body() != target || !boundary(LivingEntity.class)) return original.getAsBoolean();
        hit.hurtCalls++;
        boolean owns = hit.hurtCalls == 1 && !hit.inNativeHurt && source != null && source.getEntity() == hit.field.party.body;
        if (!owns) { hit.invalid = true; return original.getAsBoolean(); }
        hit.nativeSource = source; hit.inNativeHurt = true;
        try { hit.nativeAccepted = original.getAsBoolean(); return hit.nativeAccepted; }
        finally { hit.inNativeHurt = false; }
    }

    /** Called only around the original post-mitigation HP write in LivingEntity.actuallyHurt. */
    public static void nativeDamage(LivingEntity target, DamageSource source, float before, float after) {
        var hit = HIT.get();
        if (hit == null || !boundary(LivingEntity.class) || hit.target.body() != target) return;
        hit.writes++;
        if (!hit.inNativeHurt || hit.nativeSource != source || source.getEntity() != hit.field.party.body
                || hit.writes != 1 || !hit.field.paid() || !hit.mark.present()
                || !hit.field.party.current(hit.target) || hit.tick != target.level().getGameTime()) { hit.invalid = true; return; }
        hit.before = before; hit.after = after;
    }

    private static void finish(Hit hit, boolean accepted) {
        observe(hit.field.world, hit.field.party.body);
        if (!accepted || !hit.nativeAccepted || hit.invalid || hit.hurtCalls != 1 || hit.writes != 1
                || !hit.field.paid() || !hit.mark.present() || !hit.field.party.current(hit.target)
                || hit.tick != hit.field.party.level.getGameTime()
                || Float.floatToRawIntBits(hit.target.body().getHealth()) != Float.floatToRawIntBits(hit.after)) return;
        final NpcFireResearch.Health health;
        try { health = new NpcFireResearch.Health(hit.before, hit.after); }
        catch (IllegalArgumentException nonUseful) { return; }
        var result = new Outcome(hit.mark, hit.target, health, hit.tick);
        if (hit.primary == hit.target.body()) hit.field.primary = result;
        else hit.field.secondary = result;
    }

    public static void consumed(LivingEntity actor, LivingEntity primary, LivingEntity secondary,
                                PowerEngine.StepLease markLease, PowerEngine.StepLease fieldLease) {
        if (!boundary(PowerMarks.class)) return;
        var world = world(actor); observe(world, actor); if (world == null) return;
        var mark = world.marks.get(markLease);
        var field = world.fields.values().stream().filter(value -> value.lease == fieldLease && value.party.body == actor).findFirst().orElse(null);
        if (mark == null || field == null || mark.party != field.party || mark.target.body() != primary
                || !mark.paid() || !field.paid() || field.primary == null || field.secondary == null) return;
        var a = field.primary; var b = field.secondary; field.primary = null; field.secondary = null;
        if (a.mark() != mark || b.mark() != mark || a.target().body() != primary || b.target().body() != secondary
                || a.tick() != b.tick() || a.tick() != actor.level().getGameTime()
                || a.target().encounter() != b.target().encounter() || !a.target().room().equals(b.target().room())
                || !mark.party.current(a.target()) || !mark.party.current(b.target())) return;
        final NpcFireResearch.Sample sample;
        try {
            sample = new NpcFireResearch.Sample(mark.party.profile.hunterId, mark.party.instance.id(), a.target().encounterId(),
                    primary.getUUID(), secondary.getUUID(), mark.payment.eventId(), field.payment.eventId(),
                    mark.payment.tick(), field.payment.tick(), a.tick(), mark.payment.paidAmount(), field.payment.paidAmount(), a.health(), b.health());
        } catch (IllegalArgumentException unsupported) { mark.retired = true; return; }
        // The exact original mark is already gone. Consume this observation even
        // when a duplicate encounter, paused option or full native record refuses it.
        mark.retired = true; world.marks.remove(markLease);
        var carrier = (NativeGrowthCarrier) (Object) mark.party.profile; var state = carrier.hg$getPowers();
        if (state == null || state.portfolio().revision() == Long.MAX_VALUE || !field.paid()) return;
        var previous = state.portfolio(); var before = previous.families().get("fire");
        var next = NpcFireResearch.observe(before, sample);
        if (next != before) NativeSocietyPowerBridge.updatePortfolio(mark.party.body, previous.revision(), previous.progress("fire", next));
    }

    public static void sweep(MinecraftServer server) {
        if (!server.isSameThread()) return; var world = WORLDS.get(server); if (world == null) return;
        for (var actor : List.copyOf(world.admitted.keySet())) observe(world, actor);
        world.admitted.entrySet().removeIf(entry -> {
            if (!entry.getKey().isRemoved() && entry.getKey().isAlive() && !entry.getValue().player.isRemoved()) return false;
            entry.getValue().retire(); clear(entry.getKey()); return true;
        });
    }

    public static void clear(LivingEntity actor) {
        var world = world(actor); if (world == null) return;
        world.marks.values().removeIf(source -> { if (source.party.body != actor) return false; source.retired = true; return true; });
        world.fields.values().removeIf(source -> { if (source.party.body != actor) return false; source.retired = true; return true; });
    }
    public static void removed(PowerFieldEntity entity) {
        if (!(entity.level() instanceof ServerLevel level) || !level.getServer().isSameThread()) return;
        var world = WORLDS.get(level.getServer()); if (world == null) return;
        var source = world.fields.remove(entity); if (source != null) source.retired = true;
    }
    public static void stopped(MinecraftServer server) { WORLDS.remove(server); HIT.remove(); }
}
