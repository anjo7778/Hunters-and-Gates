package com.huntersandgates.society.life;

import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/** Applies prospective condition only at the original native condition multiplier. */
public final class NativePhysiologyBridge {
    /** No copied age, wear, health, condition or status is retained here. */
    public record Binding(HunterSocietySavedData owner, SocietyServicesState services,
                          LifeState life, LifeState.Person person) {}
    private record Loading(HunterSocietySavedData owner, SocietyServicesState services) {}
    private static final ThreadLocal<Loading> LOADING = new ThreadLocal<>();
    // Exact pinned HunterSocietySavedData.get constant. Lookup never invokes its factory.
    private static final String ORIGINAL_DATA_KEY = "hunter_society";

    private NativePhysiologyBridge() {}

    private static SocietyServicesState services(HunterSocietySavedData owner) {
        if (!((Object) owner instanceof SocietyServicesCarrier carrier) || carrier.hg$getQuarantinedServices() != null) return null;
        return carrier.hg$getServices();
    }

    private static HunterSocietySavedData cachedOwner(MinecraftServer server) {
        if (server == null || !server.isSameThread() || server.overworld() == null) return null;
        var cache = ((WorkshopDataStorageAccessor) (Object) server.overworld().getDataStorage()).huntersgates$cachedData();
        var value = cache.get(ORIGINAL_DATA_KEY);
        return value instanceof HunterSocietySavedData owner ? owner : null;
    }

    private static boolean current(HunterSocietySavedData owner, SocietyServicesState state) {
        if (owner == null || state == null || services(owner) != state) return false;
        Loading loading = LOADING.get();
        if (loading != null) return loading.owner() == owner && loading.services() == state;
        return cachedOwner(ServerLifecycleHooks.getCurrentServer()) == owner;
    }

    /** Read-only projection: neither a load, adoption nor a native attribute write occurs here. */
    public static double conditionFactor(SocietyHunterProfile profile, double original) {
        if (profile == null || profile.status == HunterLifeStatus.DEAD || profile.canonical
                || !Double.isFinite(original) || original <= 0 || !((Object) profile instanceof NativePhysiologyCarrier carrier)) return original;
        Binding binding = carrier.hg$getPhysiologyBinding();
        if (binding == null || !current(binding.owner(), binding.services())
                || binding.services().life() != binding.life()
                || binding.owner().getHunterProfile(profile.hunterId) != profile
                || binding.life().person(profile.hunterId) != binding.person()
                || !binding.person().id().equals(profile.hunterId) || binding.person().canonical()
                || binding.life().physiologyPolicy() == null || binding.person().physiology() == null) return original;
        return original * binding.person().physiology().conditionFactor();
    }

    /** Original registration may replace a profile; the same original biography is retained. */
    public static void registered(HunterSocietySavedData owner, SocietyHunterProfile profile) {
        if (profile == null || !((Object) profile instanceof NativePhysiologyCarrier carrier)) return;
        var state = services(owner);
        if (!current(owner, state) || owner.getHunterProfile(profile.hunterId) != profile) return;
        var person = state.life().person(profile.hunterId);
        if (person == null || person.physiology() == null || person.canonical() || profile.canonical) {
            carrier.hg$setPhysiologyBinding(null); return;
        }
        var existing = carrier.hg$getPhysiologyBinding();
        if (existing != null && existing.owner() == owner && existing.services() == state
                && existing.life() == state.life() && existing.person() == person) return;
        carrier.hg$setPhysiologyBinding(new Binding(owner, state, state.life(), person));
    }

    /** Called only after the original outer factory load and all service decoding have completed. */
    public static void loaded(HunterSocietySavedData owner) {
        var state = services(owner);
        if (state == null || state.life().physiologyPolicy() == null) return;
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server != null && !server.isSameThread()) throw new IllegalStateException("Native physiology load requires the original owner thread");
        Loading previous = LOADING.get();
        LOADING.set(new Loading(owner, state));
        try {
            for (var person : state.life().people()) {
                if (person.physiology() == null) continue;
                var profile = owner.getHunterProfile(person.id());
                if (profile == null || profile.canonical) continue;
                registered(owner, profile);
                // Original profile load recalculated before its LifeState was decoded.
                // Re-run that same native owner once now that the condition binding is valid.
                HunterProgressionRules.recalculatePower(profile);
            }
        } finally {
            if (previous == null) LOADING.remove(); else LOADING.set(previous);
        }
    }

    /** Bounded LifeService work observes its own current native profile, including retired living people. */
    public static void observe(MinecraftServer server, HunterSocietySavedData owner, LifeState life,
                               UUID id, long cycle) {
        var state = services(owner);
        if (cachedOwner(server) != owner || state == null || state.life() != life || life.physiologyPolicy() == null) return;
        var person = life.person(id); if (person == null) return;
        double before = person.physiology() == null ? 1.0 : person.physiology().conditionFactor();
        boolean changed = life.observePhysiology(id, cycle, availability(owner, id));
        var profile = owner.getHunterProfile(id);
        if (profile != null) {
            registered(owner, profile);
            double after = person.physiology() == null ? 1.0 : person.physiology().conditionFactor();
            if (Double.compare(before, after) != 0) HunterProgressionRules.recalculatePower(profile);
        }
        if (changed) owner.setDirty();
    }

    public static HunterPhysiologyState.Availability availability(HunterSocietySavedData owner, UUID id) {
        var profile = owner.getHunterProfile(id);
        if (profile == null || !id.equals(profile.hunterId)) return HunterPhysiologyState.Availability.MISSING;
        if (profile.status == HunterLifeStatus.DEAD) return HunterPhysiologyState.Availability.DEAD;
        return profile.canonical || profile.status == null ? HunterPhysiologyState.Availability.INELIGIBLE
                : HunterPhysiologyState.Availability.PRESENT;
    }

    /** Re-project only an actually changed factor at the explicit original policy boundary. */
    public static void policyChanged(MinecraftServer server, HunterSocietySavedData owner,
                                     java.util.Map<UUID, Double> previousFactors) {
        var state = services(owner);
        if (cachedOwner(server) != owner || state == null || state.life().physiologyPolicy() == null) return;
        for (var person : state.life().people()) {
            var profile = owner.getHunterProfile(person.id());
            if (profile != null) {
                registered(owner, profile);
                double after = person.physiology() == null ? 1.0 : person.physiology().conditionFactor();
                if (Double.compare(previousFactors.getOrDefault(person.id(), 1.0), after) != 0)
                    HunterProgressionRules.recalculatePower(profile);
            }
        }
    }
}
