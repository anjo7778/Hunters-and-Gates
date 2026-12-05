package com.huntersandgates.monster;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import static com.huntersandgates.monster.MonsterSocietyState.*;

/** Bounded memories of observed projectile wounds, owned by the original ecological individual. */
public final class MonsterAdaptation {
    public static final int MAX_OBSERVATIONS = 3;
    public static final long MIN_OBSERVATION_TICKS = 200, MEMORY_DAYS = 14;

    public record ProjectileMemory(UUID individual, Region home, long observedDay, long nativeTick,
                                   List<UUID> projectiles) {
        public ProjectileMemory {
            Objects.requireNonNull(individual); Objects.requireNonNull(home); projectiles = List.copyOf(projectiles);
            if (projectiles.contains(individual) || observedDay < 0 || nativeTick < 0
                    || projectiles.isEmpty() || projectiles.size() > MAX_OBSERVATIONS
                    || new HashSet<>(projectiles).size() != projectiles.size())
                throw new IllegalArgumentException("Invalid projectile observation");
        }
        public int observations() { return projectiles.size(); }
        public UUID projectile() { return projectiles.getLast(); }
        public int retainedObservations(long day) {
            return day >= observedDay && day - observedDay <= MEMORY_DAYS ? observations() : 0;
        }
    }

    private final NavigableMap<UUID, ProjectileMemory> memories = new TreeMap<>();
    public Optional<ProjectileMemory> memory(UUID individual) { return Optional.ofNullable(memories.get(individual)); }
    public int size() { return memories.size(); }

    /** These authored species can learn routes; no elemental immunity or universal intelligence is inferred. */
    public static boolean supportsRoutes(Species species) {
        return species != Species.FUNGAL && species != Species.UNDEAD;
    }
    public static boolean seeksCover(Species species) {
        return switch (species) {
            case GOBLIN, ORC, DRAGON, DEMON -> true;
            default -> false;
        };
    }

    /** The native adapter supplies a real accepted wound. This method cannot award XP or alter a population. */
    boolean observe(MonsterSocietyState state, MonsterPresences.Lease lease, UUID individual,
                    UUID projectile, long nativeTick, boolean enabled) {
        if (!state.difficulty().individualGrowth(enabled) || lease == null || individual == null || projectile == null || nativeTick < 0
                || individual.equals(projectile) || !supportsRoutes(lease.species())
                || state.presence(lease.home()).filter(lease::equals).isEmpty()
                || state.colony(lease.home()).filter(c -> !c.extinct()).isEmpty()
                || state.presenceVitals(lease.home()).filter(v -> v.individualId().equals(individual)).isEmpty()
                || state.evolution().individual(individual).filter(p -> p.home().equals(lease.home())).isEmpty()) return false;
        long day = state.colony(lease.home()).orElseThrow().lastDay();
        ProjectileMemory old = memories.get(individual);
        if (old != null && (!old.home().equals(lease.home()) || day < old.observedDay()
                || nativeTick <= old.nativeTick() || nativeTick - old.nativeTick() < MIN_OBSERVATION_TICKS
                || old.projectiles().contains(projectile))) return false;
        int retained = old == null ? 0 : old.retainedObservations(day);
        if (retained == MAX_OBSERVATIONS) return false;
        var projectiles = new ArrayList<UUID>(MAX_OBSERVATIONS);
        if (retained > 0) projectiles.addAll(old.projectiles());
        projectiles.add(projectile);
        memories.put(individual, new ProjectileMemory(individual, lease.home(), day, nativeTick, projectiles));
        return true;
    }

    /** Knowledge survives an ordinary unload, but a replacement cannot inherit a dead individual's memory. */
    void retire(UUID individual) { memories.remove(individual); }

    void write(DataOutputStream out) throws IOException {
        out.writeInt(memories.size());
        for (ProjectileMemory memory : memories.values()) {
            uuid(out, memory.individual()); out.writeInt(memory.home().x()); out.writeInt(memory.home().z());
            out.writeLong(memory.observedDay()); out.writeLong(memory.nativeTick());
            out.writeByte(memory.observations());
            for (UUID projectile : memory.projectiles()) uuid(out, projectile);
        }
    }
    void read(DataInputStream in, MonsterSocietyState state) throws IOException {
        read(in, state, false);
    }
    void read(DataInputStream in, MonsterSocietyState state, boolean policyLayout) throws IOException {
        int count = in.readInt();
        if (count < (policyLayout ? 0 : 1) || count > MAX_COLONIES * (MAX_ELITE_GENERATIONS + 1))
            throw new IllegalArgumentException("Invalid adaptation population");
        for (int n = 0; n < count; n++) {
            UUID identity = uuid(in); var home = new Region(in.readInt(), in.readInt());
            long day = in.readLong(), tick = in.readLong();
            int observations = in.readUnsignedByte();
            if (observations < 1 || observations > MAX_OBSERVATIONS)
                throw new IllegalArgumentException("Invalid adaptation source count");
            var projectiles = new ArrayList<UUID>(observations);
            for (int i = 0; i < observations; i++) projectiles.add(uuid(in));
            var memory = new ProjectileMemory(identity, home, day, tick, projectiles);
            var colony = state.colony(memory.home()).orElseThrow(() -> new IllegalArgumentException("Missing adaptation home"));
            var individual = state.evolution().individual(memory.individual()).orElseThrow(
                    () -> new IllegalArgumentException("Missing original adaptation identity"));
            if (!individual.home().equals(memory.home()) || !supportsRoutes(colony.species())
                    || memory.observedDay() < colony.founded() || memory.observedDay() > colony.lastDay()
                    || memories.putIfAbsent(memory.individual(), memory) != null)
                throw new IllegalArgumentException("Foreign or inconsistent adaptation memory");
        }
    }
    private static void uuid(DataOutputStream out, UUID id) throws IOException {
        out.writeLong(id.getMostSignificantBits()); out.writeLong(id.getLeastSignificantBits());
    }
    private static UUID uuid(DataInputStream in) throws IOException { return new UUID(in.readLong(), in.readLong()); }
}
