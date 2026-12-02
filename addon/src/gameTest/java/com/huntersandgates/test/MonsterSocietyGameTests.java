package com.huntersandgates.test;

import com.huntersandgates.monster.MonsterSocietySavedData;
import com.huntersandgates.monster.MonsterSocietyState;
import com.huntersandgates.monster.MonsterSocietyState.Region;
import com.huntersandgates.monster.MonsterSocietyState.Species;
import java.util.Arrays;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native SavedData adapter coverage without seeding the live test world's ecology. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class MonsterSocietyGameTests {
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void monsterEcologyPreservesPendingBorderWork(GameTestHelper helper) {
        long seed = helper.getLevel().getSeed();
        var west = new Region(0, 0);
        var east = new Region(1, 0);
        var state = new MonsterSocietyState(seed, 0);
        state.found(west, Species.FUNGAL, 0);
        state.found(east, Species.UNDEAD, 0);
        while (state.completedDay() < 6) state.advance(6, 32);
        state.advance(7, 1);
        helper.assertTrue(state.summary().pending(), "A partial day is present");
        var registries = helper.getLevel().registryAccess();
        var saved = new MonsterSocietySavedData(state);
        var encoded = saved.save(new CompoundTag(), registries);
        var restored = MonsterSocietySavedData.load(encoded, registries);
        helper.assertTrue(restored.healthy(seed) && !restored.healthy(seed ^ 1L), "Only the matching world seed is admitted");
        helper.assertTrue(Arrays.equals(state.encode(), restored.state().encode()), "Native NBT preserves the exact cursor");
        while (state.completedDay() < 14) state.advance(14, 32);
        while (restored.state().completedDay() < 14) restored.state().advance(14, 1);
        helper.assertTrue(Arrays.equals(state.encode(), restored.state().encode()), "Resumed work cannot duplicate border contacts");
        helper.assertTrue(restored.state().strategy(west).orElseThrow().contacts() > 0, "Actual simulated border encounters are retained");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void monsterEcologyPersistsExceptionalGuardIdentity(GameTestHelper helper) {
        var state = new MonsterSocietyState(0, 0);
        state.found(new Region(0, 0), Species.INSECTOID, 0);
        while (state.completedDay() < 120) state.advance(120, 32);
        helper.assertTrue(state.livingElites() > 0, "Seeded mature ecology develops an exceptional guard");
        var registries = helper.getLevel().registryAccess();
        var encoded = new MonsterSocietySavedData(state).save(new CompoundTag(), registries);
        var restored = MonsterSocietySavedData.load(encoded, registries);
        helper.assertTrue(restored.healthy(0), "Current native NBT schema is admitted");
        helper.assertTrue(Arrays.equals(state.encode(), restored.state().encode()), "Exceptional identities and assignments survive native save/load");
        for (var colony : restored.state().colonies()) {
            helper.assertTrue(restored.state().castes(colony.region()).total() == colony.guards(), "Specialized guards are not an extra population");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void monsterEcologyPreservesChampionGenerations(GameTestHelper helper) {
        // Explicit schema-4 fixture with two generations, one fallen and one alive.
        var seed = 77L;
        var region = new Region(0, 0);
        var initial = new MonsterSocietyState(seed, 0);
        var colony = initial.found(region, Species.UNDEAD, 0);
        byte[] fixture;
        try {
            var bytes = new java.io.ByteArrayOutputStream();
            try (var out = new java.io.DataOutputStream(bytes)) {
                out.writeInt(4); out.writeLong(seed); out.writeLong(63); out.writeBoolean(false); out.writeInt(1);
                out.writeInt(0); out.writeInt(0); out.writeUTF(colony.species().name());
                out.writeLong(colony.id().getMostSignificantBits()); out.writeLong(colony.id().getLeastSignificantBits());
                out.writeLong(0); out.writeLong(63); out.writeInt(1); out.writeInt(16); out.writeInt(5); out.writeInt(0);
                out.writeInt(120); out.writeInt(512); out.writeInt(120);
                out.writeLong(colony.id().getMostSignificantBits()); out.writeLong(colony.id().getLeastSignificantBits());
                out.writeInt(0); out.writeLong(0); out.writeLong(0); out.writeLong(-1); out.writeBoolean(false);
                out.writeByte(2);
                for (long day : new long[] {28, 56}) {
                    var id = java.util.UUID.nameUUIDFromBytes(("hg-elite-1:" + colony.id() + ":" + day).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    out.writeLong(id.getMostSignificantBits()); out.writeLong(id.getLeastSignificantBits());
                    out.writeUTF(MonsterSocietyState.EliteTrait.DEATH_WARDEN.name());
                    out.writeLong(day); out.writeLong(day == 28 ? 35 : -1);
                }
            }
            fixture = bytes.toByteArray();
        } catch (java.io.IOException impossible) { throw new java.io.UncheckedIOException(impossible); }
        var state = MonsterSocietyState.decode(fixture);
        var registries = helper.getLevel().registryAccess();
        var encoded = new MonsterSocietySavedData(state).save(new CompoundTag(), registries);
        var restored = MonsterSocietySavedData.load(encoded, registries);
        helper.assertTrue(restored.healthy(seed), "Schema 4 archive survives native NBT");
        var history = restored.state().eliteHistory(region);
        helper.assertTrue(history.equals(state.eliteHistory(region)) && history.size() == 2
                && !history.getFirst().alive() && history.getLast().alive(), "No lost predecessor or resurrection");
        helper.assertTrue(restored.state().castes(region).exceptional() == 1
                && restored.state().summary().population() == 22, "Only the living champion occupies an existing guard slot");
        helper.assertTrue(Arrays.equals(state.encode(), restored.state().encode()), "Archive round-trip preserves the exact state");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void monsterEcologyPreservesTravelingGuards(GameTestHelper helper) {
        var state = new MonsterSocietyState(0, 0);
        state.found(new Region(0, 0), Species.INSECTOID, 0);
        while (state.completedDay() < 31) state.advance(31, 32);
        helper.assertTrue(state.travelingGuards() > 0, "A naturally founded colony dispatches actual abstract guards");
        int roster = state.colonies().stream().mapToInt(MonsterSocietyState.Colony::population).sum();
        helper.assertTrue(state.summary().population() == roster + state.travelingGuards(), "Traveling guards counted exactly once");
        var registries = helper.getLevel().registryAccess();
        var encoded = new MonsterSocietySavedData(state).save(new CompoundTag(), registries);
        var restored = MonsterSocietySavedData.load(encoded, registries);
        helper.assertTrue(restored.healthy(0) && Arrays.equals(state.encode(), restored.state().encode()), "NBT preserves active mission identity and due day");
        while (state.completedDay() < 35) state.advance(35, 32);
        while (restored.state().completedDay() < 35) restored.state().advance(35, 1);
        helper.assertTrue(Arrays.equals(state.encode(), restored.state().encode()), "Interrupted travel and return resolve once");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void monsterEcologyPreservesPendingRaidsAndReports(GameTestHelper helper) {
        var home = new Region(0, 0); var east = new Region(1, 0);
        var initial = new MonsterSocietyState(1, 0);
        var a = initial.found(home, Species.UNDEAD, 0);
        var b = initial.found(east, Species.DEMON, 0);
        byte[] fixture;
        try {
            var bytes = new java.io.ByteArrayOutputStream();
            try (var out = new java.io.DataOutputStream(bytes)) {
                out.writeInt(5); out.writeLong(1); out.writeLong(30); out.writeBoolean(false); out.writeInt(2);
                for (var c : java.util.List.of(a, b)) {
                    boolean attacker = c.id().equals(a.id());
                    out.writeInt(c.region().x()); out.writeInt(c.region().z()); out.writeUTF(c.species().name());
                    out.writeLong(c.id().getMostSignificantBits()); out.writeLong(c.id().getLeastSignificantBits());
                    out.writeLong(0); out.writeLong(30); out.writeInt(1);
                    out.writeInt(attacker ? 24 : 12); out.writeInt(attacker ? 16 : 4); out.writeInt(0);
                    out.writeInt(240); out.writeInt(attacker ? 512 : 384); out.writeInt(120);
                    out.writeLong(c.id().getMostSignificantBits()); out.writeLong(c.id().getLeastSignificantBits());
                    out.writeInt(0); out.writeLong(0); out.writeLong(0); out.writeLong(-1);
                    out.writeBoolean(false); out.writeByte(0);
                }
                out.writeInt(0);
            }
            fixture = bytes.toByteArray();
        } catch (java.io.IOException impossible) { throw new java.io.UncheckedIOException(impossible); }
        var state = MonsterSocietyState.decode(fixture);
        while (state.completedDay() < 45) state.advance(45, 32);
        state.advance(46, 1);
        helper.assertTrue(state.expedition(home).orElseThrow().status() == com.huntersandgates.monster.MonsterExpeditions.Status.ENGAGING,
                "Real abstract scout and raid have reached a pending engagement");
        var registries = helper.getLevel().registryAccess();
        var restored = MonsterSocietySavedData.load(new MonsterSocietySavedData(state).save(new CompoundTag(), registries), registries);
        helper.assertTrue(restored.healthy(1) && Arrays.equals(state.encode(), restored.state().encode()),
                "Pending engagement survives the native NBT adapter");
        while (state.completedDay() < 47) state.advance(47, 32);
        while (restored.state().completedDay() < 47) restored.state().advance(47, 1);
        helper.assertTrue(Arrays.equals(state.encode(), restored.state().encode()), "Attack and withdrawal commit once across interrupted work");
        var report = restored.state().lastRaid(home).orElseThrow();
        helper.assertTrue(report.raidOutcome() == com.huntersandgates.monster.MonsterExpeditions.RaidOutcome.DISRUPTED
                && report.attackerLosses() == 1 && report.defenderLosses() == 2 && report.stockDisrupted() == 6,
                "Saved report contains the actual simulated casualties and resource debit");
        var archived = MonsterSocietySavedData.load(new MonsterSocietySavedData(restored.state()).save(new CompoundTag(), registries), registries);
        helper.assertTrue(archived.healthy(1) && archived.state().lastRaid(home).orElseThrow().equals(report),
                "Completed raid history survives native NBT");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void monsterEcologyPersistsAutonomousFactionRelations(GameTestHelper helper) {
        var state = new MonsterSocietyState(0, 0);
        var a = state.found(new Region(0, 0), Species.GOBLIN, 0);
        var b = state.found(new Region(1, 0), Species.ORC, 0);
        while (state.completedDay() < 35) state.advance(35, 32);
        var relation = state.relation(a.id(), b.id()).orElseThrow();
        helper.assertTrue(relation.stance() == com.huntersandgates.monster.MonsterDiplomacy.Stance.COOPERATIVE
                && relation.meetings() == 5, "Peaceful meetings earn cooperation after the slower-maturing tribe's initial shortage");
        state.advance(36, 1);
        var registries = helper.getLevel().registryAccess();
        var encoded = new MonsterSocietySavedData(state).save(new CompoundTag(), registries);
        var restored = MonsterSocietySavedData.load(encoded, registries);
        helper.assertTrue(restored.healthy(0) && Arrays.equals(state.encode(), restored.state().encode()), "Native NBT preserves the relation and pending work");
        while (state.completedDay() < 70) state.advance(70, 32);
        while (restored.state().completedDay() < 70) restored.state().advance(70, 1);
        helper.assertTrue(Arrays.equals(state.encode(), restored.state().encode()), "Reload cannot repeat faction meetings or supplies");
        // Real repair spending lowers the reserve; cooperation must pay aid from the other faction's actual surplus.
        var core = state.settlement(a.region()).orElseThrow();
        helper.assertTrue(state.damageSettlement(a.region(), core.id(), 1, 70)
                && restored.state().damageSettlement(a.region(), core.id(), 1, 70), "Equivalent living-core repair need is admitted");
        while (state.completedDay() < 77) state.advance(77, 32);
        while (restored.state().completedDay() < 77) restored.state().advance(77, 1);
        helper.assertTrue(Arrays.equals(state.encode(), restored.state().encode()), "Repair and diplomatic aid remain conserved across native NBT reload");
        helper.assertTrue(restored.state().relation(a.id(), b.id()).orElseThrow().suppliesShared() > 0,
                "Autonomous cooperating factions share existing resources after a real expense");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void monsterEcologyPhysicalDeathDebitsExistingGuard(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(net.minecraft.core.BlockPos.ZERO).above();
        var region = Region.atBlock(pos.getX(),pos.getZ());
        var state = new MonsterSocietyState(level.getSeed(),0);
        state.found(region,Species.ORC,0);
        int population = state.summary().population();
        var lease = state.reservePresence(region).orElseThrow();
        var guard = com.huntersandgates.monster.MonsterGuardEntity.create(level,lease);
        guard.setNoAi(true); guard.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        try {
            helper.assertTrue(level.addFreshEntity(guard) && guard.getUUID().equals(lease.id()), "Real projected entity owns the reserved guard identity");
            helper.assertTrue(state.summary().population() == population && state.colony(region).orElseThrow().guards() == 1, "Native admission does not add population");
            var profile = com.huntersandgates.monster.MonsterPresences.profile(lease.species(),lease.role());
            helper.assertTrue(Math.abs(guard.getMaxHealth()-profile.health()) < .01, "Real native attributes use the role profile");
            guard.setHealth(1);
            helper.assertTrue(guard.retreating(), "Low-health guard chooses its retreat condition");
            guard.hurt(level.damageSources().generic(),1000);
            helper.assertTrue(guard.isDeadOrDying(), "Actual native damage kills the guard");
            helper.assertTrue(com.huntersandgates.monster.MonsterGuardRuntime.finish(state,guard)
                    && !com.huntersandgates.monster.MonsterGuardRuntime.finish(state,guard), "The actual death settles only once");
            helper.assertTrue(state.physicalGuards() == 0 && state.summary().population() == population-1,
                    "Actual physical death consumes the reserved abstract member");
        } finally { guard.discard(); }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void monsterEcologyNativeCheckpointRecoversGuardAndSighting(GameTestHelper helper) {
        var level = helper.getLevel(); var region = new Region(0,0);
        var state = new MonsterSocietyState(level.getSeed(),0);
        state.found(region,Species.INSECTOID,0);
        var lease = state.reservePresence(region).orElseThrow();
        helper.assertTrue(state.observePresence(region,lease.id(),8,8), "Fixture commits a trusted observation");
        var registries = level.registryAccess();
        var encoded = new MonsterSocietySavedData(state).save(new CompoundTag(),registries);
        var restored = MonsterSocietySavedData.load(encoded,registries);
        helper.assertTrue(restored.healthy(level.getSeed()) && Arrays.equals(state.encode(),restored.state().encode()), "Schema 8 native NBT retains active guard and sighting");
        helper.assertTrue(restored.state().recoverPresences() == 1 && restored.state().recoverPresences() == 0,
                "Unsaved surviving entity returns exactly once at restart");
        helper.assertTrue(restored.state().knownSightings().getFirst().outcome() == com.huntersandgates.monster.MonsterPresences.SeenOutcome.RETURNED
                && restored.state().summary().population() == 9,"Recovery retains report, not a false defeat or new population");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void monsterEcologyPreservesUnreadableSavedData(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var corrupt = new CompoundTag();
        corrupt.putInt("schema", 1);
        corrupt.putByteArray("state", new byte[] {0, 0, 0, 127});
        var original = corrupt.copy();
        var restored = MonsterSocietySavedData.load(corrupt, registries);
        helper.assertTrue(!restored.healthy(helper.getLevel().getSeed()), "Unknown inner schema is read-only");
        helper.assertTrue(original.equals(restored.save(new CompoundTag(), registries)), "Invalid original bytes are retained");
        boolean denied = false;
        try { restored.state(); } catch (IllegalStateException expected) { denied = true; }
        helper.assertTrue(denied, "Quarantined data cannot enter the scheduler");
        helper.succeed();
    }
}
