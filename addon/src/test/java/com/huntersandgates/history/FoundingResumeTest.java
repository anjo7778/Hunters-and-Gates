package com.huntersandgates.history;

import com.huntersandgates.society.generation.*;
import java.io.*;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.history.WorldChronicle.*;
import static org.junit.jupiter.api.Assertions.*;

class FoundingResumeTest {
    private static final long SEED = 316;
    private static final UUID REGION = CivicChronicleSource.countryRegion(SEED, 0);

    // Small manifest slice only. Native quotas and registration remain with the founding owner.
    private static SocietyGenerationStorage.Snapshot prepare(Era era) {
        var plan = SocietyGenerationPlan.original(SEED, null, SocietyGenerationPlan.Era.valueOf(era.name()),
                SocietyGenerationPlan.Population.SMALL);
        var settings = new SocietyGenerationSettings(plan, true, true, true,
                SocietyGenerationSettings.EventIntensity.NORMAL, true);
        var vacancies = Map.of("guild-0", 2, "guild-1", 1);
        var guilds = FoundingGuildManifest.from(plan, FoundingGuildNames.allocate(
                plan, vacancies.keySet(), List.of(), List.of()));
        var leaders = guilds.names().values().stream().map(FoundingGuildNames.Names::leader).toList();
        var roster = FoundingIndependentRoster.plan(plan, 4, leaders);
        var members = FoundingGuildMemberRoster.plan(plan, guilds, roster, vacancies, List.of());
        return SocietyGenerationStorage.Snapshot.configured(settings, guilds,
                new FoundingIndependentRoster.Progress(roster, 0), members);
    }

    private static CompoundTag restart(SocietyGenerationStorage.Snapshot population, WorldChronicle history)
            throws IOException {
        var root = new CompoundTag();
        SocietyGenerationStorage.write(population, root);
        ChronicleStorage.write(ChronicleStorage.Snapshot.configured(history), root);
        assertEquals(Set.of(SocietyGenerationStorage.TAG_KEY, ChronicleStorage.TAG_KEY), root.getAllKeys());
        var bytes = new ByteArrayOutputStream();
        NbtIo.write(root, new DataOutputStream(bytes));
        return NbtIo.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
    }

    private static SocietyGenerationStorage.Snapshot advance(SocietyGenerationStorage.Snapshot state,
            int stop, Set<UUID> ids) {
        var progress = state.independents();
        while (progress.cursor() < stop) {
            int slot = progress.cursor();
            assertTrue(ids.add(FoundingEliteIdentity.id(state.settings().plan(), slot)));
            progress = progress.commit(slot);
        }
        return SocietyGenerationStorage.Snapshot.configured(state.settings(), state.guilds(), progress,
                state.guildMembers());
    }

    private static Set<UUID> resume(SocietyGenerationStorage.Snapshot population) throws IOException {
        var plan = population.settings().plan();
        var era = Era.valueOf(plan.era().name());
        var initial = WorldChronicle.newWorld(SEED, plan.seed(), 0, era, List.of(REGION));
        var identities = new HashSet<UUID>();
        for (var entry : population.guildMembers().members().entrySet()) {
            for (int i = 0; i < entry.getValue().size(); i++)
                assertTrue(identities.add(FoundingGuildMemberIdentity.id(plan, entry.getKey(), i)));
        }
        var checkpoint = advance(population, 2, identities);
        var tag = restart(checkpoint, initial);
        var saved = SocietyGenerationStorage.read(tag);
        assertEquals(checkpoint, saved);
        var history = ChronicleStorage.read(tag).chronicle();
        assertEquals(initial.snapshot(), history.snapshot());
        assertEquals(era, history.recognizedEra(REGION, 0));
        assertEquals(era == Era.ESTABLISHED ? List.of(Kind.EARLY_GATE_ACCOUNTS, Kind.INSTITUTIONAL_HISTORY)
                        : List.of(), history.snapshot().events().stream().map(Event::kind).toList());
        assertTrue(history.snapshot().events().stream().allMatch(e ->
                e.origin() == Origin.BACKSTORY && e.subjects().isEmpty() && e.cycle() < 0));
        assertTrue(history.milestone(REGION, Kind.GUILD_FUNCTIONAL_OBSERVED).isEmpty());
        assertTrue(history.milestone(REGION, Kind.ASSOCIATION_STAFFED_OBSERVED).isEmpty());
        assertTrue(history.milestone(REGION, Kind.RAID_CLEARED).isEmpty());
        assertEquals(0, history.pendingCount());
        assertThrows(IllegalStateException.class, () -> saved.independents().commit(1));
        assertEquals(checkpoint.independents().nextName(), saved.independents().nextName());

        int slots = population.independents().roster().names().size();
        var completed = advance(saved, slots, identities);
        assertEquals(advance(population, slots, new HashSet<>()), completed);
        assertEquals(0, completed.independents().remaining());
        assertEquals(slots + population.guildMembers().total(), identities.size());
        var finalTag = restart(completed, history);
        assertEquals(completed, SocietyGenerationStorage.read(finalTag));
        assertEquals(initial.snapshot(), ChronicleStorage.read(finalTag).chronicle().snapshot());
        assertThrows(IllegalStateException.class, () -> SocietyGenerationStorage.read(finalTag)
                .independents().commit(slots));
        return identities;
    }

    @Test void firstAwakeningAndEstablishedResumeWithStableIdentitiesAndDistinctHistory() throws IOException {
        var early = prepare(Era.FIRST_AWAKENING);
        var mature = prepare(Era.ESTABLISHED);
        assertEquals(early.guilds(), mature.guilds());
        assertEquals(early.guildMembers(), mature.guildMembers());
        assertEquals(early.independents(), mature.independents());
        assertEquals(resume(early), resume(mature));
    }
    @Test void separatelyReadableMismatchedEraFailsTheFoundingSnapshotComparison() throws IOException {
        var settings = prepare(Era.FIRST_AWAKENING);
        var wrong = WorldChronicle.newWorld(SEED, settings.settings().plan().seed(), 0, Era.ESTABLISHED, List.of(REGION));
        var saved = restart(settings, wrong);
        var population = SocietyGenerationStorage.read(saved);
        var actual = ChronicleStorage.read(saved).chronicle();
        assertEquals(settings, population);
        assertEquals(wrong.snapshot(), actual.snapshot());
        var plan = population.settings().plan();
        // Match the original fresh-install predicate. This test never initializes native progress.
        var expected = WorldChronicle.newWorld(actual.seed(), plan.seed(), 0,
                Era.valueOf(plan.era().name()), actual.regions());
        assertNotEquals(expected.snapshot(), actual.snapshot());
        var valid = restart(settings, expected);
        assertEquals(expected.snapshot(), ChronicleStorage.read(valid).chronicle().snapshot());
    }
}
