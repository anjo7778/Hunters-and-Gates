package com.huntersandgates.society;

import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.solocraft.entity.HunterEntity;

/** One paid Complete Authority source extends its finite ward to its original nearby native allies. */
public final class NativeDivineAllyWard {
    private static final int MAX_WARDS = 64, MAX_DAMAGE_PER_TICK = 128, DURATION = 160;
    private static final double RANGE_SQUARED = 25;
    private static final String ABILITY = "divine_energy_authority";
    private static final StackWalker WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private static final class State {
        final Map<HunterEntity, Ward> wards = new IdentityHashMap<>();
        final Map<DamageContainer, Boolean> consumed = new IdentityHashMap<>();
    }
    private static final Map<MinecraftServer, State> STATES = new IdentityHashMap<>();
    private NativeDivineAllyWard() {}

    private record Ally(LivingEntity body, Object owner, UUID identity) {
        static Ally current(LivingEntity body) {
            if (!(body.level() instanceof ServerLevel level) || !level.getServer().isSameThread() || !body.isAlive()
                    || body.isRemoved() || body.isSpectator() || level.getEntity(body.getUUID()) != body
                    || com.huntersandgates.tournament.TournamentService.protectedEntity(body)) return null;
            if (body instanceof ServerPlayer player)
                return !player.isCreative() && level.getServer().getPlayerList().getPlayer(player.getUUID()) == player
                        ? new Ally(player, player, player.getUUID()) : null;
            if (!(body instanceof HunterEntity hunter) || !NativeSocietyPowerBridge.eligible(hunter)) return null;
            var data = HunterSocietySavedData.get(level.getServer().overworld()); var profile = HunterPresenceManager.profileFor(data, hunter);
            return profile != null && data.getHunterProfile(profile.hunterId) == profile && data.getPlayerProfile(profile.hunterId) == null
                    ? new Ally(hunter, profile, profile.hunterId) : null;
        }
        boolean matches() { var current = current(body); return current != null && current.owner == owner && current.identity.equals(identity); }
    }
    private static final class Ward {
        final HunterEntity body;
        final NativeDivineActors.Current owner;
        final NativeDivineEvolutionState qualification;
        final NativeCastCommits.Receipt payment;
        final PowerPolicyServer.Scope policyScope;
        final PowerEngine.StepLease lease;
        final List<Ally> allies;
        final long until, evolutionRevision;
        boolean retired;
        DivineWardBudget budget = new DivineWardBudget(DivineWardBudget.CAPACITY);
        Ward(HunterEntity body, NativeDivineActors.Current owner, NativeCastCommits.Receipt payment,
                PowerEngine.StepLease lease, List<Ally> allies, PowerPolicyServer.Scope policyScope) {
            this.body = body; this.owner = owner; this.payment = payment; this.lease = lease; this.allies = allies;
            this.policyScope = policyScope;
            qualification = NativeDivineEvolutionStorage.state(owner.profile()); until = payment.tick() + DURATION;
            evolutionRevision = EvolutionPolicyServer.snapshot(body.getServer()).policy().revision();
        }
        boolean live() {
            if (retired) return false;
            long now = body.level().getGameTime(); var current = NativeDivineActors.current(body);
            boolean valid = current != null && current.profile() == owner.profile() && current.data() == owner.data()
                    && current.authority().equals(owner.authority()) && NativeDivineEvolutionStorage.state(owner.profile()) == qualification
                    && qualification != null && qualification.ascension() != null && now >= payment.tick() && now < until
                    && payment.level() == body.level() && PowerCombat.isCurrentSession(body, payment.castSession())
                    && payment.catalogueFingerprint().equals(PowerCatalog.fingerprint())
                    && PowerPolicyServer.currentScope(body.getServer(), policyScope)
                    && payment.policyRevision() <= PowerPolicyServer.revision(body.getServer())
                    && evolutionRevision == EvolutionPolicyServer.snapshot(body.getServer()).policy().revision()
                    && budget.remaining() > 0 && lease.valid(body) && PowerRuntime.ownsDivineWardSource(body, lease)
                    && allies.stream().allMatch(ally -> ally.matches() && ally.body.level() == body.level() && PowerTargets.ally(body, ally.body));
            // A later restoration of the same UUID is not a new original payment.
            if (!valid) retired = true;
            return valid;
        }
    }

