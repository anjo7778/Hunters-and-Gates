package com.huntersandgates.immersion;

import com.huntersandgates.entity.PowerDecoyEntity;
import com.huntersandgates.society.NativeMedicalSupportReceipt;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.tournament.TournamentService;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.solocraft.entity.HunterEntity;
import net.solocraft.util.MageCombatHelper;

/**
 * Runtime evidence from native health writes, never reconstructed from saved health.
 * A completed medical appointment still belongs to the original life/work owner.
 */
public final class MedicalSupportEvidence {
    private static final int MAX_PATIENTS = 256, MAX_APPOINTMENTS = 16;
    private static final long WOUND_TICKS = 1_200;
    private static final double MAX_WOUND_HEALTH = 8;
    private record Wound(UUID event, UUID patient, UUID aggressor, long tick, double remaining) {}
    private static final class State {
        final LinkedHashMap<LivingEntity, Wound> wounds = new LinkedHashMap<>();
        final Map<LivingEntity, Treatment> appointments = new IdentityHashMap<>();
        final Map<LivingEntity, Integer> healDepth = new IdentityHashMap<>();
    }
    private static final Map<MinecraftServer, State> STATES = Collections.synchronizedMap(new WeakHashMap<>());
    private MedicalSupportEvidence() {}

    private static State existing(LivingEntity entity) {
        if (!(entity.level() instanceof ServerLevel level) || !level.getServer().isSameThread()) return null;
        return STATES.get(level.getServer());
    }
    private static long clock(LivingEntity entity) { return entity.getServer().overworld().getGameTime(); }
    private static boolean live(LivingEntity entity, Wound wound) {
        long now = clock(entity);
        return entity.isAlive() && !entity.isRemoved() && wound.remaining() > 0
                && now >= wound.tick() && now - wound.tick() <= WOUND_TICKS;
    }
    private static boolean temporary(LivingEntity entity) {
        return entity instanceof PowerDecoyEntity || entity.getPersistentData().contains("huntersgates_summoner")
                || entity.getPersistentData().getBoolean("huntersgates_mastery_farm");
    }
    private static UUID patientIdentity(LivingEntity entity) {
        if (!(entity.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !level.dimension().equals(Level.OVERWORLD) || !entity.isAlive() || entity.isRemoved()
                || entity.isSpectator() || temporary(entity) || TournamentService.protectedEntity(entity)) return null;
        if (entity instanceof ServerPlayer player) return player.isCreative() ? null : player.getUUID();
        if (!(entity instanceof HunterEntity hunter) || !HunterPresenceManager.isSocietyCombatant(hunter)) return null;
        var data = HunterSocietySavedData.get(level.getServer().overworld());
        var profile = HunterPresenceManager.profileFor(data, hunter);
        return profile != null && data.getHunterProfile(profile.hunterId) == profile
                && hunter.getUUID().equals(profile.presenceEntityId) && level.getEntity(hunter.getUUID()) == hunter
                ? profile.hunterId : null;
    }

    /** Called only around the native actuallyHurt health write, after armor, absorption and cancellation. */
    public static void nativeDamage(LivingEntity patient, DamageSource source, float before, float after) {
        if (!(patient.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !(patient instanceof ServerPlayer || patient instanceof HunterEntity)
                || !ModList.get().isLoaded("hunter_society") || !Float.isFinite(before) || !Float.isFinite(after)
                || after <= 0 || after >= before || !(source.getEntity() instanceof Mob hostile)
                || !(hostile instanceof Enemy) || hostile == patient || hostile.getTarget() != patient
                || hostile.level() != level || temporary(hostile) || patient.isAlliedTo(hostile)
                || hostile.isAlliedTo(patient) || !MageCombatHelper.isValidTarget(patient, hostile)) return;
        UUID identity = patientIdentity(patient); if (identity == null) return;
        var state = STATES.computeIfAbsent(level.getServer(), ignored -> new State());
        state.wounds.entrySet().removeIf(entry -> !live(entry.getKey(), entry.getValue()));
        if (!state.wounds.containsKey(patient) && state.wounds.size() >= MAX_PATIENTS)
            state.wounds.remove(state.wounds.keySet().iterator().next());
        state.wounds.put(patient, new Wound(UUID.randomUUID(), identity, hostile.getUUID(), clock(patient),
                Math.min(MAX_WOUND_HEALTH, before - after)));
    }

    /** Every native/raw health write consumes recovery or invalidates unproven new damage. Never changes health. */
    public static void healthChanged(LivingEntity entity, float before, float after) {
        State state = existing(entity); if (state == null || before == after) return;
        Wound wound = state.wounds.get(entity);
        if (!Float.isFinite(before) || !Float.isFinite(after) || after < before) {
            state.wounds.remove(entity);
            Treatment appointment = state.appointments.get(entity);
            if (appointment != null) appointment.invalidated = true;
        } else if (wound != null) {
            double remaining = wound.remaining() - (after - before);
            if (!live(entity, wound) || remaining <= 0) state.wounds.remove(entity);
            else state.wounds.put(entity, new Wound(wound.event(), wound.patient(), wound.aggressor(), wound.tick(), remaining));
        }
    }

    /** Native heal nesting prevents another callback's treatment from lending its recovery to this appointment. */
    public static boolean enterNativeHeal(LivingEntity entity) {
        State state = existing(entity);
        if (state == null || !state.appointments.containsKey(entity)) return false;
        int depth = state.healDepth.getOrDefault(entity, 0) + 1;
        state.healDepth.put(entity, depth);
        if (depth > MAX_APPOINTMENTS) state.appointments.get(entity).invalidated = true;
        return true;
    }
    public static void leaveNativeHeal(LivingEntity entity, boolean tracked) {
        if (!tracked) return;
        State state = existing(entity); if (state == null) return;
        int depth = state.healDepth.getOrDefault(entity, 1);
        if (depth <= 1) state.healDepth.remove(entity); else state.healDepth.put(entity, depth - 1);
    }
    public static final class HealWrite {
        private final Treatment appointment;
        private final Wound wound;
        private final float before;
        private boolean consumed;
        private HealWrite(Treatment appointment, Wound wound, float before) {
            this.appointment = appointment; this.wound = wound; this.before = before;
        }
    }
    /** A read-only lease immediately around heal()'s own uncancelled setHealth call. */
    public static HealWrite beforeNativeHealWrite(LivingEntity entity) {
        State state = existing(entity); if (state == null) return null;
        Treatment appointment = state.appointments.get(entity); Wound wound = state.wounds.get(entity);
        if (appointment == null || appointment.invalidated || wound == null || !live(entity, wound)
                || !appointment.wound.event().equals(wound.event())
                || state.healDepth.getOrDefault(entity, 0) != appointment.expectedDepth) return null;
        return new HealWrite(appointment, wound, entity.getHealth());
    }
    public static void afterNativeHealWrite(HealWrite write) {
        if (write == null || write.consumed) return;
        write.consumed = true;
        Treatment appointment = write.appointment;
        if (appointment.invalidated || appointment.state.appointments.get(appointment.patient) != appointment) return;
        float actual = appointment.patient.getHealth() - write.before;
        if (Float.isFinite(actual) && actual > 0)
            appointment.restored = Math.min(FirstAidPolicy.MAX_HEAL,
                    appointment.restored + Math.min(actual, write.wound.remaining()));
    }

    /** Package-private entry: only the actual original medical service stages an appointment. */
    static Treatment begin(HunterSocietySavedData data, SocietyServicesState services, UUID medic,
                            HunterEntity body, LivingEntity patient, int country, long cycle) {
        State state = existing(patient); if (state == null || state.appointments.size() >= MAX_APPOINTMENTS
                || state.appointments.containsKey(patient)) return null;
        Wound wound = state.wounds.get(patient);
        if (wound == null || !live(patient, wound) || !wound.patient().equals(patientIdentity(patient))
                || wound.aggressor().equals(medic) || wound.aggressor().equals(body.getUUID())) return null;
        var appointment = new Treatment(state, data, services, medic, body, patient, country, cycle, wound);
        if (!appointment.currentOwner() || !services.life().canRecordProfessionalWork(medic, cycle)) return null;
        state.appointments.put(patient, appointment);
        return appointment;
    }

    static final class Treatment implements AutoCloseable {
        final State state;
        final HunterSocietySavedData data;
        final SocietyServicesState services;
        final UUID medic;
        final HunterEntity body;
        final LivingEntity patient;
        final int country, expectedDepth;
        final long cycle;
        final Wound wound;
        final float initialHealth;
        boolean invalidated, completed;
        double restored;
        Treatment(State state, HunterSocietySavedData data, SocietyServicesState services, UUID medic,
                    HunterEntity body, LivingEntity patient, int country, long cycle, Wound wound) {
            this.state = state; this.data = data; this.services = services; this.medic = medic;
            this.body = body; this.patient = patient; this.country = country; this.cycle = cycle; this.wound = wound;
            initialHealth = patient.getHealth(); expectedDepth = state.healDepth.getOrDefault(patient, 0) + 1;
        }
        boolean currentOwner() {
            var server = body.getServer();
            return server != null && server.isSameThread() && server.overworld() != null
                    && data == HunterSocietySavedData.get(server.overworld())
                    && ((SocietyServicesCarrier) (Object) data).hg$getServices() == services
                    && ((SocietyServicesCarrier) (Object) data).hg$getQuarantinedServices() == null
                    && data.getSimulationCycle() == cycle
                    && ProfessionDutyService.publicDuty(services, medic) == ProfessionDutyService.Duty.MEDICAL_CARE
                    && ProfessionDutyService.availableBody(server, data, data.getHunterProfile(medic), country) == body
                    && wound.patient().equals(patientIdentity(patient));
        }
        void completed() {
            if (completed) return;
            completed = true;
            if (invalidated || state.appointments.get(patient) != this || !currentOwner()
                    || services.life().person(medic).lastWorkCycle() != cycle) return;
            double actual = Math.min(restored, patient.getHealth() - initialHealth);
            if (!Double.isFinite(actual) || actual <= 0) return;
            int milli = (int) Math.floor(Math.min(FirstAidPolicy.MAX_HEAL, actual) * 1_000);
            if (milli < 1) return;
            var receipt = new NativeMedicalSupportReceipt(medic, wound.event(), wound.patient(), wound.aggressor(), cycle, milli);
            NativeSocietyGrowthBridge.medicalSupportCompleted(new Completion(this, receipt));
            com.huntersandgates.society.NativeNpcSystemBridge.medicalSupportCompleted(new Completion(this, receipt));
        }
        @Override public void close() { state.appointments.remove(patient, this); }
    }

    /** Unforgeable completion capability; only a measured, committed treatment constructs it. */
    public static final class Completion {
        private final Treatment appointment;
        private final NativeMedicalSupportReceipt receipt;
        private boolean consumed;
        private Completion(Treatment appointment, NativeMedicalSupportReceipt receipt) {
            this.appointment = appointment; this.receipt = receipt;
        }
        public MinecraftServer server() { return appointment.body.getServer(); }
        public HunterSocietySavedData owner() { return appointment.data; }
        public SocietyHunterProfile hunter() { return appointment.data.getHunterProfile(receipt.hunter()); }
        public NativeMedicalSupportReceipt consume() {
            if (consumed) return null;
            consumed = true;
            return appointment.completed && !appointment.invalidated && appointment.currentOwner()
                    && appointment.services.life().person(receipt.hunter()).lastWorkCycle() == receipt.cycle()
                    ? receipt : null;
        }
        /** A completion cannot outlive this actual still-open original work transaction. */
        public boolean current() {
            return consumed && appointment.completed && !appointment.invalidated
                    && appointment.state.appointments.get(appointment.patient) == appointment
                    && appointment.currentOwner()
                    && appointment.services.life().person(receipt.hunter()).lastWorkCycle() == receipt.cycle();
        }
    }

    @SubscribeEvent public static void left(EntityLeaveLevelEvent event) {
        if (!(event.getEntity() instanceof LivingEntity entity)) return;
        State state = existing(entity); if (state == null) return;
        state.wounds.remove(entity);
        Treatment appointment = state.appointments.get(entity);
        if (appointment != null) appointment.invalidated = true;
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { STATES.remove(event.getServer()); }
}
