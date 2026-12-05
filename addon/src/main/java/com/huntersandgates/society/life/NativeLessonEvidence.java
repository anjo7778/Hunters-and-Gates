package com.huntersandgates.society.life;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.NativeDisciplineTalents;
import com.huntersandgates.society.NativeEvolutionState;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeGrowthState;
import com.huntersandgates.society.NativePaidLessonReceipt;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.server.MinecraftServer;

/** A short-lived capability inside the original academy payment/award/fatigue transaction. */
public final class NativeLessonEvidence {
    private static final int MAX_NESTING = 16;
    private static final Map<SocietyHunterProfile, Award> AWARDS = new IdentityHashMap<>();
    private NativeLessonEvidence() {}

    /** Only the original package-owned academy producer can open an appointment. */
    static Transaction begin(MinecraftServer server, HunterSocietySavedData owner, LifeState life,
                             SocietyHunterProfile pupil, SocietyHunterProfile teacher, long cycle, long tuition) {
        return new Transaction(server, owner, life, pupil, teacher, cycle, tuition);
    }

    /** The bridge can claim only the exact award currently executing on its owning server thread. */
    public static Award currentAward(SocietyHunterProfile profile, long rawXp) {
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread()) return null;
        Award award = AWARDS.get(profile);
        return award != null && award.receipt.rawXp() == rawXp && award.current() ? award : null;
    }

    static final class Transaction implements AutoCloseable {
        final MinecraftServer server;
        final HunterSocietySavedData owner;
        final LifeState life;
        final SocietyHunterProfile pupil, teacher;
        final LifeState.Person pupilLife, teacherLife;
        final NativeDisciplineTalents.Discipline discipline;
        final long cycle, tuition, pupilGold, teacherGold, training, raids, wins;
        final int pupilFatigue, teacherFatigue, country;
        Award award;
        boolean awarded, returned, completed, closed;

        Transaction(MinecraftServer server, HunterSocietySavedData owner, LifeState life,
                    SocietyHunterProfile pupil, SocietyHunterProfile teacher, long cycle, long tuition) {
            this.server = server; this.owner = owner; this.life = life; this.pupil = pupil; this.teacher = teacher;
            this.cycle = cycle; this.tuition = tuition;
            pupilLife = life.person(pupil.hunterId); teacherLife = life.person(teacher.hunterId);
            discipline = pupilLife == null ? null : discipline(pupilLife.specialty());
            country = pupilLife == null ? -1 : pupilLife.country();
            pupilGold = pupil.marketGold; teacherGold = teacher.marketGold;
            pupilFatigue = pupil.combatFatigue; teacherFatigue = teacher.combatFatigue;
            training = pupil.trainingSessions; raids = pupil.raids; wins = pupil.wins;
        }

        boolean currentOwner() {
            if (closed || server == null || !server.isSameThread() || server.overworld() == null
                    || owner != HunterSocietySavedData.get(server.overworld()) || owner.getSimulationCycle() != cycle
                    || owner.getHunterProfile(pupil.hunterId) != pupil || owner.getHunterProfile(teacher.hunterId) != teacher
                    || pupilLife == null || teacherLife == null || life.person(pupil.hunterId) != pupilLife
                    || life.person(teacher.hunterId) != teacherLife || !pupilLife.active() || !teacherLife.active()
                    || !teacher.hunterId.equals(pupilLife.mentor()) || teacherLife.career() != LifeState.Career.INSTRUCTOR
                    || pupilLife.specialty() != teacherLife.specialty() || country < 0
                    || pupilLife.country() != country || teacherLife.country() != country
                    || pupil.status != HunterLifeStatus.ACTIVE || teacher.status != HunterLifeStatus.ACTIVE
                    || pupil.retirementRequested || teacher.retirementRequested
                    || pupil.injuryDaysRemaining > 0 || teacher.injuryDaysRemaining > 0) return false;
            var services = (SocietyServicesCarrier) (Object) owner;
            if (services.hg$getQuarantinedServices() != null || services.hg$getServices() == null
                    || services.hg$getServices().life() != life) return false;
            var countries = CountryServer.data(server);
            if (!countries.healthy()) return false;
            var p = countries.state().citizen(pupil.hunterId); var t = countries.state().citizen(teacher.hunterId);
            return p != null && t != null && p.residence() == country && t.residence() == country;
        }

        boolean paid() {
            return currentOwner() && training < Long.MAX_VALUE && pupil.trainingSessions == training + 1
                    && pupil.raids == raids && pupil.wins == wins && tuition >= 6 && tuition <= 105
                    && pupilGold >= tuition && teacherGold >= 0 && teacherGold <= Long.MAX_VALUE - tuition
                    && pupil.marketGold == pupilGold - tuition && teacher.marketGold == teacherGold + tuition;
        }

        /** The existing award remains the sole XP transaction, including unadopted and unsupported actors. */
        void award(long rawXp) {
            if (awarded) throw new IllegalStateException("Academy award already executed");
            awarded = true;
            if (discipline != null && rawXp > 0 && paid() && pupil.combatFatigue == pupilFatigue
                    && teacher.combatFatigue == teacherFatigue && pupil.operationalState == HunterOperationalState.TRAINING
                    && AWARDS.size() < MAX_NESTING && !AWARDS.containsKey(pupil)) {
                award = new Award(this, new NativePaidLessonReceipt(pupil.hunterId, teacher.hunterId, discipline,
                        cycle, pupil.trainingSessions, tuition, rawXp));
                AWARDS.put(pupil, award);
            }
            try { HunterProgressionRules.awardXp(pupil, rawXp); returned = true; }
            finally { if (award != null) AWARDS.remove(pupil, award); }
        }

        void completed() {
            if (completed) return;
            completed = true;
            if (award != null && returned && validCompletion()) NativeSocietyGrowthBridge.paidLessonCompleted(new Completion(this));
        }

        boolean validCompletion() {
            if (!completed || !returned || award == null || !award.consumed || award.settled == null || !paid()
                    || pupil.combatFatigue != Math.min(100, pupilFatigue + 8)
                    || teacher.combatFatigue != Math.min(100, teacherFatigue + 2)
                    || pupilLife.lessonCycle() != cycle || pupilLife.nativeTrainingCycle() != cycle
                    || pupilLife.observedTraining() != pupil.trainingSessions) return false;
            var carrier = (NativeGrowthCarrier) (Object) pupil;
            var growth = carrier.hg$getGrowth();
            return carrier.hg$getQuarantinedGrowth() == null && growth != null
                    && growth.trainingSessions() == pupil.trainingSessions && award.settled.equals(growth.evolution());
        }

        @Override public void close() { closed = true; if (award != null) AWARDS.remove(pupil, award); }
    }

    /** Construction is private; fields alone cannot manufacture an admitted paid award. */
    public static final class Award {
        private final Transaction transaction;
        private final NativePaidLessonReceipt receipt;
        private boolean consumed, exact;
        private NativeEvolutionState settled;
        private Award(Transaction transaction, NativePaidLessonReceipt receipt) { this.transaction = transaction; this.receipt = receipt; }
        private boolean current() { return AWARDS.get(transaction.pupil) == this && transaction.paid(); }
        public NativePaidLessonReceipt consume() {
            if (consumed) return null;
            consumed = true;
            return current() ? receipt : null;
        }
        public void settled(NativeGrowthState state, boolean exactSource) {
            if (!consumed || !current() || state == null || !state.hunterId().equals(receipt.hunter())
                    || state.trainingSessions() != receipt.trainingSessions()) return;
            settled = state.evolution(); exact = exactSource;
        }
    }

    /** A once-only original work capability, consumed before that appointment closes. */
    public static final class Completion {
        private final Transaction transaction;
        private boolean consumed;
        private Completion(Transaction transaction) { this.transaction = transaction; }
        public MinecraftServer server() { return transaction.server; }
        public HunterSocietySavedData owner() { return transaction.owner; }
        public SocietyHunterProfile hunter() { return transaction.pupil; }
        public boolean exactSource() { return transaction.award.exact; }
        public NativePaidLessonReceipt consume() {
            if (consumed) return null;
            consumed = true;
            return transaction.validCompletion() ? transaction.award.receipt : null;
        }
    }

    static NativeDisciplineTalents.Discipline discipline(LifeState.Specialty specialty) {
        return switch (specialty) {
            case FRONTLINE, PROTECTION -> NativeDisciplineTalents.Discipline.PHYSICAL;
            case MARKSMAN, SCOUT -> NativeDisciplineTalents.Discipline.WEAPON_TECHNIQUE;
            case ARCANE -> NativeDisciplineTalents.Discipline.ARCANE;
            case MEDIC -> NativeDisciplineTalents.Discipline.HEALING;
            case GENERAL -> null;
        };
    }
}