    /** Only the native timed barrier owner can stage this; original fatigue and cooldown commit first. */
    public static void stage(LivingEntity actor, PowerEngine.StepLease lease) {
        if (!(actor instanceof HunterEntity body) || lease == null || !ABILITY.equals(lease.abilityId())
                || lease.step().type() != PowerCatalog.Operator.BARRIER || !lease.step().text("mode", "").equals("authority")
                || lease.step().number("capacity", 0) != DivineWardBudget.CAPACITY || lease.step().integer("duration_ticks", 0) != DURATION
                || !sourceOwner() || !lease.valid(body) || !PowerRuntime.ownsDivineWardSource(body, lease)) return;
        var current = NativeDivineActors.current(body);
        var qualification = current == null ? null : NativeDivineEvolutionStorage.state(current.profile());
        if (qualification == null || qualification.ascension() == null) return;
        var scope = PowerPolicyServer.captureScope(body.getServer(), PowerHolder.nativeHunter(current.profile().hunterId));
        long stagedRevision = PowerPolicyServer.revision(body.getServer());
        if (scope == null) return;
        NativeCastCommits.afterCommit(body, lease, receipt -> {
            var owner = NativeDivineActors.current(body);
            if (owner == null || owner.profile() != current.profile() || !owner.authority().equals(current.authority())
                    || NativeDivineEvolutionStorage.state(owner.profile()) != qualification || !lease.valid(body)
                    || !PowerRuntime.ownsDivineWardSource(body, lease) || !receipt.eventId().equals(lease.nativeCastIdentity())
                    || receipt.paymentKind() != NativeCastCommits.PaymentKind.MANAGED_FATIGUE || receipt.paidAmount() <= 0
                    || receipt.borrowed() || !receipt.actorId().equals(body.getUUID()) || receipt.level() != body.level()
                    || !receipt.holder().equals(PowerHolder.nativeHunter(owner.profile().hunterId))
                    || !ABILITY.equals(receipt.abilityId()) || receipt.ability() != PowerCatalog.get().abilities().get(ABILITY)
                    || !receipt.catalogueFingerprint().equals(PowerCatalog.fingerprint())
                    || !PowerPolicyServer.currentScope(body.getServer(), scope)
                    || receipt.policyRevision() < stagedRevision || receipt.policyRevision() > PowerPolicyServer.revision(body.getServer())
                    || receipt.tick() < qualification.ascension().completedAt()
                    || receipt.tick() > Long.MAX_VALUE - DURATION) return;
            var state = STATES.computeIfAbsent(body.getServer(), ignored -> new State());
            var old = state.wards.get(body);
            if (old != null && old.live() || old == null && state.wards.size() >= MAX_WARDS) return;
            var allies = PowerTargets.allies(body, 5).stream().filter(target -> target != body)
                    .map(Ally::current).filter(java.util.Objects::nonNull).limit(7).toList();
            if (!allies.isEmpty()) state.wards.put(body, new Ward(body, owner, receipt, lease, allies, scope));
        });
    }

    /** Native post-armor debit. The original damage pipeline alone changes absorption and health afterward. */
    public static float debit(LivingEntity recipient, DamageContainer container, float remaining) {
        if (!(recipient.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !Float.isFinite(remaining) || remaining <= 0 || !Float.isFinite(recipient.getAbsorptionAmount())
                || recipient.getAbsorptionAmount() < 0 || remaining <= recipient.getAbsorptionAmount()
                || Float.floatToIntBits(remaining) != Float.floatToIntBits(container.getNewDamage())
                || !(container.getSource().getEntity() instanceof LivingEntity hostile) || hostile == recipient
                || hostile.level() != level || !hostile.isAlive() || hostile.isRemoved()
                || !NativeHunterAccess.isValidTarget(recipient, hostile) || PowerTargets.ally(recipient, hostile)) return remaining;
        var state = STATES.get(level.getServer());
        if (state == null || state.consumed.size() >= MAX_DAMAGE_PER_TICK || state.consumed.containsKey(container)
                || !nativeDamageOwner()) return remaining;
        var choices = state.wards.values().stream().filter(ward -> ward.body != recipient && ward.body.level() == level
                        && ward.body.distanceToSqr(recipient) <= RANGE_SQUARED
                        && ward.allies.stream().anyMatch(ally -> ally.body == recipient))
                .sorted(Comparator.comparingDouble((Ward ward) -> ward.body.distanceToSqr(recipient))
                        .thenComparing(ward -> ward.body.getUUID())).limit(16).toList();
        for (var ward : choices) {
            if (!ward.live() || !PowerCombat.hasLoadedLineOfSight(ward.body, recipient)) continue;
            var debit = ward.budget.debit(remaining, recipient.getAbsorptionAmount());
            if (debit.blocked() <= 0) return remaining;
            ward.budget = debit.next(); state.consumed.put(container, Boolean.TRUE);
            container.setNewDamage(debit.after());
            // No mastery, XP, quest credit or another guard receipt is minted by this qualitative benefit.
            return debit.after();
        }
        return remaining;
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        var state = STATES.get(event.getServer()); if (state == null) return;
        state.wards.values().removeIf(ward -> !ward.live()); state.consumed.clear();
        if (state.wards.isEmpty()) STATES.remove(event.getServer());
    }
    @SubscribeEvent public static void left(EntityLeaveLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.getServer().isSameThread()) return;
        var state = STATES.get(level.getServer()); if (state == null) return;
        state.wards.values().removeIf(ward -> ward.body == event.getEntity()
                || ward.allies.stream().anyMatch(ally -> ally.body == event.getEntity()));
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { STATES.remove(event.getServer()); }
    private static boolean sourceOwner() {
        return WALKER.walk(frames -> frames.map(StackWalker.StackFrame::getDeclaringClass)
                .dropWhile(c -> c == NativeDivineAllyWard.class || c == SocietyPowerAccess.class)
                .findFirst().map(c -> c == PowerRuntime.class).orElse(false));
    }
    private static boolean nativeDamageOwner() {
        return WALKER.walk(frames -> frames.anyMatch(frame -> frame.getMethodName().equals("actuallyHurt")
                && (frame.getDeclaringClass() == LivingEntity.class || frame.getDeclaringClass() == Player.class)));
    }
}
