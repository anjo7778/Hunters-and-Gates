package com.huntersandgates.society;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Bounded service history and recovery within the original saved NPC Monarch.
 * These are useful-combat witnesses, never XP, native Shadow data or live entity state.
 */
public record NativeShadowArmy(boolean commandLearned, boolean legionLearned, UUID general,
                              Doctrine doctrine, long encounter, long lastActivity,
                              List<Battle> battles, List<UUID> encounterTargets, List<Recovery> recovery) {
    public enum Doctrine { FOCUS, SCREEN }
    public static final int MAX_BATTLES = 24, MAX_RETAINERS = 128;
    public static final long ENCOUNTER_BREAK = 600, RECOVERY_TICKS = 600, GENERAL_RECOVERY_TICKS = 300;
    public static final NativeShadowArmy EMPTY = new NativeShadowArmy(false, false, null, Doctrine.FOCUS,
            0, -1, List.of(), List.of(), List.of());

    public record Battle(UUID retainer, UUID target, UUID cast, long encounter, long tick) {
        public Battle {
            requireId(retainer); requireId(target); requireId(cast);
            if (retainer.equals(target) || encounter < 0 || tick < encounter)
                throw new IllegalArgumentException("Invalid Shadow service witness");
        }
    }
    public record Recovery(UUID retainer, long until) {
        public Recovery {
            requireId(retainer);
            if (until < 0) throw new IllegalArgumentException("Invalid Shadow recovery");
        }
    }

    public NativeShadowArmy {
        Objects.requireNonNull(doctrine);
        battles = List.copyOf(battles); encounterTargets = List.copyOf(encounterTargets); recovery = List.copyOf(recovery);
        if (general != null) requireId(general);
        if (legionLearned && !commandLearned || commandLearned && general == null
                || !commandLearned && doctrine != Doctrine.FOCUS
                || encounter < 0 || lastActivity < -1 || lastActivity >= 0 && encounter > lastActivity
                || lastActivity == -1 && (encounter != 0 || !battles.isEmpty() || !encounterTargets.isEmpty())
                || battles.size() > MAX_BATTLES || encounterTargets.size() > MAX_BATTLES
                || recovery.size() > MAX_RETAINERS)
            throw new IllegalArgumentException("Invalid bounded Shadow army");
        var targetIds = new HashSet<UUID>();
        for (var id : encounterTargets) { requireId(id); if (!targetIds.add(id)) throw invalid("Duplicate encounter target"); }
        var pairs = new HashSet<String>();
        long previous = -1;
        for (var battle : battles) {
            if (battle.tick() < previous || battle.tick() > lastActivity || battle.encounter() > encounter
                    || !pairs.add(battle.target() + ":" + battle.encounter())
                    || battle.encounter() == encounter && !targetIds.contains(battle.target()))
                throw invalid("Invalid Shadow encounter history");
            previous = battle.tick();
        }
        var recovering = new HashSet<UUID>();
        for (var record : recovery) if (!recovering.add(record.retainer())) throw invalid("Duplicate recovery record");
    }

    public int rosterCapacity() { return legionLearned ? 128 : commandLearned ? 32 : 6; }
    public int activeLimit() { return legionLearned ? 6 : commandLearned ? 4 : 3; }
    public int targets() { return (int) battles.stream().map(Battle::target).distinct().count(); }
    public int encounters() { return (int) battles.stream().map(Battle::encounter).distinct().count(); }
    public int service(UUID retainer) { return (int) battles.stream().filter(b -> b.retainer().equals(retainer)).count(); }
    public boolean recovering(UUID id, long now) {
        return now < 0 || recovery.stream().anyMatch(r -> r.retainer().equals(id) && now < r.until());
    }

    /** One target per real encounter for the whole army; discarded history cannot be replayed within that encounter. */
    NativeShadowArmy observe(UUID retainer, UUID target, UUID cast, long now, List<NativeMonarchState.Retainer> owned) {
        requireId(retainer); requireId(target); requireId(cast);
        if (now < 0 || now < lastActivity || legionLearned || owned.stream().noneMatch(r -> r.id().equals(retainer))) return this;
        boolean fresh = lastActivity < 0 || now - lastActivity > ENCOUNTER_BREAK;
        long nextEncounter = fresh ? now : encounter;
        var seen = new ArrayList<>(fresh ? List.<UUID>of() : encounterTargets);
        var next = new ArrayList<>(battles);
        if (!seen.contains(target) && seen.size() < MAX_BATTLES) {
            seen.add(target);
            if (next.size() == MAX_BATTLES) next.removeFirst();
            next.add(new Battle(retainer, target, cast, nextEncounter, now));
        }
        UUID nextGeneral = general;
        if (nextGeneral == null) {
            nextGeneral = owned.stream().filter(r -> experienced(next, r.id()))
                    .sorted(Comparator.comparingLong(NativeMonarchState.Retainer::earnedTick)
                            .thenComparing(r -> r.id().toString()))
                    .map(NativeMonarchState.Retainer::id).findFirst().orElse(null);
        }
        boolean command = commandLearned || nextGeneral != null && qualifies(next, 12, 4, 3);
        boolean legion = legionLearned || command && qualifies(next, 24, 8, 6);
        Doctrine nextDoctrine = doctrine;
        if (command && !commandLearned) {
            UUID leader = nextGeneral;
            var kind = owned.stream().filter(r -> r.id().equals(leader)).findFirst().orElseThrow().kind();
            nextDoctrine = kind == NativeMonarchState.RetainerKind.GUARD ? Doctrine.SCREEN : Doctrine.FOCUS;
        }
        var value = new NativeShadowArmy(command, legion, nextGeneral, nextDoctrine, nextEncounter, now,
                next, seen, recovery.stream().filter(r -> r.until() > now).toList());
        return equals(value) ? this : value;
    }

    /** Destruction retires the current paid body; only a later paid cast can deploy this record again. */
    NativeShadowArmy defeated(UUID retainer, long now) {
        requireId(retainer);
        if (now < 0) return this;
        long delay = retainer.equals(general) ? GENERAL_RECOVERY_TICKS : RECOVERY_TICKS;
        long until = now > Long.MAX_VALUE - delay ? Long.MAX_VALUE : now + delay;
        for (var prior : recovery) if (prior.retainer().equals(retainer)) until = Math.max(until, prior.until());
        var next = new ArrayList<>(recovery.stream().filter(r -> r.until() > now && !r.retainer().equals(retainer)).toList());
        if (next.size() >= MAX_RETAINERS) return this;
        next.add(new Recovery(retainer, until));
        return new NativeShadowArmy(commandLearned, legionLearned, general, doctrine, encounter, lastActivity,
                battles, encounterTargets, next);
    }

    private static boolean experienced(List<Battle> battles, UUID retainer) {
        return qualifies(battles.stream().filter(b -> b.retainer().equals(retainer)).toList(), 4, 3, 3);
    }
    private static boolean qualifies(List<Battle> battles, int outcomes, int targets, int encounters) {
        return battles.size() >= outcomes && battles.stream().map(Battle::target).distinct().count() >= targets
                && battles.stream().map(Battle::encounter).distinct().count() >= encounters;
    }
    private static void requireId(UUID id) {
        if (id == null || id.equals(new UUID(0, 0))) throw invalid("Invalid Shadow witness identity");
    }
    private static IllegalArgumentException invalid(String reason) { return new IllegalArgumentException(reason); }
}
